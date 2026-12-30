package com.yohan.gladiators;

import com.jme3.math.Vector3f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Default arena: size 40, so walls end at 19.5 and pillars cover 9..11 around (+-10, +-10). */
class CollisionTest {

    private final GameConfig config = new GameConfig("game.properties");

    /** Walks the Knight from (x, z) in the given direction for some seconds. */
    private Vector3f walk(float x, float z, Vector3f direction, float seconds) {
        Player knight = new Player("Knight", 5f, new Health(100), config);
        knight.getNode().setLocalTranslation(x, 1.1f, z);
        for (int i = 0; i < seconds * 30; i++) knight.move(direction, 1f / 30f);
        return knight.getNode().getLocalTranslation();
    }

    @Test
    void stopsAtAWall() {
        Vector3f end = walk(0, 0, new Vector3f(1, 0, 0), 10);
        assertEquals(19f, end.x, 0.001f);
    }

    @Test
    void stopsAtAPillar() {
        Vector3f end = walk(5, 10, new Vector3f(1, 0, 0), 3);
        assertEquals(8.5f, end.x, 0.001f);
        assertEquals(10f, end.z, 0.001f);
    }

    @Test
    void slidesPastAPillarCorner() {
        Vector3f end = walk(5, 11.3f, new Vector3f(1, 0, 0), 3);
        assertTrue(end.x > 12f, "should get past the pillar, stopped at x=" + end.x);
    }

    @Test
    void leavesHeightAlone() {
        assertEquals(1.1f, walk(10, 5, new Vector3f(0, 0, 1), 3).y, 0.001f);
    }
}
