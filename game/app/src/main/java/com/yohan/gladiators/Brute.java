package com.yohan.gladiators;
import java.util.ArrayList;
import java.util.List;

public class Brute extends Character {

    private final List<Character> TARGETS = new ArrayList<>();
    private HealthBar healthBar;

    public Brute(String name, float speed, Health health, GameConfig config) {
        super(name, speed, health);
        float cooldown = config.getFloat("brute.swordCooldown");
        float range    = config.getFloat("brute.attackStartRange");
        float damage   = config.getFloat("brute.swordDamage");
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