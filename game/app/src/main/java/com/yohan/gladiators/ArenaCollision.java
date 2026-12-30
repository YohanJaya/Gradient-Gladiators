package com.yohan.gladiators;

import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;

import java.util.List;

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

    /** True if an arrow or knife at this spot is inside a pillar. */
    public boolean insidePillar(Vector3f position) {
        float dx = Math.abs(Math.abs(position.x) - pillarOffset);
        float dz = Math.abs(Math.abs(position.z) - pillarOffset);
        return dx <= pillarHalf && dz <= pillarHalf;
    }

    /** True if no pillar stands on the straight floor line between the two spots. */
    public boolean clearLine(Vector3f from, Vector3f to) {
        Vector3f path = to.subtract(from);
        int samples = (int) (path.length() / 0.2f) + 1;
        for (int i = 0; i <= samples; i++) {
            if (insidePillar(from.add(path.mult((float) i / samples)))) return false;
        }
        return true;
    }

    /** Pushes living characters apart so no two bodies overlap. Each of a pair moves half the way. */
    public void separate(List<? extends Character> characters) {
        for (int i = 0; i < characters.size(); i++) {
            for (int j = i + 1; j < characters.size(); j++) {
                Character first = characters.get(i);
                Character second = characters.get(j);
                if (first.isDead() || second.isDead()) continue;

                Vector3f a = first.getNode().getLocalTranslation().clone();
                Vector3f b = second.getNode().getLocalTranslation().clone();
                float dx = b.x - a.x;
                float dz = b.z - a.z;
                float distance = FastMath.sqrt(dx * dx + dz * dz);
                float needed = first.getRadius() + second.getRadius();
                if (distance >= needed) continue;

                // On exactly the same spot there is no "away", so pick the x axis
                float awayX = distance > 0f ? dx / distance : 1f;
                float awayZ = distance > 0f ? dz / distance : 0f;
                float half = (needed - distance) / 2f;
                a.addLocal(-awayX * half, 0, -awayZ * half);
                b.addLocal(awayX * half, 0, awayZ * half);

                // Being pushed must not put anyone into a wall or pillar
                resolve(a, first.getRadius());
                resolve(b, second.getRadius());
                first.getNode().setLocalTranslation(a);
                second.getNode().setLocalTranslation(b);
            }
        }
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
