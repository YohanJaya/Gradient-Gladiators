from stable_baselines3 import PPO
from gladiator_env import GladiatorEnv

def main():
    env = GladiatorEnv(host="127.0.0.1", port=5555)

    model = PPO(
        "MlpPolicy",
        env,
        verbose=1,
        tensorboard_log="./tb_logs/",
    )

    model.learn(total_timesteps=50_000)
    model.save("../models/reach_brute")

    env.close()
    print("Training complete. Model saved.")

if __name__ == "__main__":
    main()