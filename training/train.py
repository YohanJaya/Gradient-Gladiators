# Usage:
#   python train.py                                   # original Brute fight run
#   python train.py --steps 50000 --name archer_test  # quick Archer sanity run
#   python train.py --steps 1000000 --name fight_archer
# Start the game first: ./gradlew run --args="--headless --rl --archer"  (drop --archer for the Brute)
import argparse

from stable_baselines3 import PPO
from gladiator_env import GladiatorEnv

parser = argparse.ArgumentParser()
parser.add_argument("--steps", type=int, default=200_000)
parser.add_argument("--name", default="fight_brute", help="model file name, saved to ../models/<name>")
args = parser.parse_args()

env = GladiatorEnv()

model = PPO(
    "MlpPolicy",
    env,
    verbose=1,
    tensorboard_log="tb_logs/",
)

model.learn(total_timesteps=args.steps, tb_log_name=args.name)
model.save(f"../models/{args.name}")
