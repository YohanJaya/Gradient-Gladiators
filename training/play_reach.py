from stable_baselines3 import PPO
from gladiator_env import GladiatorEnv

def main():
    env = GladiatorEnv(host="127.0.0.1", port=5555)
    model = PPO.load("../models/reach_brute", device="cpu")

    obs, _ = env.reset()
    ep_reward = 0.0
    episodes = 0
    while episodes < 20:
        action, _ = model.predict(obs, deterministic=True)
        obs, reward, terminated, truncated, _ = env.step(action)
        ep_reward += reward
        if terminated or truncated:
            episodes += 1
            print(f"Episode {episodes} reward={ep_reward:.2f}")
            ep_reward = 0.0
            obs, _ = env.reset()
    env.close()

if __name__ == "__main__":
    main()
