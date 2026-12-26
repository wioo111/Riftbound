package dev.riftstrata.world.lostvillage;

import dev.riftstrata.world.badlands.BadlandsProductionPiece;
import dev.riftstrata.world.badlands.BadlandsAdaptiveApproach;
import dev.riftstrata.world.badlands.NativeFootingSampler;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.block.Blocks;
import dev.riftstrata.world.reshape.NativeStructureProtection;
import dev.riftstrata.world.reshape.NativeStructureProtection.Verdict;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/** Authored folk village owns its terraced topography. Normal native spacing and biome select roots;
 * surrounding height selects datum/approach, never a favorable seed or alternate root. */
public final class LostVillageProductionStructure extends Structure {
    public static final int VERSION=1,SIZE=144,GROUND=24;
    private static final Codec<LostVillageProductionStructure> CODEC=RecordCodecBuilder.create(i->i.group(
        settingsCodec(i)).apply(i,LostVillageProductionStructure::new));
    private static final DeferredRegister<StructureType<?>> TYPES=DeferredRegister.create(Registries.STRUCTURE_TYPE,"riftstrata");
    private static final RegistryObject<StructureType<LostVillageProductionStructure>> TYPE=TYPES.register("lost_village_production",()->()->CODEC);
    public LostVillageProductionStructure(StructureSettings s){super(s);}
    public static void register(IEventBus bus){TYPES.register(bus);}
    @Override public StructureType<?> type(){return TYPE.get();}

    public record Instance(ChunkPos root,BlockPos origin,Rotation rotation,int version,
                           int adaptiveApproachEnd,int adaptiveApproachMode,int adaptiveApproachEndX) {
        public Instance(ChunkPos root,BlockPos origin,Rotation rotation,int version){this(root,origin,rotation,version,GROUND,3,70);}
        public BlockPos world(BlockPos p){
            int x=p.getX(),z=p.getZ();
            return switch(rotation){
                case NONE -> origin.offset(x,p.getY(),z);
                case CLOCKWISE_90 -> origin.offset(143-z,p.getY(),x);
                case CLOCKWISE_180 -> origin.offset(143-x,p.getY(),143-z);
                case COUNTERCLOCKWISE_90 -> origin.offset(z,p.getY(),143-x);
            };
        }
        public BlockPos local(BlockPos p){
            int x=p.getX()-origin.getX(),y=p.getY()-origin.getY(),z=p.getZ()-origin.getZ();
            return switch(rotation){
                case NONE -> new BlockPos(x,y,z);
                case CLOCKWISE_90 -> new BlockPos(z,y,143-x);
                case CLOCKWISE_180 -> new BlockPos(143-x,y,143-z);
                case COUNTERCLOCKWISE_90 -> new BlockPos(143-z,y,x);
            };
        }
        public Vec3 world(Vec3 p){
            return switch(rotation){
                case NONE -> new Vec3(origin.getX()+p.x,origin.getY()+p.y,origin.getZ()+p.z);
                case CLOCKWISE_90 -> new Vec3(origin.getX()+144-p.z,origin.getY()+p.y,origin.getZ()+p.x);
                case CLOCKWISE_180 -> new Vec3(origin.getX()+144-p.x,origin.getY()+p.y,origin.getZ()+144-p.z);
                case COUNTERCLOCKWISE_90 -> new Vec3(origin.getX()+p.z,origin.getY()+p.y,origin.getZ()+144-p.x);
            };
        }
        public Vec3 local(Vec3 p){
            double x=p.x-origin.getX(),y=p.y-origin.getY(),z=p.z-origin.getZ();
            return switch(rotation){
                case NONE -> new Vec3(x,y,z);
                case CLOCKWISE_90 -> new Vec3(z,y,144-x);
                case CLOCKWISE_180 -> new Vec3(144-x,y,144-z);
                case COUNTERCLOCKWISE_90 -> new Vec3(144-z,y,x);
            };
        }
        public Direction world(Direction d){return rotation.rotate(d);}
        public AABB world(AABB b){
            Vec3 a=world(new Vec3(b.minX,b.minY,b.minZ)),z=world(new Vec3(b.maxX,b.maxY,b.maxZ));
            return new AABB(Math.min(a.x,z.x),Math.min(a.y,z.y),Math.min(a.z,z.z),Math.max(a.x,z.x),Math.max(a.y,z.y),Math.max(a.z,z.z));
        }
        public BoundingBox worldBox(int x,int y,int z,int dx,int dy,int dz){
            BlockPos a=world(new BlockPos(x,y,z)),b=world(new BlockPos(x+dx-1,y+dy-1,z+dz-1));
            return new BoundingBox(Math.min(a.getX(),b.getX()),a.getY(),Math.min(a.getZ(),b.getZ()),
                Math.max(a.getX(),b.getX()),b.getY(),Math.max(a.getZ(),b.getZ()));
        }
        public BlockPos entryFeet(){return world(new BlockPos(72,25,142));}
        public Vec3 entryPoint(){return world(new Vec3(72.5,25,142.5));}
        public Direction entryDirection(){return world(Direction.NORTH);}
        public boolean valid(){
            return version==VERSION&&origin.getX()==root.getMinBlockX()-64&&origin.getZ()==root.getMinBlockZ()-64
                &&adaptiveApproachMode>=1&&adaptiveApproachMode<=3&&adaptiveApproachEndX>=66&&adaptiveApproachEndX<=77
                &&adaptiveApproachEnd>=-394&&adaptiveApproachEnd<=374;
        }
        CompoundTag save(){
            var t=new CompoundTag();t.putInt("VillageVersion",version);t.putInt("VillageRootX",root.x);t.putInt("VillageRootZ",root.z);
            t.putLong("VillageOrigin",origin.asLong());t.putString("VillageTurn",rotation.name());
            t.putInt("VillageApproachEnd",adaptiveApproachEnd);t.putInt("VillageApproachMode",adaptiveApproachMode);t.putInt("VillageApproachEndX",adaptiveApproachEndX);return t;
        }
        static Optional<Instance> read(CompoundTag t){
            if(!t.contains("VillageVersion",Tag.TAG_INT)||!t.contains("VillageRootX",Tag.TAG_INT)||!t.contains("VillageRootZ",Tag.TAG_INT)
                ||!t.contains("VillageOrigin",Tag.TAG_LONG)||!t.contains("VillageTurn",Tag.TAG_STRING)
                ||!t.contains("VillageApproachEnd",Tag.TAG_INT)||!t.contains("VillageApproachMode",Tag.TAG_INT)||!t.contains("VillageApproachEndX",Tag.TAG_INT))return Optional.empty();
            try{
                var v=new Instance(new ChunkPos(t.getInt("VillageRootX"),t.getInt("VillageRootZ")),BlockPos.of(t.getLong("VillageOrigin")),
                    Rotation.valueOf(t.getString("VillageTurn")),t.getInt("VillageVersion"),t.getInt("VillageApproachEnd"),t.getInt("VillageApproachMode"),t.getInt("VillageApproachEndX"));
                return v.valid()?Optional.of(v):Optional.empty();
            }catch(IllegalArgumentException e){return Optional.empty();}
        }
    }
    /** Detached terrain-only design. No mutable level, chunk tickets, or resources outside this source. */
    private record Candidate(Instance instance,long score){}
    public static Optional<BlockPos> sourceMarker(String key){return Optional.ofNullable(LostVillageProductionSource.metadata().markers.get(key));}
    public static boolean hostEligible(GenerationContext c){
        int x=c.chunkPos().getMiddleBlockX(),z=c.chunkPos().getMiddleBlockZ();
        int y=c.chunkGenerator().getBaseHeight(x,z,Heightmap.Types.WORLD_SURFACE_WG,c.heightAccessor(),c.randomState());
        return c.validBiome().test(c.biomeSource().getNoiseBiome(net.minecraft.core.QuartPos.fromBlock(x),
            net.minecraft.core.QuartPos.fromBlock(y),net.minecraft.core.QuartPos.fromBlock(z),c.randomState().sampler()));
    }
    public static Optional<Instance> preview(GenerationContext c){
        return hostEligible(c)?candidates(c).stream().findFirst().map(Candidate::instance):Optional.empty();
    }
    private static boolean dryBank(NoiseColumn col,int top,BlockPos at,int min){
        for(int y=top;y>=min;y--){
            var state=col.getBlock(y);
            if(BadlandsProductionPiece.stable(state,at.atY(y)))return true;
            if(!state.getFluidState().isEmpty()||!(state.is(Blocks.SAND)||state.is(Blocks.RED_SAND)||state.is(Blocks.GRAVEL)))return false;
        }return false;
    }
    /** Per-admission primitive memo, shared only across this root's actual candidate relations.
     * No retained NoiseColumn, level or shared/global sampler; fixed caps fail back
     * to identical native reads, never to an assumed bearing or height. */
    private static final class TerrainMemo {
        private static final int HEIGHT_CAP=24_576,BEARING_CAP=32_768;
        private final GenerationContext c;
        private final Long2IntOpenHashMap heights=new Long2IntOpenHashMap();
        private final Long2IntOpenHashMap bearings=new Long2IntOpenHashMap();
        TerrainMemo(GenerationContext c){this.c=c;heights.defaultReturnValue(Integer.MIN_VALUE);bearings.defaultReturnValue(Integer.MIN_VALUE);}
        int height(int x,int z){
            if(c.chunkGenerator().getClass()!=NoiseBasedChunkGenerator.class)
                return c.chunkGenerator().getBaseHeight(x,z,Heightmap.Types.WORLD_SURFACE_WG,c.heightAccessor(),c.randomState());
            long key=ChunkPos.asLong(x,z);int h=heights.get(key);
            if(h==Integer.MIN_VALUE){
                h=c.chunkGenerator().getBaseHeight(x,z,Heightmap.Types.WORLD_SURFACE_WG,c.heightAccessor(),c.randomState());
                if(heights.size()<HEIGHT_CAP)heights.put(key,h);
            }
            return h;
        }
        OptionalInt sampledBearingBottom(BlockPos p,NativeFootingSampler sampler){
            if(sampler==null||!sampler.available())return OptionalInt.empty();
            long key=p.asLong();boolean packed=BlockPos.of(key).equals(p);
            int bottom=packed?bearings.get(key):Integer.MIN_VALUE;
            if(bottom!=Integer.MIN_VALUE)return OptionalInt.of(bottom);
            try{
                bottom=sampler.bearingBottom(p);
                if(packed&&bearings.size()<BEARING_CAP)bearings.put(key,bottom);
                return OptionalInt.of(bottom);
            }catch(RuntimeException unavailable){sampler.disable();return OptionalInt.empty();}
        }
    }
    private static List<Candidate> candidates(GenerationContext c){return candidates(c,new TerrainMemo(c));}
    private static List<Candidate> candidates(GenerationContext c,TerrainMemo terrain){
        final int lo=c.heightAccessor().getMinBuildHeight(),hi=c.heightAccessor().getMaxBuildHeight();
        if(hi-lo<72)return List.of();
        int bx=c.chunkPos().getMinBlockX()-64,bz=c.chunkPos().getMinBlockZ()-64;
        int[] h=new int[81];int k=0;
        for(int x=8;x<144;x+=16)for(int z=8;z<144;z+=16)
            h[k++]=terrain.height(bx+x,bz+z)-1;
        Arrays.sort(h);
        int base=Math.max(lo+4,Math.min(hi-68,h[h.length/2]-GROUND));
        BlockPos origin=new BlockPos(bx,base,bz);
        var options=new ArrayList<Candidate>(52);
        // Stable seed-dependent rotation ordering, never retry different native roots.
        int first=Math.floorMod(Long.hashCode(c.seed()^c.chunkPos().toLong()),4);
        for(int i=0;i<4;i++){
            Rotation r=Rotation.values()[(first+i)&3];
            var plain=new Instance(c.chunkPos(),origin,r,VERSION,GROUND,3,70);
            for(int x=66;x<=77;x++){
                if(x==69||x==70)continue; // ladder backing stays within the same native chunk
                BlockPos q=plain.world(new BlockPos(x-6,0,160));
                int top=terrain.height(q.getX(),q.getZ())-1;
                if(top<lo+1||top+3>=hi)continue;
                NoiseColumn col=c.chunkGenerator().getBaseColumn(q.getX(),q.getZ(),c.heightAccessor(),c.randomState());
                var state=col.getBlock(top);int mode,end;
                if(state.is(Blocks.WATER)&&col.getBlock(top+1).isAir()){
                    mode=2;end=top-base;
                }else if(dryBank(col,top,q,lo)&&col.getBlock(top+1).isAir()&&col.getBlock(top+2).isAir()){
                    mode=1;end=top-base;
                }else continue;
                var proposed=new Instance(c.chunkPos(),origin,r,VERSION,end,mode,x);
                if(!LostVillageApproach.fits(proposed,lo,hi))continue;
                long rank=Math.abs((long)end-GROUND)*16+Math.abs(x-70)+(mode==2?128:0);
                options.add(new Candidate(proposed,rank));
            }
            int exteriorZ=174;
            var outside=plain.world(new BlockPos(64,GROUND,exteriorZ));
            int landing=terrain.height(outside.getX(),outside.getZ());
            int fallback=Math.max(lo+4,Math.min(hi-6,landing))-base;
            var deck=new Instance(c.chunkPos(),origin,r,VERSION,fallback,3,70);
            if(LostVillageApproach.fits(deck,lo,hi))options.add(new Candidate(deck,10_000L+Math.abs((long)fallback-GROUND)));
        }
        options.sort(Comparator.comparingLong(Candidate::score));return List.copyOf(options);
    }
    /** Protected stock starts are compared to the actual intended local columns and route,
     * not a generous phantom building box. The same confined native state is shared by nested callers. */
    public record NativePlan(Verdict verdict,Optional<Instance> instance,List<BoundingBox> logicalBoxes,
                             java.util.function.Function<BoundingBox,Verdict> relation){}
    public static NativePlan nativePlan(GenerationContext c,ChunkGeneratorStructureState confined){
        if(!hostEligible(c))return new NativePlan(Verdict.CONFLICT,Optional.empty(),List.of(),q->Verdict.CLEAR);
        var terrain=new TerrainMemo(c);
        var alternatives=candidates(c,terrain);
        if(alternatives.isEmpty())return new NativePlan(Verdict.UNKNOWN,Optional.empty(),List.of(),q->Verdict.UNKNOWN);
        var survey=confined==null?NativeStructureProtection.begin(c):NativeStructureProtection.begin(c,confined);
        var excludedRotations=EnumSet.noneOf(Rotation.class);
        int min=c.heightAccessor().getMinBuildHeight(),max=c.heightAccessor().getMaxBuildHeight()-1;
        for(var option:alternatives){
            var i=option.instance();if(excludedRotations.contains(i.rotation()))continue;
            Relation relation;
            try{relation=new Relation(c,i,terrain);}catch(RuntimeException invalid){return new NativePlan(Verdict.UNKNOWN,Optional.empty(),List.of(),q->Verdict.UNKNOWN);}
            BoundingBox search=new BoundingBox(i.origin().getX()-32,min,i.origin().getZ()-32,
                i.origin().getX()+175,max,i.origin().getZ()+175);
            Verdict result=Verdict.CLEAR;
            for(String family:List.of("villages","pillager_outposts","ruined_portals","mineshafts","strongholds",
                "desert_pyramids","jungle_temples","swamp_huts","igloos","trail_ruins","ancient_cities","woodland_mansions",
                "ocean_monuments","shipwrecks","ocean_ruins","buried_treasures")){
                result=survey.checkStock("minecraft:"+family,search,8,relation::apply);
                if(result!=Verdict.CLEAR)break;
            }
            var boxes=new ArrayList<BoundingBox>(83);
            for(int n=0;n<(i.adaptiveApproachMode()==3?83:82);n++)boxes.add(LostVillageProductionPiece.bounds(i,n));
            if(result==Verdict.CLEAR)result=survey.checkDirected("riftstrata:long_night_villages","riftstrata:far_rift_gate",
                search,2,boxes,relation::apply,NativeStructureProtection::knownDirected);
            if(result==Verdict.CLEAR)for(String target:List.of("wild_badlands_settlement","abyss_trench","ancient_waystations","corruption_rift","crimson_nest","expansion_mine")){
                result=survey.checkDirected("riftstrata:long_night_villages","riftstrata:"+target,search,8,boxes,relation::apply,NativeStructureProtection::knownDirected);
                if(result!=Verdict.CLEAR)break;
            }
            // Only a definite actual overlap permits a different geometry at this SAME native root.
            // Uncertain source/stock metadata never manufactures a successful alternate.
            if(result==Verdict.UNKNOWN)return new NativePlan(result,Optional.empty(),List.of(),q->Verdict.UNKNOWN);
            if(result==Verdict.CONFLICT){if(relation.coreConflict)excludedRotations.add(i.rotation());continue;}
            return new NativePlan(Verdict.CLEAR,Optional.of(i),List.copyOf(boxes),relation::apply);
        }
        return new NativePlan(Verdict.CONFLICT,Optional.empty(),List.of(),q->Verdict.CLEAR);
    }
    public static Optional<Instance> nativeAdmission(GenerationContext c){return nativePlan(c,null).instance();}
    public static Optional<Instance> nativeAdmission(GenerationContext c,ChunkGeneratorStructureState confined){return nativePlan(c,confined).instance();}
    private static final class Relation {
        final GenerationContext c;final Instance i;final TerrainMemo terrain;
        final List<ApproachWitness> approach;boolean coreConflict;
        private record ApproachWitness(BlockPos world,boolean foundation){}
        Relation(GenerationContext c,Instance i,TerrainMemo terrain){
            this.c=c;this.i=i;this.terrain=terrain;
            approach=LostVillageApproach.plan(i).cells().stream().map(row->new ApproachWitness(i.world(row.local()),row.foundation())).toList();
        }
        Verdict apply(BoundingBox box){
            // Each invocation owns and closes its native interpolation objects. A
            // returned relation retains only bounded primitive terrain memo values.
            try(var sampler=NativeFootingSampler.open(c).orElse(null)){
                // Exact approach cell and potential foundation interval after shared noise-column contact.
                for(var row:approach){
                    var p=row.world();
                    if(box.isInside(p))return Verdict.CONFLICT;
                    if(row.foundation()&&p.getX()>=box.minX()&&p.getX()<=box.maxX()&&p.getZ()>=box.minZ()&&p.getZ()<=box.maxZ()
                        &&box.maxY()<p.getY()&&bearingTouches(p,box,sampler))return Verdict.CONFLICT;
                }
                var o=i.origin();int x0=Math.max(o.getX(),box.minX()),x1=Math.min(o.getX()+143,box.maxX());
                int z0=Math.max(o.getZ(),box.minZ()),z1=Math.min(o.getZ()+143,box.maxZ());
                for(int wx=x0;wx<=x1;wx++)for(int wz=z0;wz<=z1;wz++){
                    var l=i.local(new BlockPos(wx,o.getY(),wz));int x=l.getX(),z=l.getZ();
                    int high=LostVillageProductionSource.metadata().upper(x,z),low=LostVillageProductionSource.metadata().lower(x,z);
                    if(high==255)continue;
                    if(low>high||high>=64)return Verdict.UNKNOWN;
                    int lower=o.getY()+low,upper=o.getY()+high+3;
                    if(box.maxY()>=lower){
                        if(box.minY()<=upper){coreConflict=true;return Verdict.CONFLICT;}
                        int natural=terrain.height(wx,wz);
                        if(box.minY()<=natural){coreConflict=true;return Verdict.CONFLICT;}
                    }else if(bearingTouches(new BlockPos(wx,lower,wz),box,sampler)){coreConflict=true;return Verdict.CONFLICT;}
                }
                return Verdict.CLEAR;
            }catch(Exception invalid){return Verdict.UNKNOWN;}
        }
        boolean bearingTouches(BlockPos p,BoundingBox box,NativeFootingSampler sampler){
            int min=c.heightAccessor().getMinBuildHeight();
            var sampled=terrain.sampledBearingBottom(p,sampler);
            if(sampled.isPresent()){
                if(p.getX()<box.minX()||p.getX()>box.maxX()||p.getZ()<box.minZ()||p.getZ()>box.maxZ())return false;
                // Include the first stable contact: the original checks box
                // membership BEFORE evaluating that cell's stability.
                int guardedBottom=Math.max(min,sampled.getAsInt()-1);
                return Math.max(guardedBottom,box.minY())<=Math.min(p.getY()-1,box.maxY());
            }
            // Unsupported, disabled or failed sampler: exact historical short
            // circuit, including protected cells before deeper state reads. Do
            // not compute/cache a full fallback bottom: a later native error
            // must not replace an earlier definite protected-cell conflict.
            var col=c.chunkGenerator().getBaseColumn(p.getX(),p.getZ(),c.heightAccessor(),c.randomState());
            for(int y=p.getY()-1;y>=min;y--){
                var q=p.atY(y);if(box.isInside(q))return true;
                if(BadlandsProductionPiece.stable(col.getBlock(y),q))return false;
            }
            return false;
        }
    }
    @Override protected Optional<GenerationStub> findGenerationPoint(GenerationContext c){
        var result=nativeAdmission(c);if(result.isEmpty())return Optional.empty();
        var i=result.get();var builder=new StructurePiecesBuilder();
        for(int n=0;n<(i.adaptiveApproachMode()==3?83:82);n++)builder.addPiece(new LostVillageProductionPiece(i,n));
        // Native Structure.generate performs the original biome host test on this actual root datum.
        int x=c.chunkPos().getMiddleBlockX(),z=c.chunkPos().getMiddleBlockZ();
        int y=c.chunkGenerator().getBaseHeight(x,z,Heightmap.Types.WORLD_SURFACE_WG,c.heightAccessor(),c.randomState());
        return Optional.of(new GenerationStub(new BlockPos(x,y,z),Either.right(builder)));
    }
    public static Optional<Instance> loadedInstance(net.minecraft.server.level.ServerLevel level,net.minecraft.world.level.chunk.LevelChunk chunk){
        return LostVillageProductionWitness.loadedInstance(level,chunk);
    }
    public static Optional<Instance> loadedFinalInstance(net.minecraft.server.level.ServerLevel level,net.minecraft.world.level.chunk.LevelChunk chunk){return loadedInstance(level,chunk);}
    public static Optional<Instance> fromStart(StructureStart start){
        if(start==null||!start.isValid()||!(start.getStructure() instanceof LostVillageProductionStructure))return Optional.empty();
        var children=start.getPieces();if(children.isEmpty()||!(children.get(0) instanceof LostVillageProductionPiece first))return Optional.empty();
        var i=first.instance();if(i==null||!i.valid()||!i.root().equals(start.getChunkPos()))return Optional.empty();
        if(children.size()!=(i.adaptiveApproachMode()==3?83:82))return Optional.empty();
        for(int n=0;n<children.size();n++){
            if(!(children.get(n) instanceof LostVillageProductionPiece p)||p.order()!=n||!i.equals(p.instance())||!p.canonicalBounds())return Optional.empty();
        }
        return Optional.of(i);
    }
    public static Optional<Instance> fromStored(ChunkPos root,CompoundTag tag){
        if(!tag.contains("Children",Tag.TAG_LIST))return Optional.empty();
        var rows=tag.getList("Children",Tag.TAG_COMPOUND);if(rows.isEmpty())return Optional.empty();
        var base=Instance.read(rows.getCompound(0));if(base.isEmpty())return base;var i=base.get();
        if(!i.root().equals(root)||rows.size()!=(i.adaptiveApproachMode()==3?83:82))return Optional.empty();
        for(int n=0;n<rows.size();n++){
            var row=rows.getCompound(n);
            if(!row.getString("id").equals("riftstrata:lost_village_production_piece")||!row.contains("VillagePart",Tag.TAG_INT)
                ||row.getInt("VillagePart")!=n||!Instance.read(row).filter(i::equals).isPresent()
                ||!Arrays.equals(row.getIntArray("BB"),LostVillageProductionPiece.boundsArray(i,n)))return Optional.empty();
        }
        return base;
    }
}
