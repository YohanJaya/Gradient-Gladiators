package com.yohan.gladiators;

import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtException;
import ai.onnxruntime.OrtSession;
import ai.onnxruntime.OrtSession.Result;

import com.jme3.math.Vector3f;

import java.nio.FloatBuffer;
import java.util.Collections;

/**
 * Brain that runs a PPO policy exported to ONNX directly in Java.
 *
 * Input : 14-float observation built by {@link Observation} — same order and
 *         meaning as training.
 * Output: 4 floats [mx, mz, turn, attackLogit]. attack fires if logit > 0.5.
 */
public class OnnxBrain implements Brain {

    private static final String INPUT_NAME  = "input";
    private static final String OUTPUT_NAME = "output";

    // Training stepped the game at 30 Hz, so the policy is only asked 30 times a second
    private static final float DECISION_INTERVAL = 1f / 30f;

    private final OrtEnvironment env;
    private final OrtSession session;

    private final Player knight;
    private final RaySensor raySensor;
    private final Observation observation;
    private final Arena arena;

    private float sinceDecision = DECISION_INTERVAL;   // first call decides immediately
    private Action held = Action.idle();

    public OnnxBrain(String modelPath, Player knight, RaySensor raySensor,
                     Observation observation, Arena arena) {
        this.knight = knight;
        this.raySensor = raySensor;
        this.observation = observation;
        this.arena = arena;

        try {
            this.env = OrtEnvironment.getEnvironment();
            this.session = env.createSession(modelPath, new OrtSession.SessionOptions());
            System.out.println("[OnnxBrain] loaded " + modelPath);
            System.out.println("[OnnxBrain] input names : " + session.getInputNames());
            System.out.println("[OnnxBrain] output names: " + session.getOutputNames());
        } catch (OrtException e) {
            throw new RuntimeException("Failed to load ONNX model: " + modelPath, e);
        }
    }

    @Override
    public Action decide(Character self, float tpf) {

        sinceDecision += tpf;
        if (sinceDecision < DECISION_INTERVAL) {
            // Between decisions keep moving/attacking but don't re-apply the turn,
            // which is a per-step angle rather than a rate
            return new Action(held.getMoveDirection(), 0f, held.wantsAttack(), false, false);
        }
        sinceDecision = Math.min(sinceDecision - DECISION_INTERVAL, DECISION_INTERVAL);

        held = infer(self);
        return held;
    }

    private Action infer(Character self) {
        float[] rays = raySensor.scan(
                self.getNode().getWorldTranslation(),
                self.getNode().getLocalRotation(),
                arena.getObstacles()
        );
        float[] obs = observation.toArray(self, knight, rays);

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
