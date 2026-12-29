#!/usr/bin/env bash
# Re-creates the README GIFs and docs/demo.mp4. Needs a display and ffmpeg.
# Run from the repo root:  bash analytics/record_media.sh
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
WORK="$(mktemp -d)"
trap 'rm -rf "$WORK"' EXIT
BRUTE=../../models/fight_brute.onnx
ARCHER=../../models/fight_archer.onnx
EARLY=../../models/archer_test.onnx   # the 50k-step run: python export_onnx.py --name archer_test

# record <name> <caption> <BRUTE|ARCHER> <rules|model> <knight style> <seeds>
record() {
  echo "recording $1"
  (cd "$ROOT/game" && ./gradlew -q record --args="'$WORK/$1' '$2' $3 $4 $5 $6" >/dev/null)
  ffmpeg -v error -y -framerate 30 -start_number 1 -i "$WORK/$1/f%d.png" \
         -c:v libx264 -pix_fmt yuv420p -crf 23 "$WORK/$1.mp4"
}

gif() {   # gif <clip> <output>
  ffmpeg -v error -y -t 11 -i "$WORK/$1.mp4" -vf \
    "fps=15,scale=640:-1:flags=lanczos,split[a][b];[a]palettegen=max_colors=96[p];[b][p]paletteuse=dither=bayer" \
    "$ROOT/docs/$2"
}

card() {  # card <name> <seconds> <line 1> <line 2>
  printf '%s' "$3" > "$WORK/$1.a"; printf '%s' "$4" > "$WORK/$1.b"
  ffmpeg -v error -y -f lavfi -i "color=c=0x1a1f26:s=1280x720:r=30:d=$2" -vf \
    "drawtext=textfile=$WORK/$1.a:fontcolor=white:fontsize=56:x=(w-tw)/2:y=270,drawtext=textfile=$WORK/$1.b:fontcolor=0xc3c2b7:fontsize=30:x=(w-tw)/2:y=380" \
    -c:v libx264 -pix_fmt yuv420p -crf 23 "$WORK/$1.mp4"
}

record brute_rules   "Brute with hand-written rules"            BRUTE  rules   CHARGER     1,2
record brute_rl      "Brute trained with PPO"                   BRUTE  $BRUTE  CHARGER     1,2,3
record archer_early  "Archer after 50,000 training steps"       ARCHER $EARLY  HIT_AND_RUN 1
record archer_rules  "Archer with hand-written rules"           ARCHER rules   HIT_AND_RUN 1
record archer_still  "Archer after 1,000,000 training steps"    ARCHER $ARCHER STATIONARY  1
record archer_rl     "Trained Archer against a moving Knight"   ARCHER $ARCHER HIT_AND_RUN 1,2,3

ffmpeg -v error -y -i "$WORK/archer_rules.mp4" -t 7 -c:v libx264 -pix_fmt yuv420p -crf 23 "$WORK/short.mp4" && mv "$WORK/short.mp4" "$WORK/archer_rules.mp4"

gif brute_rl     trained_brute.gif
gif archer_rl    trained_archer.gif
gif archer_early archer_before.gif

card title 4 "Gradient Gladiators" "Arena enemies trained with reinforcement learning"
card brute 3 "The Brute" "Hand-written rules, then the trained policy"
card archer 3 "The Archer" "Early training, rules, then the full training run"
card note 5 "The honest result" "The trained Archer beats the rules. The trained Brute does not."
ffmpeg -v error -y -loop 1 -framerate 30 -t 10 -i "$ROOT/docs/experiment/win_rates.png" -vf \
  "scale=1280:720:force_original_aspect_ratio=decrease,pad=1280:720:(ow-iw)/2:(oh-ih)/2:color=0xfcfcfb" \
  -c:v libx264 -pix_fmt yuv420p -crf 23 "$WORK/chart.mp4"

for clip in title brute brute_rules brute_rl archer archer_early archer_rules archer_still archer_rl note chart; do
  echo "file '$WORK/$clip.mp4'" >> "$WORK/list.txt"
done
ffmpeg -v error -y -f concat -safe 0 -i "$WORK/list.txt" -c copy -movflags +faststart "$ROOT/docs/demo.mp4"

ls -lh "$ROOT"/docs/*.gif "$ROOT/docs/demo.mp4"
ffprobe -v error -show_entries format=duration -of csv=p=0 "$ROOT/docs/demo.mp4"
