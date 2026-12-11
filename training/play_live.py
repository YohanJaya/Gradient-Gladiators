"""Live playtest: Python drives the Brute with the trained model, you control the Knight.
Never resets the episode, so the Brute keeps chasing you around the arena."""
from stable_baselines3 import PPO
from gladiator_env import GladiatorEnv

def main():
    env = GladiatorEnv(host="127.0.0.1", port=5555)
    model = PPO.load("../models/reach_brute", device="cpu")

    obs, _ = env.reset()
    print("Model loaded. Move the Knight with WASD + mouse. Ctrl-C to stop.")
    try:
        while True:
            action, _ = model.predict(obs, deterministic=True)
            obs, _, _, _, _ = env.step(action)   # ignore done, never reset
    except KeyboardInterrupt:
        pass
    finally:
        env.close()

if __name__ == "__main__":
    main()
