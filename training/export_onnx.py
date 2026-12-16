"""
Export the trained PPO policy to ONNX so Java can run it directly.

SB3's saved zip contains a full Python PPO object (optimizer state, env refs,
etc.) that Java cannot read. We strip it down to just the policy network
wrapped as a plain nn.Module and export that.
"""

import torch
import torch.nn as nn
from stable_baselines3 import PPO


OBS_LEN = 14
MODEL_IN = "../models/fight_brute.zip"
MODEL_OUT = "../models/fight_brute.onnx"


class PolicyWrapper(nn.Module):
    """Takes a (batch, 14) obs tensor, returns a (batch, 4) action tensor.

    Output layout: [move_x, move_z, turn, attack_logit]. Java treats
    attack_logit > 0.5 as "attack".
    """

    def __init__(self, policy):
        super().__init__()
        self.policy = policy

    def forward(self, obs: torch.Tensor) -> torch.Tensor:
        # deterministic=True -> mean of the Gaussian for continuous dims
        actions, _, _ = self.policy(obs, deterministic=True)
        return actions


def main():
    model = PPO.load(MODEL_IN, device="cpu")
    wrapper = PolicyWrapper(model.policy).eval()

    dummy = torch.zeros(1, OBS_LEN, dtype=torch.float32)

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
    out = sess.run(None, {"input": np.zeros((1, OBS_LEN), dtype=np.float32)})
    print(f"Input names : {[i.name for i in sess.get_inputs()]}")
    print(f"Output names: {[o.name for o in sess.get_outputs()]}")
    print(f"Output shape: {out[0].shape}  (expected (1, 4))")


if __name__ == "__main__":
    main()
