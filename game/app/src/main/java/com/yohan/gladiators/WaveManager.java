package com.yohan.gladiators;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;

public class WaveManager {

    private final EnemyFactory enemyFactory;
    private final Player knight;
    private final GameConfig config;
    private final List<Brute> aliveBrutes = new ArrayList<>();
    private final List<Archer> aliveArchers = new ArrayList<>();
    private final Random random = new Random();
    private final ArenaCollision collision;

    private enum Kind { BRUTE, ARCHER, BOSS }

    /** One step of the game: who comes, how many, and what the screen calls it. */
    private record Wave(Kind kind, int count, String name) { }

    // WAVES: the whole game in order. currentWave is a position in this list, starting at 1.
    private final List<Wave> waves = new ArrayList<>();
    private float breakLeft;     // WAVES: seconds until the next wave appears (0 = no break running)

    private int currentWave;
    private float waveTime;      // seconds since the current wave started
    private boolean won;
    private boolean lost;

    private final int gameLevel;

    // Training can force exact spawn counts instead of reading the wave config
    private boolean overrideCounts;
    private int overrideBrutes;
    private int overrideArchers;
    private boolean training;    // TRAINING: spread fighters over the whole arena

    public WaveManager(EnemyFactory enemyFactory, Player knight, GameConfig config, int gameLevel) {
        this.enemyFactory = enemyFactory;
        this.knight = knight;
        this.config = config;
        this.collision = new ArenaCollision(config);
        this.gameLevel = gameLevel;
        this.currentWave = 0;

        // WAVES: all Brute waves, then all Archer waves, then the Boss
        addWaves(Kind.BRUTE, "Brute");
        addWaves(Kind.ARCHER, "Archer");
        waves.add(new Wave(Kind.BOSS, 1, "BOSS"));
    }

    private void addWaves(Kind kind, String label) {
        String key = label.toLowerCase();                       // "brute" or "archer"
        int total = config.getInt(key + "AllWave.count");
        for (int i = 1; i <= total; i++) {
            waves.add(new Wave(kind, config.getInt(key + "Wave" + i + ".count"),
                    label + " wave " + i + " of " + total));
        }
    }

    private static final float MIN_SPAWN_DISTANCE = 4f;
    private static final float WALL_MARGIN = 2f;

    /** Training only: the game becomes a single wave with exactly these enemies. */
    public void setSpawnOverride(int brutes, int archers) {
        this.overrideCounts = true;
        this.overrideBrutes = brutes;
        this.overrideArchers = archers;
    }

    /** TRAINING: like the override, but with the Knight and enemies anywhere, so pillars get in the way. */
    public void setTraining(int brutes, int archers) {
        setSpawnOverride(brutes, archers);
        this.training = true;
    }

    // TRAINING: the Knight starts somewhere new, each enemy some distance from it, facing anywhere
    private void startTrainingEpisode() {
        float height = knight.getNode().getLocalTranslation().y;
        float x, z;
        do {
            x = random.nextFloat() * 28 - 14;
            z = random.nextFloat() * 28 - 14;
        } while (!isFree(x, z));
        knight.getNode().setLocalTranslation(x, height, z);
        knight.turn(random.nextFloat() * FastMath.TWO_PI);

        for (int i = 0; i < overrideBrutes; i++) {
            spawnBrute(spawnAround(4f + random.nextFloat() * 6f, config.getFloat("brute.height")))
                    .turn(random.nextFloat() * FastMath.TWO_PI);
        }
        for (int i = 0; i < overrideArchers; i++) {
            spawnArcher(spawnAround(4f + random.nextFloat() * 10f, config.getFloat("archer.height")))
                    .turn(random.nextFloat() * FastMath.TWO_PI);
        }
    }

    // --archer mode spawns: a small square in the middle
    private Vector3f randomSpawnPosition(float height) {
        float x, z;
        do {
            x = random.nextFloat() * 10 - 5;
            z = random.nextFloat() * 10 - 5;
        } while (Math.sqrt(x * x + z * z) < MIN_SPAWN_DISTANCE);
        return new Vector3f(x, config.getFloat("arena.floorHeight") + height, z);
    }

    // WAVES: a random free spot exactly `distance` away from the Knight
    private Vector3f spawnAround(float distance, float height) {
        Vector3f centre = knight.getNode().getLocalTranslation();
        float y = config.getFloat("arena.floorHeight") + height;

        for (int attempt = 0; attempt < 200; attempt++) {
            float angle = random.nextFloat() * FastMath.TWO_PI;
            float x = centre.x + FastMath.cos(angle) * distance;
            float z = centre.z + FastMath.sin(angle) * distance;
            if (isFree(x, z)) return new Vector3f(x, y, z);
        }
        // Nothing free by chance: go towards the middle of the arena
        Vector3f inward = new Vector3f(-centre.x, 0, -centre.z);
        if (inward.lengthSquared() < 0.01f) inward.set(0, 0, -1);
        return inward.normalizeLocal().multLocal(distance).addLocal(centre.x, y, centre.z);
    }

    // Inside the walls and not inside one of the four pillars
    private boolean isFree(float x, float z) {
        float size = config.getInt("arena.size");
        float limit = size / 2f - WALL_MARGIN;
        float pillar = size / 4f;
        float clear = config.getInt("arena.pillarSize") / 2f + 0.8f;
        boolean inPillar = Math.abs(Math.abs(x) - pillar) < clear && Math.abs(Math.abs(z) - pillar) < clear;
        return Math.abs(x) <= limit && Math.abs(z) <= limit && !inPillar;
    }

    // Turns a new enemy towards the Knight (a character's forward is -Z)
    private void faceKnight(Character enemy) {
        Vector3f to = knight.getNode().getLocalTranslation()
                .subtract(enemy.getNode().getLocalTranslation());
        enemy.getNode().setLocalRotation(
                new Quaternion().fromAngleAxis(FastMath.atan2(-to.x, -to.z), Vector3f.UNIT_Y));
    }

    public void startWave(int waveNumber) {
        currentWave = waveNumber;
        waveTime = 0f;
        breakLeft = 0f;
        enemyFactory.resetBarSlot();

        if (training) {
            startTrainingEpisode();
        } else if (overrideCounts) {
            for (int i = 0; i < overrideBrutes; i++) {
                spawnBrute(randomSpawnPosition(config.getFloat("brute.height")));
            }
            for (int i = 0; i < overrideArchers; i++) {
                spawnArcher(randomSpawnPosition(config.getFloat("archer.height")));
            }
        } else {
            Wave wave = waves.get(waveNumber - 1);
            for (int i = 0; i < wave.count(); i++) {
                switch (wave.kind()) {
                    case BRUTE -> faceKnight(spawnBrute(spawnAround(
                            6f + random.nextFloat() * 3f, config.getFloat("brute.height"))));
                    // WAVES: Archers appear as far away as their arrows can still reach the Knight
                    case ARCHER -> faceKnight(spawnArcher(spawnAround(
                            config.getFloat("archer.arrowRange") - 1f, config.getFloat("archer.height"))));
                    case BOSS -> faceKnight(spawnBoss(spawnAround(10f, config.getFloat("boss.height"))));
                }
            }
        }

        // Give every brain a shared view of all brutes for separation steering
        float sepMinDist = config.getFloat("brute.separationMinDistance");
        float sepStrength = config.getFloat("brute.separationStrength");
        for (Brute brute : aliveBrutes) {
            Brain brain = brute.getBrain();
            if (brain instanceof BruteInputBrain b) {
                b.setAllBrutes(aliveBrutes, sepMinDist, sepStrength);
            }
        }
    }

    private Brute spawnBrute(Vector3f position) {
        return joinFight(enemyFactory.createBrute(position, knight));
    }

    private Brute spawnBoss(Vector3f position) {
        return joinFight(enemyFactory.createBoss(position, knight));
    }

    // Both sides can hit each other
    private Brute joinFight(Brute brute) {
        brute.addTarget(knight);
        knight.addTarget(brute);
        aliveBrutes.add(brute);
        return brute;
    }

    private Archer spawnArcher(Vector3f position) {
        Archer archer = enemyFactory.createArcher(position, knight);
        knight.addTarget(archer);
        // KNIFE: this Archer can be hit by knives
        knight.addRangedTarget(archer);
        aliveArchers.add(archer);
        return archer;
    }

    public void update(float tpf) {
        if (won || lost) {
            return;
        }

        waveTime += tpf;

        // 1. update the Brutes
        for (Brute brute : aliveBrutes) {
            brute.update(tpf);
        }

        // 2. remove the dead Brutes
        aliveBrutes.removeIf(brute -> {
            if (brute.getHealth().getCurrent() <= 0) {
                brute.getNode().removeFromParent();
                knight.removeTarget(brute);
                if (brute.getHealthBar() != null) {
                    brute.getHealthBar().hide();
                }
                return true;
            }
            return false;
        });

        for (Archer archer : aliveArchers) {
            archer.update(tpf);
        }

        aliveArchers.removeIf(archer -> {
            if (archer.getHealth().getCurrent() <= 0) {
                archer.getNode().removeFromParent();
                knight.removeTarget(archer);
                if (archer.getHealthBar() != null) {
                    archer.getHealthBar().hide();
                }
                return true;
            }
            return false;
        });

        // COLLISION: nobody stands inside anybody else
        List<Character> everyone = new ArrayList<>(aliveBrutes);
        everyone.addAll(aliveArchers);
        everyone.add(knight);
        collision.separate(everyone);

        // 3. lose: the Knight is dead
        if (knight.getHealth().getCurrent() <= 0) {
            lost = true;
            System.out.println("You lose! Reached wave " + currentWave);
            return;
        }

        // 4. WAVES: next wave after a short break, or win
        if (breakLeft > 0f) {
            breakLeft -= tpf;
            if (breakLeft <= 0f) {
                startWave(currentWave + 1);
            }
        } else if (waveIsOver()) {
            int totalWaves = overrideCounts ? 1 : waves.size();
            if (currentWave < totalWaves) {
                // A longer break when a new kind of enemy is coming
                boolean newKind = waves.get(currentWave).kind() != waves.get(currentWave - 1).kind();
                breakLeft = config.getFloat(newKind ? "wave.phaseBreakSeconds" : "wave.breakSeconds");
            } else if (aliveBrutes.isEmpty() && aliveArchers.isEmpty()) {
                won = true;
                System.out.println("You win!");
            }
        }
    }

    // A wave ends when all its enemies are dead, or (in timed mode) when its time is up.
    private boolean waveIsOver() {
        if (aliveBrutes.isEmpty() && aliveArchers.isEmpty()) {
            return true;
        }
        if (gameLevel == 2 && !overrideCounts && waves.get(currentWave - 1).kind() == Kind.BRUTE) {
            float limit = config.getFloat("bruteWaveBase.duration") * waves.get(currentWave - 1).count();
            return waveTime >= limit;              // Level 2: the time limit also ends a Brute wave
        }
        return false;
    }

    /** WAVES: the line shown at the top of the screen. */
    public String getStatusText() {
        if (won)  return "YOU WIN!";
        if (lost) return "YOU LOSE";
        if (breakLeft > 0f) {
            return waves.get(currentWave).name() + " in " + (int) Math.ceil(breakLeft);
        }
        return waves.get(currentWave - 1).name();
    }

    public boolean isWon() {
        return won;
    }

    public int getCurrentWave() {
        return currentWave;
    }

    /** Returns the first Brute that is still alive, or null if the wave is empty. */
    public Brute getFirstLivingBrute() {
        return aliveBrutes.isEmpty() ? null : aliveBrutes.get(0);
    }

    public Archer getFirstLivingArcher() {
        return aliveArchers.isEmpty() ? null : aliveArchers.get(0);
    }

    public List<Archer> getAliveArchers() {
        return aliveArchers;
    }

    public List<Brute> getAliveBrutes() {
        return aliveBrutes;
    }

    public void resetWave(){

        for (Brute brute : aliveBrutes) {
            brute.getNode().removeFromParent();
            knight.removeTarget(brute);
            if (brute.getHealthBar() != null) {
                brute.getHealthBar().hide();
            }
        }

        for (Archer archer : aliveArchers) {
            archer.getNode().removeFromParent();
            knight.removeTarget(archer);
            if (archer.getHealthBar() != null) {
                archer.getHealthBar().hide();
            }
        }

        currentWave = 0;
        waveTime = 0f;
        breakLeft = 0f;
        aliveBrutes.clear();
        aliveArchers.clear();
        won = false;
        lost = false;
        

        float knightHeight = 1f;   // same value Main uses when creating the Knight
        knight.getNode().setLocalTranslation(
            0,
            config.getFloat("arena.floorHeight") + knightHeight,
            0
        );
        knight.getHealth().reset();
    }
}