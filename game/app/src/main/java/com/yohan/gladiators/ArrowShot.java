package com.yohan.gladiators;

import java.util.List;
import com.jme3.math.Vector3f;

public class ArrowShot extends Ability {

    private static final float MUZZLE_OFFSET = 0.8f;   // spawn the arrow just in front of the shooter

    private final float range;
    private final float damage;
    private final float arrowSpeed;
    private final List<Character> targets;
    private final ProjectilePool pool;

    public ArrowShot(float cooldown, float range, float damage, float arrowSpeed,
                     List<Character> targets, ProjectilePool pool) {
        super(cooldown);
        this.range = range;
        this.damage = damage;
        this.arrowSpeed = arrowSpeed;
        this.targets = targets;
        this.pool = pool;
    }

    @Override
    protected void activate(Character user) {

        Vector3f facing = user.getNode().getLocalRotation().mult(new Vector3f(0, 0, -1));
        facing.y = 0;
        facing.normalizeLocal();

        Vector3f start = user.getNode().getWorldTranslation().add(facing.mult(MUZZLE_OFFSET));
        pool.fire(start, facing.mult(arrowSpeed), damage, user, targets, range);
    }
}
