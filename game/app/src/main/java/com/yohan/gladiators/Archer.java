package com.yohan.gladiators;

import java.util.ArrayList;
import java.util.List;

public class Archer extends Character {

    private final List<Character> TARGETS = new ArrayList<>();
    private final float preferredDistance;
    private HealthBar healthBar;

    public Archer(String name, float speed, Health health, GameConfig config, ProjectilePool pool) {
        super(name, speed, health);
        setCollision(new ArenaCollision(config));   // COLLISION
        float cooldown = config.getFloat("archer.arrowCooldown");
        float range    = config.getFloat("archer.arrowRange");
        float damage   = config.getFloat("archer.arrowDamage");
        float arrowSpd = config.getFloat("archer.arrowSpeed");
        this.preferredDistance = config.getFloat("archer.preferredDistance");
        setArrowShot(new ArrowShot(cooldown, range, damage, arrowSpd, TARGETS, pool));
    }

    public void addTarget(Character target) {
        TARGETS.add(target);
    }

    /** How far the Archer tries to stay from the Knight. */
    public float getPreferredDistance() {
        return preferredDistance;
    }

    public void setHealthBar(HealthBar bar) {
        this.healthBar = bar;
    }

    public HealthBar getHealthBar() {
        return healthBar;
    }
}
