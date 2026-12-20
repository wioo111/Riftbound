# #61 Hydrothermal vent: bed-flush safe exploration preview

This follow-up is stacked on #112 at ccdf1c60, whose exact integrated QA parent
is da77e1e5. Existing Crystal feature,
Glacier, Obsidian, and Cascade variants remain unchanged. Preserve #70's
3 magma +3 blackstone +3 tuff and same three hydrothermal resources; no new
currency, custom water, dimension, behavior loop, loot or armor. The old
formation occupied nine source-water cells; the new formation uses only nine
existing full-solid ocean-bed positions one block below the swim volume.
Decorative tuff is moved laterally along the bed; no original neck, water cell,
air cell, roof, or surrounding foundation is replaced. It remains a bottom
vent motif, not an independent underwater transport system.

The support preflight accepts specific full natural blocks only, or one native
gravity-bed sand/gravel cell with solid natural bed immediately below; no
waterlogged or thin blocks. Region-mode exact center and negative any known
structure starts/references; actual deep-ocean biome family and at least ten
blocks below sea level. Fixed 36 safe centers per selected chunk and bounded
offsets. Preserve an existing continuous 2-wide, 2-high lateral route, dry or
source-water throughout, away from the magma row. Also verify the original
2-by-2 approach and return pads just beyond the central lane (columns
±4/±5), continuous headroom and support, and the host at the old inner and new outer ends.
A wall immediately beyond the old lane now rejects the feature. The check
does not certify a route beyond the pads or into open ocean. Nine writes
total, no forced neighbors. Depth and geometry
gates do not alter original rarity 1/12 or placement/resource ordering.

Vanilla magma may schedule its own normal bubble update. The mapped 1.20.1
BubbleColumnBlock.updateColumn loop only advances vertically through source
water/existing bubbles and stops at the first state failing canExistIn.
Require each of the three potential shafts to contain 2–6 native source-water
cells and to end at an existing natural full-rock cap. No newly added cap,
manual bubble blocks, force stream, fluid scheduling, or artificial pressure.
A player removing the cap later follows ordinary vanilla behavior. Neither
initial propagation nor a visible effect is claimed without a native sample.
The preserved side route never intersects any potential bubble column.

## Evidence / open gates

Original exact throat counterexample rerun in the pure Java suite: a valid old
nine-water-cell mask disconnects an original two-block central neck. New
bed-only cells leave that route unchanged and the candidate rejects that
fixture for lack of a separate safe side lane. Also check supported wet/dry
escape positives, every individual missing or blocked pad cell on either
end, unsupported, uncapped/overlong, blocked head and cross-seam negatives. Separate Python read-only reviewer reports bed/source states,
short shaft/roof and paired original escape volume; synthetic negatives only.

Actual retained #18 ocean saves around seed12001 (22,-34) and seed948123
(-146,-26) each had 9 FULL chunks with starts/references; all 18 rejected by
the preflight before any feature placement or fluid question. This is useful
existing-Abyss protection evidence, not a newly generated vent or a density
estimate. Data sources are archived synthetic/native QA saves, not user saves.
After independent review, use fixed real Deep Ocean alternatives, native
new/old/control masks, no manual placed features for natural positives,
later settled and reopened bubble/route observation, and actual performance.
