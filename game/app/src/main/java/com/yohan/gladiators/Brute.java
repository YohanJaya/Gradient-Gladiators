package com.yohan.gladiators;
import java.util.ArrayList;
import java.util.List;

public class Brute extends Character {

    private final List<Character> TARGETS = new ArrayList<>();
    private HealthBar healthBar;

    public Brute(String name, float speed, Health health, GameConfig config) {
        this(name, speed, health,
                config.getFloat("brute.swordCooldown"),
                config.getFloat("brute.attackStartRange"),
                config.getFloat("brute.swordDamage"));
        setCollision(new ArenaCollision(config));   // COLLISION
    }

    protected Brute(String name, float speed, Health health, float cooldown, float range, float damage) {
        super(name, speed, health);
        setSwordSwing(new SwordSwing(cooldown, range, damage, TARGETS));
    }

    public void addTarget(Character target) {
        TARGETS.add(target);
    }

    public void setHealthBar(HealthBar bar) {
        this.healthBar = bar;
    }

    public HealthBar getHealthBar() {
        return healthBar;
    }
}