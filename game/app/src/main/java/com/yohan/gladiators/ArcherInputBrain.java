package com.yohan.gladiators;

import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;

public class ArcherInputBrain implements Brain {

    private enum State { APPROACH, KITE, SHOOT }

    private final Character target;    // the Knight
    private final float preferredMin;  // closer than this: back away
    private final float preferredMax;  // farther than this: move in

    private State state = State.APPROACH;

    public ArcherInputBrain(Character target, GameConfig config) {
        this.target = target;
        this.preferredMin = config.getFloat("archer.preferredMin");
        this.preferredMax = config.getFloat("archer.preferredMax");
    }

    @Override
    public Action decide(Character self, float tpf) {

        Vector3f toTarget = target.getNode().getWorldTranslation()
                .subtract(self.getNode().getWorldTranslation());
        toTarget.y = 0;
        float distance = toTarget.length();

        // 1. Pick the state from the distance
        if (distance > preferredMax) {
            state = State.APPROACH;
        } else if (distance < preferredMin) {
            state = State.KITE;
        } else {
            state = State.SHOOT;
        }

        // 2. Always face the Knight
        Vector3f localToTarget = self.getNode().getLocalRotation().inverse().mult(toTarget);
        float turnAngle = FastMath.atan2(-localToTarget.x, -localToTarget.z);

        Vector3f worldDir = distance > 0 ? toTarget.normalize() : new Vector3f(0, 0, -1);

        // 3. Act on the state
        switch (state) {
            case APPROACH:
                return new Action(toLocal(self, worldDir), turnAngle, false, false, false);
            case KITE:
                return new Action(toLocal(self, worldDir.negate()), turnAngle, false, false, false);
            default:
                return new Action(Vector3f.ZERO, turnAngle, true, false, false);
        }
    }

    // Actions use the body's local frame, so convert the world direction first
    private Vector3f toLocal(Character self, Vector3f worldDir) {
        Vector3f local = self.getNode().getLocalRotation().inverse().mult(worldDir);
        local.y = 0;
        return local;
    }
}
