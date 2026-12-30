package com.yohan.gladiators;

import com.jme3.asset.AssetManager;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;

import java.util.Random;

/**
 * One Knight against one enemy, stepped at the 30 Hz used in training.
 * Uses the real game classes; only the Knight's brain is scripted.
 */
public class Duel {

    public static final float DT = 1f / 30f;

    public enum Enemy { BRUTE, ARCHER }

    final Player knight;
    final Character enemy;
    final Node root = new Node("duel");
    private final ProjectilePool arrows;
    private float time = 0f;

    /**
     * @param onnxModel path of the trained policy, or null for the hand-written rules
     * @param seed      fixes the spawn point and the bot's reaction time
     */
    private final ArenaCollision collision;

    public Duel(GameConfig config, AssetManager assets, Arena arena, Enemy kind, String onnxModel,
                KnightBot.Style style, long seed) {
        Random random = new Random(seed);
        collision = new ArenaCollision(config);
        float floor = config.getFloat("arena.floorHeight");

        knight = new Player("Knight", config.getFloat("knight.speed"),
                new Health(config.getFloat("knight.maxHealth")), config);
        knight.getNode().setLocalTranslation(0, floor + 1f, 0);
        knight.turn(random.nextFloat() * FastMath.TWO_PI);
        root.attachChild(knight.getNode());

        arrows = new ProjectilePool(assets, root, config, 32);

        String prefix = kind == Enemy.BRUTE ? "brute" : "archer";
        if (kind == Enemy.BRUTE) {
            Brute brute = new Brute("Brute", config.getFloat("brute.speed"),
                    new Health(config.getFloat("brute.maxHealth")), config);
            brute.addTarget(knight);
            enemy = brute;
        } else {
            Archer archer = new Archer("Archer", config.getFloat("archer.speed"),
                    new Health(config.getFloat("archer.maxHealth")), config, arrows);
            archer.addTarget(knight);
            enemy = archer;
        }
        knight.addTarget(enemy);

        float bearing = random.nextFloat() * FastMath.TWO_PI;
        float distance = 4f + random.nextFloat() * 4f;
        enemy.getNode().setLocalTranslation(FastMath.sin(bearing) * distance,
                floor + config.getFloat(prefix + ".height"), FastMath.cos(bearing) * distance);
        root.attachChild(enemy.getNode());

        if (onnxModel != null) {
            float stopAt = kind == Enemy.BRUTE ? config.getFloat("brute.attackStartRange") : 0f;
            enemy.setBrain(new OnnxBrain(onnxModel, knight, new RaySensor(config),
                    new Observation(config), arena, stopAt));
        } else {
            enemy.setBrain(kind == Enemy.BRUTE
                    ? new BruteInputBrain(knight)
                    : new ArcherInputBrain(knight, config));
        }

        knight.setBrain(new KnightBot(style, enemy, 3 + random.nextInt(7)));   // 0.1 to 0.3 s
        root.updateGeometricState();
    }

    /** Advances one step; does nothing to the fighters once the duel is over. */
    public void step() {
        if (isOver()) return;
        time += DT;
        knight.update(DT);
        if (!enemy.isDead()) enemy.update(DT);
        collision.separate(java.util.List.of(knight, enemy));   // same as the game
        arrows.update(DT);
        if (enemy.isDead()) enemy.getNode().removeFromParent();
        refresh();
    }

    // Updates from the top of the scene: updating only a child leaves its parents' bounds stale
    private void refresh() {
        Spatial top = root;
        while (top.getParent() != null) top = top.getParent();
        top.updateGeometricState();
    }

    public boolean isOver() {
        return knight.isDead() || enemy.isDead();
    }

    public float getTime() {
        return time;
    }
}
