package com.yohan.gladiators;

import com.jme3.anim.AnimComposer;
import com.jme3.anim.SkinningControl;
import com.jme3.anim.tween.action.Action;
import com.jme3.asset.AssetManager;
import com.jme3.material.MatParam;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;

/**
 * An animated skinned body for a Character. It only draws; all game rules stay in Character.
 * Picks Idle / Walk / Run / Impact / Block from what the character is doing.
 * Attacks chain into a combo: swings made close together play the next clip in COMBO_CLIPS.
 * The model file decides which clips exist, so each enemy type can bring its own.
 */
public class CharacterVisual {

    private static final float MODEL_HEIGHT = 1.81f;      // the X Bot's native height
    private static final float WALK_SPEED_LIMIT = 2.0f;   // below this (units/s) use Walk, above it Run
    private static final float MOVING_THRESHOLD = 0.2f;

    // Swing clips in combo order. First group whose clips are in the model is used — so the
    // Knight combos through its three Combo clips, and the Brute alternates its two Strike clips.
    private static final String[][] COMBO_GROUPS = {
        {"Combo1", "Combo2", "Combo3"},
        {"Strike1", "Strike2"},
    };
    private static final float COMBO_WINDOW = 1.4f;   // a swing within this many seconds of the last one continues the combo
    private static final float SWING_SECONDS = 0.8f;  // swing clips are sped up to take about this long

    private final Node pivot = new Node("Visual");
    private final AnimComposer composer;

    private String current = "";
    private float oneShotLeft = 0f;
    private Vector3f lastPos;

    private final java.util.List<String> comboClips = new java.util.ArrayList<>();
    private int comboStep = 0;
    private float sinceAttack = 99f;
    private int nextImpact = 0;
    private boolean deathStarted = false;

    private CharacterVisual(Node model, AnimComposer composer) {
        this.composer = composer;
        pivot.attachChild(model);
        pivot.setShadowMode(ShadowMode.Cast);
        for (String[] group : COMBO_GROUPS) {
            boolean complete = true;
            for (String clip : group) if (!composer.hasAnimClip(clip)) { complete = false; break; }
            if (complete) {
                for (String clip : group) comboClips.add(clip);
                break;
            }
        }
    }

    /**
     * Builds a body for a character whose node origin is at its centre.
     *
     * @param modelPath  classpath path of the .glb, e.g. "models/knight.glb"
     * @param fullHeight total height the model should be scaled to
     * @param tint       colour for the body, or null to keep the colours stored in the model
     * @return the visual, or null if the model could not be loaded
     */
    public static CharacterVisual create(AssetManager assets, String modelPath, float fullHeight, ColorRGBA tint) {
        Spatial loaded;
        try {
            loaded = assets.loadModel(modelPath);
        } catch (RuntimeException e) {
            System.err.println("[CharacterVisual] could not load " + modelPath + ": " + e.getMessage());
            return null;
        }

        AnimComposer composer = findControl(loaded, AnimComposer.class);
        if (composer == null || !(loaded instanceof Node)) {
            System.err.println("[CharacterVisual] " + modelPath + " has no animations");
            return null;
        }

        // Software skinning keeps the model correct on any GPU/driver and is cheap for a few characters
        SkinningControl skinning = findControl(loaded, SkinningControl.class);
        if (skinning != null) skinning.setHardwareSkinningPreferred(false);

        applyMaterials(assets, loaded, tint);

        CharacterVisual visual = new CharacterVisual((Node) loaded, composer);
        float scale = fullHeight / MODEL_HEIGHT;
        visual.pivot.setLocalScale(scale);
        visual.pivot.setLocalTranslation(0, -fullHeight / 2f, 0);   // feet on the floor
        visual.pivot.rotate(0, FastMath.PI, 0);                     // the model faces +Z, the game's forward is -Z
        visual.play("Idle", true);
        return visual;
    }

    public Node getNode() {
        return pivot;
    }

    public void update(Character owner, float tpf) {
        sinceAttack += tpf;

        // When the character dies, play Death once and then freeze on its last pose so the body stays down
        if (owner.isDead()) {
            if (!deathStarted && composer.hasAnimClip("Death")) {
                current = "";
                composer.setCurrentAction("Death", AnimComposer.DEFAULT_LAYER, false);
                current = "Death";
                deathStarted = true;
            }
            return;
        }

        Vector3f pos = owner.getNode().getWorldTranslation();
        float dx = 0f, dz = 0f, speed = 0f;
        if (lastPos != null && tpf > 0f) {
            dx = (pos.x - lastPos.x) / tpf;
            dz = (pos.z - lastPos.z) / tpf;
            speed = FastMath.sqrt(dx * dx + dz * dz);
            lastPos.set(pos);
        } else if (lastPos == null) {
            lastPos = pos.clone();
        }

        if (oneShotLeft > 0f) {
            oneShotLeft -= tpf;
            return;
        }

        // Split the velocity into forward and sideways relative to the character (game forward is -Z)
        Vector3f facing = owner.getNode().getLocalRotation().mult(new Vector3f(0, 0, -1));
        float forwardSpeed = dx * facing.x + dz * facing.z;         // positive = moving the way the character faces
        float sideSpeed = dx * -facing.z + dz * facing.x;           // positive = moving to the character's right

        if (owner.isBlocking() && composer.hasAnimClip("Block")) {
            play("Block", true);
        } else if (speed <= MOVING_THRESHOLD) {
            play("Idle", true);
        } else if (Math.abs(sideSpeed) > Math.abs(forwardSpeed)
                && composer.hasAnimClip(sideSpeed > 0 ? "StrafeLeft" : "StrafeRight")) {
            // The visual pivot is rotated 180° about Y so the model faces the game's forward,
            // which flips its sense of right and left — stepping right in the clip looks like
            // stepping left in the game. We play the opposite clip to compensate.
            play(sideSpeed > 0 ? "StrafeLeft" : "StrafeRight", true);
        } else if (forwardSpeed < -MOVING_THRESHOLD && composer.hasAnimClip("Walk")) {
            play("Walk", true);                                     // the walk clip was authored as a backward step
        } else if (speed > WALK_SPEED_LIMIT) {
            play("Run", true);
        } else if (speed > MOVING_THRESHOLD) {
            play("Walk", true);
        } else {
            play("Idle", true);
        }
    }

    public void playAttack() {
        if (comboClips.isEmpty()) return;
        // Swinging again soon after the last swing moves on to the next clip; waiting restarts the combo
        comboStep = sinceAttack <= COMBO_WINDOW ? (comboStep + 1) % comboClips.size() : 0;
        sinceAttack = 0f;
        playOnce(comboClips.get(comboStep), SWING_SECONDS);
    }

    public void playImpact() {
        // Two impact clips in the model: alternate between them so repeated hits don't look identical
        String[] impacts = {"Impact1", "Impact2"};
        String clip = impacts[nextImpact % impacts.length];
        nextImpact++;
        if (!composer.hasAnimClip(clip)) clip = "Impact";  // fall back to a single Impact clip if present
        playOnce(clip, 0f);
    }

    // maxSeconds > 0 speeds a longer clip up so it takes about that long
    private void playOnce(String clip, float maxSeconds) {
        if (!composer.hasAnimClip(clip)) return;
        float length = (float) composer.getAnimClip(clip).getLength();
        float speed = (maxSeconds > 0f && length > maxSeconds) ? length / maxSeconds : 1f;
        Action action = composer.setCurrentAction(clip, AnimComposer.DEFAULT_LAYER, false);   // restarts the clip
        action.setSpeed(speed);
        current = clip;
        oneShotLeft = length / speed;
    }

    private void play(String clip, boolean loop) {
        if (clip.equals(current) || !composer.hasAnimClip(clip)) return;
        composer.setCurrentAction(clip, AnimComposer.DEFAULT_LAYER, loop);
        current = clip;
    }

    // Lighting.j3md like the rest of the game. A tint recolours the body (joints stay dark);
    // with no tint each mesh keeps the base colour the model was authored with.
    private static void applyMaterials(AssetManager assets, Spatial root, ColorRGBA tint) {
        root.depthFirstTraversal(spatial -> {
            if (!(spatial instanceof Geometry geo)) return;
            ColorRGBA color = originalColor(geo);
            if (tint != null) {
                color = geo.getName().contains("Joints") ? new ColorRGBA(0.12f, 0.12f, 0.12f, 1f) : tint;
            }
            Material m = new Material(assets, "Common/MatDefs/Light/Lighting.j3md");
            m.setBoolean("UseMaterialColors", true);
            m.setColor("Diffuse", color);
            m.setColor("Ambient", color);
            m.setColor("Specular", ColorRGBA.Black);
            geo.setMaterial(m);
            geo.setShadowMode(ShadowMode.Cast);
        });
    }

    private static ColorRGBA originalColor(Geometry geo) {
        MatParam base = geo.getMaterial().getParam("BaseColor");
        if (base != null && base.getValue() instanceof ColorRGBA c) return c.clone();
        return ColorRGBA.LightGray.clone();
    }

    private static <T extends com.jme3.scene.control.Control> T findControl(Spatial root, Class<T> type) {
        T direct = root.getControl(type);
        if (direct != null) return direct;
        if (root instanceof Node node) {
            for (Spatial child : node.getChildren()) {
                T found = findControl(child, type);
                if (found != null) return found;
            }
        }
        return null;
    }
}
