"""
Charts for the README. Run from the repo root:
    training/.venv/bin/python analytics/plot_results.py
Reads docs/experiment/results.csv and the TensorBoard logs in training/tb_logs.
"""
import csv
from pathlib import Path

import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt
from tensorboard.backend.event_processing.event_accumulator import EventAccumulator

ROOT = Path(__file__).resolve().parent.parent
RULES, RL = "#2a78d6", "#eb6834"
INK, MUTED, GRID, SURFACE = "#0b0b0b", "#52514e", "#e1e0d9", "#fcfcfb"
STYLES = {"STATIONARY": "Stands still", "CHARGER": "Charges", "HIT_AND_RUN": "Hit and run"}

plt.rcParams.update({
    "figure.facecolor": SURFACE, "axes.facecolor": SURFACE, "savefig.facecolor": SURFACE,
    "text.color": INK, "axes.labelcolor": MUTED, "xtick.color": MUTED, "ytick.color": MUTED,
    "axes.edgecolor": GRID, "font.size": 10,
})


def tidy(ax):
    ax.spines[["top", "right", "left"]].set_visible(False)
    ax.yaxis.grid(True, color=GRID, linewidth=0.8)
    ax.set_axisbelow(True)
    ax.tick_params(length=0)


def experiment_chart():
    rows = list(csv.DictReader(open(ROOT / "docs/experiment/results.csv")))
    cell = {(r["enemy"], r["brain"], r["knight_style"]): r for r in rows}
    matches = int(rows[0]["matches"])

    metrics = [("Enemy win rate (%)", lambda r: 100 * int(r["enemy_wins"]) / int(r["matches"])),
               ("Damage dealt to the Knight (of 100)", lambda r: float(r["avg_damage_to_knight"]))]
    fig, axes = plt.subplots(2, 2, figsize=(10, 7), sharey="row")
    for row, (title, value) in enumerate(metrics):
        for col, enemy in enumerate(["BRUTE", "ARCHER"]):
            ax = axes[row][col]
            for offset, brain, colour, label in [(-0.2, "rules", RULES, "Hand-written rules"),
                                                 (0.2, "rl", RL, "Trained (PPO)")]:
                values = [value(cell[(enemy, brain, s)]) for s in STYLES]
                bars = ax.bar([i + offset for i in range(len(STYLES))], values, width=0.38,
                              color=colour, label=label)
                ax.bar_label(bars, fmt="%.0f", padding=2, color=INK, fontsize=9)
            ax.set_xticks(range(len(STYLES)), STYLES.values())
            ax.set_ylim(0, 112)
            ax.set_title(f"{enemy.title()}: {title}", fontsize=10.5, loc="left")
            tidy(ax)
    fig.suptitle(f"Rule-based vs RL enemies, {matches:,} duels per bar, against a scripted Knight",
                 x=0.01, ha="left", fontsize=13)
    fig.legend(*axes[0][0].get_legend_handles_labels(), loc="upper left",
               bbox_to_anchor=(0.005, 0.955), ncol=2, frameon=False)
    fig.tight_layout(rect=(0, 0, 1, 0.91))
    fig.savefig(ROOT / "docs/experiment/win_rates.png", dpi=150)


def training_chart():
    runs = [("PPO_2", "Brute, first run"), ("PPO_3", "Brute, fight run"),
            ("fight_archer_1", "Archer, fight run")]
    fig, axes = plt.subplots(1, 3, figsize=(11, 3.4))
    for ax, (folder, title) in zip(axes, runs):
        log = EventAccumulator(str(ROOT / "training/tb_logs" / folder), size_guidance={"scalars": 0})
        log.Reload()
        events = log.Scalars("rollout/ep_rew_mean")
        ax.plot([e.step / 1000 for e in events], [e.value for e in events], color=RULES, linewidth=2)
        ax.set_title(title, fontsize=10.5, loc="left")
        ax.set_xlabel("Training steps (thousands)")
        tidy(ax)
    axes[0].set_ylabel("Mean episode reward")
    fig.suptitle("PPO training curves (each panel has its own scale)", x=0.01, ha="left", fontsize=13)
    fig.tight_layout()
    fig.savefig(ROOT / "docs/training_curves.png", dpi=150)


if __name__ == "__main__":
    experiment_chart()
    training_chart()
    print("wrote docs/experiment/win_rates.png and docs/training_curves.png")
