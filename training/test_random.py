"""
Random-action smoke test for the RLBridge.

How to run (TWO terminals):

  Terminal 1 (Java, in the game/ folder):
      ./gradlew run --args="--rl --port=5555"

  Terminal 2 (Python, in the training/ folder):
      pip install gymnasium numpy
      python test_random.py

If the obs numbers change and nothing crashes, the bridge works.
"""

import numpy as np
from gladiator_env import GladiatorEnv

N_STEPS = 50

def main():
    env = GladiatorEnv(host="127.0.0.1", port=5555)
    obs, _ = env.reset()
    print(f"First observation: {np.round(obs, 2)}")

    for i in range(N_STEPS):
        action = env.action_space.sample()
        obs, reward, done, truncated, info = env.step(action)
        print(f"step {i:02d}  action={np.round(action, 2)}  "
              f"dist={obs[0]:.2f}  brute_hp={obs[3]:.2f}  "
              f"reward={reward:+.2f}  done={done}")

    env.close()
    print("Done. If you saw changing numbers and no crash, the bridge works.")

if __name__ == "__main__":
    main()
