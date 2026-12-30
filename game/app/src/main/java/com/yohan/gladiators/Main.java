package com.yohan.gladiators;

import com.jme3.app.SimpleApplication;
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

import java.io.IOException;
import java.util.Random;

public class Main extends SimpleApplication {

    private static final String LIGHTING = "Common/MatDefs/Light/Lighting.j3md";
    private static final float FIXED_DT = 1f / 30f;

    private Player knight;
    private WaveManager waveManager;
    private EnemyFactory enemyFactory;
    private EventBus eventBus = new EventBus();
    private Arena arena;
    private GameConfig config;

    // KNIFE: knives in flight, and the on-screen hint
    private ProjectilePool knifePool;
    private BitmapText knifeHint;
    private BitmapText banner;

    private RaySensor raySensor;
    private Observation observation;

    private float sensorPrintTimer = 0f;

    private final boolean headless;
    private final boolean rlMode;
    private final int rlPort;
    private final boolean archerMode;

    private RLBridge bridge;
    private RemoteTrainingBrain bruteBrain;

    private RewardFunction rewardFn;

    private final Random random = new Random();
    private int episodeStep = 0;
    private static final int MAX_EPISODE_STEPS = 500;

    public Main(boolean headless, boolean rlMode, int rlPort, boolean archerMode) {
        this.headless   = headless;
        this.rlMode     = rlMode;
        this.rlPort     = rlPort;
        this.archerMode = archerMode;
    }

    public static void main(String[] args) {
        boolean headless = false;
        boolean rlMode   = false;
        int rlPort       = 5555;
        boolean archerMode = false;

        for (String arg : args) {
            if (arg.equals("--headless")) headless = true;
            if (arg.equals("--rl"))       rlMode = true;
            if (arg.equals("--archer"))   archerMode = true;
            if (arg.startsWith("--port=")) rlPort = Integer.parseInt(arg.substring(7));
        }

        Main app = new Main(headless, rlMode, rlPort, archerMode);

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

    @Override
    public void simpleInitApp() {
        float floorHeight = 0.1f;

        config = new GameConfig("game.properties");
        enemyFactory = new EnemyFactory(config, eventBus, assetManager, guiNode, rootNode,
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

        knight.getNode().setLocalTranslation(0, floorHeight + knightHeight, 0);

        CharacterVisual knightVisual = headless ? null
                : CharacterVisual.create(assetManager, "models/knight.glb", knightHeight * 2f, null);
        Geometry nose = createBox("Nose", 0.15f, 0.15f, 0.15f, LIGHTING, ColorRGBA.Red);
        nose.setLocalTranslation(0, 0.5f, -0.6f);
        if (knightVisual != null) {
            knight.setVisual(knightVisual);
            knightGeo.removeFromParent();
            nose.removeFromParent();
        } else {
            knight.getNode().attachChild(knightGeo);
            knight.getNode().attachChild(nose);
        }

        rootNode.attachChild(knight.getNode());

        if (!headless) {
            inputManager.setCursorVisible(false);
        }

        HealthBar knightBar = new HealthBar(assetManager, guiNode, 10,
                (headless ? 600 : settings.getHeight()) - 30, 200, 20, knight);
        knight.setEventBus(eventBus);
        eventBus.subscribe(knightBar);

        // KNIFE: create 8 knives, give them to the Knight, prepare the hint
        knifePool = new ProjectilePool(assetManager, rootNode, config, 8, ColorRGBA.White, 0.2f);
        knight.equipKnives(knifePool, config);
        if (!headless) {
            knifeHint = new BitmapText(guiFont);
            knifeHint.setText("Q / right-click: throw knife");
            knifeHint.setLocalTranslation(10, 30, 0);

            // WAVES: the line at the top that names the wave
            banner = new BitmapText(guiFont);
            banner.setSize(guiFont.getCharSet().getRenderedSize() * 2f);
            guiNode.attachChild(banner);
        }

        waveManager = new WaveManager(enemyFactory, knight, config, 1);
        // WAVES: training and --archer use one fixed enemy; the normal game plays every wave
        if (rlMode) {
            waveManager.setTraining(archerMode ? 0 : 1, archerMode ? 1 : 0);
        } else if (archerMode) {
            waveManager.setSpawnOverride(0, 1);
        }
        waveManager.startWave(1);

        // Non-RL mode: swap each Brute's default FSM brain for the trained
        // ONNX policy so the demo runs with no Python attached.
        if (!rlMode) {
            swapBrutesToOnnx();
        }

        rewardFn = archerMode
                ? new ArcherRewardFunction(config, enemyFactory.getProjectilePool())
                : new BruteRewardFunction();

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

        if (rlMode) {
            bruteBrain = new RemoteTrainingBrain();

            Character agent = firstAgent();
            if (agent != null) {
                agent.setBrain(bruteBrain);
                setTrainingKnight(agent);
            }

            bridge = new RLBridge();
            try {
                bridge.start(rlPort);
            } catch (IOException e) {
                throw new RuntimeException("Could not start RLBridge on port " + rlPort, e);
            }
        }
    }

    @Override
    public void simpleUpdate(float tpf) {
        if (rlMode) {
            rlLoopOnce();
        } else if (!headless) {
            swapBrutesToOnnx();
            step(tpf);
            updateCamera();
            // KNIFE: update the hint each frame
            showKnifeHint();
            showBanner();
        }
    }

    // KNIFE: show the hint only while knives can be used
    private void showKnifeHint() {
        if (knight.canThrowKnives()) {
            if (knifeHint.getParent() == null) guiNode.attachChild(knifeHint);
        } else {
            knifeHint.removeFromParent();
        }
    }

    // WAVES: keep the top line current and centred
    private void showBanner() {
        banner.setText(waveManager.getStatusText());
        banner.setLocalTranslation((settings.getWidth() - banner.getLineWidth()) / 2f,
                settings.getHeight() - 10, 0);
    }

    private void swapBrutesToOnnx() {
        for (Brute brute : waveManager.getAliveBrutes()) {
            if (brute instanceof Boss || brute.getBrain() instanceof OnnxBrain) continue;   // BOSS keeps its rules
            brute.setBrain(new OnnxBrain(
                    "../../models/fight_brute.onnx", knight, raySensor, observation, arena,
                    config.getFloat("brute.attackStartRange")));
        }
        for (Archer archer : waveManager.getAliveArchers()) {
            if (archer.getBrain() instanceof OnnxBrain) continue;
            archer.setBrain(new OnnxBrain(
                    "../../models/fight_archer.onnx", knight, raySensor, observation, arena, 0f));
        }
    }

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
                enemyFactory.clearProjectiles();
                // KNIFE: remove flying knives on reset
                knifePool.clear();
                episodeStep = 0;
                waveManager.startWave(1);

                Character fresh = firstAgent();
                if (fresh != null && bruteBrain != null) {
                    fresh.setBrain(bruteBrain);
                    bruteBrain.setAction(Action.idle());
                    setTrainingKnight(fresh);
                }

                rewardFn.reset();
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

    // TRAINING: a scripted Knight that fights back, with a new style and reaction time each episode
    private void setTrainingKnight(Character enemy) {
        KnightBot.Style[] styles = KnightBot.Style.values();
        knight.setBrain(new KnightBot(styles[random.nextInt(styles.length)], enemy, 3 + random.nextInt(7)));
    }

    // The enemy the RL policy is controlling: the Archer in --archer mode, else the first Brute
    private Character firstAgent() {
        return archerMode ? waveManager.getFirstLivingArcher() : waveManager.getFirstLivingBrute();
    }

    private void sendObservation() {
        Character brute = firstAgent();
        if (brute == null) {
            StringBuilder sb = new StringBuilder("OBS");
            for (int i = 0; i < Observation.LENGTH; i++) sb.append(" 0");
            sb.append(" -10 true");
            bridge.send(sb.toString());
            return;
        }

        float[] rays = raySensor.scan(
                brute.getNode().getWorldTranslation(),
                brute.getNode().getLocalRotation(),
                arena.getObstacles()
        );
        float[] obs = observation.toArray(brute, knight, rays);

        float reward = rewardFn.compute(brute, knight);
        boolean done = rewardFn.isDone(brute, knight) || episodeStep >= MAX_EPISODE_STEPS;

        StringBuilder sb = new StringBuilder("OBS");
        for (float v : obs) sb.append(" ").append(v);
        sb.append(" ").append(reward).append(" ").append(done);
        bridge.send(sb.toString());
    }

    public void step(float dt) {
        knight.update(dt);
        waveManager.update(dt);
        enemyFactory.updateProjectiles(dt);
        // KNIFE: move the knives and check for hits
        knifePool.update(dt);
        rootNode.updateGeometricState();

        if (!rlMode) printSensorDebug(dt);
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