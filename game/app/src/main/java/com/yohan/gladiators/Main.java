package com.yohan.gladiators;

import com.jme3.app.SimpleApplication;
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

public class Main extends SimpleApplication {

    private static final String LIGHTING = "Common/MatDefs/Light/Lighting.j3md";

    private static final float FIXED_DT = 1f / 30f;
    private static final int STEPS_PER_FRAME = 20;   

    private Player knight;
    private WaveManager waveManager;
    private EventBus eventBus = new EventBus();
    private Arena arena;

    private RaySensor raySensor;
    private Observation observation;

    // Accumulates time between sensor debug prints (1-second interval)
    private float sensorPrintTimer = 0f;

    private final boolean headless;

    // Temporary test values (remove after the headless test works)
    private int stepCount = 0;
    private long startNanos = 0;

    public Main(boolean headless) {
        this.headless = headless;
    }

    public static void main(String[] args) {

        boolean headless = false;
        for (String arg : args) {
            if (arg.equals("--headless")) {
                headless = true;
            }
        }

        Main app = new Main(headless);   // ONE object only

        if (headless) {
            AppSettings settings = new AppSettings(true);
            settings.setAudioRenderer(null);   // no sound system
            settings.setFrameRate(-1);
            app.setSettings(settings);
            app.setShowSettings(false);        // no settings dialog
            app.start(JmeContext.Type.Headless);
        } else {
            app.start();
        }
    }

    /**
     * Creates a coloured box, attaches it to the scene, and returns it (helper method).
     * @param name   The name of the geometry.
     * @param width  Half-width of the box.
     * @param height Half-height of the box.
     * @param depth  Half-depth of the box.
     * @param mat    Path to the material definition (.j3md).
     * @param color  The colour of the box.
     * @return The created Geometry, so the caller can move it.
     */
    private Geometry createBox(String name, float width, float height, float depth, String mat, ColorRGBA color) {

        Box box = new Box(width, height, depth);
        Geometry geometry = new Geometry(name, box);
        Material material = new Material(assetManager, mat);

        material.setColor("Diffuse", color);
        material.setColor("Ambient", color);
        material.setBoolean("UseMaterialColors", true);
        geometry.setMaterial(material);

        rootNode.attachChild(geometry);
        return geometry;
    }

    // Called once at startup: builds the scene, spawns the knight, sets up lights and camera
    @Override
    public void simpleInitApp() {

        float floorHeight = 0.1f;

        // Config and factory are created once and shared
        GameConfig config = new GameConfig("game.properties");
        EnemyFactory enemyFactory = new EnemyFactory(config, eventBus, assetManager, guiNode, rootNode, settings.getHeight());

        // Arena (floor, walls, pillars)
        arena = new Arena(assetManager, config);
        rootNode.attachChild(arena.getRoot());

        raySensor   = new RaySensor(config);
        observation = new Observation(config);

        // Knight body and facing indicator (red nose)
        float knightHeight = 1f;
        Geometry knightGeo = createBox("Knight", 0.5f, knightHeight, 0.5f, LIGHTING, ColorRGBA.Blue);
        knightGeo.setShadowMode(ShadowMode.Cast);

        Health health = new Health(config.getFloat("knight.maxHealth"));

        knight = new Player("Knight", config.getFloat("knight.speed"), health, config);

        // Keyboard and mouse only exist when we have a window
        if (!headless) {
            knight.setBrain(new PlayerInputBrain(inputManager));
        }

        knight.getNode().attachChild(knightGeo);
        knight.getNode().setLocalTranslation(0, floorHeight + knightHeight, 0);

        Geometry nose = createBox("Nose", 0.15f, 0.15f, 0.15f, LIGHTING, ColorRGBA.Red);
        nose.setLocalTranslation(0, 0.5f, -0.6f);
        knight.getNode().attachChild(nose);

        rootNode.attachChild(knight.getNode());

        if (!headless) {
            inputManager.setCursorVisible(false);
        }

        // Knight health bar: updates from DamageEvents on the event bus
        HealthBar knightBar = new HealthBar(assetManager, guiNode, 10, settings.getHeight() - 30, 200, 20, knight);
        knight.setEventBus(eventBus);
        eventBus.subscribe(knightBar);

        waveManager = new WaveManager(enemyFactory, knight, config, 1);
        waveManager.startWave(1);

        // Lights are plain scene objects, so they are fine in headless mode
        DirectionalLight sun = new DirectionalLight();
        sun.setDirection(new Vector3f(-1, -2, -3).normalizeLocal());
        sun.setColor(ColorRGBA.White);
        rootNode.addLight(sun);

        AmbientLight ambient = new AmbientLight();
        ambient.setColor(ColorRGBA.White.mult(0.3f));
        rootNode.addLight(ambient);

        // Shadows and flyCam need the screen / input, so skip them in headless mode
        if (!headless) {
            DirectionalLightShadowRenderer shadowRenderer = new DirectionalLightShadowRenderer(assetManager, 1024, 3);
            shadowRenderer.setLight(sun);
            viewPort.addProcessor(shadowRenderer);

            flyCam.setEnabled(false);
        }

        startNanos = System.nanoTime();
    }

    // Called every frame by jMonkeyEngine
    @Override
    public void simpleUpdate(float tpf) {

        if (!headless) {
            step(tpf);
            updateCamera();
            
        }
    }

    /** All game logic for one update. RL training will call this later. */
    public void step(float dt) {
        knight.update(dt);
        waveManager.update(dt);

        // jME only refreshes world transforms during rendering; in headless mode
        // (and sometimes before the first render frame) they may be stale.
        // Calling this here ensures ray origins and wall positions are up to date.
        rootNode.updateGeometricState();

        printSensorDebug(dt);
    }

    /**
     * Prints ray values for the first living Brute once per second.
     * Remove or comment out this method once Task 1 is verified.
     */
    private void printSensorDebug(float dt) {
        sensorPrintTimer += dt;
        if (sensorPrintTimer < 1f) return;
        sensorPrintTimer = 0f;

        Brute firstBrute = waveManager.getFirstLivingBrute();
        if (firstBrute == null) return;

        float[] rays = raySensor.scan(
            firstBrute.getNode().getWorldTranslation(),
            firstBrute.getNode().getLocalRotation(),
            arena.getObstacles()
        );

        StringBuilder sb = new StringBuilder("[RaySensor] rays (0=wall, 1=open): ");
        for (int i = 0; i < rays.length; i++) {
            sb.append(String.format("%.2f", rays[i]));
            if (i < rays.length - 1) sb.append(", ");
        }
        System.out.println(sb);
    }

    /** Camera follows behind the knight (needs a window, so not used in headless mode). */
    private void updateCamera() {
        Vector3f knightPos = knight.getNode().getLocalTranslation();
        Vector3f offset = new Vector3f(0, 4, 8);

        offset = knight.getNode().getLocalRotation().mult(offset);

        cam.setLocation(knightPos.add(offset));
        cam.lookAt(knightPos.add(0, 1, 0), Vector3f.UNIT_Y);
    }
}