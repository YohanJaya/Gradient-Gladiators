package com.yohan.gladiators;

import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtException;
import ai.onnxruntime.OrtSession;
import ai.onnxruntime.OrtSession.Result;
import ai.onnxruntime.TensorInfo;

import com.jme3.math.Vector3f;

import java.nio.FloatBuffer;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Brain that runs a PPO policy exported to ONNX directly in Java.
 *
 * Input : the observation built by {@link Observation} — same order and
 *         meaning as training. A model trained on fewer values gets only the first ones.
 * Output: 4 floats [mx, mz, turn, attackLogit]. attack fires if logit > 0.5.
 */
public class OnnxBrain implements Brain {

    private static final String INPUT_NAME  = "input";
    private static final String OUTPUT_NAME = "output";

    // Training stepped the game at 30 Hz, so the policy is only asked 30 times a second
    private static final float DECISION_INTERVAL = 1f / 30f;

    private static final Map<String, OrtSession> SESSIONS = new HashMap<>();

    private final OrtEnvironment env;
    private final OrtSession session;
    private final int inputSize;               // how many observation values this model expects

    private final Player knight;
    private final RaySensor raySensor;
    private final Observation observation;
    private final Arena arena;
    private final float minApproachDistance;   // won't walk closer to the Knight than this (0 = no limit)

    private float sinceDecision = DECISION_INTERVAL;   // first call decides immediately
    private Action held = Action.idle();

    public OnnxBrain(String modelPath, Player knight, RaySensor raySensor,
                     Observation observation, Arena arena, float minApproachDistance) {
        this.minApproachDistance = minApproachDistance;
        this.knight = knight;
        this.raySensor = raySensor;
        this.observation = observation;
        this.arena = arena;

        this.env = OrtEnvironment.getEnvironment();
        this.session = SESSIONS.computeIfAbsent(modelPath, this::load);
        this.inputSize = readInputSize();
    }

    // One session per model file, shared by every enemy that uses it
    private OrtSession load(String modelPath) {
        try {
            OrtSession loaded = env.createSession(modelPath, new OrtSession.SessionOptions());
            System.out.println("[OnnxBrain] loaded " + modelPath);
            return loaded;
        } catch (OrtException e) {
            throw new RuntimeException("Failed to load ONNX model: " + modelPath, e);
        }
    }

    private int readInputSize() {
        try {
            TensorInfo info = (TensorInfo) session.getInputInfo().get(INPUT_NAME).getInfo();
            return (int) info.getShape()[1];
        } catch (OrtException e) {
            throw new RuntimeException("Could not read the model's input size", e);
        }
    }

    @Override
    public Action decide(Character self, float tpf) {

        sinceDecision += tpf;
        if (sinceDecision < DECISION_INTERVAL) {
            // Between decisions keep moving/attacking but don't re-apply the turn,
            // which is a per-step angle rather than a rate
            return limitApproach(self, new Action(held.getMoveDirection(), 0f, held.wantsAttack(), false, false));
        }
        sinceDecision = Math.min(sinceDecision - DECISION_INTERVAL, DECISION_INTERVAL);

        held = infer(self);
        return limitApproach(self, held);
    }

    // Inside the stop distance, drop the part of the movement that heads toward the Knight
    private Action limitApproach(Character self, Action action) {
        if (minApproachDistance <= 0f) return action;

        Vector3f toKnight = knight.getNode().getWorldTranslation().subtract(self.getNode().getWorldTranslation());
        toKnight.y = 0;
        float distance = toKnight.length();
        if (distance <= 0f || distance > minApproachDistance) return action;

        // Same local frame the Action's move direction uses
        Vector3f toward = self.getNode().getLocalRotation().inverse().mult(toKnight.divide(distance));
        toward.y = 0;

        Vector3f move = action.getMoveDirection();
        float closing = move.dot(toward);
        if (closing <= 0f) return action;

        Vector3f limited = move.subtract(toward.mult(closing));
        return new Action(limited, action.getTurn(), action.wantsAttack(), action.wantsDash(), action.wantBlock());
    }

    private Action infer(Character self) {
        float[] rays = raySensor.scan(
                self.getNode().getWorldTranslation(),
                self.getNode().getLocalRotation(),
                arena.getObstacles()
        );
        float[] obs = Arrays.copyOf(observation.toArray(self, knight, rays), inputSize);

        OnnxTensor input = null;
        Result output = null;
        try {
            input = OnnxTensor.createTensor(env, FloatBuffer.wrap(obs), new long[]{1, obs.length});
            output = session.run(Collections.singletonMap(INPUT_NAME, input));

            float[][] raw = (float[][]) output.get(0).getValue();
            float mx     = clamp(raw[0][0], -1f, 1f);
            float mz     = clamp(raw[0][1], -1f, 1f);
            float turn   = clamp(raw[0][2], -1f, 1f);
            boolean atk  = raw[0][3] > 0.5f;

            return new Action(new Vector3f(mx, 0, mz), turn, atk, false, false);
        } catch (OrtException e) {
            System.err.println("[OnnxBrain] inference error: " + e.getMessage());
            return Action.idle();
        } finally {
            if (output != null) output.close();
            if (input != null) input.close();
        }
    }

    private static float clamp(float v, float lo, float hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
