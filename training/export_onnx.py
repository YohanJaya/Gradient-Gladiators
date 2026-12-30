"""
Export the trained PPO policy to ONNX so Java can run it directly.

SB3's saved zip contains a full Python PPO object (optimizer state, env refs,
etc.) that Java cannot read. We strip it down to just the policy network
wrapped as a plain nn.Module and export that.
"""

import argparse

import torch
import torch.nn as nn
from stable_baselines3 import PPO



class PolicyWrapper(nn.Module):
    """Takes a (batch, observations) tensor, returns a (batch, 4) action tensor.

    Output layout: [move_x, move_z, turn, attack_logit]. Java treats
    attack_logit > 0.5 as "attack".
    """

    def __init__(self, policy):
        super().__init__()
        self.policy = policy
        space = policy.action_space
        self.register_buffer("low", torch.as_tensor(space.low, dtype=torch.float32))
        self.register_buffer("high", torch.as_tensor(space.high, dtype=torch.float32))

    def forward(self, obs: torch.Tensor) -> torch.Tensor:
        # Skip the Normal distribution (not traceable): the deterministic
        # action is just the mean, clipped to the action bounds like SB3 does.
        features = self.policy.extract_features(obs)
        latent_pi = self.policy.mlp_extractor.forward_actor(features)
        mean = self.policy.action_net(latent_pi)
        return torch.max(torch.min(mean, self.high), self.low)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--name", default="fight_brute", help="model name in ../models, without extension")
    name = parser.parse_args().name
    MODEL_IN = f"../models/{name}.zip"
    MODEL_OUT = f"../models/{name}.onnx"

    model = PPO.load(MODEL_IN, device="cpu")
    wrapper = PolicyWrapper(model.policy).eval()
    obs_len = model.observation_space.shape[0]   # whatever this model was trained with

    dummy = torch.zeros(1, obs_len, dtype=torch.float32)

    torch.onnx.export(
        wrapper,
        dummy,
        MODEL_OUT,
        input_names=["input"],
        output_names=["output"],
        dynamic_axes={"input": {0: "batch"}, "output": {0: "batch"}},
        opset_version=17,
    )
    print(f"Wrote {MODEL_OUT}")

    # Sanity check: load it back and confirm the output shape.
    import onnxruntime as ort
    import numpy as np

    sess = ort.InferenceSession(MODEL_OUT, providers=["CPUExecutionProvider"])
    out = sess.run(None, {"input": np.zeros((1, obs_len), dtype=np.float32)})
    print(f"Input names : {[i.name for i in sess.get_inputs()]}")
    print(f"Output names: {[o.name for o in sess.get_outputs()]}")
    print(f"Output shape: {out[0].shape}  (expected (1, 4))")


if __name__ == "__main__":
    main()
