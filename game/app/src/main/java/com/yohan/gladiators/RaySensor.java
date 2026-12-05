package com.yohan.gladiators;

import com.jme3.collision.CollisionResults;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Ray;
import com.jme3.math.Vector3f;
import com.jme3.scene.Node;

/**
 * Fires 8 rays equally spaced (45° apart) around a character and reports how
 * close the nearest wall or pillar is in each direction.
 *
 * Values returned are distance / maxRange, so 1.0 means nothing was hit.
 * The Y-axis of every ray is fixed at a configurable height so they scan
 * horizontally through the arena geometry.
 */
public class RaySensor {

    public static final int RAY_COUNT = 8;

    private final float maxRange;
    private final float rayHeight;

    public RaySensor(GameConfig config) {
        this.maxRange  = config.getFloat("sensor.rayRange");
        this.rayHeight = config.getFloat("sensor.rayHeight");
    }

    /**
     * @param origin    world position of the character
     * @param facing    world rotation of the character (forward is -Z)
     * @param obstacles the node to test against (walls + pillars, NOT the brute itself)
     * @return float[8], each value in [0, 1]; smaller = closer obstacle
     */
    public float[] scan(Vector3f origin, Quaternion facing, Node obstacles) {

        float[] result = new float[RAY_COUNT];

        // Start a little above the floor so rays hit wall sides, not the floor edge.
        Vector3f rayOrigin = new Vector3f(origin.x, rayHeight, origin.z);

        for (int i = 0; i < RAY_COUNT; i++) {

            // Rotate forward (-Z) by i * 45° in world space, then align to character facing.
            float angleOffset = i * (FastMath.TWO_PI / RAY_COUNT);
            Quaternion spin = new Quaternion().fromAngleAxis(angleOffset, Vector3f.UNIT_Y);
            Vector3f dir = facing.mult(spin.mult(new Vector3f(0, 0, -1)));
            dir.y = 0;
            dir.normalizeLocal();

            Ray ray = new Ray(rayOrigin, dir);
            ray.setLimit(maxRange);

            CollisionResults hits = new CollisionResults();
            obstacles.collideWith(ray, hits);

            if (hits.size() > 0) {
                float dist = hits.getClosestCollision().getDistance();
                result[i] = Math.min(dist / maxRange, 1f);
            } else {
                result[i] = 1f;
            }
        }

        return result;
    }
}
