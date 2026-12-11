# train_fight.py
from stable_baselines3 import PPO
from gladiator_env import GladiatorEnv

env = GladiatorEnv()

model = PPO(
    "MlpPolicy",
    env,
    verbose=1,
    tensorboard_log="tb_logs/",
)

model.learn(total_timesteps=200_000)        #  4× longer than reach
model.save("../models/fight_brute")         #  new filename