package com.yohan.gladiators;

import com.jme3.math.Vector3f;

public class BruteRewardFunction implements RewardFunction {

    private float lastDistance     = -1f;
    private float lastKnightHealth = -1f;
    private float lastBruteHealth  = -1f;

    @Override
    public float compute(Character brute, Character knight) {
        Vector3f delta = knight.getNode().getWorldTranslation().subtract(brute.getNode().getWorldTranslation());
        delta.y = 0;
        float distance = delta.length();

        float reward = 0f;

        if (lastDistance >= 0) {
            reward += 0.1f * (lastDistance - distance);
        }

        float knightHealth = knight.getHealth().getCurrent();
        if (lastKnightHealth >= 0 && knightHealth < lastKnightHealth) {
            reward += 1f * (lastKnightHealth - knightHealth);
        }

        float bruteHealth = brute.getHealth().getCurrent();
        if (lastBruteHealth >= 0 && bruteHealth < lastBruteHealth) {
            reward -= 0.5f * (lastBruteHealth - bruteHealth);
        }

        if (knightHealth <= 0) reward += 10f;
        if (bruteHealth  <= 0) reward -= 10f;

        reward -= 0.01f;

        lastDistance     = distance;
        lastKnightHealth = knightHealth;
        lastBruteHealth  = bruteHealth;

        return reward;
    }

    @Override
    public boolean isDone(Character brute, Character knight) {
        return knight.getHealth().getCurrent() <= 0
            || brute.getHealth().getCurrent()  <= 0;
    }

    @Override
    public void reset() {
        lastDistance     = -1f;
        lastKnightHealth = -1f;
        lastBruteHealth  = -1f;
    }
}