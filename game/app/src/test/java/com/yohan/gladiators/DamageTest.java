package com.yohan.gladiators;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static com.yohan.gladiators.Fighters.fighter;
import static org.junit.jupiter.api.Assertions.*;

class DamageTest {

    @Test
    void takingDamageLowersHealthAndTellsListeners() {
        Character target = fighter(100);
        List<DamageEvent> events = new ArrayList<>();
        EventBus bus = new EventBus();
        bus.subscribe(events::add);
        target.setEventBus(bus);

        target.takeDamage(30);

        assertEquals(70, target.getHealth().getCurrent());
        assertEquals(1, events.size());
        assertSame(target, events.get(0).getHurtCharacter());
        assertEquals(30, events.get(0).getDamageAmount());
    }

    @Test
    void blockingStopsDamageAndSendsNoEvent() {
        Character target = fighter(100);
        List<DamageEvent> events = new ArrayList<>();
        EventBus bus = new EventBus();
        bus.subscribe(events::add);
        target.setEventBus(bus);

        target.startBlocking(2f);
        target.takeDamage(30);

        assertEquals(100, target.getHealth().getCurrent());
        assertTrue(events.isEmpty());
    }

    @Test
    void blockWearsOffWithTime() {
        Character target = fighter(100);
        target.startBlocking(1f);

        target.update(0.5f);
        assertTrue(target.isBlocking());

        target.update(0.5f);
        assertFalse(target.isBlocking());
        target.takeDamage(30);
        assertEquals(70, target.getHealth().getCurrent());
    }
}
