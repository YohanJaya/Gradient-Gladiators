package com.yohan.gladiators;

import com.jme3.asset.DesktopAssetManager;
import com.jme3.scene.Node;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static com.yohan.gladiators.Fighters.fighterAt;
import static org.junit.jupiter.api.Assertions.*;

class KnifeThrowTest {

    private final GameConfig config = new GameConfig("game.properties");
    private ProjectilePool knives;
    private Player knight;

    @BeforeEach
    void setUp() {
        knives = new ProjectilePool(new DesktopAssetManager(true), new Node("root"), config, 4);
        knight = new Player("Knight", 5f, new Health(100), config);
        knight.equipKnives(knives, config);
    }

    private void fly() {
        for (int i = 0; i < 30; i++) knives.update(1f / 30f);
    }

    @Test
    void notAvailableWithoutAnArcher() {
        assertFalse(knight.canThrowKnives());
    }

    @Test
    void damagesAnArcherFarBeyondSwordReach() {
        Character archer = fighterAt(0, -8);
        knight.addRangedTarget(archer);

        knight.throwKnife();
        fly();

        assertEquals(100 - config.getFloat("knight.knifeDamage"), archer.getHealth().getCurrent());
    }

    @Test
    void hasToRechargeBetweenThrows() {
        Character archer = fighterAt(0, -8);
        knight.addRangedTarget(archer);

        knight.throwKnife();
        knight.throwKnife();
        fly();
        assertEquals(90, archer.getHealth().getCurrent());

        knight.update(config.getFloat("knight.knifeCooldown"));
        knight.throwKnife();
        fly();
        assertEquals(80, archer.getHealth().getCurrent());
    }

    @Test
    void goesAwayWhenTheArcherIsRemoved() {
        Character archer = fighterAt(0, -8);
        knight.addRangedTarget(archer);
        assertTrue(knight.canThrowKnives());

        knight.removeTarget(archer);
        assertFalse(knight.canThrowKnives());
    }
}
