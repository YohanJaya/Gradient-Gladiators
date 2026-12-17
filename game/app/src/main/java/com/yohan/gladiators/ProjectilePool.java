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
public class ProjectilePool {

    private final List<Projectile> projectiles = new ArrayList<>();

    public ProjectilePool(AssetManager assetManager, Node rootNode, GameConfig config, int size) {
        float arenaHalfSize = config.getInt("arena.size") / 2f;

        Material material = new Material(assetManager, "Common/MatDefs/Light/Lighting.j3md");
        material.setBoolean("UseMaterialColors", true);
        material.setColor("Diffuse", ColorRGBA.Yellow);
        material.setColor("Ambient", ColorRGBA.Yellow);

        for (int i = 0; i < size; i++) {
            Geometry arrow = new Geometry("Arrow" + i, new Box(0.04f, 0.04f, 0.4f));
            arrow.setMaterial(material);
            rootNode.attachChild(arrow);
            projectiles.add(new Projectile(arrow, arenaHalfSize));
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
