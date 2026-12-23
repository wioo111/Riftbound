#!/bin/bash
set -euo pipefail -o noclobber
[[ ${1:-} == --root-compile-slot ]]
b="$(cd "$(dirname "$0")" && pwd)"
w=/workspace/scratch/8b668d397669
d="$w/qa-integrated-20261223/offline-46b0d0dc-full"
echo "470e92b6d3022f26f5fa2434c75452a47016d095d2f8474b7505ac6e282c7be5  $d/riftstrata-0.19.1-candidate-complete.jar
bdc172ed22ee657c258356561f4742aca3984c54e54778f3122aafd533e24185  $d/mapped.jar"|sha256sum -c -
git -C "$w/qa-repo" show 46b0d0dc5cd793104f0a1b7c69eadfa3c8f47513c0bd5a14952ecbdb6983c714:src/main/java/dev/riftstrata/Rimeblade.java | cmp - "$b/Rimeblade.base.java"
(cd "$b"; sha256sum -c inputs.sha256)
for n in 1 2;do m=$(awk '/^MemAvailable:/{print $2}' /proc/meminfo);echo "$m";test "$m" -ge 3670016 || exit 23;sleep 1;done
j="$w/qa-common/jdk/jdk-17.0.21.1+2/bin"; t="$w/qa-common/compile/tools"
mkdir "$b/classes" "$b/patch-classes"
mkdir "$b/classes/META-INF"
cp "/tmp/rift271-boss-worker/weapon52/classes/META-INF/mods.toml" "$b/classes/META-INF/"
libs=("$d/mapped.jar" "$w"/qa-common/compile/cp/*.jar); cp=$(IFS=:;echo "${libs[*]}")
J=("$j/javac" -J-Xmx170m -J-XX:ActiveProcessorCount=1 -proc:none -cp "$cp")
"${J[@]}" -d "$b/classes" "$b/MoonCombatNative.java" > "$b/javac-observer.log" 2>&1
"${J[@]}" -d "$b/patch-classes" "$b/source/Rimeblade.java" > "$b/javac-patch.log" 2>&1
(cd "$b/classes"; python -B -m zipfile -c "$b/observer-mapped.jar" *)
(cd "$b/patch-classes"; python -B -m zipfile -c "$b/patch-mapped.jar" *)
args=();for f in "${libs[@]}";do args+=(--lib "$f");done
for which in observer patch;do
 "$j/java" -Xmx250m -XX:ActiveProcessorCount=1 -jar "$t/renamer-2.0.4-all.jar" --input "$b/$which-mapped.jar" --output "$b/$which-runtime.jar" --map "$t/mappings.tsrg" --threads 1 "${args[@]}" >"$b/art-$which.log" 2>&1
done
cp "$b/observer-runtime.jar" "$b/NEVER-SHIP-rime65-trace-observer.jar"
python -B "$b/overlay.py" "$d/riftstrata-0.19.1-candidate-complete.jar" "$b/patch-runtime.jar" "$b/NEVER-SHIP-rime65-470e-overlay.jar"
(cd "$b"; unzip -tq NEVER-SHIP-rime65-trace-observer.jar; sha256sum NEVER-SHIP-rime65-*.jar > outputs.sha256;cat outputs.sha256)
