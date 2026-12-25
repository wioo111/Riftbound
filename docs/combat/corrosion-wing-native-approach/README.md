# #333 — Corrosion Wing native approach never admitted its dive

The exact dc1 Forge normal controlled iron case tracked the real player for
286 ticks, had native LOS for 300, and only emitted 12 ordinary membrane
sounds. The actual source posture remained ORBIT throughout all 300 ticks;
no WARNING, DIVE, native attack attempt, or HP loss. Native heartbeat distances
were approximately 7.55–9.67 blocks even though the synthetic arena was open.
The exact original append row, original run input and actual heartbeat lines
are retained. This is command placement in the controlled arena, not a claim
about natural generation or a graphical player's experience.

The old source chose an idle cruising path with up to 6.25 blocks of rise
above its actual home irrespective of an already marked visible player; that
can keep the actual downward launch distance outside the existing `d²<=31`
cone indefinitely. The fix changes only where the next existing bounded
cruise step aims: when a real already marked player is visible through the
original LOS check, choose the same 2.6-block horizontal home orbit, biased
about the player's bearing by ±60°, and the desired altitude targetY+2.35
clamped to the existing roof-related maximum and at most four below home.
No valid/visible player keeps the exact previous idle selection. The existing
home and target leash, roost logic, checks of up to seven same-column ceiling
cells, 16-tick cruise refresh, actual `RayFlight.clear`, original collision-
checked movement, 12-tick warning, eight original locked .59 dive steps,
recovery, cooldown, damage-6 and no midflight homing all remain intact.

The static checker covers real source gates, negative/no-target idle, exact
horizontal radius, lower/upper altitude, near/low/high target positions and
two example launch-cone geometry calculations from the original observed
feet. Those arithmetic examples are not a fabricated observed trajectory;
the same exact native normal iron control still has to run against the new
official production package. A wall/occluded negative remains part of the
next native fixture rather than a claim made from these numeric checks.
