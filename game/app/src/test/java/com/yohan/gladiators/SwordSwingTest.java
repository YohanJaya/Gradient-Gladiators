package com.yohan.gladiators;

import org.junit.jupiter.api.Test;

import java.util.List;

import static com.yohan.gladiators.Fighters.fighterAt;
import static org.junit.jupiter.api.Assertions.*;

class SwordSwingTest {

    private static final float RANGE = 2f;
    private static final float DAMAGE = 25f;

    /** Swings once from the origin, facing -Z, and returns the target's health. */
    private static float healthAfterSwing(Character target) {
        new SwordSwing(1f, RANGE, DAMAGE, List.of(target)).use(fighterAt(0, 0));
        return target.getHealth().getCurrent();
    }

    @Test
    void hitsATargetInFrontAndInRange() {
        assertEquals(75, healthAfterSwing(fighterAt(0, -1.5f)));
    }

    @Test
    void missesATargetOutOfRange() {
        assertEquals(100, healthAfterSwing(fighterAt(0, -2.5f)));
    }

    @Test
    void missesATargetBehind() {
        assertEquals(100, healthAfterSwing(fighterAt(0, 1.5f)));
    }

    @Test
    void missesATargetDirectlyToTheSide() {
        assertEquals(100, healthAfterSwing(fighterAt(1.5f, 0)));
    }

    @Test
    void hitsOnlyOncePerCooldown() {
        Character target = fighterAt(0, -1f);
        SwordSwing swing = new SwordSwing(1f, RANGE, DAMAGE, List.of(target));
        Character attacker = fighterAt(0, 0);

        swing.use(attacker);
        swing.use(attacker);

        assertEquals(75, target.getHealth().getCurrent());
    }
}
