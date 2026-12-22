package dev.riftstrata.world.wayfinding;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import static dev.riftstrata.world.wayfinding.Wayfinding.Status.AREA;
import static dev.riftstrata.world.wayfinding.Wayfinding.Status.ENTRANCE;

/** An explicit catalog; registering in a datapack never silently makes a structure a valid destination. */
final class WayfindingTargets {
    record Target(ResourceKey<Level> dimension, @Nullable ResourceLocation structure,
                  @Nullable ResourceLocation set, int sampleY, String recipe, Set<String> biomes, boolean feature) {}
    private static final ResourceKey<Level> FAR_RIFT = ResourceKey.create(Registries.DIMENSION, id("far_rift"));
    private static final Map<ResourceLocation, Target> TARGETS = catalog();
    private static final int MAX_REFERENCES = 4;
    private WayfindingTargets() {}

    private static ResourceLocation id(String s) { return new ResourceLocation("riftstrata", s); }
    static Target get(ResourceLocation id) { return TARGETS.get(id); }

    private static Map<ResourceLocation, Target> catalog() {
        var m = new HashMap<ResourceLocation, Target>();
        put(m, "corruption_ravine", "corruption_rift", "corruption_rift", 68, "corruption", Level.OVERWORLD);
        alias(m, "corruption_rift", "corruption_ravine");
        put(m, "crimson_nest", "crimson_nest", "crimson_nest", 68, "crimson", Level.OVERWORLD);
        put(m, "deep_sea_trench", "abyss_trench", "abyss_trench", 45, "buoy", Level.OVERWORLD);
        alias(m, "abyss_trench", "deep_sea_trench");
        put(m, "wild_badlands_settlement", "wild_badlands_settlement", "wild_badlands_settlement", 69, "badlands", Level.OVERWORLD);
        put(m, "lost_village", "lost_village", "lost_village", 69, "", Level.OVERWORLD);
        put(m, "expansion_mine", "expansion_mine", "expansion_mine", 39, "", Level.OVERWORLD);
        put(m, "ancient_waystation", "ancient_waystation", "ancient_waystations", 43, "", Level.OVERWORLD);
        put(m, "far_rift_ring", "far_rift_gate", "far_rift_gate", 68, "ring", Level.OVERWORLD);
        alias(m, "far_rift_gate", "far_rift_ring");
        put(m, "ice_temple", "shallow_ice_temple", "shallow_ice_temple", 69, "", Level.OVERWORLD);
        alias(m, "shallow_ice_temple", "ice_temple");
        put(m, "shallow_library", "shallow_library", "shallow_library", 68, "", Level.OVERWORLD);
        put(m, "expansion_prison", "expansion_prison", "expansion_prison", 45, "", Level.OVERWORLD);
        put(m, "expansion_corrupt_altar", "expansion_corrupt_altar", "expansion_corrupt_altar", 68, "", Level.OVERWORLD);
        put(m, "expansion_sunken_palace", "expansion_sunken_palace", "expansion_dungeons_ocean", 45, "", Level.OVERWORLD);
        for (String facility : new String[]{"abandoned_farm", "coastal_lighthouse", "shallow_supply", "water_lift_station"})
            put(m, facility, "facility/" + facility, facility, 68, "", Level.OVERWORLD);
        put(m, "far_rift_palace", "far_rift/sites/collapsed_palace", "far_rift_collapsed_palace", 85, "", FAR_RIFT);
        put(m, "far_rift_village", "far_rift/sites/suspended_village", "far_rift_suspended_village", 85, "", FAR_RIFT);
        put(m, "far_rift_whale", "far_rift/sites/whale_skeleton", "far_rift_whale_skeleton", 85, "", FAR_RIFT);
        put(m, "far_rift_shipyard", "far_rift/sites/lost_shipyard", "far_rift_lost_shipyard", 85, "", FAR_RIFT);
        put(m, "far_rift_observatory", "far_rift/sites/starlit_observatory", "far_rift_starlit_observatory", 85, "", FAR_RIFT);
        put(m, "far_rift_relay", "far_rift_relay", "far_rift_relay", 85, "", FAR_RIFT);
        m.put(id("snow_fields"), biome(76, "snowy_plains", "snowy_taiga", "snowy_slopes", "grove", "ice_spikes", "frozen_peaks"));
        m.put(id("highlands"), biome(112, "windswept_hills", "windswept_gravelly_hills", "windswept_forest", "meadow", "stony_peaks", "jagged_peaks", "frozen_peaks"));
        m.put(id("swamp"), biome(62, "swamp", "mangrove_swamp"));
        for (String feature : new String[]{"ancient_grove", "cave_cascade", "crystal_cavern", "floating_rocks",
                "fluorescent_forest", "glacier_cave", "glacier_grotto", "hydrothermal_vents",
                "obsidian_rift", "underground_lake", "starfall_crater", "far_rift_airstone",
                "life_crystal", "lush_life_crystal", "deep_life_crystal"})
            m.put(id(feature), new Target(feature.startsWith("far_") ? FAR_RIFT : Level.OVERWORLD, null, null, 0,
                    feature, Set.of(), true));
        return Map.copyOf(m);
    }

    private static void alias(Map<ResourceLocation, Target> m, String alias, String canonical) {
        m.put(id(alias), m.get(id(canonical)));
    }
    private static void put(Map<ResourceLocation, Target> m, String key, String structure, String set, int y,
                            String recipe, ResourceKey<Level> dimension) {
        m.put(id(key), new Target(dimension, id(structure), id(set), y, recipe, Set.of(), false));
    }
    private static Target biome(int y, String... names) {
        return new Target(Level.OVERWORLD, null, null, y, "", Set.of(names), false);
    }

    @Nullable static Wayfinding.Result loaded(ServerLevel level, Target t, int cx, int cz, BlockPos origin) {
        var chunks = level.getChunkSource();
        var local = chunks.getChunkNow(cx, cz);
        if (local == null) return null;
        var structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(t.structure());
        if (structure == null) return null;
        var best = fromStart(level, t, local.getStartForStructure(structure), origin);
        var refs = local.getReferencesForStructure(structure);
        if (refs.size() > MAX_REFERENCES) return best;
        for (var i = refs.iterator(); i.hasNext();) {
            long ref = i.nextLong();
            if (ref == local.getPos().toLong()) continue;
            LevelChunk root = chunks.getChunkNow(ChunkPos.getX(ref), ChunkPos.getZ(ref));
            if (root != null) best = better(best, fromStart(level, t, root.getStartForStructure(structure), origin), origin);
        }
        return best;
    }

    @Nullable private static Wayfinding.Result fromStart(ServerLevel level, Target t,
                                                         @Nullable StructureStart start, BlockPos origin) {
        if (start == null || !start.isValid() || start.getPieces().size() > 8) return null;
        var center = start.getBoundingBox().getCenter();
        if (!level.getWorldBorder().isWithinBounds(center)) return null;
        Wayfinding.Result best = lead(level, center, "generated_structure_area");
        for (var raw : start.getPieces()) {
            if (!(raw instanceof PoolElementStructurePiece piece)) continue;
            var entry = switch (t.recipe()) {
                case "corruption" -> bestLadder(level, piece, origin, new BlockPos(10,25,7), new BlockPos(20,25,16));
                case "crimson" -> bestLadder(level, piece, origin, new BlockPos(8,95,10), new BlockPos(22,95,20));
                case "buoy" -> buoy(level, piece);
                case "badlands" -> badlands(level, piece, origin);
                case "ring" -> ring(level, piece, origin);
                default -> null;
            };
            if (entry != null) best = better(best, new Wayfinding.Result(ENTRANCE, level.dimension(), entry,
                    "verified_" + t.recipe()), origin);
        }
        return best;
    }

    @Nullable private static Wayfinding.Result better(@Nullable Wayfinding.Result a, @Nullable Wayfinding.Result b, BlockPos origin) {
        if (b == null) return a;
        if (a == null || b.status().ordinal() < a.status().ordinal()
                || b.status() == a.status() && Wayfinding.horizontalDistance(origin, b.position())
                < Wayfinding.horizontalDistance(origin, a.position())) return b;
        return a;
    }

    static BlockPos rotate(PoolElementStructurePiece p, BlockPos local) {
        return p.getPosition().offset(StructureTemplate.transform(local, Mirror.NONE, p.getRotation(), BlockPos.ZERO));
    }

    @Nullable private static BlockPos bestLadder(ServerLevel level, PoolElementStructurePiece p, BlockPos origin,
                                                 BlockPos first, BlockPos second) {
        var a = ladder(level, rotate(p, first));
        var b = ladder(level, rotate(p, second));
        return a == null ? b : b == null ? a :
                Wayfinding.horizontalDistance(origin, a) <= Wayfinding.horizontalDistance(origin, b) ? a : b;
    }

    @Nullable private static BlockPos ladder(ServerLevel l, BlockPos top) {
        if (!is(l, top, Blocks.LADDER) || !is(l, top.below(), Blocks.LADDER)
                || !is(l, top.below(2), Blocks.LADDER) || !air(l, top.above()) || !air(l, top.above(2)))
            return null;
        // The mouth must face an actual dry two-high step, not a sealed decorative shaft.
        for (var dir : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            var stand = top.above().relative(dir);
            if (air(l, stand) && air(l, stand.above()) && footing(l, stand.below())) return top.above();
            if (air(l, stand.below()) && air(l, stand) && footing(l, stand.below(2))) return top.above();
        }
        return null;
    }

    @Nullable private static BlockPos buoy(ServerLevel l, PoolElementStructurePiece p) {
        var at = rotate(p, new BlockPos(4,49,15));
        if (!is(l, rotate(p,new BlockPos(2,52,14)), Blocks.SEA_LANTERN)
                || !is(l, rotate(p,new BlockPos(6,49,14)), Blocks.RED_WOOL)
                || !air(l,at) || !air(l,at.above()) || !footing(l, at.below())) return null;
        return at;
    }

    @Nullable private static BlockPos ring(ServerLevel l, PoolElementStructurePiece p, BlockPos origin) {
        if (!is(l, rotate(p, new BlockPos(4,1,3)), Blocks.LODESTONE)
                || !is(l, rotate(p, new BlockPos(4,4,3)), Blocks.AMETHYST_BLOCK)
                || !is(l, rotate(p, new BlockPos(2,2,3)), Blocks.CUT_COPPER)
                || !is(l, rotate(p, new BlockPos(6,2,3)), Blocks.CUT_COPPER)) return null;
        BlockPos best = null;
        for (int z : new int[]{2,4}) {
            var at = rotate(p, new BlockPos(4,1,z));
            var approach = rotate(p, new BlockPos(4,1,z == 2 ? 1 : 5));
            if (!air(l,at) || !air(l,at.above()) || !footing(l,at.below()) ||
                    !air(l,approach) || !air(l,approach.above()) || !footing(l,approach.below())) continue;
            if (best == null || Wayfinding.horizontalDistance(origin,at) < Wayfinding.horizontalDistance(origin,best))
                best = at;
        }
        return best;
    }

    @Nullable private static BlockPos badlands(ServerLevel l, PoolElementStructurePiece p, BlockPos origin) {
        BlockPos best = null;
        for (int edge : new int[]{0, 42}) {
            var at = rotate(p, new BlockPos(edge,1,18));
            var tread = rotate(p, new BlockPos(edge == 0 ? 1 : 41,1,18));
            if (!is(l, tread, Blocks.RED_SANDSTONE_STAIRS) || !air(l, at) || !air(l, at.above())
                    || !footing(l, at.below())) continue;
            var outside = rotate(p, new BlockPos(edge == 0 ? -1 : 43,1,18));
            if (!footing(l,outside.below()) || !air(l,outside) || !air(l,outside.above())) continue;
            if (best == null || Wayfinding.horizontalDistance(origin, at) < Wayfinding.horizontalDistance(origin,best))
                best = at;
        }
        return best;
    }

    static boolean remainsCheckable(ServerLevel level, BlockPos at) {
        // A border-adjacent unloaded chunk is uncertainty, not evidence of a ruined entrance.
        var chunks = level.getChunkSource();
        for (int x = (at.getX() - 6) >> 4; x <= (at.getX() + 6) >> 4; x++)
            for (int z = (at.getZ() - 6) >> 4; z <= (at.getZ() + 6) >> 4; z++)
                if (chunks.getChunkNow(x,z) == null) return false;
        return true;
    }

    @Nullable private static BlockState existing(ServerLevel level, BlockPos at) {
        if (level.isOutsideBuildHeight(at) || !level.getWorldBorder().isWithinBounds(at)) return null;
        var c = level.getChunkSource().getChunkNow(at.getX() >> 4, at.getZ() >> 4);
        return c == null ? null : c.getBlockState(at);
    }

    private static boolean is(ServerLevel l, BlockPos p, Block block) {
        var s = existing(l,p); return s != null && s.is(block);
    }
    private static boolean air(ServerLevel l, BlockPos p) {
        var s = existing(l,p); return s != null && s.isAir() && s.getFluidState().isEmpty();
    }
    private static boolean footing(ServerLevel l, BlockPos p) {
        var s = existing(l,p);
        return s != null && s.getFluidState().isEmpty() && !s.is(Blocks.MAGMA_BLOCK) && !s.is(Blocks.CACTUS)
            && Block.isShapeFullBlock(s.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO));
    }

    @Nullable static Wayfinding.Result featureLead(ServerLevel l, Target t, BlockPos origin) {
        if (!"crystal_cavern".equals(t.recipe())) return null;
        var feet = existing(l,origin);
        // Height is eligibility, not a unique placement; never infer a cavern or direct digging.
        return feet != null && feet.isAir() && origin.getY() >= -45 && origin.getY() <= 17
                ? lead(l,origin,"feature_cave_range") : null;
    }

    @Nullable static Wayfinding.Result potential(ServerLevel level, Target t, BlockPos origin, int dx, int dz) {
        int x, z;
        Structure structure = null;
        var chunks = level.getChunkSource();
        if (t.set() != null) {
            var set = level.registryAccess().registryOrThrow(Registries.STRUCTURE_SET).get(t.set());
            structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(t.structure());
            if (structure == null || set == null || !(set.placement() instanceof RandomSpreadStructurePlacement placement)) return null;
            int spacing = placement.spacing();
            int gx = Math.floorDiv(origin.getX() >> 4, spacing) + dx;
            int gz = Math.floorDiv(origin.getZ() >> 4, spacing) + dz;
            var candidate = placement.getPotentialStructureChunk(level.getSeed(), gx * spacing, gz * spacing);
            x = candidate.getMiddleBlockX();
            z = candidate.getMiddleBlockZ();
            // A FULL chunk with no genuine start is negative evidence, not a viable first lead.
            var already = chunks.getChunkNow(candidate.x, candidate.z);
            if (already != null) {
                var start = already.getStartForStructure(structure);
                return start != null && start.isValid() && level.getWorldBorder().isWithinBounds(start.getBoundingBox().getCenter())
                        ? fromStart(level,t,start,origin) : null;
            }
        } else {
            x = ((origin.getX() >> 7) << 7) + 64 + dx * 384;
            z = ((origin.getZ() >> 7) << 7) + 64 + dz * 384;
        }
        var area = new BlockPos(x, t.sampleY(), z);
        if (!level.getWorldBorder().isWithinBounds(area)) return null;
        // Direct climate lookup only: no generator height/column sampling, chunk IO or synthetic starts.
        var s = chunks.getGenerator().getBiomeSource();
        var holder = s.getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(t.sampleY()),
                QuartPos.fromBlock(z), chunks.randomState().sampler());
        if (structure != null) return structure.biomes().contains(holder)
                ? lead(level,area,"placement_candidate") : null;
        return holder.unwrapKey().filter(k -> k.location().getNamespace().equals("minecraft")
                && t.biomes().contains(k.location().getPath())).isPresent()
                ? lead(level,area,"biome_area") : null;
    }

    private static Wayfinding.Result lead(ServerLevel l, BlockPos position, String evidence) {
        return new Wayfinding.Result(AREA,l.dimension(),position,evidence);
    }
}
