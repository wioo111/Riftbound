# #65 Magic release, flight, and quiet expiry

Confirmed previously merged [PR #55](https://github.com/wioo111/Riftbound/pull/55). Its blue-star HUD cues and genuine-damage signals stay unchanged; this branch doesn't touch the HUD or collision and damage callbacks. Preserve the real-hit CRIT burst from PR #55 during branch reconciliation.

- Instant amethyst: wrist-level purple release, faceted violet 3D shard, one short interpolated local trail sample per two ticks.
- Instant starlight: distinct colored release and a single luminous spark, three-axis 3D star, short dual-color flight profile. No invented charging delay; a charge pose/coalescence would require separately agreed animation timing. No projectile penetrates a new target or material.
- Both projectiles maintain the existing damage, airborne limits, gravity, cooldown and owner checks. Natural expiry emits three quiet colored motes. Wall/ceiling/floor contact now emits flattened neutral-gray chips on the outer face of the voxel, distinct from both the colored expiry and the PR #55 real-damage sparks. Entity-contact fallback still uses the legacy flash. Owner disappearance and imminent unavailable chunk remain silent. No blocks or state changed by presentation.
- True mana denial only makes a short muted cue to the caster; it stays distinct from successful release and from the original explanatory message. Limit denial sound to one per 12 ticks, no change to authoritative mana/cooldown/durability. Failed or spectator casts do not spawn a projectile or success flash. Switching hands preserves the original item-ID cooldown; wrist emission follows the hand used.
- Asset generation: PYTHONDONTWRITEBYTECODE=1 python tools/generate_magic_cast_art.py. Two original 3D projectile shapes, each with original base/shine pixel maps. Uses the existing projectile renderer and registry. No separate HUD, packet channel, persistent data, item IDs or shared-file edits.

## Verification gates

1. Reproduce PR55 mixed setup with both blue-star spells and prism. For each, prove HP/absorption/MP/durability before and after and damage only on real impact. This branch doesn't change prism. Compare true impact versus block contact, a target with absorption, full expiration, disconnected owner, unloaded forward chunk and invisible damage gates on bosses.
2. Main/offhand and left-handed player, sustained clicks, insufficient MP and ordinary cooldown. Count one mana deduction and one durability decrement on accepted casts only. Distinguish rendered result from actual damage.
3. Minimal particles with default model visibility; compare silhouettes, test dark cavern and bright field. Log first-person clipping and launch position at side and front, inspect whether “hit” remains readable in Minimal vs all particles.
4. Twenty simultaneous bolts for 20 seconds with source SHA and the same camera, hardware, settings and saved scene across old/new. 10 Hz client trail, +5 Hz only for the luminous star; server one or two release particle packets, one expiry packet, no flight packets added. Record frame time rather than assuming the budget is enough.

Current acceptance: asset determinism and JSON bounds; Java syntax and production hit-path source preservation checked separately. No Forge build, real client/HUD, combat outcome or performance measured.
