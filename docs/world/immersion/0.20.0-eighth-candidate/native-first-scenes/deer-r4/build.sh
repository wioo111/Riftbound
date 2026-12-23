#!/bin/bash
set -euo pipefail
D="$(cd "$(dirname "$0")" && pwd)"; R="$(cd "$D/../.." && pwd)"; C="$R/qa-common/compile"
BASE="$(realpath "$1")"; SHA="$2"; MAP="$(realpath "$3")"
test "$4" = --confirmed-light-slot
test "$(sha256sum "$BASE"|cut -d ' ' -f1)" = "$SHA"
test -s "$MAP"
for i in 1 2;do m=$(awk '/MemAvailable/{print $2}' /proc/meminfo);test "$m" -ge 3670016;sleep 1;done
OUT="$D/build-${SHA:0:8}-r4"
test ! -e "$OUT"
mkdir -p "$OUT/classes/META-INF"
J=$(find "$R/qa-common/jdk" -name javac|head -1); JB=$(dirname "$J")
"$J" -J-Xmx350m -J-XX:ActiveProcessorCount=1 -proc:none -cp "$MAP:$C/cp/*" -d "$OUT/classes" "$D/DeerBankMechanism.java"
cat > "$OUT/classes/META-INF/mods.toml" <<'EOF'
modLoader="javafml"
loaderVersion="[47,)"
license="Private QA, not for distribution"
[[mods]]
modId="privatedeerbank302"
version="1"
displayName="Private controlled bank mechanism observer"
EOF
cp "$R/qa-farrift63-spawn-worker/src-pinned/pack.mcmeta" "$OUT/classes/"
"$JB/jar" --create --file "$OUT/mapped.jar" -C "$OUT/classes" .
set --
for j in "$C"/cp/*.jar;do set -- "$@" --lib "$j";done
"$JB/java" -Xmx385m -XX:ActiveProcessorCount=1 -jar "$C/tools/renamer-2.0.4-all.jar" --input "$OUT/mapped.jar" --output "$OUT/NEVER-SHIP-DeerBank302.jar" --names "$C/tools/mappings.tsrg" --lib "$MAP" "$@" > "$OUT/remap.log" 2>&1
sha256sum "$BASE" "$MAP" "$OUT/NEVER-SHIP-DeerBank302.jar"
