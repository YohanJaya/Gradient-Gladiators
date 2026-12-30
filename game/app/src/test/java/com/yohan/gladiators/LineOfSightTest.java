package com.yohan.gladiators;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LineOfSightTest {

    private final GameConfig config = new GameConfig("game.properties");

    /** The last observation value for an Archer at (x, z) and a Knight at (15, 10). */
    private float seenFrom(float x, float z) {
        Player knight = new Player("Knight", 5f, new Health(100), config);
        knight.getNode().setLocalTranslation(15, 1.1f, z == 0 ? 0 : 10);
        float[] obs = new Observation(config).toArray(Fighters.fighterAt(x, z), knight,
                new float[RaySensor.RAY_COUNT]);
        assertEquals(Observation.LENGTH, obs.length);
        return obs[Observation.LENGTH - 1];
    }

    @Test
    void isOneOnOpenGround() {
        assertEquals(1f, seenFrom(5, 0));
    }

    @Test
    void isZeroWithAPillarInTheWay() {
        assertEquals(0f, seenFrom(5, 10));
    }
}
