package com.yohan.gladiators;

import com.jme3.math.Vector3f;

public abstract class Character extends Entity {

    private float speed;
    private Health health;
    private Brain brain;
    private Dash dashAbility;
    private SwordSwing swordSwingAbility;
    private ArrowShot arrowShotAbility;
    private ShieldBlock shieldBlockAbility;

    private float blockTimeLeft = 0f;   // seconds of blocking left (0 = not blocking)

    // COLLISION: walls and pillars (null = none, as in simple tests) and how wide the body is
    private ArenaCollision collision;
    private float radius = 0.5f;

    private EventBus eventBus;
    private CharacterVisual visual;

    // Sets name and movement speed
    public Character(String name, float speed, Health health) {
        super(name);
        this.speed = speed;
        this.health = health;
    }

    public float getSpeed() {
        return speed;
    }

    public void setSpeed(float speed) {
        this.speed = speed;
    }

    public void setEventBus(EventBus eventBus) {
        this.eventBus = eventBus;
    }

    // Translates the node along the given direction scaled by speed and tpf
    public void move(Vector3f direction, float tpf) {
        Vector3f movement = direction.mult(speed * tpf);

        if (dashAbility != null && dashAbility.isActive()) {
            movement.multLocal(dashAbility.getSpeedMultiplier());
        }

        node.move(movement);

        // COLLISION: push back out of anything solid
        if (collision != null) {
            Vector3f position = node.getLocalTranslation().clone();
            collision.resolve(position, radius);
            node.setLocalTranslation(position);
        }
    }

    public void setCollision(ArenaCollision collision) {
        this.collision = collision;
    }

    public float getRadius() {
        return radius;
    }

    public void setRadius(float radius) {
        this.radius = radius;
    }

    // Rotates the node around the Y-axis by the given angle (radians)
    public void turn(float angle) {
        node.rotate(0, angle, 0);
    }

    public Health getHealth() {
        return health;
    }

    public void setHealth(Health health) {
        this.health = health;
    }

    public void takeDamage(float amount) {

        // Blocking: the hit does nothing (no damage, no event)
        if (isBlocking()) {
            return;
        }

        health.damage(amount);
        if (visual != null) visual.playImpact();

        if (eventBus != null) {
            eventBus.publish(new DamageEvent(this, amount, health.getCurrent(), health.getMax()));
        }
    }

    public void heal(float amount) {
        health.heal(amount);
    }

    public boolean isDead() {
        return health.isDead();
    }

    // ---- Blocking ----

    public void startBlocking(float seconds) {
        this.blockTimeLeft = seconds;
    }

    public boolean isBlocking() {
        return blockTimeLeft > 0f;
    }

    // ---- Abilities ----

    public void attack() {
        boolean ready = isSwordReady() || isArrowReady();
        if (swordSwingAbility != null) {
            swordSwingAbility.use(this);
        }
        if (arrowShotAbility != null) {
            arrowShotAbility.use(this);
        }
        if (ready && visual != null) visual.playAttack();
    }

    public void dash() {
        if (dashAbility != null) {
            dashAbility.use(this);
        }
    }

    // KNIFE: empty here, Player overrides it
    /** Only the Knight carries knives, so by default nothing happens. */
    public void throwKnife() {
    }

    public void block() {
        if (shieldBlockAbility != null) {
            shieldBlockAbility.use(this);
        }
    }

    public void update(float tpf) {

        if (swordSwingAbility != null) swordSwingAbility.update(tpf);
        if (arrowShotAbility != null) arrowShotAbility.update(tpf);
        if (dashAbility != null) dashAbility.update(tpf);
        if (shieldBlockAbility != null) shieldBlockAbility.update(tpf);

        // Count the block timer down
        if (blockTimeLeft > 0f) {
            blockTimeLeft = Math.max(0f, blockTimeLeft - tpf);
        }

        if (brain != null) {

            Action action = brain.decide(this, tpf);

            Vector3f worldDirection = node.getLocalRotation().mult(action.getMoveDirection());
            move(worldDirection, tpf);

            turn(action.getTurn());

            if (action.wantsAttack()) {
                attack();
            }
            if (action.wantsDash()) {
                dash();
            }
            // KNIFE: throw if the brain asked for it
            if (action.wantsThrow()) {
                throwKnife();
            }
            
        }

        if (visual != null) visual.update(this, tpf);
    }

    /** Replaces the box body with an animated model; null keeps whatever is attached. */
    public void setVisual(CharacterVisual visual) {
        this.visual = visual;
        if (visual != null) {
            node.attachChild(visual.getNode());
        }
    }

    public void setBrain(Brain brain) {
        this.brain = brain;
    }

    public Brain getBrain() {
        return brain;
    }

    public boolean isSwordReady() {
        return swordSwingAbility != null && swordSwingAbility.isReady();
    }

    public void setSwordSwing(SwordSwing swordSwing) {
        this.swordSwingAbility = swordSwing;
    }

    public boolean isArrowReady() {
        return arrowShotAbility != null && arrowShotAbility.isReady();
    }

    public void setArrowShot(ArrowShot arrowShot) {
        this.arrowShotAbility = arrowShot;
    }

    public void setDash(Dash dash) {
        this.dashAbility = dash;
    }

    public void setShieldBlock(ShieldBlock shieldBlock) {
        this.shieldBlockAbility = shieldBlock;
    }
}