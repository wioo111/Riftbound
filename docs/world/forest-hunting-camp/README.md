# Forest hunt shelter and abandoned hearth (#336)

The original wilderness hunter reward was located in a Badlands-settlement
source; the forest's existing Wendigo tree contact, beast-bone traces and
Hag behavior were valid but did not constitute a separately discoverable
forest shelter. This source adds one modest native forest encounter, with
no fixed resident, item, new interaction, navigation target or text HUD.

The first route is an uneven old footpath, exposed hearth and bones on the
east, then a real pitched-roof timber shelter on the west. The hunter could
unload through the open east porch or arrive through the smaller north
opening. The player can follow either way into the shelter, open the original
`riftstrata:chests/wilderness/hunter` cache, inspect an ordinary bench, use the
stock unlit campfire, or carry on along the footpath. The two openings and
separate trail permit ordinary withdrawal. Existing natural forest danger
and night-hag occurrence remain the only resident ecology; no forced combat.
Dark spruce posts, a wall plate, ridge and small supported loading overhang
establish the modest working shelter. A damaged southern roof corner and
corresponding fallen board, mossy floor under the leak, worn path, left wood
and bone fragments tell the same interrupted hunting trip. No floating dummy
objects or free duplicated chest loop. All blocks can be used and destroyed
with their original Minecraft mechanics.

Exact source 21×10×23, 1,361 explicitly authored typed source rows and zero
source entities. Seven ordinary forest/taiga biomes, bounded native
random-spread cells (34 chunks spacing /14 separation), and one exact rigid
pool. Root Integration's existing adaptive surface writer provides local
terrain accommodation, both approaches, matching block readback, staged
foundation and prior higher-priority overlap protection. No new terrain-scan
loop and no player-world re-generation. Exact `ForestHuntingCamp` native
family connection is provided by Integration, separately from this source.

An initial independent read of the actual raw NBT demonstrated two east
rear roof squares lacked grounded adjacency following the documented broken
course; the revision retained the eave and extended the supporting beam.
The two exposed bone blocks also now each stand on actual authored ground.

Final exact raw SHA256 `2810e0268fe4fbc760d91f874ddd9ebd28d87cfbf3129718863eec3aaedbc5c1`.
The independent source checker reads native NBT, not a declared plan:
589/589 positive material cells root-connected, 180 conservative supported
two-high foot cells, four rotational route checks, exact two block entities
and original hunter loot. North/south through route 26 moves, north cache
23, south cache 17, north hearth 11, south hearth 19; each cabin doorway can
be blocked independently and the other physically reaches the cache.
Every first-person preview starts on a proved source foot cell. The static
neutral-color visualization distinguishes geometry only, and all six eye
views were inspected; it omits generated surrounding terrain, real textures,
light propagation, actual combat, natural occurrence, and GUI.

Reproduction:

```
PYTHONPATH=tools python -B tools/world/forest_hunting_camp.py --verify
python -B tools/world/check_forest_hunting_camp.py
python -B tools/world/render_forest_hunting_camp.py
```

**Not yet passed:** independent art reviewer, Forge build/real registry,
actual native terrain and placement across multiple seeds, player real
survival discovery/approach/return, vanilla fire/loot interactions and
encounter-frequency measurement. A naturally successful example must show
the exact native source and both real route clips, no forced or preselected
structure, one actual loot extraction and cold replay without duplication.
