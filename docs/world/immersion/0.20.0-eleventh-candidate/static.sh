#!/usr/bin/env bash
set -euo pipefail
ROOT="$(pwd)/immersion-worktrees/integration"
JAR="/tmp/rift-eleventh-build/PRIVATE-IMMERSION-77c836e7-complete.jar"
cd "$ROOT"
test -f "$JAR"
for s in check.py check_progression.py check_wayfarer_journal.py; do
  echo "==== $s exact jar"
  python -B "tools/$s" "$JAR"
done
for s in check_deer.py check_immersion_creatures.py check_far_rift_creatures.py check_long_night_creatures.py check_wildlife_assets.py check_rock_shell_guard_pose.py check_court_guard_contact_pose.py; do
  echo "==== $s"
  python -B "tools/$s"
done
python -B tools/verify_wreck_hermit.py --output "$(dirname "$JAR")/hermit-static"
echo "PASS exact candidate offline production/jar/resource/progression/guide/boss checks"
