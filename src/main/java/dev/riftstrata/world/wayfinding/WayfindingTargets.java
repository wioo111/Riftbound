package dev.riftstrata.world.wayfinding;

import java.util.ArrayDeque;
import dev.riftstrata.world.abyss.AbyssTrench;
import dev.riftstrata.world.abyss.MarineAdaptivePiece;
import dev.riftstrata.world.dungeon.SunkenPalaceStructure;
import dev.riftstrata.world.badlands.BadlandsProductionTown;
import dev.riftstrata.world.lostvillage.LostVillageProductionStructure;
import dev.riftstrata.world.lostvillage.LostVillageProductionPiece;
import dev.riftstrata.world.badlands.BadlandsProductionPiece;
import dev.riftstrata.world.reshape.AdaptiveStockSurfaceStructure;
import dev.riftstrata.world.reshape.AdaptiveSurfacePiece;
import dev.riftstrata.world.reshape.SurfaceRoute;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.visitors.CollectFields;
import net.minecraft.nbt.visitors.FieldSelector;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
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
    static final List<ResourceLocation> SURVEY_TARGETS=List.of(id("corruption_ravine"),id("wild_badlands_settlement"),id("far_rift_ring"),id("deep_sea_trench"),id("lost_village"),id("ancient_waystation"),id("expansion_mine"),id("crimson_nest"),id("ice_temple"));
    @Nullable static ResourceLocation surveyId(@Nullable Target t){
        if(t==null || !Level.OVERWORLD.equals(t.dimension()))return null;
        for(var key:SURVEY_TARGETS)if(t.equals(get(key)))return key;
        return null;
    }
    static boolean isSurveyTarget(ResourceLocation key){return key!=null&&SURVEY_TARGETS.contains(key);}
    static java.util.List<ResourceLocation> withEntrances(ResourceKey<Level> key) {
        return TARGETS.entrySet().stream().filter(e -> e.getValue().dimension().equals(key)
                && (crystal(e.getValue()) || e.getValue().structure() != null && !e.getValue().recipe().isEmpty())).map(Map.Entry::getKey).toList();
    }

    private static Map<ResourceLocation, Target> catalog() {
        var m = new HashMap<ResourceLocation, Target>();
        put(m, "corruption_ravine", "corruption_rift", "corruption_rift", 68, "corruption", Level.OVERWORLD);
        alias(m, "corruption_rift", "corruption_ravine");
        put(m, "crimson_nest", "crimson_nest", "crimson_nest", 68, "crimson", Level.OVERWORLD);
        put(m, "deep_sea_trench", "abyss_trench", "abyss_trench", 45, "buoy", Level.OVERWORLD);
        alias(m, "abyss_trench", "deep_sea_trench");
        put(m, "wild_badlands_settlement", "wild_badlands_settlement", "wild_badlands_settlement", 69, "badlands", Level.OVERWORLD);
        put(m, "lost_village", "long_night/lost_village", "long_night_villages", 69, "lost_village", Level.OVERWORLD);
        put(m, "expansion_mine", "expansion_mine", "expansion_mine", 39, "mine", Level.OVERWORLD);
        put(m, "ancient_waystation", "ancient_waystation", "ancient_waystations", 43, "ancient", Level.OVERWORLD);
        put(m, "far_rift_ring", "far_rift_gate", "far_rift_gate", 68, "ring", Level.OVERWORLD);
        alias(m, "far_rift_gate", "far_rift_ring");
        put(m, "ice_temple", "shallow_ice_temple", "shallow_ice_temple", 69, "ice", Level.OVERWORLD);
        alias(m, "shallow_ice_temple", "ice_temple");
        // Full ice hall deliberately has no navigation row until verified all-clips material.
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

    // Exact four telescope-only landmarks; the observatory is the viewpoint, not a target.
    static final List<ResourceLocation> TELESCOPE_LANDMARKS = List.of(id("far_rift_palace"), id("far_rift_village"),
            id("far_rift_whale"), id("far_rift_shipyard"));

    static boolean telescopeLandmark(ResourceLocation key) { return TELESCOPE_LANDMARKS.contains(key); }

    record LandmarkObservation(@Nullable BlockPos at) {}
    private static final LandmarkObservation NO_LANDMARK=new LandmarkObservation(null);
    /** Null observation = temporarily unknown. A loaded wrong/removed root is a distinct negative observation. */
    @Nullable static LandmarkObservation observeLandmark(ServerLevel level,ResourceLocation target,LevelChunk chunk){
        var spec=get(target);
        if(!telescopeLandmark(target)||spec==null||!spec.dimension().equals(level.dimension()))return NO_LANDMARK;
        var type=level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(spec.structure());
        if(type==null)return NO_LANDMARK;
        var start=chunk.getStartForStructure(type);
        if(start==null||!start.isValid()||!start.getChunkPos().equals(chunk.getPos())||start.getPieces().size()>8)return NO_LANDMARK;
        var authored=modernSurface(level,spec,start);
        if(authored!=null)return surfaceLandmark(level,authored);
        if(start.getPieces().stream().anyMatch(AdaptiveSurfacePiece.class::isInstance))return NO_LANDMARK;
        return new LandmarkObservation(start.getBoundingBox().getCenter());
    }
    private static @Nullable BlockPos districtDeck(AdaptiveSurfacePiece source){
        if(!source.structureId().equals("riftstrata:far_rift/sites/suspended_village"))return null;
        String asset=switch(source.nativeFamily()){
            case "far_rift_village_district","far_rift_village_realm"->"riftstrata:far_rift/sites/village_split/deck_district";
            case "far_rift_village_district_courtyard","far_rift_village_realm_courtyard"->"riftstrata:far_rift/sites/village_split/deck_courtyard_district";
            default->null;
        };
        return asset!=null&&asset.equals(source.templateId())?source.world(new BlockPos(31,12,32)):null;
    }
    private static BlockPos surfaceArea(AdaptiveSurfacePiece source){
        return PurpleComplexRoute.source(source.nativeFamily(),source.templateId())?
                source.world(PurpleComplexRoute.AREA_MARK):CrimsonComplexRoute.source(source.nativeFamily(),source.templateId())?
                source.world(CrimsonComplexRoute.AREA_MARK):MineNetworkRoute.source(source.nativeFamily(),source.templateId())?
                source.world(MineNetworkRoute.AREA_MARK):RoyalCourtRoute.source(source.nativeFamily(),source.templateId())?
                source.world(RoyalCourtRoute.AREA_MARK):source.authoredBox().getCenter();
    }
    private static @Nullable LandmarkObservation surfaceLandmark(ServerLevel level,AdaptiveSurfacePiece source){
        var floor=districtDeck(source);
        if(floor==null)return new LandmarkObservation(surfaceArea(source));
        var chunk=level.getChunkSource().getChunkNow(floor.getX()>>4,floor.getZ()>>4);
        if(chunk==null||!source.loadedWitness(level,chunk))return null;
        return chunk.getBlockState(floor).is(Blocks.SPRUCE_PLANKS)&&villageWalkable(level,floor.above())?
                new LandmarkObservation(floor):NO_LANDMARK;
    }
    @Nullable static BlockPos witnessedLandmarkCenter(ServerLevel level,ResourceLocation target,LevelChunk chunk){
        var seen=observeLandmark(level,target,chunk);return seen==null?null:seen.at();
    }
    /** The original central deck may be in a different chunk from the structure root. Observe either load order.
     * Never walk the outer islands, request missing chunks, or turn an AREA bearing into an entrance. */
    static void loadedDistrictMarker(ServerLevel level,LevelChunk chunk,WayfindingDirectory directory){
        var target=id("far_rift_village");var spec=get(target);
        var type=level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(spec.structure());if(type==null)return;
        var refs=chunk.getReferencesForStructure(type);if(refs.size()>MAX_REFERENCES)return;
        for(var it=refs.iterator();it.hasNext();){
            long root=it.nextLong();if(root==chunk.getPos().toLong())continue;
            var c=level.getChunkSource().getChunkNow(ChunkPos.getX(root),ChunkPos.getZ(root));if(c==null)continue;
            var st=c.getStartForStructure(type);if(st==null||!st.isValid()||st.getChunkPos().toLong()!=root)continue;
            var p=modernSurface(level,spec,st);if(p==null)continue;var at=districtDeck(p);
            if(at==null||!new ChunkPos(at).equals(chunk.getPos()))continue;
            var seen=surfaceLandmark(level,p);if(seen!=null)directory.observeLandmarkRoot(target,root,seen.at());
        }
    }

    // Explicit telescope query only. A previously cached AREA may have been witnessed before
    // the directory existed. Recover it only from an actually loaded root, never from its prediction.
    @Nullable static LevelChunk loadedLandmarkRoot(ServerLevel level,ResourceLocation target,BlockPos center) {
        var spec=get(target);
        if (spec==null || !telescopeLandmark(target) || !spec.dimension().equals(level.dimension())) return null;
        var type=level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(spec.structure());
        var chunks=level.getChunkSource();
        var local=chunks.getChunkNow(center.getX()>>4,center.getZ()>>4);
        if (type==null || local==null) return null;
        if (center.equals(witnessedLandmarkCenter(level,target,local))) return local;
        var refs=local.getReferencesForStructure(type);
        if (refs.size()>MAX_REFERENCES) return null;
        for (var it=refs.iterator();it.hasNext();) {
            long root=it.nextLong();
            var loaded=chunks.getChunkNow(ChunkPos.getX(root),ChunkPos.getZ(root));
            if (loaded!=null && center.equals(witnessedLandmarkCenter(level,target,loaded))) return loaded;
        }
        return null;
    }

    static boolean crystal(@Nullable Target t) { return t != null && t.feature() && "crystal_cavern".equals(t.recipe()); }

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
        return loadedForRoot(level,t,cx,cz,origin,null);
    }
    static boolean rootMatches(@Nullable Long expected,ChunkPos observed){
        return expected==null||observed.toLong()==expected.longValue();
    }
    /** A chart with a real structure root must not silently terminate at a neighbouring structure of the same type. */
    @Nullable static Wayfinding.Result loadedForRoot(ServerLevel level,Target t,int cx,int cz,BlockPos origin,@Nullable Long expected){
        var local=level.getChunkSource().getChunkNow(cx,cz);
        if(local==null||t==null||t.structure()==null)return null;
        return loadedStructure(level,t,local,t.structure(),origin,expected);
    }

    @Nullable private static Wayfinding.Result loadedStructure(ServerLevel level, Target t, LevelChunk local,
                                                                 ResourceLocation id,BlockPos origin,@Nullable Long expected) {
        var structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(id);
        if (structure == null) return null;
        if(structure instanceof BadlandsProductionTown && "badlands".equals(t.recipe())){
            // The gate can be seen from its own source chunk before the parent is resident.
            // Never request the root chunk just to read this clue.
            var town=BadlandsProductionTown.loadedInstance(level,local).filter(i->rootMatches(expected,i.root())&&townInBounds(level,i)).orElse(null);
            if(town!=null){
                if((local.getPos().equals(new ChunkPos(origin))||local.getPos().equals(new ChunkPos(town.entryFeet())))
                        &&Wayfinding.horizontalDistance(origin,town.entryFeet())<=80L*80L
                        &&BadlandsMapRoute.open(level,town))
                    return new Wayfinding.Result(ENTRANCE,level.dimension(),town.entryFeet(),"verified_badlands");
                return townArea(level,town);
            }
        }
        if(structure instanceof LostVillageProductionStructure&&lostSurvey(t)){
            var v=LostVillageProductionStructure.loadedInstance(level,local).filter(i->rootMatches(expected,i.root())&&lostInBounds(level,i)).orElse(null);
            if(v!=null){
                if((local.getPos().equals(new ChunkPos(origin))||local.getPos().equals(new ChunkPos(v.entryFeet())))
                        &&Wayfinding.horizontalDistance(origin,v.entryFeet())<=80L*80L&&LostVillageMapRoute.open(level,v))
                    return new Wayfinding.Result(ENTRANCE,level.dimension(),v.entryFeet(),"verified_lost_village");
                return lostArea(level,v);
            }
        }
        var own=rootMatches(expected,local.getPos())?local.getStartForStructure(structure):null;
        var best=own!=null&&rootMatches(expected,own.getChunkPos())?fromStart(level,t,own,origin):null;
        var refs = local.getReferencesForStructure(structure);
        if(expected!=null){
            long ref=expected.longValue();
            if(ref==local.getPos().toLong()||!refs.contains(ref))return best;
            return better(best,referencedSite(level,t,structure,origin,ref),origin);
        }
        if(refs.size()>MAX_REFERENCES)return best;
        for(var i=refs.iterator();i.hasNext();){
            long ref=i.nextLong();
            if(ref!=local.getPos().toLong())best=better(best,referencedSite(level,t,structure,origin,ref),origin);
        }
        return best;
    }

    @Nullable private static Wayfinding.Result referencedSite(ServerLevel level,Target t,net.minecraft.world.level.levelgen.structure.Structure structure,BlockPos origin,long ref){
        var root=level.getChunkSource().getChunkNow(ChunkPos.getX(ref),ChunkPos.getZ(ref));
        var start=root==null?null:root.getStartForStructure(structure);
        return start!=null&&start.getChunkPos().toLong()==ref?fromStart(level,t,start,origin):null;
    }

    @Nullable private static Wayfinding.Result fromStart(ServerLevel level, Target t,
                                                         @Nullable StructureStart start, BlockPos origin) {
        if (start == null || !start.isValid()) return null;
        // The 127 authored parts and 1–2 native apron pieces are a single town.
        // Keep the historical eight-piece bound for generic readers only.
        if(fullVillagePieces(start)){var v=exactLost(level,t,start);return v==null?null:lostArea(level,v);}
        if(townPieces(start)){
            var town=exactTown(level,t,start);
            return town==null?null:townArea(level,town);
        }
        if(marinePieces(start)){
            if(!exactMarine(level,t,start))return null;
            var source=(MarineAdaptivePiece)start.getPieces().get(0);
            var at=source.authoredBox().getCenter();
            if(abyssSurvey(t)){
                var open=MarineEntranceRoute.open(level,start,source,origin);
                if(open!=null)return new Wayfinding.Result(ENTRANCE,level.dimension(),open,"verified_abyss_breathing_route");
            }
            // A complete layout by itself certifies a district, never a usable entrance.
            Long root=abyssSurvey(t)?Long.valueOf(start.getChunkPos().toLong()):null;
            return new Wayfinding.Result(AREA,level.dimension(),at,"generated_structure_area",root);
        }
        if(start.getPieces().size()>8)return null;
        var modern=modernSurface(level,t,start);
        if(modern!=null){
            var landmark=surfaceLandmark(level,modern);
            if(landmark==null||landmark.at()==null)return null;
            var center=landmark.at();
            if(!level.getWorldBorder().isWithinBounds(center))return null;
            var entry=adaptiveSurfaceEntrance(level,t,modern,origin);
            return entry!=null?new Wayfinding.Result(ENTRANCE,level.dimension(),entry,"verified_"+t.recipe())
                    :new Wayfinding.Result(AREA,level.dimension(),center,"generated_structure_area",
                            surveyId(t)==null?null:Long.valueOf(start.getChunkPos().toLong()));
        }
        // Unsupported or invalid modern subtype must never pass the historical
        // stock template's entrance checks on its logical route envelope.
        if(start.getPieces().stream().anyMatch(AdaptiveSurfacePiece.class::isInstance))return null;
        var legacyRail="ancient".equals(t.recipe())?LegacyWaystation.live(level,start):null;
        if("ancient".equals(t.recipe())&&legacyRail==null)return null;
        var archive=LegacySurveySites.handles(t.recipe())?LegacySurveySites.live(level,t.recipe(),start):null;
        if(LegacySurveySites.handles(t.recipe())&&archive==null)return null;
        var center = archive!=null?archive:legacyRail!=null?legacyRail:start.getBoundingBox().getCenter();
        if (!level.getWorldBorder().isWithinBounds(center)) return null;
        Long surveyRoot=surveyId(t)!=null && exactSurveyStart(level,t,start)
            ? start.getChunkPos().toLong():null;
        if(surveyId(t)!=null&&surveyRoot==null)return null;
        Wayfinding.Result best = new Wayfinding.Result(AREA,level.dimension(),center,"generated_structure_area",surveyRoot);
        for (var raw : start.getPieces()) {
            if (!(raw instanceof PoolElementStructurePiece piece)) continue;
            var entry = switch (t.recipe()) {
                case "corruption" -> bestLadder(level, piece, origin, new BlockPos(10,25,7), new BlockPos(20,25,16));
                case "crimson" -> nearest(origin,crimson(level,piece,origin),crimsonMouth(level,start,piece));
                case "buoy" -> buoy(level, piece);
                case "badlands" -> surveyRoot==null?null:badlands(level,piece,origin);
                case "ring" -> ring(level, piece, origin);
                case "ancient" -> raw==start.getPieces().get(0)?ancient(level,start,piece,origin):null;
                case "mine" -> mine(level,piece,origin);
                case "ice" -> ice(level,piece,origin);
                case "lost_village" -> village(level,piece,origin);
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

    @Nullable private static BlockPos ancient(ServerLevel l,StructureStart st,PoolElementStructurePiece p,BlockPos origin) {
        var seen=new HashSet<ChunkPos>();
        java.util.function.Predicate<BlockPos> proof=at->{var pos=new ChunkPos(at);if(seen.contains(pos))return true;
            var c=l.getChunkSource().getChunkNow(pos.x,pos.z);
            if(c==null||!(pos.equals(st.getChunkPos())&&c.getStartForStructure(st.getStructure())==st
                    ||c.getReferencesForStructure(st.getStructure()).contains(st.getChunkPos().toLong())))return false;
            seen.add(pos);return true;};
        BlockPos best=null;for(boolean north:new boolean[]{false,true}){
            var oldMouth=new BlockPos(11,north?32:27,north?0:14);
            var next=oldMouth.offset(0,0,north?-1:1);
            if(Wayfinding.horizontalDistance(origin,rotate(p,oldMouth))>80L*80L)continue;
            var exterior=ancientApproach(l,p,oldMouth,next);
            if(exterior!=null&&proof.test(exterior)&&railInterior(l,x->rotate(p,x),p.getRotation(),proof,north)!=null)
                best=nearest(origin,best,exterior);
        }
        return best;
    }

    @Nullable private static BlockPos ancientApproach(ServerLevel l, PoolElementStructurePiece p, BlockPos mouth, BlockPos next) {
        var at = rotate(p,mouth);
        if (!ancientWalkable(l,at)) return null;
        var out = rotate(p,next);
        return ancientWalkable(l,out) || ancientWalkable(l,out.above()) || ancientWalkable(l,out.below()) ? at : null;
    }

    private static boolean ancientWalkable(ServerLevel l, BlockPos feet) {
        var s = existing(l,feet);
        return s != null && s.getFluidState().isEmpty()
            && (s.isAir() || s.is(Blocks.SNOW)
                && s.getValue(net.minecraft.world.level.block.SnowLayerBlock.LAYERS) == 1
                && s.getCollisionShape(EmptyBlockGetter.INSTANCE,BlockPos.ZERO).isEmpty())
            && air(l,feet.above()) && footing(l,feet.below());
    }

    @Nullable private static BlockPos mine(ServerLevel level, PoolElementStructurePiece p, BlockPos origin) {
        // Side opening candidates are accepted only with an open, continuous natural apron and a mine brick rim.
        BlockPos a = null;
        for (int z : new int[]{14,15}) {
            var feet = rotate(p,new BlockPos(17,1,z));
            if (!is(level,feet.below(),Blocks.DEEPSLATE_BRICKS)) continue;
            if (!walkable(level,feet) || !walkable(level,rotate(p,new BlockPos(18,1,z)))
                    || !walkable(level,rotate(p,new BlockPos(19,1,z)))) continue;
            a = nearest(origin,a,feet);
        }
        for (int x : new int[]{7,8,11,12}) {
            var at = rotate(p,new BlockPos(x,1,0));
            if (is(level,at.below(),Blocks.DEEPSLATE_BRICKS))
                a = nearest(origin,a,verifiedApproach(level,p,new BlockPos(x,1,0),new BlockPos(x,1,-1)));
        }
        for (int x : new int[]{7,8}) {
            var at = rotate(p,new BlockPos(x,1,22));
            if (is(level,at.below(),Blocks.DEEPSLATE_BRICKS))
                a = nearest(origin,a,verifiedApproach(level,p,new BlockPos(x,1,22),new BlockPos(x,1,23)));
        }
        return a;
    }

    @Nullable private static BlockPos crimson(ServerLevel level,PoolElementStructurePiece p,BlockPos origin) {
        // The deep ladders at (8,95,10)/(22,95,20) terminate under a solid gallery roof.
        // The original outer shafts are retained in the deep template shifted up by 88.
        var box = p.getBoundingBox();
        if (box.getXSpan() != 31 || box.getZSpan() != 31) return null;
        int y = switch (box.getYSpan()) { case 25 -> 22; case 113 -> 110; default -> -1; };
        if (y < 0) return null;
        return bestLadder(level,p,origin,new BlockPos(14,y,4),new BlockPos(20,y,25));
    }

    /** Only the actual authored new outer mouth belonging to this deep parent.
     * The hood intentionally covers the top rung; access is the side aperture. */
    private static int crimsonMouthRise(ServerLevel level,StructureStart start,PoolElementStructurePiece mouth){
        var box=mouth.getBoundingBox();
        if(start.getPieces().size()>3||box.getXSpan()!=3||box.getZSpan()!=3)return 0;
        int rise=box.getYSpan()-3;
        if(rise<1||rise>8||!crimsonElement(level,mouth,"mouth_"+rise))return 0;
        for(var raw:start.getPieces()){
            if(!(raw instanceof PoolElementStructurePiece root)||root==mouth)continue;
            var b=root.getBoundingBox();
            if(b.getXSpan()!=31||b.getZSpan()!=31||b.getYSpan()!=113
                    || !(crimsonElement(level,root,"nest_deep_0")||crimsonElement(level,root,"nest_deep_1")))continue;
            for(int[] shaft:new int[][]{{14,4,1},{20,25,-1}}){
                int dir=shaft[2];
                var expected=rotate(root,new BlockPos(shaft[0]-dir,111,shaft[1]-dir));
                var turn=dir==1?root.getRotation():root.getRotation().getRotated(net.minecraft.world.level.block.Rotation.CLOCKWISE_180);
                if(mouth.getPosition().equals(expected)&&mouth.getRotation()==turn)return rise;
            }
        }
        return 0;
    }

    private static boolean crimsonElement(ServerLevel level,PoolElementStructurePiece piece,String name){
        var ops=net.minecraft.resources.RegistryOps.create(net.minecraft.nbt.NbtOps.INSTANCE,level.registryAccess());
        var e=net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement.CODEC.encodeStart(ops,piece.getElement()).result();
        return e.isPresent() && e.get() instanceof CompoundTag row
            && "minecraft:single_pool_element".equals(row.getString("element_type"))
            && ("riftstrata:world/corruption/"+name).equals(row.getString("location"))
            && "riftstrata:world/corruption/preserve".equals(row.getString("processors"))
            && "rigid".equals(row.getString("projection"));
    }

    private static BlockPos crimsonMouthStand(PoolElementStructurePiece p,int rise){
        return rotate(p,new BlockPos(1,rise,2));
    }

    @Nullable private static BlockPos crimsonMouth(ServerLevel level,StructureStart start,PoolElementStructurePiece p){
        int rise=crimsonMouthRise(level,start,p);
        if(rise==0)return null;
        var at=crimsonMouthStand(p,rise);
        if(!air(level,at)||!air(level,at.above())||!is(level,at.below(),Blocks.RED_SANDSTONE)
                || !footing(level,at.below()))return null;
        var facing=p.getRotation().rotate(net.minecraft.core.Direction.SOUTH);
        // Native dry ladder connects continuously through the new mouth and
        // two existing rungs in the original nest, never a decorative false opening.
        for(int y=-2;y<=rise+1;y++){
            var rung=existing(level,rotate(p,new BlockPos(1,y,1)));
            if(rung==null||!rung.is(Blocks.LADDER)||!rung.getFluidState().isEmpty()
                    ||rung.getValue(net.minecraft.world.level.block.LadderBlock.FACING)!=facing)return null;
        }
        // Two actual usable dry exterior steps, allowing only the already
        // supported noncolliding grass/fern vegetation. Check step head clearance.
        for(int dy:new int[]{0,1,-1}){
            var next=rotate(p,new BlockPos(1,rise+dy,3));
            if(!crimsonMouthStep(level,at,next))continue;
            for(int dz:new int[]{0,1,-1}){
                var outside=rotate(p,new BlockPos(1,rise+dy+dz,4));
                if(crimsonMouthStep(level,next,outside))return at;
            }
        }
        return null;
    }

    private static boolean crimsonMouthStep(ServerLevel level,BlockPos from,BlockPos to){
        return villageWalkable(level,to)
                && (to.getY()<=from.getY()||villageClear(level,from.above(2)))
                && (from.getY()<=to.getY()||villageClear(level,to.above(2)));
    }

    /** Exact metadata witness for permanent demolition only; an unloaded parent
     * is uncertainty. Do not interpret a temporary blocked lateral aperture
     * as the original vertical ladder-above anchor. */
    private static boolean crimsonMissingFabric(ServerLevel level,Target target,BlockPos at){
        var chunks=level.getChunkSource();
        var local=chunks.getChunkNow(at.getX()>>4,at.getZ()>>4);
        var type=level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(target.structure());
        if(type==null||local==null)return false;
        var starts=new ArrayList<StructureStart>(MAX_REFERENCES+1);
        var own=local.getStartForStructure(type);
        if(own!=null)starts.add(own);
        var refs=local.getReferencesForStructure(type);
        if(refs.size()>MAX_REFERENCES)return false;
        for(var it=refs.iterator();it.hasNext();){
            long ref=it.nextLong();
            if(ref==local.getPos().toLong())continue;
            var chunk=chunks.getChunkNow(ChunkPos.getX(ref),ChunkPos.getZ(ref));
            if(chunk==null)continue;
            var start=chunk.getStartForStructure(type);
            if(start!=null)starts.add(start);
        }
        for(var start:starts){
            if(!start.isValid()||start.getPieces().size()>8)continue;
            for(var raw:start.getPieces()){
                if(!(raw instanceof PoolElementStructurePiece p))continue;
                int rise=crimsonMouthRise(level,start,p);
                if(rise>0&&at.equals(crimsonMouthStand(p,rise))){
                    var floor=existing(level,at.below());
                    if(floor==null)return false;
                    boolean missing=floor.isAir()||floor.is(Blocks.WATER);
                    for(int y=-2;y<=rise+1;y++){
                        var rung=existing(level,rotate(p,new BlockPos(1,y,1)));
                        if(rung==null)return false;
                        missing|=rung.isAir()||rung.is(Blocks.WATER);
                    }
                    return missing;
                }
                var box=p.getBoundingBox();
                int y=box.getYSpan()==25?22:box.getYSpan()==113?110:-1;
                if(y>=0&&box.getXSpan()==31&&box.getZSpan()==31
                        && (at.equals(rotate(p,new BlockPos(14,y+1,4)))||at.equals(rotate(p,new BlockPos(20,y+1,25)))))
                    return missingVerticalFabric(level,at);
            }
        }
        return false;
    }

    private static boolean missingVerticalFabric(ServerLevel level,BlockPos at){
        boolean missing=false;
        for(int step=1;step<=3;step++){
            var rung=existing(level,at.below(step));
            if(rung==null)return false;
            missing|=rung.isAir()||rung.is(Blocks.WATER);
        }
        return missing;
    }

    @Nullable private static BlockPos ice(ServerLevel level,PoolElementStructurePiece p,BlockPos origin) {
        // Thin surface snow on a genuinely walkable cold mouth is not an obstruction.
        // Keep the general ladder rule unchanged: only an ice entrance gets this exception.
        BlockPos best = null;
        for (int y : new int[]{5,4}) {
            for (int x : new int[]{2,9}) {
                var top = rotate(p,new BlockPos(x,y,3));
                if (!is(level,top,Blocks.LADDER) || !is(level,top.below(),Blocks.LADDER)
                        || !is(level,top.below(2),Blocks.LADDER) || !air(level,top.above())
                        || !air(level,top.above(2))) continue;
                for (var dir : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                    var stand = top.above().relative(dir);
                    if (iceExteriorClear(level,stand) && air(level,stand.above()) && footing(level,stand.below())
                            || iceExteriorClear(level,stand.below()) && air(level,stand) && footing(level,stand.below(2))) {
                        best = nearest(origin,best,top.above());
                        break;
                    }
                }
            }
            // Preserve the previous higher-ladder priority when both template elevations exist.
            if (best != null) return best;
        }
        return best;
    }

    private static boolean iceExteriorClear(ServerLevel level, BlockPos at) {
        var state = existing(level,at);
        return state != null && state.getFluidState().isEmpty()
            && (state.isAir() || state.is(Blocks.SNOW)
                && state.getValue(net.minecraft.world.level.block.SnowLayerBlock.LAYERS) == 1
                && state.getCollisionShape(EmptyBlockGetter.INSTANCE,BlockPos.ZERO).isEmpty());
    }

    @Nullable private static BlockPos village(ServerLevel level,PoolElementStructurePiece p,BlockPos origin) {
        var west = villageDryMouth(level,p,0);
        var east = villageDryMouth(level,p,33);
        if (west == null) west = villagePier(level,p,0,1,6);
        if (east == null) east = villagePier(level,p,33,32,27);
        return nearest(origin,west,east);
    }

    private record Journey(BlockPos local, BlockPos anchor) {}
    private static final int VILLAGE_EXTERIOR_COLUMNS = 7, VILLAGE_EXTERIOR_VISITS = 72;
    private static final int[][] STEP_DIRS = {{1,0},{0,-1},{0,1},{-1,0}};
    private static final int[] STEP_HEIGHTS = {0,1,-1};

    @Nullable private static BlockPos villageDryMouth(ServerLevel l,PoolElementStructurePiece p,int edge) {
        int outward = edge == 0 ? -1 : 1;
        var starts = new ArrayList<Journey>(3);
        for (int z : new int[]{1,0,2}) {
            var stair = rotate(p,new BlockPos(edge-outward,1,z));
            var second = rotate(p,new BlockPos(edge-2*outward,2,z));
            var foot = rotate(p,new BlockPos(edge,1,z));
            if (!is(l,stair,Blocks.STONE_BRICK_STAIRS) || !is(l,second,Blocks.STONE_BRICK_STAIRS)
                    || !villageClear(l,stair.above()) || !villageClear(l,stair.above(2))
                    || !villageWalkable(l,foot)) continue;
            starts.add(new Journey(new BlockPos(0,1,z),foot));
        }
        return villageExterior(l,p,edge,outward,starts);
    }

    /** At most 72 visited positions total; follow genuine adjacent steps, including a short bend. */
    @Nullable private static BlockPos villageExterior(ServerLevel l,PoolElementStructurePiece piece,
                                                        int edge,int outward,List<Journey> starts) {
        if (starts.isEmpty()) return null;
        var queue = new ArrayDeque<Journey>(starts);
        var visited = new HashSet<BlockPos>();
        var walkable = new HashMap<BlockPos,Boolean>();
        for (var start : starts) visited.add(start.local());
        for (int count=0;count<VILLAGE_EXTERIOR_VISITS && !queue.isEmpty();count++) {
            var current=queue.removeFirst();
            var local=current.local();
            if (local.getX()==VILLAGE_EXTERIOR_COLUMNS) return current.anchor();
            for (var step : STEP_DIRS) for (int dy : STEP_HEIGHTS) {
                var next=local.offset(step[0],dy,step[1]);
                if (next.getX()<0 || next.getX()>VILLAGE_EXTERIOR_COLUMNS || next.getY()<-4 || next.getY()>6
                        || next.getZ()<-3 || next.getZ()>6 || visited.contains(next)) continue;
                if (!walkable.computeIfAbsent(next,q -> villageWalkable(l,villageWorld(piece,edge,outward,q)))) continue;
                if (dy != 0 && !villageClear(l,villageWorld(piece,edge,outward,dy>0?local.above(2):next.above(2)))) continue;
                visited.add(next);
                queue.addLast(new Journey(next,current.anchor()));
            }
        }
        return null;
    }

    private static BlockPos villageWorld(PoolElementStructurePiece p,int edge,int outward,BlockPos local) {
        return rotate(p,new BlockPos(edge+outward*local.getX(),local.getY(),local.getZ()));
    }

    private static boolean villageWalkable(ServerLevel l, BlockPos feet) {
        return villageClear(l,feet) && villageClear(l,feet.above()) && footing(l,feet.below());
    }

    private static boolean villageClear(ServerLevel l, BlockPos at) {
        var s=existing(l,at);
        return s != null && s.getFluidState().isEmpty() && (s.isAir() || s.is(Blocks.GRASS)
            || s.is(Blocks.TALL_GRASS) || s.is(Blocks.FERN) || s.is(Blocks.LARGE_FERN) || s.is(Blocks.DEAD_BUSH));
    }

    @Nullable private static BlockPos villagePier(ServerLevel l,PoolElementStructurePiece p,int edge,int near,int end) {
        var at = rotate(p,new BlockPos(near,6,3));
        int inward = Integer.signum(end - near);
        for (int x = near; x != end+inward; x += inward)
            if (!walkable(l,rotate(p,new BlockPos(x,6,3)))) return null;
        if (!air(l,rotate(p,new BlockPos(edge,6,3))) || !air(l,rotate(p,new BlockPos(edge,7,3)))) return null;
        for (int y=1;y<=5;y++)
            if (!is(l,rotate(p,new BlockPos(edge,y,3)),Blocks.LADDER)) return null;
        // A real wet approach continues away from the ladder; a single isolated water cell is not a dock.
        for (int y : new int[]{3,2,4,1,5}) {
            if (!waterFoot(l,rotate(p,new BlockPos(edge-inward,y,3)))) continue;
            for (int dz : new int[]{0,-1,1,-2,2}) {
                boolean wet = true;
                for (int z=3; z!=3+dz; z+=Integer.signum(dz))
                    if (!waterFoot(l,rotate(p,new BlockPos(edge-inward,y,z)))) { wet=false; break; }
                if (!wet) continue;
                for (int u=1;u<=3;u++)
                    if (!waterFoot(l,rotate(p,new BlockPos(edge-inward*u,y,3+dz)))) { wet=false; break; }
                if (wet) return at;
            }
        }
        var dry=new ArrayList<Journey>(3);
        for (int y : new int[]{1,0,2}) {
            var local = new BlockPos(1,y,3);
            if (villageWalkable(l,villageWorld(p,edge,-inward,local))) dry.add(new Journey(local,at));
        }
        return villageExterior(l,p,edge,-inward,dry);
    }

    private static boolean waterFoot(ServerLevel l, BlockPos p) {
        var feet = existing(l,p);
        var head = existing(l,p.above());
        return swimmableWater(feet) && head != null && (head.isAir() || swimmableWater(head));
    }

    private static boolean swimmableWater(@Nullable BlockState state) {
        return state != null && state.getFluidState().is(FluidTags.WATER)
                && state.getCollisionShape(EmptyBlockGetter.INSTANCE,BlockPos.ZERO).isEmpty();
    }

    @Nullable private static BlockPos verifiedApproach(ServerLevel level, PoolElementStructurePiece p,
                                                        BlockPos mouth, BlockPos next) {
        var at = rotate(p,mouth);
        if (!walkable(level,at)) return null;
        var out = rotate(p,next);
        return walkable(level,out) || walkable(level,out.above()) || walkable(level,out.below()) ? at : null;
    }

    private static boolean walkable(ServerLevel level, BlockPos feet) {
        return air(level,feet) && air(level,feet.above()) && footing(level,feet.below());
    }

    @Nullable private static BlockPos nearest(BlockPos origin,@Nullable BlockPos a,@Nullable BlockPos b) {
        return a == null ? b : b == null ? a : Wayfinding.horizontalDistance(origin,a) <=
            Wayfinding.horizontalDistance(origin,b) ? a : b;
    }

    @Nullable private static BlockPos ring(ServerLevel l, PoolElementStructurePiece p, BlockPos origin) {
        if (!is(l, rotate(p, new BlockPos(4,1,3)), Blocks.LODESTONE)
                || !is(l, rotate(p, new BlockPos(4,4,3)), Blocks.AMETHYST_BLOCK)
                || !dev.riftstrata.world.farrift.FarRiftPortal.cutCopperSupport(existing(l, rotate(p, new BlockPos(2,2,3))))
                || !dev.riftstrata.world.farrift.FarRiftPortal.cutCopperSupport(existing(l, rotate(p, new BlockPos(6,2,3))))) return null;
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
        var bounds=p.getBoundingBox();
        boolean extended=bounds.getYSpan()==21 && ((bounds.getXSpan()==59 && bounds.getZSpan()==51)
                || (bounds.getXSpan()==51 && bounds.getZSpan()==59));
        // Existing saves still use their original two ramps. In the extended
        // village the old eastern ramp opens into an interior ravine; maps
        // must indicate a real exterior entrance, not this internal threshold.
        var west=badlandsGate(l,p,new BlockPos(0,1,18),new BlockPos(1,1,18),new BlockPos(-1,1,18));
        var other=extended
                ? badlandsGate(l,p,new BlockPos(34,1,50),new BlockPos(34,1,49),new BlockPos(34,1,51))
                : badlandsGate(l,p,new BlockPos(42,1,18),new BlockPos(41,1,18),new BlockPos(43,1,18));
        return nearest(origin,west,other);
    }

    @Nullable private static BlockPos badlandsGate(ServerLevel l, PoolElementStructurePiece p,
                                                    BlockPos foot, BlockPos inner, BlockPos outer) {
        var at=rotate(p,foot);
        if (!is(l,rotate(p,inner),Blocks.RED_SANDSTONE_STAIRS) || !walkable(l,at)
                || !walkable(l,rotate(p,outer))) return null;
        return at;
    }

    /** The original entrance guaranteed these pieces. Closed doors and obstructed headroom are not demolition. */
    static boolean missingEntranceFabric(ServerLevel level, Target target, BlockPos at) {
        return switch (target.recipe()) {
            case "corruption", "ice" -> missingVerticalFabric(level,at);
            case "crimson" -> crimsonMissingFabric(level,target,at);
            case "buoy", "badlands", "ring", "ancient", "mine", "lost_village" -> {
                var floor=existing(level,at.below());
                yield floor!=null && (floor.isAir() || floor.is(Blocks.WATER));
            }
            default -> false;
        };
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

    static boolean hasSurveyRoot(ServerLevel level,ResourceLocation target, LevelChunk chunk) {
        if(!isSurveyTarget(target))return false;
        var type=level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(get(target).structure());
        if(type==null)return false;
        var start=chunk.getStartForStructure(type);
        return start!=null && start.isValid() && start.getChunkPos().equals(chunk.getPos())
                && exactSurveyStart(level,get(target),start);
    }

    /** Genuine area anchor for the exact current native root. Never request a chunk. */
    @Nullable static BlockPos liveSaleAnchor(ServerLevel level,ResourceLocation target,LevelChunk chunk){
        var t=get(target);
        var type=level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(t.structure());
        var s=type==null?null:chunk.getStartForStructure(type);
        if(s==null||!s.isValid()||!s.getChunkPos().equals(chunk.getPos()))return null;
        if(fullVillagePieces(s)){var v=exactLost(level,t,s);return v==null?null:v.entryFeet();}
        if(townPieces(s)){var town=exactTown(level,t,s);return town==null?null:town.entryFeet();}
        if(marinePieces(s))return exactMarine(level,t,s)?((MarineAdaptivePiece)s.getPieces().get(0)).authoredBox().getCenter():null;
        var surface=modernSurface(level,t,s);
        if(surface!=null)return surfaceArea(surface);
        if("ancient".equals(t.recipe()))return LegacyWaystation.live(level,s);
        if(LegacySurveySites.handles(t.recipe()))return LegacySurveySites.live(level,t.recipe(),s);
        return exactSurveyStart(level,t,s)?s.getBoundingBox().getCenter():null;
    }

    /** FULL exact loaded start absent is negative. Valid unsupported identities remain unknown;
     * an older reader cannot permanently retire a modern native layout. */
    @Nullable static Boolean surveyObservation(ServerLevel level,ResourceLocation target,LevelChunk chunk){
        if(!isSurveyTarget(target))return null;
        var type=level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(get(target).structure());
        if(type==null)return null;
        var start=chunk.getStartForStructure(type);
        if(start==null||!start.isValid())return false;
        return hasSurveyRoot(level,target,chunk)?Boolean.TRUE:null;
    }

    private static boolean marinePieces(StructureStart s){
        var parts=s.getPieces();
        return !parts.isEmpty()&&(parts.get(0) instanceof MarineAdaptivePiece
                ||parts.size()<=8&&parts.stream().anyMatch(MarineAdaptivePiece.class::isInstance));
    }
    private static boolean exactMarine(ServerLevel level,Target t,StructureStart s){
        var actual=level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(t.structure());
        if(s.getStructure()!=actual)return false;
        boolean ok=abyssSurvey(t)?actual instanceof AbyssTrench&&MarineAdaptivePiece.completeAbyss(s)
                :id("expansion_sunken_palace").equals(t.structure())
                    &&actual instanceof SunkenPalaceStructure&&MarineAdaptivePiece.completePalace(s)
                    ||MarineAdaptivePiece.completeFacility(s)&&t.structure().toString().equals(MarineAdaptivePiece.facilityId(((MarineAdaptivePiece)s.getPieces().get(0)).role()));
        if(!ok)return false;
        var src=(MarineAdaptivePiece)s.getPieces().get(0);
        var box=src.authoredBox();
        return !level.isOutsideBuildHeight(box.minY())&&!level.isOutsideBuildHeight(box.maxY())
                &&level.getWorldBorder().isWithinBounds(box.getCenter());
    }

    private static boolean fullVillagePieces(StructureStart s){
        return !s.getPieces().isEmpty()&&s.getPieces().get(0) instanceof LostVillageProductionPiece;
    }
    private static boolean lostInBounds(ServerLevel l,LostVillageProductionStructure.Instance i){
        return !l.isOutsideBuildHeight(i.origin())&&!l.isOutsideBuildHeight(i.origin().above(63))
                &&l.getWorldBorder().isWithinBounds(i.entryFeet());
    }
    private static @Nullable LostVillageProductionStructure.Instance exactLost(ServerLevel l,Target t,StructureStart s){
        if(!lostSurvey(t)||s.getStructure()!=l.registryAccess().registryOrThrow(Registries.STRUCTURE).get(t.structure()))return null;
        return LostVillageProductionStructure.fromStart(s).filter(i->lostInBounds(l,i)).orElse(null);
    }
    private static Wayfinding.Result lostArea(ServerLevel l,LostVillageProductionStructure.Instance i){
        return new Wayfinding.Result(AREA,l.dimension(),i.entryFeet(),"generated_structure_area",i.root().toLong());
    }

    private static boolean currentTownType(ServerLevel level,Target t){
        return "badlands".equals(t.recipe())&&level.registryAccess().registryOrThrow(Registries.STRUCTURE)
                .get(t.structure()) instanceof BadlandsProductionTown;
    }
    private static boolean townPieces(StructureStart s){
        return !s.getPieces().isEmpty()&&s.getPieces().get(0) instanceof BadlandsProductionPiece;
    }
    private static @Nullable BadlandsProductionTown.Instance exactTown(ServerLevel level,Target t,StructureStart s){
        if(!currentTownType(level,t)||s.getStructure()!=level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(t.structure()))
            return null;
        return BadlandsProductionTown.fromStart(s).filter(i->townInBounds(level,i)).orElse(null);
    }
    private static boolean townInBounds(ServerLevel level,BadlandsProductionTown.Instance town){
        return !level.isOutsideBuildHeight(town.origin())&&!level.isOutsideBuildHeight(town.origin().above(111))
                &&level.getWorldBorder().isWithinBounds(town.entryFeet());
    }
    private static Wayfinding.Result townArea(ServerLevel level,BadlandsProductionTown.Instance town){
        return new Wayfinding.Result(AREA,level.dimension(),town.entryFeet(),"generated_structure_area",town.root().toLong());
    }

    private static @Nullable String modernFamily(Target target){
        return switch(target.recipe()){case "ring"->"far_rift_gate";case "lost_village"->"lost_village";default->null;};
    }
    private static boolean currentSurfaceType(ServerLevel level,Target target){
        if(target==null||target.structure()==null)return false;
        var type=level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(target.structure());
        var family=modernFamily(target);
        if(family!=null&&type instanceof AdaptiveStockSurfaceStructure stock)return stock.matchesFamily(family);
        if(type==null||target.structure()==null)return false;
        String expected=switch(target.structure().getPath()){
            case "long_night/lost_village"->"lost_village_production";case "ancient_waystation"->"ancient_waystation";case "corruption_rift"->"adaptive_corruption_rift";case "expansion_mine"->"cave_mine";case "shallow_ice_temple"->"micro_ice_temple";
            case "shallow_library"->"shallow_library";case "expansion_prison"->"shallow_prison";
            case "expansion_corrupt_altar"->"surface_corrupt_altar";case "crimson_nest"->"crimson_nest";
            case "facility/abandoned_farm"->"abandoned_farm";case "far_rift_relay"->"far_rift_relay";
            case "far_rift/sites/collapsed_palace"->"collapsed_palace";case "far_rift/sites/lost_shipyard"->"lost_shipyard";
            case "far_rift/sites/starlit_observatory"->"starlit_observatory";case "far_rift/sites/whale_skeleton"->"whale_skeleton";
            case "far_rift/sites/suspended_village"->"suspended_village";default->null;
        };
        return expected!=null&&id(expected).equals(net.minecraft.core.registries.BuiltInRegistries.STRUCTURE_TYPE.getKey(type.type()));
    }
    /** Same actual root, not distance: both modern village excavations can be farther than 96
     * blocks from their own door. No unknown target is promoted; legacy distance stays in caller. */
    static boolean ownArchaeologyEntrance(ServerLevel l,Target t,BlockPos source,BlockPos door){
        if(!lostSurvey(t)&&!"mine".equals(t.recipe()))return false;
        var chunks=l.getChunkSource();var local=chunks.getChunkNow(door.getX()>>4,door.getZ()>>4);
        if(local==null)return false;
        if(lostSurvey(t)){
            var v=LostVillageProductionStructure.loadedFinalInstance(l,local).filter(i->i.entryFeet().equals(door)).orElse(null);
            if(v==null)return false;
            return modernVillageOwnDeposit(v.local(source));
        }
        var type=l.registryAccess().registryOrThrow(Registries.STRUCTURE).get(t.structure());if(type==null)return false;
        var refs=local.getReferencesForStructure(type);if(refs.size()>MAX_REFERENCES)return false;
        var roots=new java.util.LinkedHashSet<Long>();roots.add(local.getPos().toLong());for(long key:refs)roots.add(key);
        for(long key:roots){
            var r=chunks.getChunkNow(ChunkPos.getX(key),ChunkPos.getZ(key));if(r==null)continue;
            var st=r.getStartForStructure(type);if(st==null||!st.isValid()||!st.getChunkPos().equals(r.getPos()))continue;
            var p=modernSurface(l,t,st);
            if(p==null||!MineNetworkRoute.source(p.nativeFamily(),p.templateId())||!dev.riftstrata.world.reshape.MineNetworkWing.exact(p.mineWings(),p.nativeFamily().equals("mine_complex_w")?0:1))continue;
            if((p.world(MineNetworkRoute.AREA_MARK).equals(door)||p.world(new BlockPos(50,17,-56)).equals(door))
                    &&p.world(new BlockPos(12,1,8)).equals(source))return true;
        }
        return false;
    }
    static boolean modernVillageOwnDeposit(BlockPos local){
        return local.equals(new BlockPos(70,32,17))||local.equals(new BlockPos(98,32,11));
    }

    private static final List<BlockPos> MINE_RECORDS=List.of(new BlockPos(63,-23,66));
    private static final List<BlockPos> COURT_RECORDS=List.of(new BlockPos(16,20,86),new BlockPos(-51,-5,84),new BlockPos(68,-5,84));
    static boolean deepRecordSource(ServerLevel l,BlockPos at,ResourceLocation table){
        if(!l.getServer().isSameThread()||!Level.OVERWORLD.equals(l.dimension())||!table.getNamespace().equals("riftstrata"))return false;
        boolean mine=table.getPath().equals("chests/wilderness/reshape_mine_deep");
        if(!mine&&!table.getPath().equals("chests/wilderness/reshape_court_relic"))return false;
        var spec=get(id(mine?"expansion_mine":"ancient_waystation"));
        var type=l.registryAccess().registryOrThrow(Registries.STRUCTURE).get(spec.structure());
        var cs=l.getChunkSource();var local=cs.getChunkNow(at.getX()>>4,at.getZ()>>4);if(local==null||type==null)return false;
        var s=local.getBlockState(at);if(!s.is(Blocks.BARREL)||s.getValue(net.minecraft.world.level.block.BarrelBlock.FACING)!=net.minecraft.core.Direction.UP
                ||!(local.getBlockEntity(at) instanceof net.minecraft.world.level.block.entity.BarrelBlockEntity))return false;
        var refs=local.getReferencesForStructure(type);if(refs.size()>MAX_REFERENCES)return false;
        var roots=new java.util.LinkedHashSet<Long>();roots.add(local.getPos().toLong());for(long key:refs)roots.add(key);
        for(long key:roots){
            var rc=cs.getChunkNow(ChunkPos.getX(key),ChunkPos.getZ(key));if(rc==null)continue;
            var start=rc.getStartForStructure(type);if(start==null||!start.isValid()||!start.getChunkPos().equals(rc.getPos()))continue;
            var p=modernSurface(l,spec,start);if(p==null)continue;
            if(mine){
                if(!MineNetworkRoute.source(p.nativeFamily(),p.templateId())
                        ||!dev.riftstrata.world.reshape.MineNetworkWing.exact(p.mineWings(),p.nativeFamily().equals("mine_complex_w")?0:1))continue;
            }else if(!RoyalCourtRoute.source(p.nativeFamily(),p.templateId())
                        ||!dev.riftstrata.world.reshape.RoyalCourtWing.exact(p.royalWings())
                        ||!dev.riftstrata.world.reshape.WaystationChild.exact(p.waystationChildren()))continue;
            if(!p.loadedWitness(l,local))continue;
            for(var expected:mine?MINE_RECORDS:COURT_RECORDS)if(p.world(expected).equals(at))return true;
        }
        return false;
    }
    /** An explicit nearby route reading only: read native references already resident at the real threshold. */
    record FieldInteraction(String key,BlockPos position){}
    static @Nullable FieldInteraction fieldDoorCue(net.minecraft.server.level.ServerPlayer viewer,String name,BlockPos door){
        var l=viewer.serverLevel();var actor=viewer.blockPosition();
        if(!l.dimension().equals(Level.OVERWORLD)||!MarineEntranceRoute.readingRange(name,door,actor))return null;
        boolean mine="expansion_mine".equals(name),sea="deep_sea_trench".equals(name);
        if(!mine&&!sea&&!"ancient_waystation".equals(name))return null;
        var target=get(id(name));var type=l.registryAccess().registryOrThrow(Registries.STRUCTURE).get(target.structure());
        var chunks=l.getChunkSource();var local=chunks.getChunkNow(door.getX()>>4,door.getZ()>>4);if(type==null||local==null)return null;
        var refs=local.getReferencesForStructure(type);if(refs.size()>MAX_REFERENCES)return null;
        var roots=new java.util.LinkedHashSet<Long>();roots.add(local.getPos().toLong());for(long key:refs)roots.add(key);
        for(long key:roots){
            var c=chunks.getChunkNow(ChunkPos.getX(key),ChunkPos.getZ(key));if(c==null)continue;
            var st=c.getStartForStructure(type);
            if(st==null||!st.isValid()||!st.getChunkPos().equals(c.getPos()))continue;
            if(sea){
                if(marinePieces(st)&&exactMarine(l,target,st)){
                    var cue=MarineEntranceRoute.cue(l,st,(MarineAdaptivePiece)st.getPieces().get(0),door,viewer);
                    if(cue!=null)return cue;
                }
                continue;
            }
            var p=modernSurface(l,target,st);
            if(p!=null){var cue=mine?MineNetworkRoute.cue(l,p,door,actor):RoyalCourtRoute.cue(l,p,door,actor);if(cue!=null)return cue;}
        }
        return null;
    }

    private static @Nullable AdaptiveSurfacePiece modernSurface(ServerLevel level,Target target,StructureStart start){
        if(!currentSurfaceType(level,target)||start.getStructure()!=level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(target.structure()))return null;
        if(start.getStructure() instanceof AdaptiveStockSurfaceStructure)
            return AdaptiveStockSurfaceStructure.completeStart(start).filter(p->p.nativeFamily().equals(modernFamily(target))).orElse(null);
        if(start.getPieces().size()!=1||!(start.getPieces().get(0) instanceof AdaptiveSurfacePiece p)
                ||!p.validSurface()||!start.getChunkPos().equals(p.rootChunk())
                ||!target.structure().toString().equals(p.structureId()))return null;
        for(var f:AdaptiveSurfacePiece.Family.values())
            if(f.name.equals(p.nativeFamily())&&f.templateId().equals(p.templateId())
                    &&id(f.id).equals(target.structure()))return p;
        return null;
    }
    /** No missing-route guess: a loaded modern source which may have distant
     * unloaded dependencies cannot inherit the old local three-cell demotion. */
    static boolean modernSurfaceUncertain(ServerLevel level,Target t,BlockPos at){
        if(!currentSurfaceType(level,t)&&!currentTownType(level,t)&&!abyssSurvey(t))return false;
        var local=level.getChunkSource().getChunkNow(at.getX()>>4,at.getZ()>>4);
        if(local==null)return true;
        var structure=level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(t.structure());
        var direct=local.getStartForStructure(structure);
        if(direct!=null&&direct.isValid())return fullVillagePieces(direct)||marinePieces(direct)||townPieces(direct)||modernSurface(level,t,direct)!=null
                ||direct.getPieces().stream().anyMatch(AdaptiveSurfacePiece.class::isInstance)||surveyId(t)!=null&&!exactSurveyStart(level,t,direct);
        var refs=local.getReferencesForStructure(structure);
        if(refs.isEmpty()||refs.size()>MAX_REFERENCES)return true;
        boolean old=false;
        for(var i=refs.iterator();i.hasNext();){
            long ref=i.nextLong();
            var root=level.getChunkSource().getChunkNow(ChunkPos.getX(ref),ChunkPos.getZ(ref));
            if(root==null)return true;
            var start=root.getStartForStructure(structure);
            if(start==null||!start.isValid()||start.getChunkPos().toLong()!=ref)return true;
            if(fullVillagePieces(start)||marinePieces(start)||townPieces(start)||modernSurface(level,t,start)!=null||start.getPieces().stream().anyMatch(AdaptiveSurfacePiece.class::isInstance))return true;
            if(exactSurveyStart(level,t,start))old=true;else return true;
        }
        return !old;
    }

    private static boolean surfaceWitness(ServerLevel level,AdaptiveSurfacePiece piece,BlockPos at){
        var chunk=level.getChunkSource().getChunkNow(at.getX()>>4,at.getZ()>>4);
        return chunk!=null&&piece.loadedWitness(level,chunk);
    }
    private static boolean sameRouteState(BlockState actual,BlockState expected){
        if(actual.equals(expected))return true;
        if(actual.isAir()&&expected.isAir()&&actual.getFluidState().isEmpty())return true;
        if(actual.is(Blocks.COBBLESTONE_STAIRS)&&expected.is(Blocks.COBBLESTONE_STAIRS)){
            return actual.getValue(net.minecraft.world.level.block.StairBlock.FACING)==expected.getValue(net.minecraft.world.level.block.StairBlock.FACING)
                    &&actual.getValue(net.minecraft.world.level.block.StairBlock.HALF)==expected.getValue(net.minecraft.world.level.block.StairBlock.HALF)
                    &&actual.getFluidState().isEmpty()&&expected.getFluidState().isEmpty();
        }
        return false;
    }
    /** A planned or engineered landing can support AREA; only all genuine
     * local native typed states plus the external physical handoff supports OPEN. */
    static boolean adaptiveRouteOpen(ServerLevel level,AdaptiveSurfacePiece piece,SurfaceRoute route){
        if(!route.external())return false;
        var checked=new HashSet<ChunkPos>();
        for(var cell:route.cells()){
            var at=cell.pos();
            if(level.isOutsideBuildHeight(at)||!level.getWorldBorder().isWithinBounds(at))return false;
            var key=new ChunkPos(at);
            if(checked.add(key)&&!surfaceWitness(level,piece,at))return false;
            var actual=existing(level,at);if(actual==null||!sameRouteState(actual,cell.state()))return false;
        }
        var outside=route.outside();
        return route.mode()==SurfaceRoute.Mode.WET?waterFoot(level,outside)&&waterFoot(level,outside.relative(route.forward()))
                :villageWalkable(level,outside);
    }
    /** Follow the selected original source shaft rather than a nearby look-alike.
     * A source or route chunk which did not finish its fresh writer cannot attest a route. */
    private static @Nullable BlockPos buriedMouth(ServerLevel l,AdaptiveSurfacePiece p,SurfaceRoute r){
        var fs=p.nativeFamily();
        if(PurpleComplexRoute.source(fs,p.templateId()))return PurpleComplexRoute.mouth(l,p,r);
        if(MineNetworkRoute.source(fs,p.templateId()))return MineNetworkRoute.mouth(l,p,r);
        if(CrimsonComplexRoute.source(fs,p.templateId()))return CrimsonComplexRoute.mouth(l,p,r);
        boolean purple=fs.equals("purple_w")||fs.equals("purple_e"),
                crimson=fs.equals("crimson_w")||fs.equals("crimson_e"),
                micro=fs.equals("micro_ice_w")||fs.equals("micro_ice_e");
        boolean mine=fs.equals("mine_w")||fs.equals("mine_e");
        if(!mine&&!micro&&!purple&&!crimson)return null;
        var seen=new HashSet<ChunkPos>();
        java.util.function.Predicate<BlockPos> witnessed=at->{
            var c=new ChunkPos(at);if(seen.contains(c))return true;
            if(!surfaceWitness(l,p,at))return false;
            seen.add(c);return true;
        };
        if(mine){
            // Original front, rear and west-variant side openings are not interchangeable.
            var ports=fs.equals("mine_w")?new int[][]{{8,-1,0,1},{8,23,0,-1},{19,15,-1,0}}
                    :new int[][]{{12,-1,0,1},{8,23,0,-1}};
            for(var q:ports){
                if(!r.start().equals(p.world(new BlockPos(q[0],0,q[1]))))continue;
                var front=p.world(new BlockPos(q[0]+q[2],1,q[1]+q[3]));
                if(!is(l,front.below(),Blocks.DEEPSLATE_BRICKS))continue;
                for(int n=1;n<=3;n++){
                    var feet=p.world(new BlockPos(q[0]+n*q[2],1,q[1]+n*q[3]));
                    if(!witnessed.test(feet)||!walkable(l,feet))return null;
                }
                return front;
            }
            return null;
        }
        int x=micro&&fs.equals("micro_ice_w")?2:9;
        // head X/Z, authored top/bottom Y, outward source deck X/Z, length, ladder facing.
        int[][] heads=purple?new int[][]{{10,7,25,9,1,0,21,0},{20,16,25,9,-1,0,21,1}}
                :crimson?new int[][]{{14,4,110,94,0,1,27,2},{20,25,110,94,0,-1,26,3}}
                :new int[][]{{x,3,5,1,0,-1,4,fs.equals("micro_ice_w")?0:2}};
        var faces=new net.minecraft.core.Direction[]{net.minecraft.core.Direction.EAST,net.minecraft.core.Direction.WEST,
                net.minecraft.core.Direction.SOUTH,net.minecraft.core.Direction.NORTH};
        for(var h:heads){
            var end=p.world(new BlockPos(h[0]+h[4]*h[6],h[2],h[1]+h[5]*h[6]));
            var head=p.world(new BlockPos(h[0],h[2],h[1]));
            if(!end.equals(r.start()))continue;
            var facing=p.getRotation().rotate(faces[h[7]]);
            for(int n=1;n<h[6];n++){
                var floor=p.world(new BlockPos(h[0]+n*h[4],h[2],h[1]+n*h[5]));
                if(!witnessed.test(floor)||!is(l,floor,purple?Blocks.COBBLED_DEEPSLATE:crimson?Blocks.MUD_BRICKS:Blocks.PACKED_ICE)
                        ||!walkable(l,floor.above()))return null;
            }
            if(!witnessed.test(head)||!air(l,head.above())||!air(l,head.above(2)))return null;
            for(int y=h[3];y<=h[2];y++){
                var at=p.world(new BlockPos(h[0],y,h[1]));
                var state=existing(l,at);var back=at.relative(facing.getOpposite());
                if(state==null||!state.is(Blocks.LADDER)||state.getValue(net.minecraft.world.level.block.LadderBlock.FACING)!=facing
                        ||!witnessed.test(back)||!footing(l,back))return null;
            }
            var bottom=p.world(new BlockPos(h[0],h[3],h[1]));
            for(var d:net.minecraft.core.Direction.Plane.HORIZONTAL){
                var out=bottom.relative(d);
                if(p.authoredBox().isInside(out)&&witnessed.test(out)&&walkable(l,out))return head;
            }
        }
        return null;
    }

    private static @Nullable BlockPos waystationEntrance(ServerLevel l,AdaptiveSurfacePiece p,SurfaceRoute route){
        if(RoyalCourtRoute.source(p.nativeFamily(),p.templateId()))return RoyalCourtRoute.mouth(l,p,route);
        if(!"waystation".equals(p.nativeFamily())||!dev.riftstrata.world.reshape.WaystationChild.exact(p.waystationChildren()))return null;
        boolean north=route.start().equals(p.world(new BlockPos(12,31,-1)));
        if(!north&&!route.start().equals(p.world(new BlockPos(12,26,15))))return null;
        var seen=new HashSet<ChunkPos>();
        java.util.function.Predicate<BlockPos> proof=q->{var c=new ChunkPos(q);if(seen.contains(c))return true;
            if(!surfaceWitness(l,p,q))return false;seen.add(c);return true;};
        return railInterior(l,p::world,p.getRotation(),proof,north);
    }
    static @Nullable BlockPos railInterior(ServerLevel l,java.util.function.Function<BlockPos,BlockPos> transform,
            net.minecraft.world.level.block.Rotation rotation,java.util.function.Predicate<BlockPos> proof,boolean north){
        var path=new ArrayList<BlockPos>();
        if(north){
            for(int z=0;z<=6;z++)path.add(new BlockPos(12,z<=3?32:31,z));
        }else{
            int[] grades={26,26,27,28,29,29};
            for(int i=0;i<grades.length;i++)path.add(new BlockPos(12,grades[i]+1,14-i));
            path.add(new BlockPos(13,30,9));path.add(new BlockPos(14,30,9));
            for(int z=8;z>=6;z--)path.add(new BlockPos(14,30,z));
            path.add(new BlockPos(13,31,6));path.add(new BlockPos(12,31,6));
        }
        for(var floor:path){var at=transform.apply(floor);if(!proof.test(at)||!walkable(l,at))return null;}
        var face=rotation.rotate(net.minecraft.core.Direction.SOUTH);
        for(int y=11;y<=30;y++){var at=transform.apply(new BlockPos(11,y,6));var s=existing(l,at);var back=at.relative(face.getOpposite());
            if(!proof.test(at)||!proof.test(back)||s==null||!s.is(Blocks.LADDER)
                ||s.getValue(net.minecraft.world.level.block.LadderBlock.FACING)!=face||!footing(l,back))return null;}
        var head=transform.apply(new BlockPos(11,30,6));var hall=transform.apply(new BlockPos(11,11,7));
        return air(l,head.above())&&air(l,head.above(2))&&proof.test(hall)&&walkable(l,hall)?transform.apply(path.get(0)):null;
    }

    private static @Nullable BlockPos adaptiveSurfaceEntrance(ServerLevel level,Target target,AdaptiveSurfacePiece piece,BlockPos origin){
        BlockPos best=null;
        for(var route:piece.approaches()){
            if(Wayfinding.horizontalDistance(origin,route.start())>80L*80L)continue;
            BlockPos entry=null,inner=null;
            if("ring".equals(target.recipe())){
                if(!route.start().equals(piece.world(new BlockPos(4,0,0)))||route.forward()!=piece.getRotation().rotate(net.minecraft.core.Direction.NORTH))continue;
                if(!is(level,piece.world(new BlockPos(4,1,3)),Blocks.LODESTONE)
                    ||!is(level,piece.world(new BlockPos(4,4,3)),Blocks.AMETHYST_BLOCK)
                    ||!dev.riftstrata.world.farrift.FarRiftPortal.cutCopperSupport(existing(level,piece.world(new BlockPos(2,2,3))))
                    ||!dev.riftstrata.world.farrift.FarRiftPortal.cutCopperSupport(existing(level,piece.world(new BlockPos(6,2,3)))))continue;
                entry=piece.world(new BlockPos(4,1,1));inner=piece.world(new BlockPos(4,1,2));
                if(!walkable(level,entry)||!walkable(level,inner))continue;
            }else if("lost_village".equals(target.recipe())){
                int edge=route.start().equals(piece.world(new BlockPos(-1,0,1)))?0:
                        route.start().equals(piece.world(new BlockPos(34,0,1)))?33:-1;
                if(edge<0)continue;
                int outward=edge==0?-1:1;
                entry=piece.world(new BlockPos(edge,1,1));inner=piece.world(new BlockPos(edge-outward,1,1));
                var second=piece.world(new BlockPos(edge-2*outward,2,1));
                if(!villageWalkable(level,entry)||!is(level,inner,Blocks.STONE_BRICK_STAIRS)
                        ||!is(level,second,Blocks.STONE_BRICK_STAIRS)||!villageClear(level,inner.above())
                        ||!villageClear(level,inner.above(2)))continue;
            }
            if(entry!=null&&inner!=null&&surfaceWitness(level,piece,entry)&&surfaceWitness(level,piece,inner)
                    &&adaptiveRouteOpen(level,piece,route))best=nearest(origin,best,entry);
            if(entry==null&&route.external()){
                var buried="ancient".equals(target.recipe())?waystationEntrance(level,piece,route):buriedMouth(level,piece,route);
                if(buried!=null&&adaptiveRouteOpen(level,piece,route))best=nearest(origin,best,buried);
            }
        }
        return best;
    }

    private static boolean exactSurveyStart(ServerLevel level,Target target,StructureStart start){
        if(fullVillagePieces(start))return exactLost(level,target,start)!=null;
        if(townPieces(start))return exactTown(level,target,start)!=null;
        if(marinePieces(start))return exactMarine(level,target,start);
        if(modernSurface(level,target,start)!=null)return true;
        if(start.getPieces().stream().anyMatch(AdaptiveSurfacePiece.class::isInstance))return false;
        if("ancient".equals(target.recipe()))return LegacyWaystation.live(level,start)!=null;
        if(LegacySurveySites.handles(target.recipe()))return LegacySurveySites.live(level,target.recipe(),start)!=null;
        if(storedOnlySurvey(target))return actualStoredRoot(level,target,start);
        if(start.getPieces().size()!=1||!(start.getPieces().get(0) instanceof PoolElementStructurePiece piece))return false;
        var registry=level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        if(!(registry.get(target.structure()) instanceof net.minecraft.world.level.levelgen.structure.structures.JigsawStructure)
                &&!currentSurfaceType(level,target)&&!currentTownType(level,target))return false;
        var ops=net.minecraft.resources.RegistryOps.create(net.minecraft.nbt.NbtOps.INSTANCE,level.registryAccess());
        var encoded=net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement.CODEC.encodeStart(ops,piece.getElement()).result();
        if(encoded.isEmpty()||!(encoded.get() instanceof CompoundTag element))return false;
        var box=piece.getBoundingBox();
        return legacyGenericIdentity(level,start.getChunkPos(),target,piece.getPosition(),piece.getRotation(),
                new int[]{box.minX(),box.minY(),box.minZ(),box.maxX(),box.maxY(),box.maxZ()},element,false);
    }

    /** Historical compact identities only. A new registered native subclass must
     * supply its own exact roster matcher rather than broadening these dimensions. */
    private static boolean legacyGenericIdentity(ServerLevel level,ChunkPos root,Target target,BlockPos pos,
            net.minecraft.world.level.block.Rotation turn,int[] bounds,CompoundTag element,boolean serializedLegacy){
        if(pos.getX()!=root.getMinBlockX()||pos.getZ()!=root.getMinBlockZ()
                ||!"minecraft:single_pool_element".equals(element.getString("element_type"))
                ||!"rigid".equals(element.getString("projection")))return false;
        String asset=element.getString("location"),processor=element.getString("processors");
        int[][] dims;
        switch(target.recipe()){
            case "corruption" -> {
                if(!Set.of("riftstrata:world/corruption/rift_0","riftstrata:world/corruption/rift_1").contains(asset)
                        ||!"riftstrata:world/corruption/preserve".equals(processor))return false;
                dims=new int[][]{{31,28,25}};
            }
            case "ring" -> {
                if(!"riftstrata:far_rift/ruined_ring".equals(asset)||!"minecraft:empty".equals(processor))return false;
                dims=new int[][]{{9,6,7}};
            }
            case "badlands" -> {
                // Both documented historical dimensions and original pool variants.
                boolean alias=Set.of("riftstrata:wild_badlands/settlement_compact","riftstrata:wild_badlands/settlement_compact_a","riftstrata:wild_badlands/settlement_compact_b").contains(asset);
                if(alias)asset=asset.replace("settlement_compact","settlement");
                if(!(asset.equals("riftstrata:wild_badlands/settlement_a")&&processor.equals("riftstrata:long_night/frame_anchor")
                        ||asset.equals("riftstrata:wild_badlands/settlement_b")&&processor.equals("minecraft:empty")
                        ||asset.equals("riftstrata:wild_badlands/settlement")
                        &&Set.of("minecraft:empty","riftstrata:long_night/frame_anchor").contains(processor)))return false;
                // Raw legacy 59 may still name old IDs. Once native construction has run,
                // the migration resolves that historical piece to its exact preserved compact asset.
                dims=alias?new int[][]{{59,21,51}}:serializedLegacy?new int[][]{{43,18,35},{59,21,51}}:new int[][]{{43,18,35}};
            }
            default -> {return false;}
        }
        for(int[] size:dims){
            var far=new BlockPos(size[0]-1,size[1]-1,size[2]-1).rotate(turn).offset(pos);
            if(!level.isOutsideBuildHeight(pos)&&!level.isOutsideBuildHeight(far)
                &&java.util.Arrays.equals(bounds,new int[]{Math.min(pos.getX(),far.getX()),pos.getY(),Math.min(pos.getZ(),far.getZ()),
                        Math.max(pos.getX(),far.getX()),far.getY(),Math.max(pos.getZ(),far.getZ())}))return true;
        }
        return false;
    }

    private static boolean abyssSurvey(Target t){
        return t.equals(get(id("deep_sea_trench")));
    }

    private static boolean lostSurvey(Target t){
        return t.equals(get(id("lost_village")));
    }

    static boolean storedOnlySurvey(Target t){
        return abyssSurvey(t)||lostSurvey(t);
    }

    /** A lost village shares a native weighted placement with two alternatives.
     * Keep all three actual candidates, their loaded order and native rejection behavior.
     * Never plan the isolated Lost member on virgin terrain. */
    private static boolean lostSurveyType(ServerLevel level,Target t,Structure structure){
        if(!lostSurvey(t)||!(structure instanceof net.minecraft.world.level.levelgen.structure.structures.JigsawStructure)
                &&!currentSurfaceType(level,t))return false;
        var types=level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        var set=level.registryAccess().registryOrThrow(Registries.STRUCTURE_SET).get(t.set());
        if(set==null||set.structures().size()!=3||!(set.placement() instanceof RandomSpreadStructurePlacement))return false;
        Set<ResourceLocation> found=new HashSet<>();
        for(var row:set.structures()){
            var member=row.structure().value();var key=types.getKey(member);
            if(key==null||row.weight()!=1||!found.add(key))return false;
            if(member instanceof LostVillageProductionStructure){if(!key.equals(id("long_night/lost_village")))return false;}
            else if(member instanceof AdaptiveStockSurfaceStructure p){
                if(!key.equals(id("long_night/"+p.nativeFamily())))return false;
            }else if(member.getClass()!=net.minecraft.world.level.levelgen.structure.structures.JigsawStructure.class)return false;
        }
        return structure==types.get(t.structure())&&found.equals(Set.of(id("long_night/declining_village"),
                id("long_night/lost_village"),id("long_night/cursed_village")));
    }

    private static boolean surveyType(ServerLevel level,Target t){
        if(storedOnlySurvey(t))return storedSurveyType(level,t);
        if(!genericSurvey(t))return false;
        var registry=level.registryAccess();
        var structure=registry.registryOrThrow(Registries.STRUCTURE).get(t.structure());
        var set=registry.registryOrThrow(Registries.STRUCTURE_SET).get(t.set());
        return (structure instanceof net.minecraft.world.level.levelgen.structure.structures.JigsawStructure||currentSurfaceType(level,t)||currentTownType(level,t))
                &&set!=null&&set.structures().size()==1&&set.structures().get(0).structure().value()==structure
                &&set.placement() instanceof RandomSpreadStructurePlacement;
    }

    private static boolean storedSurveyType(ServerLevel level,Target t){
        if(abyssSurvey(t))return abyssType(level);
        var structure=level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(t.structure());
        return lostSurveyType(level,t,structure);
    }

    private static boolean actualStoredRoot(ServerLevel level,Target t,StructureStart start){
        if(abyssSurvey(t))return actualAbyssRoot(level,start);
        if(!storedSurveyType(level,t)||start.getPieces().size()!=1
                || !(start.getPieces().get(0) instanceof PoolElementStructurePiece p))return false;
        var b=p.getBoundingBox();
        int[] bounds={b.minX(),b.minY(),b.minZ(),b.maxX(),b.maxY(),b.maxZ()};
        if(!lostRootBounds(level,start.getChunkPos(),p.getPosition(),p.getRotation(),bounds))return false;
        var ops=net.minecraft.resources.RegistryOps.create(net.minecraft.nbt.NbtOps.INSTANCE,level.registryAccess());
        var encoded=net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement.CODEC.encodeStart(ops,p.getElement()).result();
        return encoded.isPresent()&&encoded.get() instanceof CompoundTag row&&canonicalLostElement(row);
    }

    private static boolean lostRootBounds(ServerLevel level,ChunkPos root,BlockPos pos,
                                          net.minecraft.world.level.block.Rotation rotation,int[] bounds){
        if(pos.getX()!=root.getMinBlockX()||pos.getZ()!=root.getMinBlockZ()
                ||level.isOutsideBuildHeight(pos)||level.isOutsideBuildHeight(pos.above(17)))return false;
        var far=new BlockPos(33,17,23).rotate(rotation).offset(pos);
        return java.util.Arrays.equals(bounds,new int[]{Math.min(pos.getX(),far.getX()),pos.getY(),Math.min(pos.getZ(),far.getZ()),
                Math.max(pos.getX(),far.getX()),far.getY(),Math.max(pos.getZ(),far.getZ())});
    }

    private static boolean canonicalLostElement(CompoundTag element){
        return "minecraft:single_pool_element".equals(element.getString("element_type"))
                && "riftstrata:long_night/lost_village".equals(element.getString("location"))
                && "riftstrata:long_night/frame_anchor".equals(element.getString("processors"))
                && "rigid".equals(element.getString("projection"));
    }

    private static boolean abyssType(ServerLevel level){
        return level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(id("abyss_trench"))
                instanceof AbyssTrench;
    }

    private static boolean actualAbyssRoot(ServerLevel level,StructureStart start){
        if (!abyssType(level) || start.getPieces().size()!=1
                || !(start.getPieces().get(0) instanceof PoolElementStructurePiece piece))return false;
        var pos=start.getChunkPos();
        var box=piece.getBoundingBox();
        int x=pos.getMiddleBlockX()-15,z=pos.getMiddleBlockZ()-14;
        int y=level.getChunkSource().getGenerator().getSeaLevel()-48;
        if(piece.getRotation()!=net.minecraft.world.level.block.Rotation.NONE
                || !piece.getPosition().equals(new BlockPos(x,y,z))
                || box.minX()!=x || box.minY()!=y || box.minZ()!=z
                || box.maxX()!=x+30 || box.maxY()!=y+52 || box.maxZ()!=z+28)return false;
        var ops=net.minecraft.resources.RegistryOps.create(net.minecraft.nbt.NbtOps.INSTANCE,level.registryAccess());
        var encoded=net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement.CODEC
                .encodeStart(ops,piece.getElement()).result();
        return encoded.isPresent() && encoded.get() instanceof CompoundTag row && canonicalAbyssElement(row);
    }

    private static boolean canonicalAbyssElement(CompoundTag element){
        return "minecraft:single_pool_element".equals(element.getString("element_type"))
                && "minecraft:empty".equals(element.getString("processors"))
                && "rigid".equals(element.getString("projection"))
                && Set.of("riftstrata:abyss/trench_living","riftstrata:abyss/thermal_living",
                    "riftstrata:abyss/trench_living_wreck_pocket").contains(element.getString("location"));
    }

    // A retained request owns one future at a time: read-only path preflight,
    // then native metadata I/O. Only the server thread changes phases or detaches.
    static final class AbyssScan {
        final ChunkPos candidate;
        final long startedTick;
        final java.nio.file.Path file;
        java.util.concurrent.CompletableFuture<?> future;
        @Nullable CollectFields fields;
        @Nullable WayfindingRegionRead.Absence presence;
        @Nullable DetachedSurveyInputs inputs;
        @Nullable DetachedPlan proposed;
        boolean canPlanVirgin;
        boolean nativeStarted, planningStarted, postPlanPreflight, postPlanNative, detached, unresolved=true;
        AbyssScan(ChunkPos candidate,long startedTick,java.nio.file.Path file,java.util.concurrent.CompletableFuture<RegionSlot> preflight){
            this.candidate=candidate;this.startedTick=startedTick;this.file=file;this.future=preflight;
        }
        long startedTick(){return startedTick;}
        java.util.concurrent.CompletableFuture<?> future(){return future;}
        void detach(){detached=true;}
        boolean reclaimable(){return detached&&future.isDone();}
    }

    /** The native RegionFileStorage scan may create absent files. Preflight only
     * the immutable path on Minecraft's I/O executor, not level or registry data.
     * Only existing regular region headers are read; unknown paths fail closed. */
    private enum RegionSlot { PRESENT, EMPTY_EXISTING_FILE, MISSING_FILE, UNKNOWN }
    // The world generation APIs already accept detached registry/random/height inputs.
    // One actual worker, no queued backlog and no retained ServerLevel or ChunkAccess.
    private static final java.util.concurrent.ThreadPoolExecutor NATIVE_PLAN_WORKER=
            new java.util.concurrent.ThreadPoolExecutor(0,1,30,java.util.concurrent.TimeUnit.SECONDS,
                new java.util.concurrent.SynchronousQueue<>(),task->{
                    var thread=new Thread(task,"Riftstrata-Survey-Plan");thread.setDaemon(true);return thread;
                },new java.util.concurrent.ThreadPoolExecutor.AbortPolicy());
    private record DetachedHeight(int getMinBuildHeight,int getHeight)
            implements net.minecraft.world.level.LevelHeightAccessor {}
    private record DetachedPlan(boolean placementEligible,@Nullable StructureStart start){}
    // The only consumer is the detached executor's single worker. A warm ring shares one
    // registry-derived placement state, not one registry rebuild per candidate. A GC or
    // the worker's 30s idle expiry releases it; never retain a ServerLevel or ChunkAccess.
    private record PlacementContext(net.minecraft.core.RegistryAccess registry,
            net.minecraft.world.level.chunk.ChunkGenerator generator,net.minecraft.world.level.levelgen.RandomState random,
            long seed,net.minecraft.world.level.chunk.ChunkGeneratorStructureState state){}
    private static final ThreadLocal<java.lang.ref.WeakReference<PlacementContext>> PLAN_CONTEXT=new ThreadLocal<>();
    private static net.minecraft.world.level.chunk.ChunkGeneratorStructureState placementState(DetachedSurveyInputs input){
        var ref=PLAN_CONTEXT.get();var old=ref==null?null:ref.get();
        if(old!=null&&old.registry()==input.registry()&&old.generator()==input.generator()&&old.random()==input.random()&&old.seed()==input.seed())return old.state();
        var state=net.minecraft.world.level.chunk.ChunkGeneratorStructureState.createForNormal(input.random(),input.seed(),
                input.generator().getBiomeSource(),input.registry().registryOrThrow(Registries.STRUCTURE_SET).asLookup());
        PLAN_CONTEXT.set(new java.lang.ref.WeakReference<>(new PlacementContext(input.registry(),input.generator(),input.random(),input.seed(),state)));
        return state;
    }
    private record DetachedSurveyInputs(net.minecraft.core.RegistryAccess registry,
            net.minecraft.world.level.chunk.ChunkGenerator generator,
            net.minecraft.world.level.levelgen.RandomState random,
            net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager templates,
            long seed,DetachedHeight height,Structure structure,
            net.minecraft.world.level.levelgen.structure.StructureSet set,ChunkPos root){
        static @Nullable DetachedSurveyInputs capture(ServerLevel level,Target target,ChunkPos root){
            var registry=level.registryAccess();var chunks=level.getChunkSource();
            var structure=registry.registryOrThrow(Registries.STRUCTURE).get(target.structure());
            var set=registry.registryOrThrow(Registries.STRUCTURE_SET).get(target.set());
            if(structure==null||set==null||!(set.placement() instanceof RandomSpreadStructurePlacement))return null;
            if(lostSurvey(target)){if(!lostSurveyType(level,target,structure))return null;}
            else if(set.structures().size()!=1||set.structures().get(0).structure().value()!=structure)return null;
            return new DetachedSurveyInputs(registry,chunks.getGenerator(),chunks.randomState(),
                    level.getStructureManager(),level.getSeed(),
                    new DetachedHeight(level.getMinBuildHeight(),level.getHeight()),structure,set,root);
        }
        boolean current(ServerLevel level,Target target){
            var chunks=level.getChunkSource();
            return level.registryAccess()==registry&&chunks.getGenerator()==generator&&chunks.randomState()==random
                    &&level.getStructureManager()==templates&&level.getSeed()==seed
                    &&level.getMinBuildHeight()==height.getMinBuildHeight()&&level.getHeight()==height.getHeight()
                    &&registry.registryOrThrow(Registries.STRUCTURE).get(target.structure())==structure
                    &&registry.registryOrThrow(Registries.STRUCTURE_SET).get(target.set())==set
                    &&level.getServer().getWorldData().worldGenOptions().generateStructures();
        }
        DetachedPlan plan(){
            var state=placementState(this);
            if(state.possibleStructureSets().stream().noneMatch(h->h.value()==set)
                    ||!set.placement().isStructureChunk(state,root.x,root.z))return new DetachedPlan(false,null);
            if(set.structures().size()==1)return new DetachedPlan(true,generate(structure));
            // Only the previously validated three-member settlement set enters here. Use the exact
            // native generator's first-success sequence; even a valid Lost layout loses to an earlier
            // successful Declining/Cursed draw. Per-structure generate owns its separate placement RNG.
            var rows=new ArrayList<>(set.structures());
            var draw=new net.minecraft.world.level.levelgen.WorldgenRandom(new net.minecraft.world.level.levelgen.LegacyRandomSource(0L));
            draw.setLargeFeatureSeed(seed,root.x,root.z);
            int total=rows.stream().mapToInt(row->row.weight()).sum();
            while(!rows.isEmpty()){
                int ticket=draw.nextInt(total),ix=0;
                for(;ix<rows.size();ix++){ticket-=rows.get(ix).weight();if(ticket<0)break;}
                var chosen=rows.remove(ix);var member=chosen.structure().value();var start=generate(member);
                if(start.isValid())return member==structure?new DetachedPlan(true,start):new DetachedPlan(false,null);
                total-=chosen.weight();
            }
            return new DetachedPlan(false,null);
        }
        private StructureStart generate(Structure selected){
            return selected.generate(registry,generator,generator.getBiomeSource(),random,templates,seed,root,0,
                    height,selected.biomes()::contains);
        }
    }
    private static RegionSlot existingAbyssRegion(java.nio.file.Path file,ChunkPos root){
        try{
            if(java.nio.file.Files.notExists(file,java.nio.file.LinkOption.NOFOLLOW_LINKS))return RegionSlot.MISSING_FILE;
            var attributes=java.nio.file.Files.readAttributes(file,java.nio.file.attribute.BasicFileAttributes.class,
                    java.nio.file.LinkOption.NOFOLLOW_LINKS);
            if(!attributes.isRegularFile()||attributes.size()<8192)return RegionSlot.UNKNOWN;
            try(var channel=java.nio.channels.FileChannel.open(file,java.nio.file.StandardOpenOption.READ)){
                var header=java.nio.ByteBuffer.allocate(4);
                long offset=4L*(Math.floorMod(root.x,32)+32*Math.floorMod(root.z,32));
                while(header.hasRemaining())if(channel.read(header,offset+header.position())<=0)return RegionSlot.UNKNOWN;
                header.flip();return header.getInt()==0?RegionSlot.EMPTY_EXISTING_FILE:RegionSlot.PRESENT;
            }
        }catch(java.io.IOException|SecurityException unreadable){return RegionSlot.UNKNOWN;}
    }

    @Nullable private static AbyssScan beginAbyssScan(ServerLevel level,Target t,ChunkPos candidate){
        var file=level.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT)
                .resolve("region").resolve("r."+Math.floorDiv(candidate.x,32)+"."+Math.floorDiv(candidate.z,32)+".mca");
        try{
            var preflight=java.util.concurrent.CompletableFuture.supplyAsync(()->existingAbyssRegion(file,candidate),net.minecraft.Util.ioPool());
            return new AbyssScan(candidate,level.getGameTime(),file,preflight);
        }catch(RuntimeException unavailable){return null;}
    }

    /** Called by the existing survey job only after successful completion of its
     * first phase. Never dispatch native I/O after detachment or timeout. */
    static boolean advanceAbyssScan(ServerLevel level,Target t,AbyssScan request){
        if(request.detached||request.postPlanNative||!request.future().isDone())return false;
        var candidate=request.candidate;
        if(!surveyType(level,t)||!Wayfinding.surveyUsable(level,surveyId(t),candidate.toLong()))return false;
        var chunks=level.getChunkSource();
        if(chunks.getChunkNow(candidate.x,candidate.z)!=null)return false; // live root supersedes
        try{
            Object result=request.future().getNow(null);
            if(request.planningStarted){
                if(request.inputs==null||!request.inputs.current(level,t))return false;
                if(!request.postPlanPreflight){
                    if(!(result instanceof DetachedPlan plan))return false;
                    if(!plan.placementEligible()){request.unresolved=false;return false;}
                    if(plan.start()==null||!plan.start().isValid()||!plan.start().getChunkPos().equals(candidate))return false;
                    request.proposed=plan;
                    // Terrain could have become native/pending while detached work ran.
                    // Re-read the same file and native pending metadata before adopting.
                    var file=request.file;
                    request.future=java.util.concurrent.CompletableFuture.supplyAsync(
                            ()->existingAbyssRegion(file,candidate),net.minecraft.Util.ioPool());
                    request.postPlanPreflight=true;return true;
                }
                if(result!=RegionSlot.EMPTY_EXISTING_FILE&&result!=RegionSlot.MISSING_FILE)return false;
                if(!WayfindingRegionRead.Installed.class.isAssignableFrom(net.minecraft.world.level.chunk.storage.RegionFileStorage.class))return false;
                var witness=new WayfindingRegionRead.Absence(candidate,request.file);
                request.future=chunks.chunkScanner().scanChunk(candidate,witness);
                request.presence=witness;request.postPlanNative=true;return true;
            }
            if(request.nativeStarted){
                // Only the exact existing-file empty slot plus native pending-write
                // absence can authorize a detached preview. Never create a missing file.
                if(request.presence==null||!request.presence.provenAbsent())return false;
                if(!request.canPlanVirgin){request.unresolved=false;return false;}
                var inputs=DetachedSurveyInputs.capture(level,t,candidate);
                if(inputs==null)return false;
                request.future=java.util.concurrent.CompletableFuture.supplyAsync(inputs::plan,NATIVE_PLAN_WORKER);
                request.inputs=inputs;request.planningStarted=true;return true;
            }
            if(result==RegionSlot.EMPTY_EXISTING_FILE||result==RegionSlot.MISSING_FILE){
                if(!WayfindingRegionRead.Installed.class.isAssignableFrom(net.minecraft.world.level.chunk.storage.RegionFileStorage.class))return false;
                var witness=new WayfindingRegionRead.Absence(candidate,request.file);
                request.future=chunks.chunkScanner().scanChunk(candidate,witness);
                request.presence=witness;request.nativeStarted=true;return true;
            }
            if(result!=RegionSlot.PRESENT)return false;
            var scan=new CollectFields(
                    new FieldSelector(StringTag.TYPE,"Status"),new FieldSelector(IntTag.TYPE,"DataVersion"),
                    new FieldSelector(IntTag.TYPE,"xPos"),new FieldSelector(IntTag.TYPE,"zPos"),
                    new FieldSelector("structures","starts",CompoundTag.TYPE,t.structure().toString()));
            request.future=chunks.chunkScanner().scanChunk(candidate,scan);
            request.fields=scan;request.nativeStarted=true;return true;
        }catch(RuntimeException unreadableOrBusy){return false;}
    }

    @Nullable static Wayfinding.Result finishAbyssScan(ServerLevel level,Target t,BlockPos origin,AbyssScan scan){
        if(!scan.future().isDone())return null;
        var candidate=scan.candidate;
        if(!surveyType(level,t))return null;
        var chunks=level.getChunkSource();
        var loaded=chunks.getChunkNow(candidate.x,candidate.z);
        if(loaded!=null){
            scan.unresolved=true; // live FULL supersedes earlier disk absence
            var type=level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(t.structure());
            var start=type==null?null:loaded.getStartForStructure(type);
            if(type!=null&&(start==null||!start.isValid())){scan.unresolved=false;return null;}
            if(!Wayfinding.surveyUsable(level,surveyId(t),candidate.toLong()))return null;
            var lead=fromStart(level,t,start,origin);
            if(lead!=null&&(lead.status()==ENTRANCE||lead.surveyRoot()!=null&&lead.surveyRoot()==candidate.toLong())){
                scan.unresolved=false;return lead;}
            return null;
        }
        try{scan.future().getNow(null);}
        catch(java.util.concurrent.CompletionException|java.util.concurrent.CancellationException unreadable){return null;}
        if(!Wayfinding.surveyUsable(level,surveyId(t),candidate.toLong()))return null;
        if(scan.planningStarted){
            if(scan.inputs==null||!scan.inputs.current(level,t))return null;
            if(!scan.postPlanNative||scan.proposed==null||scan.presence==null||!scan.presence.provenAbsent())return null;
            var start=scan.proposed.start();
            // A rejected modern structure may represent unresolved native protection;
            // preserve UNKNOWN rather than extrapolating from an ungenerated root.
            if(start==null||!start.isValid()||!start.getChunkPos().equals(candidate)||!exactSurveyStart(level,t,start))return null;
            var surf=modernSurface(level,t,start);
            var v=fullVillagePieces(start)?exactLost(level,t,start):null;
            var historical=surf==null&&LegacySurveySites.handles(t.recipe())?LegacySurveySites.live(level,t.recipe(),start):null;
            var site=v!=null?v.entryFeet():surf!=null?surfaceArea(surf):historical!=null?historical:marinePieces(start)?((MarineAdaptivePiece)start.getPieces().get(0)).authoredBox().getCenter():start.getBoundingBox().getCenter();
            var center=start.getBoundingBox().getCenter();
            if(level.isOutsideBuildHeight(site)||level.isOutsideBuildHeight(center)
                    ||!level.getWorldBorder().isWithinBounds(site)||!level.getWorldBorder().isWithinBounds(center))return null;
            scan.unresolved=false;
            // A distant town's authored entrance is often outside the root chunk.
            // Only the planner's actual complete structure can name this point.
            var town=townPieces(start)?exactTown(level,t,start):null;
            return new Wayfinding.Result(AREA,level.dimension(),town==null?site:town.entryFeet(),"detached_structure_plan",candidate.toLong());
        }
        if(!scan.nativeStarted||scan.fields==null||!(scan.fields.getResult() instanceof CompoundTag saved)
                || !"minecraft:full".equals(saved.getString("Status"))
                || !saved.contains("DataVersion",Tag.TAG_INT)
                || saved.getInt("DataVersion")!=net.minecraft.SharedConstants.getCurrentVersion().getDataVersion().getVersion()
                || !saved.contains("xPos",Tag.TAG_INT) || !saved.contains("zPos",Tag.TAG_INT)
                || saved.getInt("xPos")!=candidate.x || saved.getInt("zPos")!=candidate.z)return null;
        var structures=saved.getCompound("structures");
        var starts=structures.getCompound("starts");
        // A selective projection cannot distinguish absent/malformed parent/target; UNKNOWN.
        if(!saved.contains("structures",Tag.TAG_COMPOUND)||!structures.contains("starts",Tag.TAG_COMPOUND)
                ||!starts.contains(t.structure().toString(),Tag.TAG_COMPOUND))return null;
        var start=starts.getCompound(t.structure().toString());
        if("INVALID".equals(start.getString("id"))){scan.unresolved=false;return null;}
        if(!t.structure().toString().equals(start.getString("id"))
                || !start.contains("ChunkX",Tag.TAG_INT) || !start.contains("ChunkZ",Tag.TAG_INT)
                || start.getInt("ChunkX")!=candidate.x || start.getInt("ChunkZ")!=candidate.z)return null;
        var children=start.getList("Children",Tag.TAG_COMPOUND);
        if(!children.isEmpty()&&"riftstrata:marine_adaptive".equals(children.getCompound(0).getString("id"))){
            if(!abyssSurvey(t)||!abyssType(level)||!MarineAdaptivePiece.completeStoredAbyss(candidate,start))return null;
            var root=MarineAdaptivePiece.decodeStored(candidate,children.getCompound(0)).orElse(null);
            if(root==null)return null;
            var box=root.authored();
            var at=box.getCenter();
            if(level.isOutsideBuildHeight(box.minY())||level.isOutsideBuildHeight(box.maxY())
                    ||level.isOutsideBuildHeight(root.upper())||!level.getWorldBorder().isWithinBounds(at))return null;
            scan.unresolved=false;
            return new Wayfinding.Result(AREA,level.dimension(),at,"stored_verified_site",candidate.toLong());
        }
        if(!children.isEmpty()&&"riftstrata:badlands_production_piece".equals(children.getCompound(0).getString("id"))){
            if(!currentTownType(level,t))return null;
            var town=BadlandsProductionTown.fromStored(candidate,start).filter(i->townInBounds(level,i)).orElse(null);
            if(town==null)return null;
            var site=new BlockPos(candidate.getMiddleBlockX(),64,candidate.getMiddleBlockZ());
            if(level.isOutsideBuildHeight(site)||!level.getWorldBorder().isWithinBounds(site))return null;
            scan.unresolved=false;
            return new Wayfinding.Result(AREA,level.dimension(),town.entryFeet(),"stored_verified_site",candidate.toLong());
        }
        if(!children.isEmpty()&&"riftstrata:lost_village_production_piece".equals(children.getCompound(0).getString("id"))){
            if(!lostSurvey(t)||!(level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(t.structure()) instanceof LostVillageProductionStructure))return null;
            var v=LostVillageProductionStructure.fromStored(candidate,start).filter(i->lostInBounds(level,i)).orElse(null);
            if(v==null)return null;scan.unresolved=false;
            return new Wayfinding.Result(AREA,level.dimension(),v.entryFeet(),"stored_verified_site",candidate.toLong());
        }
        if("ancient".equals(t.recipe())&&children.size()>=6&&children.size()<=7){
            var at=LegacyWaystation.stored(level,candidate,children);
            if(at==null)return null;scan.unresolved=false;
            return new Wayfinding.Result(AREA,level.dimension(),at,"stored_verified_site",candidate.toLong());
        }
        if(!children.isEmpty()&&"minecraft:jigsaw".equals(children.getCompound(0).getString("id"))&&LegacySurveySites.handles(t.recipe())){
            var at=LegacySurveySites.stored(level,t.recipe(),candidate,children);
            if(at==null||!level.getWorldBorder().isWithinBounds(at)||level.isOutsideBuildHeight(at))return null;
            scan.unresolved=false;return new Wayfinding.Result(AREA,level.dimension(),at,"stored_verified_site",candidate.toLong());
        }
        if(children.size()!=1)return null;
        var piece=children.getCompound(0);
        if("riftstrata:adaptive_surface_piece".equals(piece.getString("id"))){
            if(!currentSurfaceType(level,t))return null;
            var identity=AdaptiveSurfacePiece.storedIdentity(piece).filter(id->id.root().equals(candidate)
                    &&id(id.family().id).equals(t.structure())&&(modernFamily(t)==null||id.nativeFamily().equals(modernFamily(t)))).orElse(null);
            if(identity==null)return null;
            var context=net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext.fromLevel(level);
            if(AdaptiveSurfacePiece.readStored(context,candidate,identity.nativeFamily(),piece).isEmpty())return null;
            var site=new BlockPos(candidate.getMiddleBlockX(),64,candidate.getMiddleBlockZ());
            var center=PurpleComplexRoute.source(identity.nativeFamily(),identity.templateId())?identity.world(PurpleComplexRoute.AREA_MARK):CrimsonComplexRoute.source(identity.nativeFamily(),identity.templateId())?identity.world(CrimsonComplexRoute.AREA_MARK):MineNetworkRoute.source(identity.nativeFamily(),identity.templateId())?identity.world(MineNetworkRoute.AREA_MARK):RoyalCourtRoute.source(identity.nativeFamily(),identity.templateId())?identity.world(RoyalCourtRoute.AREA_MARK):identity.authoredBox().getCenter();
            if(level.isOutsideBuildHeight(site)||level.isOutsideBuildHeight(center)
                    ||!level.getWorldBorder().isWithinBounds(site)||!level.getWorldBorder().isWithinBounds(center))return null;
            scan.unresolved=false;
            return new Wayfinding.Result(AREA,level.dimension(),center,"stored_verified_site",candidate.toLong());
        }
        var element=piece.getCompound("pool_element");
        if(!"minecraft:jigsaw".equals(piece.getString("id"))
                ||!piece.contains("PosX",Tag.TAG_INT)||!piece.contains("PosY",Tag.TAG_INT)||!piece.contains("PosZ",Tag.TAG_INT))return null;
        BlockPos center;
        var site=new BlockPos(candidate.getMiddleBlockX(),64,candidate.getMiddleBlockZ());
        if(abyssSurvey(t)){
            if(!"NONE".equals(piece.getString("rotation"))||!canonicalAbyssElement(element))return null;
            int x=candidate.getMiddleBlockX()-15,z=candidate.getMiddleBlockZ()-14;
            int y=chunks.getGenerator().getSeaLevel()-48;
            if(piece.getInt("PosX")!=x||piece.getInt("PosY")!=y||piece.getInt("PosZ")!=z
                    ||!java.util.Arrays.equals(piece.getIntArray("BB"),new int[]{x,y,z,x+30,y+52,z+28}))return null;
            center=new BlockPos(site.getX(),y+26,site.getZ());
        }else{
            if(lostSurvey(t)&&!canonicalLostElement(element))return null;
            net.minecraft.world.level.block.Rotation turn;
            try{turn=net.minecraft.world.level.block.Rotation.valueOf(piece.getString("rotation"));}
            catch(IllegalArgumentException unknown){return null;}
            var pos=new BlockPos(piece.getInt("PosX"),piece.getInt("PosY"),piece.getInt("PosZ"));
            int[] bounds=piece.getIntArray("BB");
            if(lostSurvey(t)?!lostRootBounds(level,candidate,pos,turn,bounds)
                    :!legacyGenericIdentity(level,candidate,t,pos,turn,bounds,element,true))return null;
            center=new BlockPos(bounds[0]+(bounds[3]-bounds[0])/2,bounds[1]+(bounds[4]-bounds[1])/2,bounds[2]+(bounds[5]-bounds[2])/2);
        }
        if(level.isOutsideBuildHeight(site)||level.isOutsideBuildHeight(center)
                || !level.getWorldBorder().isWithinBounds(site))return null;
        scan.unresolved=false;
        return new Wayfinding.Result(AREA,level.dimension(),center,"stored_verified_site",candidate.toLong());
    }

    static boolean exactSaleEvidence(Target t,String evidence){
        return "generated_structure_area".equals(evidence)||"detached_corruption_plan".equals(evidence)
                ||"detached_structure_plan".equals(evidence)
                ||"stored_verified_site".equals(evidence)
                ||storedOnlySurvey(t)&&"stored_structure_site".equals(evidence);
    }

    static boolean genericSurvey(Target t){
        return surveyId(t)!=null && !storedOnlySurvey(t);
    }

    private static ChunkPos placementChunk(ServerLevel level,RandomSpreadStructurePlacement placement,BlockPos origin,int dx,int dz){
        int spacing=placement.spacing();
        int gx=Math.floorDiv(origin.getX()>>4,spacing)+dx;
        int gz=Math.floorDiv(origin.getZ()>>4,spacing)+dz;
        return placement.getPotentialStructureChunk(level.getSeed(),gx*spacing,gz*spacing);
    }

    /** Only reorder a wholly non-FULL ring. If any exact live root chunk can
     * be read now, keep the historical ring order and first live entrance.
     * Distance is the exact same midpoint used for every unloaded survey lead.
     * No region access, generation, or chunk request occurs here. */
    @Nullable static int[] genericSurveyRingOrder(ServerLevel level,Target t,BlockPos origin,int first,int last){
        if(!genericSurvey(t)||!((first==1&&last==8)||(first==9&&last==24)))return null;
        var set=level.registryAccess().registryOrThrow(Registries.STRUCTURE_SET).get(t.set());
        var structure=level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(t.structure());
        if(!(structure instanceof net.minecraft.world.level.levelgen.structure.structures.JigsawStructure)&&!currentSurfaceType(level,t)&&!currentTownType(level,t)
                ||set==null||set.structures().size()!=1||set.structures().get(0).structure().value()!=structure
                ||!(set.placement() instanceof RandomSpreadStructurePlacement placement))return null;
        var chunks=level.getChunkSource();
        int count=last-first+1;
        Integer[] order=new Integer[count];
        long[] distance=new long[count];
        for(int i=first;i<=last;i++){
            int[] offset=Wayfinding.ringOffset(i);
            var candidate=placementChunk(level,placement,origin,offset[0],offset[1]);
            if(chunks.getChunkNow(candidate.x,candidate.z)!=null)return null;
            order[i-first]=i;
            var site=new BlockPos(candidate.getMiddleBlockX(),64,candidate.getMiddleBlockZ());
            distance[i-first]=Wayfinding.horizontalDistance(origin,site);
        }
        java.util.Arrays.sort(order,java.util.Comparator.comparingLong((Integer i)->distance[i-first]).thenComparingInt(i->i));
        int[] result=new int[count];
        for(int i=0;i<count;i++)result[i]=order[i];
        return result;
    }

    @Nullable static Wayfinding.Result potential(ServerLevel level, Target t, BlockPos origin, int dx, int dz,
                                                  @Nullable Wayfinding.Result best,
                                                  java.util.function.Consumer<AbyssScan> defer) {
        int x, z;
        Structure structure = null;
        var structureRegistry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        var chunks = level.getChunkSource();
        if (t.set() != null) {
            if (!level.getServer().getWorldData().worldGenOptions().generateStructures()) return null;
            var set = level.registryAccess().registryOrThrow(Registries.STRUCTURE_SET).get(t.set());
            structure = structureRegistry.get(t.structure());
            if (structure == null || set == null || !(set.placement() instanceof RandomSpreadStructurePlacement placement)) return null;
            var candidate = placementChunk(level,placement,origin,dx,dz);
            x = candidate.getMiddleBlockX();
            z = candidate.getMiddleBlockZ();
            // Existing actual native FULL roots stay authoritative even if a new
            // datapack has changed prospective placement frequency/exclusion.
            var already=chunks.getChunkNow(candidate.x,candidate.z);
            if(already!=null){
                var start=already.getStartForStructure(structure);
                return start!=null&&start.isValid()&&level.getWorldBorder().isWithinBounds(start.getBoundingBox().getCenter())
                        ?fromStart(level,t,start,origin):null;
            }
            var survey=surveyId(t);
            if(survey!=null){
                var site=new BlockPos(x,64,z);
                if(!Wayfinding.withinRange(origin,site)||!level.getWorldBorder().isWithinBounds(site)
                        ||!surveyType(level,t)||!Wayfinding.surveyUsable(level,survey,candidate.toLong()))return null;
                if(genericSurvey(t)&&Wayfinding.skipGenericSurveyMetadata(best,origin,site))return null;
                var scan=beginAbyssScan(level,t,candidate);
                if(scan!=null){
                    // Inner 25 use the complete native set draw. Outer 24 remain disk-only for marine and village targets.
                    scan.canPlanVirgin=!storedOnlySurvey(t)||Math.max(Math.abs(dx),Math.abs(dz))<=2;
                    defer.accept(scan);
                }
                return null;
            }
            if(!placement.isStructureChunk(chunks.getGeneratorState(),candidate.x,candidate.z))return null;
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
        if (structure != null) {
            if (structure.biomes().contains(holder)) return lead(level,area,"placement_candidate");
            return null;
        }
        return holder.unwrapKey().filter(k -> k.location().getNamespace().equals("minecraft")
                && t.biomes().contains(k.location().getPath())).isPresent()
                ? lead(level,area,"biome_area") : null;
    }

    private static Wayfinding.Result lead(ServerLevel l, BlockPos position, String evidence) {
        return new Wayfinding.Result(AREA,l.dimension(),position,evidence);
    }
}
