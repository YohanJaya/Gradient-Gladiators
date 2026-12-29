package com.yohan.gladiators;

import com.jme3.app.SimpleApplication;
import com.jme3.app.state.ScreenshotAppState;
import com.jme3.font.BitmapText;
import com.jme3.light.AmbientLight;
import com.jme3.light.DirectionalLight;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Geometry;
import com.jme3.scene.shape.Box;
import com.jme3.shadow.DirectionalLightShadowRenderer;
import com.jme3.system.AppSettings;
import com.jme3.system.JmeContext;
import com.jme3.system.Timer;

import java.io.File;

/**
 * Plays duels in a window and saves every frame as a PNG, for the README GIFs and demo video.
 * Run through analytics/record_media.sh.
 *
 * Args: framesDir caption BRUTE|ARCHER rules|path/to/model.onnx knightStyle seed[,seed...]
 */
public class DemoRecorder extends SimpleApplication {

    private static final int FPS = 30;
    private static final float PAUSE_AFTER = 1.5f;   // seconds shown after someone dies
    private static final float TIME_LIMIT = 14f;     // cut a duel that drags on

    private final String framesDir, caption, model;
    private final Duel.Enemy kind;
    private final KnightBot.Style style;
    private final long[] seeds;

    private GameConfig config;
    private Arena arena;
    private Duel duel;
    private ScreenshotAppState shots;
    private HealthBar knightBar, enemyBar;
    private int next = 0;
    private int sinceStart = 0;
    private float overFor = 0f;
    private final Vector3f focus = new Vector3f();

    private DemoRecorder(String[] args) {
        framesDir = args[0].endsWith("/") ? args[0] : args[0] + "/";
        caption = args[1];
        kind = Duel.Enemy.valueOf(args[2]);
        model = args[3].equals("rules") ? null : args[3];
        style = KnightBot.Style.valueOf(args[4]);
        String[] parts = args[5].split(",");
        seeds = new long[parts.length];
        for (int i = 0; i < parts.length; i++) seeds[i] = Long.parseLong(parts[i]);
    }

    public static void main(String[] args) {
        DemoRecorder app = new DemoRecorder(args);
        new File(app.framesDir).mkdirs();
        AppSettings settings = new AppSettings(true);
        settings.setResolution(1280, 720);
        settings.setAudioRenderer(null);
        settings.setFrameRate(FPS);
        app.setSettings(settings);
        app.setShowSettings(false);
        app.setPauseOnLostFocus(false);
        app.start(JmeContext.Type.OffscreenSurface);   // no window, so nothing on the desktop can drop frames
    }

    @Override
    public void simpleInitApp() {
        setTimer(new FixedTimer());          // animations advance exactly one game step per frame
        setDisplayStatView(false);
        setDisplayFps(false);
        flyCam.setEnabled(false);
        viewPort.setBackgroundColor(new ColorRGBA(0.1f, 0.12f, 0.15f, 1f));

        config = new GameConfig("game.properties");
        arena = new Arena(assetManager, config);
        arena.getRoot().updateGeometricState();   // the ray sensors need it before the first frame
        rootNode.attachChild(arena.getRoot());

        DirectionalLight sun = new DirectionalLight();
        sun.setDirection(new Vector3f(-1, -2, -3).normalizeLocal());
        rootNode.addLight(sun);
        AmbientLight ambient = new AmbientLight();
        ambient.setColor(ColorRGBA.White.mult(0.5f));
        rootNode.addLight(ambient);
        DirectionalLightShadowRenderer shadows = new DirectionalLightShadowRenderer(assetManager, 1024, 3);
        shadows.setLight(sun);
        viewPort.addProcessor(shadows);

        shots = new ScreenshotAppState(framesDir, "f");
        stateManager.attach(shots);
        nextDuel();
    }

    private void nextDuel() {
        if (duel != null) duel.root.removeFromParent();
        guiNode.detachAllChildren();

        duel = new Duel(config, assetManager, arena, kind, model, style, seeds[next++]);
        rootNode.attachChild(duel.root);
        overFor = 0f;
        sinceStart = 0;

        addBody(duel.knight, "models/knight.glb", new ColorRGBA(0.25f, 0.45f, 0.95f, 1f));
        addBody(duel.enemy, kind == Duel.Enemy.BRUTE ? "models/brute.glb" : "models/archer.glb",
                kind == Duel.Enemy.BRUTE ? new ColorRGBA(0.85f, 0.25f, 0.2f, 1f) : new ColorRGBA(0.2f, 0.75f, 0.3f, 1f));

        EventBus bus = new EventBus();
        int top = settings.getHeight();
        knightBar = new HealthBar(assetManager, guiNode, 16, top - 92, 220, 16, duel.knight);
        enemyBar = new HealthBar(assetManager, guiNode, settings.getWidth() - 236, top - 92, 220, 16, duel.enemy);
        bus.subscribe(knightBar);
        bus.subscribe(enemyBar);
        duel.knight.setEventBus(bus);
        duel.enemy.setEventBus(bus);

        text(caption, 16, top - 10, 28);
        text("Knight (scripted)", 16, top - 48, 20);
        String name = (kind == Duel.Enemy.BRUTE ? "Brute" : "Archer") + (model == null ? " (rules)" : " (trained)");
        text(name, settings.getWidth() - 236, top - 48, 20);

        focus.set(midpoint());
    }

    // Tinted here (not in the game) so viewers can tell the two mannequins apart
    private void addBody(Character character, String modelPath, ColorRGBA colour) {
        if (modelPath != null) {
            CharacterVisual visual = CharacterVisual.create(assetManager, modelPath, 2f, colour);
            if (visual != null) {
                character.setVisual(visual);
                return;
            }
        }
        Geometry box = new Geometry("body", new Box(0.4f, 1f, 0.4f));
        Material material = new Material(assetManager, "Common/MatDefs/Light/Lighting.j3md");
        material.setBoolean("UseMaterialColors", true);
        material.setColor("Diffuse", colour);
        material.setColor("Ambient", colour);
        box.setMaterial(material);
        box.setShadowMode(ShadowMode.Cast);
        character.getNode().attachChild(box);
    }

    private void text(String value, float x, float y, int size) {
        BitmapText label = new BitmapText(guiFont);
        label.setSize(size);
        label.setText(value);
        label.setLocalTranslation(x, y, 0);
        guiNode.attachChild(label);
    }

    private Vector3f midpoint() {
        return duel.knight.getNode().getLocalTranslation()
                .add(duel.enemy.getNode().getLocalTranslation()).multLocal(0.5f);
    }

    @Override
    public void simpleUpdate(float tpf) {
        if (!duel.isOver() && duel.getTime() < TIME_LIMIT) {
            duel.step();
        } else {
            duel.knight.setBrain(null);
            duel.knight.update(Duel.DT);      // lets the last animation finish
            overFor += Duel.DT;
            if (overFor >= PAUSE_AFTER) {
                if (next >= seeds.length) {
                    stop();
                    return;
                }
                nextDuel();
            }
        }

        // Camera follows the middle of the fight, pulling back when the two are far apart
        float apart = duel.knight.getNode().getLocalTranslation()
                .distance(duel.enemy.getNode().getLocalTranslation());
        if (!duel.enemy.isDead()) focus.interpolateLocal(midpoint(), 0.12f);
        float zoom = Math.max(1f, Math.min(apart / 7f, 2f));
        cam.setLocation(focus.add(0, 4.2f * zoom, 6.5f * zoom));
        cam.lookAt(focus, Vector3f.UNIT_Y);

        if (++sinceStart > 4) shots.takeScreenshot();   // skip the T-pose while a new duel loads
    }

    /** Every frame counts as exactly 1/30 s, however long it takes to draw and save. */
    private static final class FixedTimer extends Timer {
        private long ticks;
        @Override public long getTime()          { return ticks; }
        @Override public long getResolution()    { return FPS; }
        @Override public float getFrameRate()    { return FPS; }
        @Override public float getTimePerFrame() { return 1f / FPS; }
        @Override public void update()           { ticks++; }
        @Override public void reset()            { ticks = 0; }
    }
}
