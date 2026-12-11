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

import java.io.IOException;

public class Main extends SimpleApplication {

    private static final String LIGHTING = "Common/MatDefs/Light/Lighting.j3md";

    private static final float FIXED_DT = 1f / 30f;

    private Player knight;
    private WaveManager waveManager;
    private EventBus eventBus = new EventBus();
    private Arena arena;

    private RaySensor raySensor;
    private Observation observation;

    // Accumulates time between sensor debug prints (1-second interval)
    private float sensorPrintTimer = 0f;

    private final boolean headless;
    private final boolean rlMode;         // drives the game from Python
    private final int rlPort;             // TCP port to listen on

    private RLBridge bridge;
    private RemoteTrainingBrain bruteBrain;   // created once, reused across every RESET

    private int episodeStep = 0;
    private static final int MAX_EPISODE_STEPS = 500;
    private static final float SUCCESS_DISTANCE = 2.0f;

    public Main(boolean headless, boolean rlMode, int rlPort) {
        this.headless = headless;
        this.rlMode   = rlMode;
        this.rlPort   = rlPort;
    }

    public static void main(String[] args) {

        boolean headless = false;
        boolean rlMode   = false;
        int rlPort       = 5555;

        for (String arg : args) {
            if (arg.equals("--headless")) headless = true;
            if (arg.equals("--rl"))       { rlMode = true; } // RL forces headless
            if (arg.startsWith("--port=")) rlPort = Integer.parseInt(arg.substring(7));
        }

        Main app = new Main(headless, rlMode, rlPort);

        if (headless) {
            AppSettings settings = new AppSettings(true);
            settings.setAudioRenderer(null);
            settings.setFrameRate(-1);
            app.setSettings(settings);
            app.setShowSettings(false);
            app.start(JmeContext.Type.Headless);
        } else {
            app.start();
        }
    }

    /** Helper: creates a coloured box and attaches it to the scene. */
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

    // Called once at startup
    @Override
    public void simpleInitApp() {

        float floorHeight = 0.1f;

        GameConfig config = new GameConfig("game.properties");
        EnemyFactory enemyFactory = new EnemyFactory(config, eventBus, assetManager, guiNode, rootNode,
                headless ? 600 : settings.getHeight());

        arena = new Arena(assetManager, config);
        rootNode.attachChild(arena.getRoot());

        raySensor   = new RaySensor(config);
        observation = new Observation(config);

        float knightHeight = 1f;
        Geometry knightGeo = createBox("Knight", 0.5f, knightHeight, 0.5f, LIGHTING, ColorRGBA.Blue);
        knightGeo.setShadowMode(ShadowMode.Cast);

        Health health = new Health(config.getFloat("knight.maxHealth"));
        knight = new Player("Knight", config.getFloat("knight.speed"), health, config);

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

        HealthBar knightBar = new HealthBar(assetManager, guiNode, 10,
                (headless ? 600 : settings.getHeight()) - 30, 200, 20, knight);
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

        if (!headless) {
            DirectionalLightShadowRenderer shadowRenderer = new DirectionalLightShadowRenderer(assetManager, 1024, 3);
            shadowRenderer.setLight(sun);
            viewPort.addProcessor(shadowRenderer);
            flyCam.setEnabled(false);
        }

        // --- RL mode setup ---
        if (rlMode) {
            // Create ONE puppet brain, remember it in the field, hand it to the first Brute.
            bruteBrain = new RemoteTrainingBrain();

            Brute firstBrute = waveManager.getFirstLivingBrute();
            if (firstBrute != null) {
                firstBrute.setBrain(bruteBrain);
            }

            bridge = new RLBridge();
            try {
                bridge.start(rlPort);
            } catch (IOException e) {
                throw new RuntimeException("Could not start RLBridge on port " + rlPort, e);
            }
        }
    }

    // Called every frame by jMonkeyEngine
    @Override
    public void simpleUpdate(float tpf) {
        if (rlMode) {
            rlLoopOnce();          // Python drives timing: wait for a command, process, reply
            if (!headless) updateCamera();
        } else if (!headless) {
            step(tpf);
            updateCamera();
        }
    }

    /** One round-trip with Python: receive command, apply, send observation. */
    private void rlLoopOnce() {
        try {
            String line = bridge.receive();
            if (line == null || line.equals("QUIT")) {
                bridge.close();
                stop();
                return;
            }

            String[] tok = line.trim().split("\\s+");

            if (tok[0].equals("STEP") && tok.length >= 5) {
                float mx     = Float.parseFloat(tok[1]);
                float mz     = Float.parseFloat(tok[2]);
                float turn   = Float.parseFloat(tok[3]);
                boolean atk  = tok[4].equals("1");

                Action a = new Action(new Vector3f(mx, 0, mz), turn, atk, false, false);
                if (bruteBrain != null) bruteBrain.setAction(a);

                step(FIXED_DT);
                episodeStep++;
            }
            else if (tok[0].equals("RESET")) {
                waveManager.resetWave();
                episodeStep = 0;
                waveManager.startWave(1);

                // Hand the SAME puppet brain to the fresh Brute (don't make a new one)
                Brute fresh = waveManager.getFirstLivingBrute();
                if (fresh != null && bruteBrain != null) {
                    fresh.setBrain(bruteBrain);
                    bruteBrain.setAction(Action.idle());
                }
            }
            else {
                System.out.println("[RLBridge] unknown command: " + line);
            }

            sendObservation();

        } catch (IOException e) {
            System.out.println("[RLBridge] connection error: " + e.getMessage());
            stop();
        }
    }

    /** Builds the Brute's observation and sends it to Python as one line. */
    private void sendObservation() {
        Brute brute = waveManager.getFirstLivingBrute();
        if (brute == null) {
            // No living brute: send zeros and done=true so Python knows to reset.
            StringBuilder sb = new StringBuilder("OBS");
            for (int i = 0; i < Observation.LENGTH; i++) sb.append(" 0");
            sb.append(" 0 true");
            bridge.send(sb.toString());
            return;
        }

        float[] rays = raySensor.scan(
                brute.getNode().getWorldTranslation(),
                brute.getNode().getLocalRotation(),
                arena.getObstacles()
        );
        float[] obs = observation.toArray(brute, knight, rays);

        Vector3f delta = knight.getNode().getWorldTranslation().subtract(brute.getNode().getWorldTranslation());
        delta.y = 0;
        float distanceToKnight = delta.length();

        float reward = -0.01f * distanceToKnight;
        boolean done = false;

        if (distanceToKnight < SUCCESS_DISTANCE) {
            reward = 10f;
            done = true;
        } else if (episodeStep >= MAX_EPISODE_STEPS) {
            reward = 0f;
            done = true;
        }

        StringBuilder sb = new StringBuilder("OBS");
        for (float v : obs) sb.append(" ").append(v);
        sb.append(" ").append(reward).append(" ").append(done);
        bridge.send(sb.toString());
    }

    /** All game logic for one update. Called by both the render loop and RL mode. */
    public void step(float dt) {
        knight.update(dt);
        waveManager.update(dt);
        rootNode.updateGeometricState();

        if (!rlMode) printSensorDebug(dt);   // keep the old sanity print only in interactive mode
    }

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

    private void updateCamera() {
        Vector3f knightPos = knight.getNode().getLocalTranslation();
        Vector3f offset = new Vector3f(0, 4, 8);
        offset = knight.getNode().getLocalRotation().mult(offset);
        cam.setLocation(knightPos.add(offset));
        cam.lookAt(knightPos.add(0, 1, 0), Vector3f.UNIT_Y);
    }
}