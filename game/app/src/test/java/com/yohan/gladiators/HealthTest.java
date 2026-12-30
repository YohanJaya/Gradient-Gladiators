package com.yohan.gladiators;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HealthTest {

    @Test
    void startsFull() {
        Health health = new Health(80);
        assertEquals(80, health.getCurrent());
        assertEquals(1f, health.getFraction());
        assertFalse(health.isDead());
    }

    @Test
    void damageNeverGoesBelowZero() {
        Health health = new Health(50);
        health.damage(70);
        assertEquals(0, health.getCurrent());
        assertTrue(health.isDead());
    }

    @Test
    void healNeverGoesAboveMax() {
        Health health = new Health(50);
        health.damage(10);
        health.heal(30);
        assertEquals(50, health.getCurrent());
    }

    @Test
    void resetRefillsADeadFighter() {
        Health health = new Health(50);
        health.damage(50);
        health.reset();
        assertEquals(50, health.getCurrent());
        assertFalse(health.isDead());
    }
}
