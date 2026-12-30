package com.yohan.gladiators;

import com.jme3.math.Vector3f;
import com.jme3.scene.Geometry;
import com.jme3.scene.shape.Box;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.yohan.gladiators.Fighters.fighterAt;
import static org.junit.jupiter.api.Assertions.*;

class ProjectileTest {

    private int hits = 0;
    private int misses = 0;

    private final Projectile arrow = new Projectile(
            new Geometry("arrow", new Box(0.1f, 0.1f, 0.1f)), 20f, new Projectile.Listener() {
        @Override public void onHit(Character owner, Character target) { hits++; }
        @Override public void onMiss(Character owner)                  { misses++; }
    });

    /** Fires from the origin towards -Z and flies for two seconds. */
    private void shootAt(Character target, float maxRange) {
        arrow.launch(new Vector3f(), new Vector3f(0, 0, -10), 15, fighterAt(0, 0), List.of(target), maxRange);
        for (int i = 0; i < 60; i++) arrow.update(1f / 30f);
    }

    @Test
    void damagesTheTargetItReachesOnce() {
        Character target = fighterAt(0, -5);
        shootAt(target, 15);

        assertEquals(85, target.getHealth().getCurrent());
        assertEquals(1, hits);
        assertEquals(0, misses);
        assertFalse(arrow.isActive());
    }

    @Test
    void countsAsAMissWhenItRunsOutOfRange() {
        Character target = fighterAt(0, -10);
        shootAt(target, 6);

        assertEquals(100, target.getHealth().getCurrent());
        assertEquals(1, misses);
        assertFalse(arrow.isActive());
    }
}
