#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
case "$1" in A|B) ;; *) exit 2 ;; esac
test "$2" = --confirmed-exclusive-gui-slot
D="qa-final-gui-prep/Run-Brain253-$1-470e"
test -s "$D/instance/private-brain253.sentinel"
ctl=(python -B "$D/native_input.py")
"${ctl[@]}" focus 'key t' 'paste /difficulty hard' 'key Return' 'key t' 'paste /gamerule doMobSpawning false' 'key Return' 'key t' 'paste /gamemode survival' 'key Return' 'key t' 'paste /tp @s 16.5 200 13.5 -90 1' 'key Return' 'wait .6' 'shot pre-summon'
# Capture in the native driver's Xorg namespace; an external command cannot see that Xorg.
args=()
for i in $(seq -w 1 24); do args+=("shot nativewindup-$i" 'wait .08'); done
"${ctl[@]}" 'key t' 'paste /summon riftstrata:brain_of_cthulhu 8.5 200.5 13.5 {UUID:[I;623902720,16384,-2147483648,595],BrainOpened:1b,BrainGuardCount:20,BrainClearMask:1048575}' 'key Return' "${args[@]}"
