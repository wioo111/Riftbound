#!/bin/bash
set -euo pipefail
D=$(cd "$(dirname "$0")";pwd); W=$PWD
for s in 1 2; do awk '/^MemAvailable:/ {exit !($2 >= 3670016)}' /proc/meminfo;sleep 1;done
J="$W/qa-common/jdk/jdk-17.0.21.1+2/bin"
M="$W/qa-integrated-20261223/offline-359395f7-full/mapped.jar"
printf '%s  %s\n' b35066b8d0fcb451b743b36857f816724efb42001e68626352bbb1d20f557df4 "$M" |sha256sum -c -
mapfile -t deps < <(find "$W/qa-common/compile/cp" -name '*.jar'|sort)
cp="$M:$(IFS=:;echo "${deps[*]}")"
mkdir "$D/planner-probe-build"
"$J/javac" -J-Xmx200m -J-XX:ActiveProcessorCount=1 -proc:none --release 17 -cp "$cp" -d "$D/planner-probe-build" "$D/CrimsonPlannerProbe.java"
cd "$D/planner-probe-build"
for seed in 12001 -50119; do
 "$J/java" -Xmx350m -XX:ActiveProcessorCount=1 -cp ".:$cp" privateqa.crimson.CrimsonPlannerProbe "$seed" >"no-decoration-$seed.log" 2>&1
 grep 'CRIMSON_PLAN_NO_DECOR' "no-decoration-$seed.log"
done
