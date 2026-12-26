package dev.riftstrata.world.reshape;

import java.util.*;
import java.util.function.Function;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.placement.*;

/**
 * Bounded, detached reservation of actual native starts. The same native
 * spacing, frequency, host and first-valid weighted member are used. The
 * supplied shape, not a favorable terrain profile, determines the relation.
 * No live chunks, world tickets, writes, or alternate seed selection.
 */
public final class NativeStructureProtection {
    private NativeStructureProtection(){}
    public enum Verdict { CLEAR, CONFLICT, UNKNOWN }
    public record Start(Verdict verdict,List<BoundingBox> boxes,boolean relocatedOcean) {
        public Start { boxes=List.copyOf(boxes); }
        public static Start empty(){return new Start(Verdict.CLEAR,List.of(),false);}
        public static Start unknown(){return new Start(Verdict.UNKNOWN,List.of(),false);}
    }
    public static List<StructureSet.StructureSelectionEntry> nativeMemberOrder(StructureSet set,long seed,ChunkPos root){
        var remaining=new ArrayList<>(set.structures());
        var order=new ArrayList<StructureSet.StructureSelectionEntry>();
        if(remaining.isEmpty()||remaining.size()>32)throw new IllegalArgumentException("native structure roster");
        if(remaining.size()==1){if(remaining.get(0).weight()<=0)throw new IllegalArgumentException("native weight");return List.copyOf(remaining);}
        int total=0;for(var e:remaining){int w=e.weight();if(w<=0||total>Integer.MAX_VALUE-w)throw new IllegalArgumentException("native weight");total+=w;}
        var draw=new WorldgenRandom(new LegacyRandomSource(0L));draw.setLargeFeatureSeed(seed,root.x,root.z);
        while(!remaining.isEmpty()){
            int selected=draw.nextInt(total),index=0;
            while((selected-=remaining.get(index).weight())>=0)index++;
            var e=remaining.remove(index);total-=e.weight();order.add(e);
        }
        return List.copyOf(order);
    }
    /** A directed higher-family plan may contain additional actual terrain
     * writes outside its logical piece boxes. Retain its precise reverse
     * relation for this traversal only; unknown never permits fallback. */
    public record DirectedStart(Verdict verdict,List<BoundingBox> logical,Function<BoundingBox,Verdict> reverse){
        public DirectedStart{
            logical=List.copyOf(logical);
            if(verdict==null||logical.size()>512||(verdict!=Verdict.CLEAR&&(!logical.isEmpty()||reverse!=null))
                    ||(verdict==Verdict.CLEAR&&(logical.isEmpty()!=(reverse==null))))throw new IllegalArgumentException("directed native start");
        }
        public static DirectedStart absent(){return new DirectedStart(Verdict.CLEAR,List.of(),null);}
        public static DirectedStart unknown(){return new DirectedStart(Verdict.UNKNOWN,List.of(),null);}
        public static DirectedStart admitted(List<BoundingBox> logical,Function<BoundingBox,Verdict> reverse){
            if(logical.isEmpty())throw new IllegalArgumentException("empty admitted source");
            return new DirectedStart(Verdict.CLEAR,logical,Objects.requireNonNull(reverse));
        }
    }
    @FunctionalInterface public interface DirectedProvider {
        DirectedStart plan(Structure member,Structure.GenerationContext context,ChunkGeneratorStructureState state);
    }
    private static final List<String> OVERWORLD_PRIORITY=List.of(
        "riftstrata:far_rift_gate","riftstrata:wild_badlands_settlement","riftstrata:abyss_trench",
        "riftstrata:ancient_waystations","riftstrata:corruption_rift","riftstrata:crimson_nest","riftstrata:expansion_mine",
        "riftstrata:long_night_villages","riftstrata:ancient_watchtowers","riftstrata:expansion_dungeons_ocean",
        "riftstrata:shallow_library","riftstrata:expansion_prison","riftstrata:full_ice_temple","riftstrata:shallow_ice_temple",
        "riftstrata:expansion_corrupt_altar","riftstrata:abandoned_farm","riftstrata:shallow_supply",
        "riftstrata:coastal_lighthouse","riftstrata:water_lift_station","riftstrata:abyss_large_wrecks","riftstrata:forest_hunting_camps");
    private static final List<String> FAR_RIFT_PRIORITY=List.of(
        "riftstrata:far_rift_relay","riftstrata:far_rift_suspended_village","riftstrata:far_rift_collapsed_palace",
        "riftstrata:far_rift_starlit_observatory","riftstrata:far_rift_whale_skeleton","riftstrata:far_rift_lost_shipyard");
    private static List<String> order(String set){return FAR_RIFT_PRIORITY.contains(set)?FAR_RIFT_PRIORITY:OVERWORLD_PRIORITY;}
    private static int rank(String set){return order(set).indexOf(set);}
    /** The exact current registered implementations are the sole owners of
     * prospective geometry. Unsupported replacements are UNKNOWN. */
    public static DirectedStart knownDirected(Structure member,Structure.GenerationContext context,ChunkGeneratorStructureState state){
        var key=context.registryAccess().registryOrThrow(Registries.STRUCTURE).getKey(member);
        if(key==null)return DirectedStart.unknown();
        String id=key.toString();
        if(id.equals("riftstrata:wild_badlands_settlement")&&member.getClass()==dev.riftstrata.world.badlands.BadlandsProductionTown.class){
            var plan=dev.riftstrata.world.badlands.BadlandsProductionTown.nativePlan(context,state);
            return switch(plan.verdict()){
                case CONFLICT -> DirectedStart.absent();
                case UNKNOWN -> DirectedStart.unknown();
                case CLEAR -> plan.instance().isPresent()?DirectedStart.admitted(plan.logicalBoxes(),plan.relation()):DirectedStart.unknown();
            };
        }
        if(id.equals("riftstrata:long_night/lost_village")&&member.getClass()==dev.riftstrata.world.lostvillage.LostVillageProductionStructure.class){
            var plan=dev.riftstrata.world.lostvillage.LostVillageProductionStructure.nativePlan(context,state);
            return switch(plan.verdict()){
                case CONFLICT -> DirectedStart.absent();
                case UNKNOWN -> DirectedStart.unknown();
                case CLEAR -> plan.instance().isPresent()?DirectedStart.admitted(plan.logicalBoxes(),plan.relation()):DirectedStart.unknown();
            };
        }
        if(id.equals("riftstrata:abyss_trench")&&member.getClass()==dev.riftstrata.world.abyss.AbyssTrench.class)
            return dev.riftstrata.world.abyss.AbyssTrench.nativePlan(context,state).directed(context);
        if(id.equals("riftstrata:expansion_sunken_palace")&&member.getClass()==dev.riftstrata.world.dungeon.SunkenPalaceStructure.class)
            return ((dev.riftstrata.world.dungeon.SunkenPalaceStructure)member).nativePlan(context,state).directed(context);
        if(id.equals("riftstrata:facility/shallow_supply")&&member.getClass()==dev.riftstrata.world.facilities.ShallowSupplyStructure.class)
            return ((dev.riftstrata.world.facilities.ShallowSupplyStructure)member).nativePlan(context,state).directed(context);
        if(id.equals("riftstrata:facility/coastal_lighthouse")&&member.getClass()==dev.riftstrata.world.facilities.CoastalLighthouseStructure.class)
            return ((dev.riftstrata.world.facilities.CoastalLighthouseStructure)member).nativePlan(context,state).directed(context);
        if(id.equals("riftstrata:facility/water_lift_station")&&member.getClass()==dev.riftstrata.world.facilities.WaterLiftStationStructure.class)
            return ((dev.riftstrata.world.facilities.WaterLiftStationStructure)member).nativePlan(context,state).directed(context);
        if(id.equals("riftstrata:abyss/large_wreck")&&member.getClass()==dev.riftstrata.world.abyss.LargeWreckStructure.class)
            return dev.riftstrata.world.abyss.LargeWreckStructure.nativePlan(context,state).directed(context);
        AdaptiveStockSurfaceStructure.Plan plan;
        if(member.getClass()==AdaptiveStockSurfaceStructure.class){
            var surface=(AdaptiveStockSurfaceStructure)member;String family=surface.nativeFamily();
            String expected=family.equals("far_rift_gate")?"riftstrata:far_rift_gate":"riftstrata:long_night/"+family;
            if(!Set.of("far_rift_gate","declining_village","cursed_village","lost_village","forest_hunting_camp").contains(family)
                    ||!expected.equals(id)||!surface.matchesFamily(family))return DirectedStart.unknown();
            plan=surface.nativePlan(context,state);
        }else if(id.equals("riftstrata:ancient_watchtower")&&member.getClass()==dev.riftstrata.world.ancient.AncientWatchtowerStructure.class){
            plan=((dev.riftstrata.world.ancient.AncientWatchtowerStructure)member).nativePlan(context,state);
        }else if(id.equals("riftstrata:facility/abandoned_farm")&&member.getClass()==dev.riftstrata.world.facilities.AbandonedFarmStructure.class){
            plan=((dev.riftstrata.world.facilities.AbandonedFarmStructure)member).nativePlan(context,state);
        }else if(id.equals("riftstrata:far_rift/sites/collapsed_palace")&&member.getClass()==dev.riftstrata.world.farrift.CollapsedPalaceStructure.class){
            plan=((dev.riftstrata.world.farrift.CollapsedPalaceStructure)member).nativePlan(context,state);
        }else if(id.equals("riftstrata:far_rift/sites/lost_shipyard")&&member.getClass()==dev.riftstrata.world.farrift.LostShipyardStructure.class){
            plan=((dev.riftstrata.world.farrift.LostShipyardStructure)member).nativePlan(context,state);
        }else if(id.equals("riftstrata:far_rift/sites/starlit_observatory")&&member.getClass()==dev.riftstrata.world.farrift.StarlitObservatoryStructure.class){
            plan=((dev.riftstrata.world.farrift.StarlitObservatoryStructure)member).nativePlan(context,state);
        }else if(id.equals("riftstrata:far_rift/sites/suspended_village")&&member.getClass()==dev.riftstrata.world.farrift.SuspendedVillageStructure.class){
            plan=((dev.riftstrata.world.farrift.SuspendedVillageStructure)member).nativePlan(context,state);
        }else if(id.equals("riftstrata:far_rift/sites/whale_skeleton")&&member.getClass()==dev.riftstrata.world.farrift.WhaleSkeletonStructure.class){
            plan=((dev.riftstrata.world.farrift.WhaleSkeletonStructure)member).nativePlan(context,state);
        }else if(id.equals("riftstrata:far_rift_relay")&&member.getClass()==dev.riftstrata.world.farrift.FarRiftRelay.class){
            plan=((dev.riftstrata.world.farrift.FarRiftRelay)member).nativePlan(context,state);
        }else if(id.equals("riftstrata:expansion_prison")&&member.getClass()==dev.riftstrata.world.dungeon.ShallowPrisonStructure.class){
            plan=((dev.riftstrata.world.dungeon.ShallowPrisonStructure)member).nativePlan(context,state);
        }else if(id.equals("riftstrata:expansion_corrupt_altar")&&member.getClass()==dev.riftstrata.world.dungeon.SurfaceCorruptAltarStructure.class){
            plan=((dev.riftstrata.world.dungeon.SurfaceCorruptAltarStructure)member).nativePlan(context,state);
        }else if(id.equals("riftstrata:shallow_library")&&member.getClass()==dev.riftstrata.world.dungeon.ShallowLibraryStructure.class){
            plan=((dev.riftstrata.world.dungeon.ShallowLibraryStructure)member).nativePlan(context,state);
        }else if(id.equals("riftstrata:expansion_mine")&&member.getClass()==dev.riftstrata.world.dungeon.CaveMineStructure.class){
            plan=((dev.riftstrata.world.dungeon.CaveMineStructure)member).nativePlan(context,state);
        }else if(id.equals("riftstrata:expansion_ice_temple")&&member.getClass()==dev.riftstrata.world.dungeon.FullIceTempleStructure.class){
            plan=((dev.riftstrata.world.dungeon.FullIceTempleStructure)member).nativePlan(context,state);
        }else if(id.equals("riftstrata:shallow_ice_temple")&&member.getClass()==dev.riftstrata.world.dungeon.MicroIceTempleStructure.class){
            plan=((dev.riftstrata.world.dungeon.MicroIceTempleStructure)member).nativePlan(context,state);
        }else if(id.equals("riftstrata:corruption_rift")&&member.getClass()==NativeCorruptionRifts.class){
            plan=((NativeCorruptionRifts)member).nativePlan(context,state);
        }else if(id.equals("riftstrata:crimson_nest")&&member.getClass()==dev.riftstrata.world.CrimsonNestStructure.class){
            plan=((dev.riftstrata.world.CrimsonNestStructure)member).nativePlan(context,state);
        }else if(id.equals("riftstrata:ancient_waystation")&&member.getClass()==dev.riftstrata.world.ancient.AncientWaystationStructure.class){
            plan=((dev.riftstrata.world.ancient.AncientWaystationStructure)member).nativePlan(context,state);
        }else return DirectedStart.unknown();
        return switch(plan.status()){
            case ABSENT -> DirectedStart.absent();
            case UNKNOWN -> DirectedStart.unknown();
            case COMPLETE -> DirectedStart.admitted(plan.logicalBoxes(),plan.protection()::relation);
        };
    }
    private static boolean otherworld(String set){return FAR_RIFT_PRIORITY.contains(set);}
    private record NativeStateEntry(long seed,java.lang.ref.WeakReference<Object> registry,
            java.lang.ref.WeakReference<Object> random,java.lang.ref.WeakReference<Object> biome,
            java.lang.ref.SoftReference<ChunkGeneratorStructureState> state){}
    private static final ArrayDeque<NativeStateEntry> DETACHED_STATES=new ArrayDeque<>(2);
    private static synchronized ChunkGeneratorStructureState detachedState(Structure.GenerationContext c){
        var registry=c.registryAccess().registryOrThrow(Registries.STRUCTURE_SET);
        var iter=DETACHED_STATES.iterator();
        while(iter.hasNext()){
            var entry=iter.next();var state=entry.state().get();
            if(state==null||entry.registry().get()==null||entry.random().get()==null||entry.biome().get()==null){iter.remove();continue;}
            if(entry.seed()==c.seed()&&entry.registry().get()==registry&&entry.random().get()==c.randomState()
                    &&entry.biome().get()==c.biomeSource())return state;
        }
        var fresh=ChunkGeneratorStructureState.createForNormal(c.randomState(),c.seed(),c.biomeSource(),registry.asLookup());
        // Native lazy placement maps are mutable during initial setup. Publish
        // only after the single locked initialization; ring futures are native.
        fresh.ensureStructuresGenerated();
        while(DETACHED_STATES.size()>=2)DETACHED_STATES.removeFirst();
        DETACHED_STATES.addLast(new NativeStateEntry(c.seed(),new java.lang.ref.WeakReference<>(registry),
                new java.lang.ref.WeakReference<>(c.randomState()),new java.lang.ref.WeakReference<>(c.biomeSource()),
                new java.lang.ref.SoftReference<>(fresh)));
        return fresh;
    }
    public static Survey begin(Structure.GenerationContext context){return new Survey(context);}
    public static Survey begin(Structure.GenerationContext context,ChunkGeneratorStructureState confined){return new Survey(context,confined);}
    public static final class Survey {
        private final Structure.GenerationContext c;
        private final ChunkGeneratorStructureState state;
        private record Key(ResourceLocation set,long root){}
        /**
         * One detached native admission tree, on its existing generation thread.
         * Nested lower-rank inspections have identical immutable seed/generator/
         * registry/height inputs and should not recompute the same stock starts.
         * No memo survives the admission, no live chunks or cross-thread access.
         */
        private static final ThreadLocal<Memo> ACTIVE=new ThreadLocal<>();
        private static final class Memo {
            final Structure.GenerationContext context;
            final ChunkGeneratorStructureState state;
            final Map<Key,Start> starts=new LinkedHashMap<>(64,.75f,true){
                @Override protected boolean removeEldestEntry(Map.Entry<Key,Start> e){return size()>256;}
            };
            final Map<Key,DirectedStart> directedStarts=new LinkedHashMap<>(16,.75f,true){
                @Override protected boolean removeEldestEntry(Map.Entry<Key,DirectedStart> e){return size()>16;}
            };
            Memo(Structure.GenerationContext c,ChunkGeneratorStructureState s){context=c;state=s;}
            boolean same(Structure.GenerationContext c,ChunkGeneratorStructureState s){
                return state==s&&context.seed()==c.seed()&&context.registryAccess()==c.registryAccess()
                    &&context.chunkGenerator()==c.chunkGenerator()&&context.biomeSource()==c.biomeSource()
                    &&context.randomState()==c.randomState()&&context.structureTemplateManager()==c.structureTemplateManager()
                    &&context.heightAccessor()==c.heightAccessor();
            }
        }
        private final Memo memo;
        private int nativeAttempts;
        private Survey(Structure.GenerationContext c){
            this(c,detachedState(c));
        }
        private Survey(Structure.GenerationContext c,ChunkGeneratorStructureState state){
            this.c=c;this.state=state;var active=ACTIVE.get();memo=active!=null&&active.same(c,state)?active:new Memo(c,state);
        }
        public ChunkGeneratorStructureState state(){return state;}
        /** Explicit stock only. A mod or an altered unknown type cannot
         * recursively be guessed into absence by this helper. */
        private Start stock(StructureSet set,ChunkPos root){
            try{
                for(var entry:nativeMemberOrder(set,state.getLevelSeed(),root)){
                    var key=entry.structure().unwrapKey();
                    var other=entry.structure().value();
                    if(key.isEmpty()||!key.get().location().getNamespace().equals("minecraft")
                        ||!other.getClass().getName().startsWith("net.minecraft.world.level.levelgen.structure.structures."))return Start.unknown();
                    if(++nativeAttempts>96)return Start.unknown();
                    var start=other.generate(c.registryAccess(),c.chunkGenerator(),c.biomeSource(),c.randomState(),
                            c.structureTemplateManager(),c.seed(),root,0,c.heightAccessor(),other.biomes()::contains);
                    if(!start.isValid())continue; // only failure permits native fallback
                    var boxes=start.getPieces().stream().map(StructurePiece::getBoundingBox).toList();
                    // Ocean ruins and shipwrecks are the exact stock native
                    // templates whose Y is changed by postProcess using live
                    // terrain. Their immutable native template XZ bounds are
                    // valid here, but the initial Y (ruins start at 90) is not.
                    String id=key.get().location().toString();
                    boolean ruin=(id.equals("minecraft:ocean_ruin_warm")||id.equals("minecraft:ocean_ruin_cold"))
                        &&other.getClass()==net.minecraft.world.level.levelgen.structure.structures.OceanRuinStructure.class;
                    boolean ship=(id.equals("minecraft:shipwreck")||id.equals("minecraft:shipwreck_beached"))
                        &&other.getClass()==net.minecraft.world.level.levelgen.structure.structures.ShipwreckStructure.class;
                    String cls=ruin?"net.minecraft.world.level.levelgen.structure.structures.OceanRuinPieces$OceanRuinPiece":
                        ship?"net.minecraft.world.level.levelgen.structure.structures.ShipwreckPieces$ShipwreckPiece":"";
                    boolean relocated=(ruin||ship)&&start.getPieces().stream().allMatch(piece->piece.getClass().getName().equals(cls));
                    return boxes.isEmpty()?Start.unknown():new Start(Verdict.CLEAR,boxes,relocated);
                }
                return Start.empty();
            }catch(RuntimeException unavailable){return Start.unknown();}
        }
        /** Explicit nearby roots only; native spread/stronghold positions are
         * the real source, with a bounded search even at mineshaft spacing 1. */
        private List<ChunkPos> roots(StructureSet set,BoundingBox bounds,int reach){
            if(reach<0||reach>16)throw new IllegalArgumentException("native reach");
            int loX=(bounds.minX()>>4)-reach,hiX=(bounds.maxX()>>4)+reach,
                loZ=(bounds.minZ()>>4)-reach,hiZ=(bounds.maxZ()>>4)+reach;
            var result=new ArrayList<ChunkPos>();
            var placement=set.placement();
            if(placement instanceof RandomSpreadStructurePlacement spread){
                int spacing=spread.spacing();if(spacing<=0)throw new IllegalArgumentException("native spacing");
                int x0=Math.floorDiv(loX,spacing),x1=Math.floorDiv(hiX,spacing),z0=Math.floorDiv(loZ,spacing),z1=Math.floorDiv(hiZ,spacing);
                if((long)(x1-x0+1)*(z1-z0+1)>4096)throw new IllegalArgumentException("native placement budget");
                for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++){
                    var root=spread.getPotentialStructureChunk(state.getLevelSeed(),x*spacing,z*spacing);
                    if(root.x>=loX&&root.x<=hiX&&root.z>=loZ&&root.z<=hiZ&&placement.isStructureChunk(state,root.x,root.z))result.add(root);
                }
            }else if(placement instanceof ConcentricRingsStructurePlacement rings){
                var positions=state.getRingPositionsFor(rings);if(positions==null)return null;
                for(var root:positions)if(root.x>=loX&&root.x<=hiX&&root.z>=loZ&&root.z<=hiZ&&placement.isStructureChunk(state,root.x,root.z))result.add(root);
            }else return null;
            return List.copyOf(result);
        }
        public Verdict checkStock(String id,BoundingBox search,int reach,Function<BoundingBox,Verdict> relation){
            return checkStock(id,search,reach,relation,false);
        }
        /** A marine writer must conservatively avoid the genuine exact
         * horizontal native template footprint of those two mobile stock
         * families: later native feature placement determines their final Y.
         * Ordinary stationary stock and other callers retain the exact 3D
         * detached relation. Never broaden a guessed/unsupported stock class. */
        public Verdict checkMarineStock(String id,BoundingBox search,int reach,Function<BoundingBox,Verdict> relation){
            return checkStock(id,search,reach,relation,id.equals("minecraft:ocean_ruins")||id.equals("minecraft:shipwrecks"));
        }
        private Verdict checkStock(String id,BoundingBox search,int reach,Function<BoundingBox,Verdict> relation,boolean mobileOcean){
            var key=new ResourceLocation(id);
            if(!key.getNamespace().equals("minecraft"))return Verdict.UNKNOWN;
            try{
                var set=c.registryAccess().registryOrThrow(Registries.STRUCTURE_SET).get(key);
                if(set==null)return Verdict.UNKNOWN;
                if(set.structures().stream().noneMatch(e->c.biomeSource().possibleBiomes().stream().anyMatch(e.structure().value().biomes()::contains)))
                    return Verdict.CLEAR;
                var roots=roots(set,search,reach);if(roots==null)return Verdict.UNKNOWN;
                for(var root:roots){
                    var k=new Key(key,root.toLong());var start=memo.starts.get(k);
                    if(start==null){start=stock(set,root);if(start.verdict()!=Verdict.UNKNOWN)memo.starts.put(k,start);}
                    if(start.verdict()!=Verdict.CLEAR)return start.verdict();
                    if(mobileOcean&&!start.boxes().isEmpty()&&!start.relocatedOcean())return Verdict.UNKNOWN;
                    for(var box:start.boxes()){
                        // Reservation only: no vertical piece extent or terrain
                        // write is expanded. Exact XZ catches all possible
                        // relocated authored/return/footing intersections.
                        var prospective=mobileOcean?new BoundingBox(box.minX(),c.heightAccessor().getMinBuildHeight(),box.minZ(),box.maxX(),c.heightAccessor().getMaxBuildHeight()-1,box.maxZ()):box;
                        var result=Objects.requireNonNull(relation.apply(prospective));
                        if(result!=Verdict.CLEAR)return result;
                    }
                }
                return Verdict.CLEAR;
            }catch(RuntimeException unavailable){return Verdict.UNKNOWN;}
        }
        /** Cache the actual first valid winner for this immutable detached
         * survey. Repeated same-root geometry alternatives re-use it, including
         * a terminal UNKNOWN. The relation is still evaluated on each caller. */
        private DirectedStart directed(StructureSet set,ChunkPos root,DirectedProvider provider){
            for(var entry:nativeMemberOrder(set,state.getLevelSeed(),root)){
                if(++nativeAttempts>96)return DirectedStart.unknown();
                var member=entry.structure().value();
                var context=new Structure.GenerationContext(c.registryAccess(),c.chunkGenerator(),c.biomeSource(),c.randomState(),
                        c.structureTemplateManager(),c.seed(),root,c.heightAccessor(),member.biomes()::contains);
                var plan=provider.plan(member,context,state);
                if(plan.verdict()!=Verdict.CLEAR||!plan.logical().isEmpty())return plan;
            }
            return DirectedStart.absent();
        }
        /** One-way actual ranked native admission, with two-way physical
         * protection of local authored writer extents. The provider must
         * prove the exact canonical registered member in the candidate context.
         * A failed real native member may permit the next weighted draw; an
         * undecidable provider must never become a fictitious absent start. */
        public Verdict checkDirected(String caller,String target,BoundingBox search,int reach,List<BoundingBox> ownLogical,
                Function<BoundingBox,Verdict> forward,DirectedProvider provider){
            int a=rank(caller),b=rank(target);
            if(a<0||b<0||ownLogical.isEmpty()||ownLogical.size()>512)return Verdict.UNKNOWN;
            if(otherworld(caller)!=otherworld(target))return Verdict.CLEAR;
            if(a==b)return Verdict.UNKNOWN;
            if(b>a)return Verdict.CLEAR; // lower families must avoid this caller
            if(target.equals("riftstrata:far_rift_gate"))reach=Math.max(reach,2);
            if(target.equals("riftstrata:expansion_dungeons_ocean"))reach=Math.max(reach,8);
            try{
                var set=c.registryAccess().registryOrThrow(Registries.STRUCTURE_SET).get(new ResourceLocation(target));
                if(set==null)return Verdict.UNKNOWN;
                if(set.structures().stream().noneMatch(e->c.biomeSource().possibleBiomes().stream().anyMatch(e.structure().value().biomes()::contains)))
                    return Verdict.CLEAR;
                var candidates=roots(set,search,reach);if(candidates==null)return Verdict.UNKNOWN;
                for(var root:candidates){
                    var key=new Key(new ResourceLocation(target),root.toLong());var plan=memo.directedStarts.get(key);
                    if(plan==null){
                        var previous=ACTIVE.get();ACTIVE.set(memo);
                        try{
                            // Do not computeIfAbsent: lower-ranked providers
                            // may insert other exact keys into the same memo.
                            plan=directed(set,root,provider);if(plan.verdict()!=Verdict.UNKNOWN)memo.directedStarts.put(key,plan);
                        }finally{
                            if(previous==null)ACTIVE.remove();else ACTIVE.set(previous);
                        }
                    }
                    if(plan.verdict()!=Verdict.CLEAR)return plan.verdict();
                    if(plan.logical().isEmpty())continue;
                    for(var box:plan.logical()){var hit=forward.apply(box);if(hit!=Verdict.CLEAR)return hit;}
                    for(var box:ownLogical){var hit=plan.reverse().apply(box);if(hit!=Verdict.CLEAR)return hit;}
                }
                return Verdict.CLEAR;
            }catch(RuntimeException unavailable){return Verdict.UNKNOWN;}
        }
        /**
         * Complete same-dimension higher-priority graph. Every custom native
         * source is constrained to the native +/-8 reference range, including
         * authored approach extensions. Check all earlier legal roots rather
         * than maintaining incomplete per-family lists. Exact predicted geometry
         * and reverse write relation decide actual conflict. A true UNKNOWN
         * cannot become clearance.
         */
        public Verdict checkHigher(String caller,BoundingBox search,List<BoundingBox> ownLogical,
                Function<BoundingBox,Verdict> relation){
            int n=rank(caller);if(n<0)return Verdict.UNKNOWN;
            var familyOrder=order(caller);
            for(int i=0;i<n;i++){
                var target=familyOrder.get(i);
                var verdict=checkDirected(caller,target,search,8,ownLogical,relation,NativeStructureProtection::knownDirected);
                if(verdict!=Verdict.CLEAR)return verdict;
            }
            return Verdict.CLEAR;
        }
        public Verdict checkStock(String id,BoundingBox exact,int reach){
            return checkStock(id,exact,reach,box->exact.intersects(box)?Verdict.CONFLICT:Verdict.CLEAR);
        }
    }
}
