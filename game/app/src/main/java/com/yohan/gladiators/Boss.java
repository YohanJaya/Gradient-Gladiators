package com.yohan.gladiators;

/**
 * BOSS: the last enemy. A bigger, tougher Brute with a longer, heavier swing,
 * driven by the hand-written Brute rules. Its numbers are the boss.* settings.
 */
public class Boss extends Brute {

    public Boss(Health health, GameConfig config) {
        super("Boss", config.getFloat("boss.speed"), health,
                config.getFloat("boss.swordCooldown"),
                config.getFloat("boss.swordRange"),
                config.getFloat("boss.swordDamage"));
        setCollision(new ArenaCollision(config));   // COLLISION
        setRadius(0.8f);                            // the Boss is wider
    }
}
