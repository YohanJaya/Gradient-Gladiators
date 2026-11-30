package com.yohan.gladiators;

import java.util.ArrayList;
import java.util.List;

public class Player extends Character {

    private static final float DASH_DURATION = 2f;
    private static final float DASH_COOLDOWN = 5f;
    private static final float DASH_SPEED_MULTIPLIER = 2.5f;

    private static final float SHIELD_COOLDOWN = 3f;
    private static final float SHIELD_DURATION = 2f;

    private final List<Character> TARGETS = new ArrayList<>();

    public Player(String name, float speed, Health health, GameConfig config) {
        super(name, speed, health);
        float swordCooldown = config.getFloat("knight.swordCooldown");
        float swordRange    = config.getFloat("knight.swordRange");
        float swordDamage   = config.getFloat("knight.swordDamage");

        setDash(new Dash(DASH_COOLDOWN, DASH_DURATION, DASH_SPEED_MULTIPLIER));
        setSwordSwing(new SwordSwing(swordCooldown, swordRange, swordDamage, TARGETS));
        setShieldBlock(new ShieldBlock(SHIELD_COOLDOWN, SHIELD_DURATION));
    }

    public void addTarget(Character target) {
        TARGETS.add(target);
    }

    public void removeTarget(Character target) {
        TARGETS.remove(target);
    }
}