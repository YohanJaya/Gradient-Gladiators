package com.yohan.gladiators;

import java.util.List;

import com.jme3.math.Vector3f;
import com.jme3.scene.Geometry;
import com.jme3.scene.Spatial.CullHint;

public class Projectile {

    public interface Listener {
        void onHit(Character owner, Character target);
        void onMiss(Character owner);
    }

    private static final float HIT_RADIUS = 0.7f;   // flat (XZ) distance that counts as touching a character

    private final Geometry geometry;
    private final float arenaHalfSize;
    private final Listener listener;

    private final Vector3f position = new Vector3f();
    private final Vector3f velocity = new Vector3f();
    private float damage;
    private Character owner;
    private List<Character> targets;
    private float distanceLeft;
    private boolean active;
    private ArenaCollision collision;   // COLLISION: pillars stop the shot (null = none)

    public Projectile(Geometry geometry, float arenaHalfSize, Listener listener) {
        this.geometry = geometry;
        this.arenaHalfSize = arenaHalfSize;
        this.listener = listener;
        deactivate();
    }

    public void setCollision(ArenaCollision collision) {
        this.collision = collision;
    }

    public boolean isActive() {
        return active;
    }

    public void launch(Vector3f position, Vector3f velocity, float damage, Character owner,
                       List<Character> targets, float maxRange) {
        this.position.set(position);
        this.velocity.set(velocity);
        this.damage = damage;
        this.owner = owner;
        this.targets = targets;
        this.distanceLeft = maxRange;
        this.active = true;

        geometry.setLocalTranslation(position);
        geometry.lookAt(position.add(velocity), Vector3f.UNIT_Y);
        geometry.setCullHint(CullHint.Inherit);
    }

    public void deactivate() {
        active = false;
        owner = null;
        targets = null;
        geometry.setCullHint(CullHint.Always);
    }

    public void update(float tpf) {
        if (!active) return;

        Vector3f step = velocity.mult(tpf);

        // COLLISION: check along this frame's path, so a fast shot cannot skip over a pillar corner
        if (collision != null && hitsPillar(step)) {
            listener.onMiss(owner);
            deactivate();
            return;
        }
        position.addLocal(step);
        distanceLeft -= step.length();

        for (Character target : targets) {
            if (target == owner || target.isDead()) continue;

            Vector3f targetPos = target.getNode().getWorldTranslation();
            float dx = targetPos.x - position.x;
            float dz = targetPos.z - position.z;
            if (dx * dx + dz * dz <= HIT_RADIUS * HIT_RADIUS) {
                target.takeDamage(damage);
                listener.onHit(owner, target);
                deactivate();
                return;
            }
        }

        boolean outOfBounds = Math.abs(position.x) > arenaHalfSize || Math.abs(position.z) > arenaHalfSize;
        if (outOfBounds || distanceLeft <= 0) {
            listener.onMiss(owner);
            deactivate();
            return;
        }

        geometry.setLocalTranslation(position);
    }

    private boolean hitsPillar(Vector3f step) {
        int samples = (int) (step.length() / 0.2f) + 1;
        for (int i = 0; i <= samples; i++) {
            if (collision.insidePillar(position.add(step.mult((float) i / samples)))) return true;
        }
        return false;
    }
}
