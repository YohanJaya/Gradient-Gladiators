package com.yohan.gladiators;

import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;

/**
 * Packages everything the AI needs to see about the world into a fixed-size
 * float array.  The order and size never change so Python can rely on them.
 *
 * Layout (LENGTH = 14):
 *   [0]      distance to Knight, normalised 0..1
 *   [1]      sin of angle to Knight relative to brute facing  (-1..1)
 *   [2]      cos of angle to Knight relative to brute facing  (-1..1)
 *   [3]      brute health fraction  (0..1)
 *   [4]      knight health fraction (0..1)
 *   [5]      attack ready: 1 if the sword or bow is off cooldown, else 0
 *   [6..13]  8 ray values from RaySensor (0..1 each)
 */
public class Observation {

    /** Number of values in toArray(). Python reads this constant to size its arrays. */
    public static final int LENGTH = 6 + RaySensor.RAY_COUNT;  // 14

    private final float maxRange;

    public Observation(GameConfig config) {
        this.maxRange = config.getFloat("sensor.rayRange");
    }

    /**
     * Builds one observation for a Brute.
     *
     * @param brute    the Brute or Archer being observed
     * @param knight   the Player (target)
     * @param rayHits  output of RaySensor.scan()
     */
    public float[] toArray(Character brute, Player knight, float[] rayHits) {

        float[] obs = new float[LENGTH];

        // --- position/angle to Knight ---
        Vector3f brutePos  = brute.getNode().getWorldTranslation();
        Vector3f knightPos = knight.getNode().getWorldTranslation();

        Vector3f toKnight = knightPos.subtract(brutePos);
        toKnight.y = 0;

        float dist = toKnight.length();
        obs[0] = Math.min(dist / maxRange, 1f);

        // Angle in the brute's local frame
        Vector3f localToKnight = brute.getNode().getLocalRotation().inverse().mult(toKnight);
        float angle = FastMath.atan2(-localToKnight.x, -localToKnight.z);  // forward = -Z
        obs[1] = FastMath.sin(angle);
        obs[2] = FastMath.cos(angle);

        // --- health ---
        obs[3] = brute.getHealth().getFraction();
        obs[4] = knight.getHealth().getFraction();

        // --- sword ready (1 = can attack now) ---
        // We check via the brute's sword cooldown left; 0 means ready.
        obs[5] = (brute.isSwordReady() || brute.isArrowReady()) ? 1f : 0f;

        // --- ray hits ---
        for (int i = 0; i < RaySensor.RAY_COUNT; i++) {
            obs[6 + i] = rayHits[i];
        }

        return obs;
    }
}
