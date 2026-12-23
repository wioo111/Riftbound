#!/usr/bin/env bash
set -euo pipefail
root=/workspace/scratch/8b668d397669
base=/tmp/rift271-boss-worker
case "${1:?pass portal, seed948123 or core-window}" in
 portal) w=$base/wall79-native-portal; source=$w/compact-r5/MoonCombatNative.java; name=wall79-native-portal-compact ;;
 seed948123) w=$base/wall79-seed948123; source=$w/src/MoonCombatNative.java; name=wall79-seed948123 ;;
 core-window) w=$base/wall79-cold-ground10; source=$w/core-window-src/MoonCombatNative.java; name=wall79-core-window ;;
 *) exit 2 ;;
esac
j=$root/qa-common/jdk/jdk-17.0.21.1+2/bin
map=$root/qa-common/compile/tools/mappings.tsrg
renamer=$root/qa-common/compile/tools/renamer-2.0.4-all.jar
m=$root/qa-integrated-20261223/offline-2767b1f8-full/mapped.jar
cp="$m:$(printf '%s:' "$root"/qa-common/compile/cp/*.jar)"
out="$w/$name-classes"; mkdir "$out"
"$j/javac" -J-Xmx170m -proc:none -cp "$cp" -d "$out" "$source"
(cd "$out"; unzip -o -q "$base/wall79-stock/mapped-long.jar" META-INF/mods.toml; "$j/jar" --create --file "$w/$name-mapped.jar" -C "$out" .)
args=(--lib "$m"); for x in "$root"/qa-common/compile/cp/*.jar; do args+=(--lib "$x"); done
"$j/java" -Xmx250m -XX:ActiveProcessorCount=1 -jar "$renamer" --input "$w/$name-mapped.jar" --output "$w/NEVER-SHIP-$name.jar" --map "$map" "${args[@]}"
sha256sum "$source" "$w/NEVER-SHIP-$name.jar"
