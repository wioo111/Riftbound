# Exact King Slime cosmetic frustum A/B (no GUI/JVM without root lease)

Use separate A and B copies of the original 25-file synthetic donor, manifest 4ac2f0b01a8c79fc06d1c90a6e00d99ad6155aad57009da006574f348ba03d50. Guard launcher:
  D=$(python -B /tmp/rift253-king-crown/prepare-gui.py A "$OLD_JAR" "$OLD_SHA" --renderer-sha "$OLD_RENDERER_SHA" --root-approved)
B changes arm and supplied exact pins. --dry-run does not create anything. Sample twice MemAvailable >=3670016 KiB AFTER clone, confirm Java/Xorg0 and disk each>=170MiB, then cd "$D"; python -B client_driver.py >driver-session.log 2>&1. The driver uses private localhost Xorg, 640x360 /24fps, 1280MiB/1CPU, live resource guards, no extra mods. Only one GUI process, no Windows. New B package must pass class/resource diff (expected only KingSlimeRenderer.class if single-class test overlay); actual root-proven full production candidate also acceptable with explicit diff. 
Commands via isolated native GUI (do not send if actual menu/world unexpected):
  python -B native_input.py 'key t' 'wait .4' 'paste /command' 'key Return' 'wait 1'
1. Normal Singleplayer UI sole Immersion35VisualQA clone. First-person, creative, no effects, actual FOV normal70; verify options and F3. Existing controlled stone floor at y79 in (12,9),(12,12) is cold-read valid, y80..85 air. No natural or survival declaration.
2. On disposable clone only:
   /gamemode creative @s
   /summon riftstrata:king_slime 12.5 80 12.5 {NoAI:1b,NoGravity:1b,PersistenceRequired:1b,Tags:["qa253_king"],Rotation:[180f,0f]}
   /data get entity @e[tag=qa253_king,limit=1] Health
   /data get entity @e[tag=qa253_king,limit=1] Pos
   /data get entity @e[tag=qa253_king,limit=1] UUID
   /setblock 12 80 9 minecraft:stone
   /setblock 12 81 9 minecraft:snow[layers=7]
   /tp @s 12.5 81.75 9.5 0 0
Record actual full HP140, exact position and distinct same-arm UUID; no custom phase or health edits. 7 snow layers should supply collision height .75; actual F3 foot y81.75 after settling is required, no flight. Player eye relative root3.37. If FOV, root or floor differ HOLD before score.
3. Actual pitch0 control full body, F3+B and no-HUD screenshots. F3+B uses down F3/key b/up F3. Then rotating-only exact same XYZ: /tp @s ~ ~ ~ 0 -35 . F3 verify same XYZ and yaw0/pitch-35. At normal vertical FOV70 lower plane is horizontal at world y83.37; old inflated root box upper83.188, real crown top83.65625. Capture at least 2 no-HUD F1 frames at stable pose .9s apart; idle crown bottom shift1px still leaves real top83.59375 >83.37. In A crown expected absent; B actual image decides. No claim for any failed condition.
4. /tp @s ~ ~ ~ 0 0, positive body and same UUID+position+HP again, confirming not unload; F3+B+ordinary screenshot. No additional attack or phase manipulation. No assertions on normal combat or natural spawn. 
5. Normal Escape/Save&Quit/Title/Quit Game. Actual four dimensions save, Java0 exit and Xorg termination, immutable original donor check, screenshot/console/driver SHA, cold actor and tagged entity. Only reclaim own QA clone and exact duplicate package after lock+receipt and root approval. A and B separately, never reuse warm A save in B.
