package com.yohan.gladiators;

import org.junit.jupiter.api.Test;

import static com.yohan.gladiators.Fighters.fighter;
import static org.junit.jupiter.api.Assertions.*;

class CooldownTest {

    /** Counts how often the ability really fired. */
    private static final class CountingAbility extends Ability {
        int uses = 0;

        CountingAbility(float cooldown) {
            super(cooldown);
        }

        @Override
        protected void activate(Character user) {
            uses++;
        }
    }

    @Test
    void cannotBeUsedAgainUntilTheCooldownEnds() {
        CountingAbility ability = new CountingAbility(1f);
        Character user = fighter(100);

        ability.use(user);
        ability.use(user);
        ability.update(0.75f);
        ability.use(user);
        assertEquals(1, ability.uses);

        ability.update(0.25f);
        assertTrue(ability.isReady());
        ability.use(user);
        assertEquals(2, ability.uses);
    }

    @Test
    void cooldownLeftNeverGoesNegative() {
        CountingAbility ability = new CountingAbility(1f);
        ability.update(5f);
        assertEquals(0f, ability.getCoolDownLeft());
    }

    @Test
    void dashEndsBeforeItCanBeUsedAgain() {
        Dash dash = new Dash(5f, 2f, 2.5f);
        dash.use(fighter(100));
        assertTrue(dash.isActive());

        dash.update(2f);
        assertFalse(dash.isActive());
        assertFalse(dash.isReady());

        dash.update(3f);
        assertTrue(dash.isReady());
    }

    @Test
    void shieldBlocksForItsDurationThenHasToRecharge() {
        Character knight = fighter(100);
        knight.setShieldBlock(new ShieldBlock(3f, 2f));

        knight.block();
        assertTrue(knight.isBlocking());

        knight.update(2f);
        assertFalse(knight.isBlocking());

        knight.block();                       // 1 second of cooldown still left
        assertFalse(knight.isBlocking());

        knight.update(1f);
        knight.block();
        assertTrue(knight.isBlocking());
    }
}
