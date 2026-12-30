package com.yohan.gladiators;

import java.util.ArrayList;
import java.util.List;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.shape.Box;

/**
 * Fixed set of reusable arrows. Arrows are built once and hidden when idle,
 * so shooting never allocates scene objects mid-fight.
 */
public class ProjectilePool implements Projectile.Listener {

    private final List<Projectile> projectiles = new ArrayList<>();
    private int hits;
    private int misses;

    // KNIFE: this one makes the yellow arrows
    public ProjectilePool(AssetManager assetManager, Node rootNode, GameConfig config, int size) {
        this(assetManager, rootNode, config, size, ColorRGBA.Yellow, 0.4f);   // arrows
    }

    // KNIFE: colour and length can be chosen, used for the white knives
    public ProjectilePool(AssetManager assetManager, Node rootNode, GameConfig config, int size,
                          ColorRGBA colour, float halfLength) {
        float arenaHalfSize = config.getInt("arena.size") / 2f;

        Material material = new Material(assetManager, "Common/MatDefs/Light/Lighting.j3md");
        material.setBoolean("UseMaterialColors", true);
        material.setColor("Diffuse", colour);
        material.setColor("Ambient", colour);

        for (int i = 0; i < size; i++) {
            Geometry arrow = new Geometry("Projectile" + i, new Box(0.04f, 0.04f, halfLength));
            arrow.setMaterial(material);
            rootNode.attachChild(arrow);
            Projectile projectile = new Projectile(arrow, arenaHalfSize, this);
            projectile.setCollision(new ArenaCollision(config));   // COLLISION
            projectiles.add(projectile);
        }
    }

    /** Launches an idle arrow; if every arrow is in flight the shot is dropped. */
    public void fire(Vector3f position, Vector3f velocity, float damage, Character owner,
                     List<Character> targets, float maxRange) {
        for (Projectile p : projectiles) {
            if (!p.isActive()) {
                p.launch(position, velocity, damage, owner, targets, maxRange);
                return;
            }
        }
    }

    @Override
    public void onHit(Character owner, Character target) {
        hits++;
    }

    @Override
    public void onMiss(Character owner) {
        misses++;
    }

    /** Arrow hits since the last call; reading resets the count. */
    public int consumeHits() {
        int n = hits;
        hits = 0;
        return n;
    }

    /** Arrows that expired without hitting since the last call; reading resets the count. */
    public int consumeMisses() {
        int n = misses;
        misses = 0;
        return n;
    }

    public void update(float tpf) {
        for (Projectile p : projectiles) {
            p.update(tpf);
        }
    }

    /** Hides every arrow, used when a wave or episode resets. */
    public void clear() {
        for (Projectile p : projectiles) {
            p.deactivate();
        }
    }
}
