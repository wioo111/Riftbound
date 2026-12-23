# Distant Far Rift silhouette

Missing #68 distant silhouette cosmetic: six original angular sky scars, 60 inward-facing triangles / 180 fixed vertices. No world position, new blocks, navigation targets, particles or data changes. CPU angular projection and static geometry checks only; client rendering and full Forge build remain pending. Keep the vanilla sky draw and subsequent terrain fog setup via the existing AFTER_SKY event, with blindness/darkness/fluid and boss fog exclusions.

The position_color shader does not apply a fog-distance curve to these purely celestial silhouettes; terrain fog and the dimension's normal sky profile remain intact. This dimension's isFoggyAt returns false.
