#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
test "$1" = --confirmed-exclusive-gui-slot
B=qa-final-gui-prep/Run-Brain253-B-470e
test -f "$B/GUI-SLOT-APPROVED"
grep -q 'phase=3 root=false echo_mask=2 geom_mask=2 loaded_mask=7 blocked_mask=0 eligible_phase=true render=true' "$B/client-console.log"
ctl=(python -B "$B/native_input.py")
# This is a separate controlled-world condition, not an obstruction in the untouched donor.
# Peaceful clears the prior native encounter without a kill, then return to the exact Hard fixture.
"${ctl[@]}" 'key t' 'paste /difficulty peaceful' 'key Return' 'wait 1' 'key t' 'paste /tp @s 16.5 200 13.5 -90 1' 'key Return' 'key t' 'paste /setblock 20 200 13 minecraft:smooth_stone' 'key Return' 'key t' 'paste /difficulty hard' 'key Return' 'wait .3' 'shot obstruction-before'
args=();for i in $(seq -w 1 29);do args+=('key F2 .04');done
"${ctl[@]}" 'key t' 'paste /summon riftstrata:brain_of_cthulhu 8.5 200.5 13.5 {UUID:[I;623902720,16384,-2147483648,595],BrainOpened:1b,BrainGuardCount:20,BrainClearMask:1048575}' 'key Return' "${args[@]}"
