package com.yohan.gladiators;

import com.jme3.asset.AssetManager;
import com.jme3.system.JmeSystem;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/**
 * Rule-based vs RL: runs many duels without a window and writes the win rates to CSV.
 * Run with: ./gradlew experiment            (optionally --args="1000" for more matches)
 */
public class Experiment {

    private static final float TIME_LIMIT = 60f;   // seconds of game time, then it is a draw

    public static void main(String[] args) throws IOException {
        int matches = args.length > 0 ? Integer.parseInt(args[0]) : 500;

        AssetManager assets = JmeSystem.newAssetManager(Thread.currentThread()
                .getContextClassLoader().getResource("com/jme3/asset/Desktop.cfg"));
        GameConfig config = new GameConfig("game.properties");
        Arena arena = new Arena(assets, config);
        arena.getRoot().updateGeometricState();

        Path out = Path.of("../../docs/experiment/results.csv");
        Files.createDirectories(out.getParent());
        try (PrintWriter csv = new PrintWriter(Files.newBufferedWriter(out))) {
            csv.println("enemy,brain,knight_style,matches,enemy_wins,knight_wins,draws,"
                    + "avg_damage_to_knight,avg_damage_to_enemy,avg_seconds");

            for (Duel.Enemy enemy : Duel.Enemy.values()) {
                for (String brain : new String[]{"rules", "rl"}) {
                    String model = brain.equals("rl")
                            ? "../../models/fight_" + enemy.name().toLowerCase(Locale.ROOT) + ".onnx" : null;
                    for (KnightBot.Style style : KnightBot.Style.values()) {
                        int enemyWins = 0, knightWins = 0, draws = 0;
                        double toKnight = 0, toEnemy = 0, seconds = 0;

                        for (int seed = 0; seed < matches; seed++) {   // same seeds for both brains
                            Duel duel = new Duel(config, assets, arena, enemy, model, style, seed);
                            while (!duel.isOver() && duel.getTime() < TIME_LIMIT) duel.step();

                            if (duel.knight.isDead()) enemyWins++;
                            else if (duel.enemy.isDead()) knightWins++;
                            else draws++;
                            toKnight += duel.knight.getHealth().getMax() - duel.knight.getHealth().getCurrent();
                            toEnemy += duel.enemy.getHealth().getMax() - duel.enemy.getHealth().getCurrent();
                            seconds += duel.getTime();
                        }

                        String row = String.format(Locale.ROOT, "%s,%s,%s,%d,%d,%d,%d,%.1f,%.1f,%.1f",
                                enemy, brain, style, matches, enemyWins, knightWins, draws,
                                toKnight / matches, toEnemy / matches, seconds / matches);
                        csv.println(row);
                        csv.flush();
                        System.out.println(row);
                    }
                }
            }
        }
        System.out.println("Wrote " + out.toAbsolutePath().normalize());
    }
}
