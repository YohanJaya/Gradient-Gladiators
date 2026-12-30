package com.yohan.gladiators;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.shape.Box;

public class EnemyFactory {

    private final GameConfig config;
    private final EventBus eventBus;
    private final AssetManager assetManager;
    private final Node guiNode;
    private final Node rootNode;
    private final int screenHeight;
    private final ProjectilePool projectilePool;
    private int bruteBarSlot = 0;

    private static final int ARROW_POOL_SIZE = 32;

    public EnemyFactory(GameConfig config, EventBus eventBus, AssetManager assetManager, Node guiNode, Node rootNode, int screenHeight) {

        this.config = config;
        this.eventBus = eventBus;
        this.assetManager = assetManager;
        this.guiNode = guiNode;
        this.rootNode = rootNode;
        this.screenHeight = screenHeight;
        this.projectilePool = new ProjectilePool(assetManager, rootNode, config, ARROW_POOL_SIZE);
    }

    public void resetBarSlot() {
        bruteBarSlot = 0;
    }

    public ProjectilePool getProjectilePool() {
        return projectilePool;
    }

    public void updateProjectiles(float tpf) {
        projectilePool.update(tpf);
    }

    public void clearProjectiles() {
        projectilePool.clear();
    }

    public Brute createBrute(Vector3f position, Character target) {

        Health bruteHealth = new Health(config.getFloat("brute.maxHealth"));
        float speed = config.getFloat("brute.speed");
        Brain bruteBrain = new BruteInputBrain(target);

        Brute brute = new Brute("Brute", speed, bruteHealth, config);
        brute.setBrain(bruteBrain);
        brute.setEventBus(eventBus);

        float barY = screenHeight - 60 - bruteBarSlot * 25;
        bruteBarSlot++;
        HealthBar bruteBar = new HealthBar(assetManager, guiNode, 10, barY, 200, 20, brute);
        brute.setHealthBar(bruteBar);
        eventBus.subscribe(bruteBar);

        float bruteHeight = config.getFloat("brute.height");
        CharacterVisual bruteVisual = CharacterVisual.create(assetManager, "models/brute.glb", bruteHeight * 2f, null);
        if (bruteVisual != null) {
            brute.setVisual(bruteVisual);
        } else {
            // the model failed to load (for example in a headless run) — keep the red box so the brute is still visible
            Geometry bruteGeo = createBox("Brute", 0.5f, bruteHeight, 0.5f, ColorRGBA.Red);
            bruteGeo.setShadowMode(ShadowMode.Cast);
            brute.getNode().attachChild(bruteGeo);
        }

        brute.getNode().setLocalTranslation(position);
        rootNode.attachChild(brute.getNode());

        return brute;
    }

    // BOSS: the Brute model, larger and purple
    public Boss createBoss(Vector3f position, Character target) {

        Boss boss = new Boss(new Health(config.getFloat("boss.maxHealth")), config);
        float reach = config.getFloat("boss.swordRange");
        boss.setBrain(new BruteInputBrain(target, reach - 0.5f, reach - 0.1f));
        boss.setEventBus(eventBus);

        float barY = screenHeight - 60 - bruteBarSlot * 25;
        bruteBarSlot++;
        HealthBar bossBar = new HealthBar(assetManager, guiNode, 10, barY, 400, 20, boss);
        boss.setHealthBar(bossBar);
        eventBus.subscribe(bossBar);

        float height = config.getFloat("boss.height");
        ColorRGBA purple = new ColorRGBA(0.55f, 0.2f, 0.75f, 1f);
        CharacterVisual visual = CharacterVisual.create(assetManager, "models/brute.glb", height * 2f, purple);
        if (visual != null) {
            boss.setVisual(visual);
        } else {
            Geometry box = createBox("Boss", 0.8f, height, 0.8f, purple);
            box.setShadowMode(ShadowMode.Cast);
            boss.getNode().attachChild(box);
        }

        boss.getNode().setLocalTranslation(position);
        rootNode.attachChild(boss.getNode());

        return boss;
    }

    public Archer createArcher(Vector3f position, Character target) {

        Health archerHealth = new Health(config.getFloat("archer.maxHealth"));
        float speed = config.getFloat("archer.speed");

        Archer archer = new Archer("Archer", speed, archerHealth, config, projectilePool);
        archer.addTarget(target);
        archer.setBrain(new ArcherInputBrain(target, config));
        archer.setEventBus(eventBus);

        float barY = screenHeight - 60 - bruteBarSlot * 25;
        bruteBarSlot++;
        HealthBar archerBar = new HealthBar(assetManager, guiNode, 10, barY, 200, 20, archer);
        archer.setHealthBar(archerBar);
        eventBus.subscribe(archerBar);

        float archerHeight = config.getFloat("archer.height");
        CharacterVisual archerVisual = CharacterVisual.create(assetManager, "models/archer.glb", archerHeight * 2f, null);
        if (archerVisual != null) {
            archer.setVisual(archerVisual);
        } else {
            // the model is not in the repository, so fall back to a box
            Geometry archerGeo = createBox("Archer", config.getFloat("archer.width"),
                    config.getFloat("archer.height"), config.getFloat("archer.depth"), ColorRGBA.Green);
            archerGeo.setShadowMode(ShadowMode.Cast);
            archer.getNode().attachChild(archerGeo);
        }

        archer.getNode().setLocalTranslation(position);
        rootNode.attachChild(archer.getNode());

        return archer;
    }

    private Geometry createBox(String name, float halfX, float halfY, float halfZ, ColorRGBA color) {
        Box box = new Box(halfX, halfY, halfZ);
        Geometry geometry = new Geometry(name, box);
        Material material = new Material(assetManager, "Common/MatDefs/Light/Lighting.j3md");
        material.setBoolean("UseMaterialColors", true);
        material.setColor("Diffuse", color);
        material.setColor("Ambient", color);
        geometry.setMaterial(material);
        return geometry;
    }
}