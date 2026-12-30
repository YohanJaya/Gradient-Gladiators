package com.yohan.gladiators;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import com.jme3.math.Vector3f;

public class WaveManager {

    private final EnemyFactory enemyFactory;
    private final Player knight;
    private final GameConfig config;
    private final List<Brute> aliveBrutes = new ArrayList<>();
    private final List<Archer> aliveArchers = new ArrayList<>();
    private final Random random = new Random();

    private final int totalWaves;
    

    private int currentWave;
    private float waveTime;      // seconds since the current wave started
    private boolean won;
    private boolean lost;

    private final int gameLevel;

    // Training can force exact spawn counts instead of reading the wave config
    private boolean overrideCounts;
    private int overrideBrutes;
    private int overrideArchers;

    public WaveManager(EnemyFactory enemyFactory, Player knight, GameConfig config, int gameLevel) {
        this.enemyFactory = enemyFactory;
        this.knight = knight;
        this.config = config;
        this.gameLevel = gameLevel;
        this.totalWaves = config.getInt("bruteAllWave.count");
        this.currentWave = 0;
    }

    private static final float MIN_SPAWN_DISTANCE = 4f;

    public void setSpawnOverride(int brutes, int archers) {
        this.overrideCounts = true;
        this.overrideBrutes = brutes;
        this.overrideArchers = archers;
    }

    private Vector3f randomSpawnPosition(float height) {
        float x, z;
        do {
            x = random.nextFloat() * 10 - 5;
            z = random.nextFloat() * 10 - 5;
        } while (Math.sqrt(x * x + z * z) < MIN_SPAWN_DISTANCE);
        return new Vector3f(x, config.getFloat("arena.floorHeight") + height, z);
    }

    public void startWave(int waveNumber) {
        currentWave = waveNumber;
        waveTime = 0f;
        enemyFactory.resetBarSlot();
        int count = overrideCounts ? overrideBrutes : config.getInt("bruteWave" + waveNumber + ".count");
        int archerCount = overrideCounts ? overrideArchers : 0;

        float sepMinDist = config.getFloat("brute.separationMinDistance");
        float sepStrength = config.getFloat("brute.separationStrength");

        for (int i = 0; i < count; i++) {
            Vector3f spawnPosition = randomSpawnPosition(config.getFloat("brute.height"));

            Brute brute = enemyFactory.createBrute(spawnPosition, knight);

            // Both sides can hit each other
            brute.addTarget(knight);
            knight.addTarget(brute);

            aliveBrutes.add(brute);
        }

        for (int i = 0; i < archerCount; i++) {
            Vector3f spawnPosition = randomSpawnPosition(config.getFloat("archer.height"));

            Archer archer = enemyFactory.createArcher(spawnPosition, knight);
            knight.addTarget(archer);
            // KNIFE: this Archer can be hit by knives
            knight.addRangedTarget(archer);
            aliveArchers.add(archer);
        }

        // Give every brain a shared view of all brutes for separation steering
        for (Brute brute : aliveBrutes) {
            Brain brain = brute.getBrain();
            if (brain instanceof BruteInputBrain b) {
                b.setAllBrutes(aliveBrutes, sepMinDist, sepStrength);
            }
        }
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

        // 3. lose: the Knight is dead
        if (knight.getHealth().getCurrent() <= 0) {
            lost = true;
            System.out.println("You lose! Reached wave " + currentWave);
            return;
        }

        // 4. next wave, or win
        if (shouldStartNextWave()) {
            if (currentWave < totalWaves) {
                startWave(currentWave + 1);
            } else if (aliveBrutes.isEmpty() && aliveArchers.isEmpty()) {
                won = true;
                System.out.println("You win!");
            }
        }
    }

    // A wave ends when all Brutes are dead, or (in timed mode) when its time is up.
    private boolean shouldStartNextWave() {
        if (aliveBrutes.isEmpty() && aliveArchers.isEmpty()) {
            return true;
        }
        if (gameLevel == 2) {                      // Level 2: the time limit also ends the wave
            float limit = config.getFloat("bruteWaveBase.duration")
                        * config.getInt("bruteWave" + currentWave + ".count");
            return waveTime >= limit;
        }
        return false;                              // Level 1: only killing all Brutes ends the wave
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