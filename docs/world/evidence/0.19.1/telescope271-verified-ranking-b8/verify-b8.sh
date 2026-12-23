#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/../.."
D=qa-route271-gui/n4-ranking-b8
P=qa-integrated-20261223/offline-8711bfb3-full
test "$1" = --root-confirmed-light-slot
test "$(sha256sum "$P/mapped.jar"|cut -d ' ' -f1)" = ef1932f721de053b60b857742800cd4becc4c5cb2303eb31798c84edd2c134d7
test "$(sha256sum "$P/riftstrata-0.19.1-candidate-complete.jar"|cut -d ' ' -f1)" = b8a8af496813d41cbafeb87b3e4330a74abb2bc1f49d2d9c9af87ffafbbedcbb
test ! -e "$D/build"
for i in 1 2;do m=$(awk '/MemAvailable/{print $2}' /proc/meminfo);echo "$m";test "$m" -ge 3670016;sleep 1;done
J=qa-common/jdk/jdk-17.0.21.1+2/bin
cp="qa-common/compile/cp/*:$P/mapped.jar"
mkdir -p "$D/build/probe" "$D/build/B"
"$J/javac" -J-Xmx196m -J-XX:ActiveProcessorCount=1 --release 17 -proc:none -cp "$cp" -d "$D/build/B" "$D/src/dev/riftstrata/world/wayfinding/Wayfinding.java"
"$J/javac" -J-Xmx196m -J-XX:ActiveProcessorCount=1 --release 17 -proc:none -cp "$cp" -d "$D/build/probe" "$D/N4RankProbe.java"
"$J/java" -Xmx160m -XX:ActiveProcessorCount=1 -cp "$D/build/probe:$cp" dev.riftstrata.world.wayfinding.N4RankProbe baseline | tee "$D/build/A.log"
"$J/java" -Xmx160m -XX:ActiveProcessorCount=1 -cp "$D/build/probe:$D/build/B:$cp" dev.riftstrata.world.wayfinding.N4RankProbe | tee "$D/build/B.log"
grep -q 'N4_RANK_TOTAL 4 ' "$D/build/A.log"
grep -q 'N4_RANK_TOTAL 19 ' "$D/build/B.log"
