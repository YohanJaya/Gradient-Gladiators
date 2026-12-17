package com.yohan.gladiators;

import java.util.List;
import com.jme3.math.Vector3f;

public class ArrowShot extends Ability {

    private static final float HIT_RADIUS = 0.5f;   // how far off the aim line still counts as a hit

    private final float range;
    private final float damage;
    private final List<Character> targets;

    public ArrowShot(float cooldown, float range, float damage, List<Character> targets) {
        super(cooldown);
        this.range = range;
        this.damage = damage;
        this.targets = targets;
    }

    @Override
    protected void activate(Character user) {

        Vector3f position = user.getNode().getWorldTranslation();
        Vector3f facing = user.getNode().getLocalRotation().mult(new Vector3f(0, 0, -1));
        facing.y = 0;
        facing.normalizeLocal();

        for (Character target : targets) {

            Vector3f toTarget = target.getNode().getWorldTranslation().subtract(position);
            toTarget.y = 0;

            // distance along the aim line; negative means the target is behind
            float along = toTarget.dot(facing);
            if (along <= 0 || along > range) continue;

            // sideways distance from the aim line
            float offLine = toTarget.subtract(facing.mult(along)).length();
            if (offLine <= HIT_RADIUS) {
                target.takeDamage(damage);
            }
        }
    }
}
