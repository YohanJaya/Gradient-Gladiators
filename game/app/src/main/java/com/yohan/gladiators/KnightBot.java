package com.yohan.gladiators;

import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Scripted stand-in for the human player: the opponent during training, and in experiments.
 * It throws knives too, if it has been given some.
 * It sees the enemy a few steps late (reaction time) and can only turn so fast.
 */
public class KnightBot implements Brain {

    public enum Style {
        STATIONARY,   // turns and swings, never walks
        CHARGER,      // walks straight in and keeps swinging
        HIT_AND_RUN   // steps in to swing, backs off while the sword recharges
    }

    private static final float MAX_TURN_RATE = 6f;   // radians per second

    private final Style style;
    private final Character enemy;
    private final int reactionSteps;
    private final Deque<Vector3f> seen = new ArrayDeque<>();

    public KnightBot(Style style, Character enemy, int reactionSteps) {
        this.style = style;
        this.enemy = enemy;
        this.reactionSteps = reactionSteps;
    }

    @Override
    public Action decide(Character self, float tpf) {
        seen.addLast(enemy.getNode().getLocalTranslation().clone());
        while (seen.size() > reactionSteps + 1) seen.removeFirst();

        Vector3f toEnemy = seen.peekFirst().subtract(self.getNode().getLocalTranslation());
        toEnemy.y = 0;
        float distance = toEnemy.length();

        Vector3f local = self.getNode().getLocalRotation().inverse().mult(toEnemy);
        float angle = FastMath.atan2(-local.x, -local.z);
        float maxTurn = MAX_TURN_RATE * tpf;
        float turn = FastMath.clamp(angle, -maxTurn, maxTurn);

        Vector3f move = new Vector3f();
        if (style == Style.CHARGER && distance > 2.0f) {
            move.set(0, 0, -1);
        } else if (style == Style.HIT_AND_RUN) {
            if (self.isSwordReady() && distance > 2.3f) move.set(0, 0, -1);
            else if (!self.isSwordReady() && distance < 4f) move.set(0, 0, 1);
        }

        boolean attack = self.isSwordReady() && distance <= 2.4f && FastMath.abs(angle) < 0.5f;
        // Knives: only when aimed well and out of sword reach (Player ignores it without an Archer)
        boolean throwKnife = distance > 3f && FastMath.abs(angle) < 0.1f;

        return new Action(move, turn, attack, false, false, throwKnife);
    }
}
