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
        setCollision(new ArenaCollision(config));   // COLLISION
        float swordCooldown = config.getFloat("knight.swordCooldown");
        float swordRange    = config.getFloat("knight.swordRange");
        float swordDamage   = config.getFloat("knight.swordDamage");

        setDash(new Dash(DASH_COOLDOWN, DASH_DURATION, DASH_SPEED_MULTIPLIER));
        setSwordSwing(new SwordSwing(swordCooldown, swordRange, swordDamage, TARGETS));
        setShieldBlock(new ShieldBlock(SHIELD_COOLDOWN, SHIELD_DURATION));
    }

    // Knives fly like arrows, so they reuse ArrowShot. Null until equipKnives is called.
    // KNIFE: the throwing ability
    private ArrowShot knifeThrow;
    // KNIFE: the living Archers, the only things knives can hit
    private final List<Character> RANGED_TARGETS = new ArrayList<>();

    // KNIFE: set up the ability from game.properties
    /** Gives the Knight throwing knives. They fly from their own pool so they never count as Archer arrows. */
    public void equipKnives(ProjectilePool knives, GameConfig config) {
        knifeThrow = new ArrowShot(
                config.getFloat("knight.knifeCooldown"),
                config.getFloat("knight.knifeRange"),
                config.getFloat("knight.knifeDamage"),
                config.getFloat("knight.knifeSpeed"),
                RANGED_TARGETS, knives);
    }

    // KNIFE: true only while an Archer is alive
    /** Knives are only available while an enemy that shoots from a distance is alive. */
    public boolean canThrowKnives() {
        return knifeThrow != null && RANGED_TARGETS.stream().anyMatch(target -> !target.isDead());
    }

    // KNIFE: throw one knife (does nothing without an Archer)
    @Override
    public void throwKnife() {
        if (canThrowKnives()) {
            knifeThrow.use(this);
        }
    }

    // KNIFE: count down the knife cooldown each frame
    @Override
    public void update(float tpf) {
        if (knifeThrow != null) knifeThrow.update(tpf);
        super.update(tpf);
    }

    // KNIFE: called when an Archer spawns
    public void addRangedTarget(Character target) {
        RANGED_TARGETS.add(target);
    }

    public void addTarget(Character target) {
        TARGETS.add(target);
    }

    public void removeTarget(Character target) {
        TARGETS.remove(target);
        // KNIFE: a dead Archer is no longer a target
        RANGED_TARGETS.remove(target);
    }
}