package com.yohan.gladiators;

import com.jme3.asset.DesktopAssetManager;
import com.jme3.scene.Node;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class WaveFlowTest {

    private final GameConfig config = new GameConfig("game.properties");
    private Player knight;
    private WaveManager waves;

    @BeforeEach
    void setUp() {
        EnemyFactory factory = new EnemyFactory(config, new EventBus(), new DesktopAssetManager(true),
                new Node("gui"), new Node("root"), 600);
        knight = new Player("Knight", 5f, new Health(100), config);
        waves = new WaveManager(factory, knight, config, 1);
        waves.startWave(1);
    }

    private List<Character> enemies() {
        List<Character> all = new ArrayList<>(waves.getAliveBrutes());
        all.addAll(waves.getAliveArchers());
        return all;
    }

    /** Kills everything, then lets the break run out. */
    private void clearWave() {
        for (Character enemy : enemies()) enemy.getHealth().damage(10_000);
        waves.update(0.1f);
        waves.update(10f);
    }

    private String describeWave() {
        long bosses = waves.getAliveBrutes().stream().filter(b -> b instanceof Boss).count();
        if (bosses > 0) return "boss " + bosses;
        if (!waves.getAliveArchers().isEmpty()) return "archers " + waves.getAliveArchers().size();
        return "brutes " + waves.getAliveBrutes().size();
    }

    @Test
    void playsBrutesThenArchersThenTheBossAndThenYouWin() {
        List<String> seen = new ArrayList<>();
        while (!waves.isWon() && seen.size() < 10) {
            seen.add(describeWave());
            clearWave();
        }

        assertEquals(List.of("brutes 1", "brutes 3", "brutes 4", "archers 1", "archers 2", "boss 1"), seen);
        assertEquals("YOU WIN!", waves.getStatusText());
    }

    @Test
    void waitsBeforeTheNextWave() {
        for (Character enemy : enemies()) enemy.getHealth().damage(10_000);
        waves.update(0.1f);

        assertTrue(enemies().isEmpty());
        assertEquals("Brute wave 2 of 3 in 3", waves.getStatusText());

        waves.update(2f);
        assertTrue(enemies().isEmpty());
        waves.update(1f);
        assertEquals(3, enemies().size());
    }

    @Test
    void archersAppearAtTheEdgeOfTheirArrowRange() {
        float expected = config.getFloat("archer.arrowRange") - 1f;
        for (float[] spot : new float[][] {{0, 0}, {17, 17}, {-18, 0}}) {
            waves.resetWave();
            waves.startWave(4);                                      // first Archer wave
            knight.getNode().setLocalTranslation(spot[0], 1.1f, spot[1]);
            waves.startWave(5);                                      // spawned around the moved Knight

            for (Archer archer : waves.getAliveArchers().subList(1, 3)) {
                var offset = archer.getNode().getLocalTranslation()
                        .subtract(knight.getNode().getLocalTranslation());
                offset.y = 0;
                assertEquals(expected, offset.length(), 0.01f);
                assertTrue(Math.abs(archer.getNode().getLocalTranslation().x) <= 18.01f);
                assertTrue(Math.abs(archer.getNode().getLocalTranslation().z) <= 18.01f);
            }
        }
    }
}
