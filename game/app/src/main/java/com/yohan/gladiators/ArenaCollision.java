package com.yohan.gladiators;

import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;

/**
 * COLLISION: keeps a character inside the walls and outside the four pillars.
 * A character counts as a circle on the floor. The shapes here match {@link Arena}.
 */
public class ArenaCollision {

    private final float wallLimit;     // distance from the centre to the inner face of a wall
    private final float pillarOffset;  // pillars stand at (+-offset, +-offset)
    private final float pillarHalf;    // half the width of a pillar

    public ArenaCollision(GameConfig config) {
        float size = config.getInt("arena.size");
        this.wallLimit = size / 2f - config.getInt("arena.wallThickness") / 2f;
        this.pillarOffset = size / 4f;
        this.pillarHalf = config.getInt("arena.pillarSize") / 2f;
    }

    /** Moves the position out of any wall or pillar it overlaps. Height (y) is left alone. */
    public void resolve(Vector3f position, float radius) {
        // Walls
        float limit = wallLimit - radius;
        position.x = FastMath.clamp(position.x, -limit, limit);
        position.z = FastMath.clamp(position.z, -limit, limit);

        // Pillars: only the one in the same quarter of the arena can be touched
        float centreX = Math.copySign(pillarOffset, position.x);
        float centreZ = Math.copySign(pillarOffset, position.z);
        float dx = position.x - centreX;
        float dz = position.z - centreZ;

        // The point of the pillar closest to the character
        float nearX = FastMath.clamp(dx, -pillarHalf, pillarHalf);
        float nearZ = FastMath.clamp(dz, -pillarHalf, pillarHalf);
        float awayX = dx - nearX;
        float awayZ = dz - nearZ;
        float distanceSquared = awayX * awayX + awayZ * awayZ;

        if (distanceSquared >= radius * radius) return;   // not touching

        if (distanceSquared > 0f) {
            // Push straight away from the closest point, so the character slides around corners
            float push = radius / FastMath.sqrt(distanceSquared);
            position.x = centreX + nearX + awayX * push;
            position.z = centreZ + nearZ + awayZ * push;
        } else if (Math.abs(dx) > Math.abs(dz)) {
            // The centre is inside the pillar: leave through the nearest side
            position.x = centreX + Math.copySign(pillarHalf + radius, dx);
        } else {
            position.z = centreZ + Math.copySign(pillarHalf + radius, dz);
        }
    }
}
