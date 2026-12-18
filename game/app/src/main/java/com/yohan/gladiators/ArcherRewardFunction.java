package com.yohan.gladiators;

import com.jme3.math.Vector3f;

/**
 * Rewards the Archer for holding its comfort zone and landing arrows,
 * not for closing in on the Knight (that would teach it to act like a Brute).
 */
public class ArcherRewardFunction implements RewardFunction {

    private static final float IN_BAND_BONUS    = 0.01f;
    private static final float OUT_OF_BAND_RATE = 0.01f;

    private final float preferredMin;
    private final float preferredMax;
    private final float sweetSpot;       // middle of the band, the pull-back target
    private final float arrowHitReward;
    private final float arrowMissPenalty;
    private final ProjectilePool arrows;

    public ArcherRewardFunction(GameConfig config, ProjectilePool arrows) {
        this.preferredMin = config.getFloat("archer.preferredMin");
        this.preferredMax = config.getFloat("archer.preferredMax");
        this.sweetSpot = (preferredMin + preferredMax) / 2f;
        this.arrowHitReward = config.getFloat("archer.arrowHitReward");
        this.arrowMissPenalty = config.getFloat("archer.arrowMissPenalty");
        this.arrows = arrows;
    }

    @Override
    public float compute(Character archer, Character knight) {
        Vector3f delta = knight.getNode().getWorldTranslation().subtract(archer.getNode().getWorldTranslation());
        delta.y = 0;
        float distance = delta.length();

        float reward = 0f;

        if (distance >= preferredMin && distance <= preferredMax) {
            reward += IN_BAND_BONUS;
        } else {
            reward -= OUT_OF_BAND_RATE * Math.abs(distance - sweetSpot);
        }

        reward += arrowHitReward * arrows.consumeHits();
        reward -= arrowMissPenalty * arrows.consumeMisses();

        if (knight.getHealth().getCurrent() <= 0) reward += 10f;
        if (archer.getHealth().getCurrent() <= 0) reward -= 10f;

        return reward;
    }

    @Override
    public boolean isDone(Character archer, Character knight) {
        return knight.getHealth().getCurrent() <= 0
            || archer.getHealth().getCurrent()  <= 0;
    }

    @Override
    public void reset() {
        arrows.consumeHits();
        arrows.consumeMisses();
    }
}
