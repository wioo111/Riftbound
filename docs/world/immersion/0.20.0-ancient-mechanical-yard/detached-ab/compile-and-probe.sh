#!/usr/bin/env bash
set -euo pipefail
D=/tmp/rift19-yard-probe
W=$(pwd); BASE=/tmp/rift68-sky-build/mapped.jar
J="$W/qa-common/jdk/jdk-17.0.21.1+2/bin"
CP="$BASE:$W/qa-common/compile/cp/*"
[[ $(sha256sum "$BASE" | cut -d' ' -f1) == 43c2bbbcd89f9c08f9f3ea193e390fb062a85c3d649c3bf9b749d5c5cbb94c98 ]]
if [[ "${1:-}" == --compile ]];then
 mkdir -p "$D/classes" "$D/overlay"
 "$J/javac" -J-Xmx380m -J-XX:ActiveProcessorCount=1 --release 17 -encoding UTF-8 -proc:none -cp "$CP" -d "$D/classes" "$D/YardDetached.java"
 "$J/javac" -J-Xmx380m -J-XX:ActiveProcessorCount=1 --release 17 -encoding UTF-8 -proc:none -cp "$CP" -d "$D/overlay" /tmp/rift19-yard-src/AncientWaystationStructure.java
 exit
fi
arm="${1:?arm}";seed="${2:?seed}";radius="${3:-8}"
[[ $arm == A || $arm == B ]]
[[ $seed == 12001 || $seed == 948123 || $seed == -50119 || $seed == 12001,948123,-50119 ]]
prefix="$D/classes"
[[ $arm == A ]] || prefix="$D/overlay:$prefix"
"$J/java" -Xmx500m -XX:ActiveProcessorCount=1 -cp "$prefix:$CP" YardDetached "$D/pack" "$D/store-$arm-$seed" "$seed" "$radius" | tee "$D/$arm-$seed.log"
