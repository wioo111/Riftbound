package dev.riftstrata.world.badlands;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.*;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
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
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/** Authored town owns its topography. Normal native spacing and biome select roots;
 * surrounding height selects datum/approach, never a favorable seed or alternate root. */
public final class BadlandsProductionTown extends Structure {
    public static final int VERSION=2,SIZE=224,GROUND=34;
    private static final Codec<BadlandsProductionTown> CODEC=RecordCodecBuilder.create(i->i.group(
        settingsCodec(i)).apply(i,BadlandsProductionTown::new));
    private static final DeferredRegister<StructureType<?>> TYPES=DeferredRegister.create(Registries.STRUCTURE_TYPE,"riftstrata");
    private static final RegistryObject<StructureType<BadlandsProductionTown>> TYPE=TYPES.register("badlands_production_town",()->()->CODEC);
    public BadlandsProductionTown(StructureSettings s){super(s);}
    public static void register(IEventBus bus){TYPES.register(bus);}
    @Override public StructureType<?> type(){return TYPE.get();}

    public record Instance(ChunkPos root,BlockPos origin,Rotation rotation,int version,
                           int adaptiveApproachEnd,int adaptiveApproachMode,int adaptiveApproachEndX) {
        public Instance(ChunkPos root,BlockPos origin,Rotation rotation,int version){this(root,origin,rotation,version,GROUND,rotation==Rotation.NONE||rotation==Rotation.COUNTERCLOCKWISE_90?3:4,70);}
        public BlockPos world(BlockPos p){
            int x=p.getX(),z=p.getZ();
            return switch(rotation){
                case NONE -> origin.offset(x,p.getY(),z);
                case CLOCKWISE_90 -> origin.offset(223-z,p.getY(),x);
                case CLOCKWISE_180 -> origin.offset(223-x,p.getY(),223-z);
                case COUNTERCLOCKWISE_90 -> origin.offset(z,p.getY(),223-x);
            };
        }
        public BlockPos local(BlockPos p){
            int x=p.getX()-origin.getX(),y=p.getY()-origin.getY(),z=p.getZ()-origin.getZ();
            return switch(rotation){
                case NONE -> new BlockPos(x,y,z);
                case CLOCKWISE_90 -> new BlockPos(z,y,223-x);
                case CLOCKWISE_180 -> new BlockPos(223-x,y,223-z);
                case COUNTERCLOCKWISE_90 -> new BlockPos(223-z,y,x);
            };
        }
        public Vec3 world(Vec3 p){
            return switch(rotation){
                case NONE -> new Vec3(origin.getX()+p.x,origin.getY()+p.y,origin.getZ()+p.z);
                case CLOCKWISE_90 -> new Vec3(origin.getX()+224-p.z,origin.getY()+p.y,origin.getZ()+p.x);
                case CLOCKWISE_180 -> new Vec3(origin.getX()+224-p.x,origin.getY()+p.y,origin.getZ()+224-p.z);
                case COUNTERCLOCKWISE_90 -> new Vec3(origin.getX()+p.z,origin.getY()+p.y,origin.getZ()+224-p.x);
            };
        }
        public Vec3 local(Vec3 p){
            double x=p.x-origin.getX(),y=p.y-origin.getY(),z=p.z-origin.getZ();
            return switch(rotation){
                case NONE -> new Vec3(x,y,z);
                case CLOCKWISE_90 -> new Vec3(z,y,224-x);
                case CLOCKWISE_180 -> new Vec3(224-x,y,224-z);
                case COUNTERCLOCKWISE_90 -> new Vec3(224-z,y,x);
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
        public BlockPos entryFeet(){return world(new BlockPos(91,35,198));}
        public Vec3 entryPoint(){return world(new Vec3(91.5,35,198.5));}
        public Direction entryDirection(){return world(Direction.NORTH);}
        public boolean valid(){
            return version==VERSION&&origin.getX()==root.getMinBlockX()-112&&origin.getZ()==root.getMinBlockZ()-112
                &&adaptiveApproachMode>=1&&adaptiveApproachMode<=4&&adaptiveApproachEndX>=66&&adaptiveApproachEndX<=77
                &&adaptiveApproachEnd>=-384&&adaptiveApproachEnd<=384
                &&(adaptiveApproachMode!=3||rotation==Rotation.NONE||rotation==Rotation.COUNTERCLOCKWISE_90)
                &&(adaptiveApproachMode!=4||rotation==Rotation.CLOCKWISE_90||rotation==Rotation.CLOCKWISE_180);
        }
        public CompoundTag save(){
            var t=new CompoundTag();t.putInt("TownVersion",version);t.putInt("TownRootX",root.x);t.putInt("TownRootZ",root.z);
            t.putLong("TownOrigin",origin.asLong());t.putString("TownTurn",rotation.name());
            t.putInt("TownApproachEnd",adaptiveApproachEnd);t.putInt("TownApproachMode",adaptiveApproachMode);t.putInt("TownApproachEndX",adaptiveApproachEndX);return t;
        }
        static Optional<Instance> read(CompoundTag t){
            if(!t.contains("TownVersion",Tag.TAG_INT)||!t.contains("TownRootX",Tag.TAG_INT)||!t.contains("TownRootZ",Tag.TAG_INT)
                ||!t.contains("TownOrigin",Tag.TAG_LONG)||!t.contains("TownTurn",Tag.TAG_STRING)
                ||!t.contains("TownApproachEnd",Tag.TAG_INT)||!t.contains("TownApproachMode",Tag.TAG_INT)||!t.contains("TownApproachEndX",Tag.TAG_INT))return Optional.empty();
            try{
                var v=new Instance(new ChunkPos(t.getInt("TownRootX"),t.getInt("TownRootZ")),BlockPos.of(t.getLong("TownOrigin")),
                    Rotation.valueOf(t.getString("TownTurn")),t.getInt("TownVersion"),t.getInt("TownApproachEnd"),t.getInt("TownApproachMode"),t.getInt("TownApproachEndX"));
                return v.valid()?Optional.of(v):Optional.empty();
            }catch(IllegalArgumentException e){return Optional.empty();}
        }
    }
    /** Detached terrain-only design. No mutable level, chunk tickets, or resources outside this source. */
    private record Candidate(Instance instance,long score){}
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
    /** Per-admission detached terrain memo. No persistent world reference or
     * raw column retention. Identical candidate geometry can query the same
     * column from many stock pieces and same-root approach alternatives. */
    private static final class TerrainMemo {
        private final GenerationContext c;
        private final Long2IntOpenHashMap heights=new Long2IntOpenHashMap();
        private final Long2IntOpenHashMap lowestBearing=new Long2IntOpenHashMap();
        TerrainMemo(GenerationContext c){this.c=c;heights.defaultReturnValue(Integer.MIN_VALUE);lowestBearing.defaultReturnValue(Integer.MIN_VALUE);}
        int height(int x,int z){
            long key=ChunkPos.asLong(x,z);int h=heights.get(key);
            if(h==Integer.MIN_VALUE){h=c.chunkGenerator().getBaseHeight(x,z,Heightmap.Types.WORLD_SURFACE_WG,c.heightAccessor(),c.randomState());heights.put(key,h);}
            return h;
        }
        int bearingBottom(BlockPos p,NativeFootingSampler sampler){
            long key=p.asLong();int bottom=lowestBearing.get(key);if(bottom!=Integer.MIN_VALUE)return bottom;
            if(sampler!=null&&sampler.available()){
                try{bottom=sampler.bearingBottom(p);lowestBearing.put(key,bottom);return bottom;}
                catch(RuntimeException unavailable){sampler.disable();/* Exact original native fallback. */}
            }
            var col=c.chunkGenerator().getBaseColumn(p.getX(),p.getZ(),c.heightAccessor(),c.randomState());
            bottom=c.heightAccessor().getMinBuildHeight();
            for(int y=p.getY()-1;y>=bottom;y--)if(BadlandsProductionPiece.stable(col.getBlock(y),p.atY(y))){bottom=y+1;break;}
            lowestBearing.put(key,bottom);return bottom;
        }
    }
    private static List<Candidate> candidates(GenerationContext c){return candidates(c,new TerrainMemo(c));}
    private static List<Candidate> candidates(GenerationContext c,TerrainMemo terrain){
        final int lo=c.heightAccessor().getMinBuildHeight(),hi=c.heightAccessor().getMaxBuildHeight();
        if(hi-lo<120)return List.of();
        int bx=c.chunkPos().getMinBlockX()-112,bz=c.chunkPos().getMinBlockZ()-112;
        int[] h=new int[196];int k=0;
        for(int x=8;x<224;x+=16)for(int z=8;z<224;z+=16)
            h[k++]=terrain.height(bx+x,bz+z)-1;
        Arrays.sort(h);
        int base=Math.max(lo+4,Math.min(hi-116,h[h.length/2]-GROUND));
        BlockPos origin=new BlockPos(bx,base,bz);
        var options=new ArrayList<Candidate>(52);
        // Stable seed-dependent rotation ordering, never retry different native roots.
        int first=Math.floorMod(Long.hashCode(c.seed()^c.chunkPos().toLong()),4);
        for(int i=0;i<4;i++){
            Rotation r=Rotation.values()[(first+i)&3];
            boolean positive=r==Rotation.NONE||r==Rotation.COUNTERCLOCKWISE_90;
            var plain=new Instance(c.chunkPos(),origin,r,VERSION,GROUND,positive?3:4,70);
            for(int x=66;x<=77;x++){
                BlockPos q=plain.world(new BlockPos(x,0,240));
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
                if(!BadlandsAdaptiveApproach.fits(proposed,lo,hi))continue;
                long rank=Math.abs((long)end-GROUND)*16+Math.abs(x-70)+(mode==2?128:0);
                options.add(new Candidate(proposed,rank));
            }
            int exteriorZ=positive?254:238;
            var outside=plain.world(new BlockPos(70,GROUND,exteriorZ));
            int landing=terrain.height(outside.getX(),outside.getZ());
            int fallback=Math.max(lo+4,Math.min(hi-6,landing))-base;
            var deck=new Instance(c.chunkPos(),origin,r,VERSION,fallback,positive?3:4,70);
            if(BadlandsAdaptiveApproach.fits(deck,lo,hi))options.add(new Candidate(deck,10_000L+Math.abs((long)fallback-GROUND)));
        }
        options.sort(Comparator.comparingLong(Candidate::score));return List.copyOf(options);
    }
    /** Protected stock starts are compared to the actual intended local columns and route,
     * not a generous phantom building box. The same confined native state is shared by nested callers. */
    public record NativePlan(Verdict verdict,Optional<Instance> instance,List<BoundingBox> logicalBoxes,
                             java.util.function.Function<BoundingBox,Verdict> relation){}
    public static NativePlan nativePlan(GenerationContext c,ChunkGeneratorStructureState confined){
        if(!hostEligible(c))return new NativePlan(Verdict.CONFLICT,Optional.empty(),List.of(),q->Verdict.CLEAR);
        var terrain=new TerrainMemo(c);var alternatives=candidates(c,terrain);
        if(alternatives.isEmpty())return new NativePlan(Verdict.UNKNOWN,Optional.empty(),List.of(),q->Verdict.UNKNOWN);
        var survey=confined==null?NativeStructureProtection.begin(c):NativeStructureProtection.begin(c,confined);
        var excludedRotations=EnumSet.noneOf(Rotation.class);
        int min=c.heightAccessor().getMinBuildHeight(),max=c.heightAccessor().getMaxBuildHeight()-1;
        for(var option:alternatives){
            var i=option.instance();if(excludedRotations.contains(i.rotation()))continue;
            Relation relation;
            try{relation=new Relation(c,i,terrain);}catch(RuntimeException invalid){return new NativePlan(Verdict.UNKNOWN,Optional.empty(),List.of(),q->Verdict.UNKNOWN);}
            BoundingBox search=new BoundingBox(i.origin().getX()-32,min,i.origin().getZ()-32,
                i.origin().getX()+255,max,i.origin().getZ()+255);
            Verdict result=Verdict.CLEAR;
            for(String family:List.of("villages","pillager_outposts","ruined_portals","mineshafts","strongholds",
                "desert_pyramids","jungle_temples","swamp_huts","igloos","trail_ruins","ancient_cities","woodland_mansions",
                "ocean_monuments","shipwrecks","ocean_ruins","buried_treasures")){
                result=survey.checkStock("minecraft:"+family,search,8,relation::apply);
                if(result!=Verdict.CLEAR)break;
            }
            var boxes=new ArrayList<BoundingBox>(129);
            for(int n=0;n<(i.adaptiveApproachMode()==3?129:128);n++)boxes.add(BadlandsProductionPiece.bounds(i,n));
            if(result==Verdict.CLEAR)result=survey.checkDirected("riftstrata:wild_badlands_settlement","riftstrata:far_rift_gate",
                search,2,boxes,relation::apply,NativeStructureProtection::knownDirected);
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
        final GenerationContext c;final Instance i;
        final TerrainMemo terrain;
        final List<ApproachWitness> approach;boolean coreConflict;
        private record ApproachWitness(BlockPos world,boolean foundation){}
        Relation(GenerationContext c,Instance i,TerrainMemo terrain){
            this.c=c;this.i=i;this.terrain=terrain;
            approach=BadlandsAdaptiveApproach.plan(i).cells().stream().map(row->new ApproachWitness(i.world(row.local()),row.foundation())).toList();
        }
        Verdict apply(BoundingBox box){
            try(var sampler=NativeFootingSampler.open(c).orElse(null)){
                // Exact approach cell and potential foundation interval after shared noise-column contact.
                for(var row:approach){
                    var p=row.world();
                    if(box.isInside(p))return Verdict.CONFLICT;
                    if(row.foundation()&&p.getX()>=box.minX()&&p.getX()<=box.maxX()&&p.getZ()>=box.minZ()&&p.getZ()<=box.maxZ()
                        &&box.maxY()<p.getY()&&bearingTouches(p,box,sampler))return Verdict.CONFLICT;
                }
                var o=i.origin();int x0=Math.max(o.getX(),box.minX()),x1=Math.min(o.getX()+223,box.maxX());
                int z0=Math.max(o.getZ(),box.minZ()),z1=Math.min(o.getZ()+223,box.maxZ());
                for(int wx=x0;wx<=x1;wx++)for(int wz=z0;wz<=z1;wz++){
                    var l=i.local(new BlockPos(wx,o.getY(),wz));int x=l.getX(),z=l.getZ();
                    int high=BadlandsProductionSource.metadata().upper(x,z),low=BadlandsProductionSource.metadata().lower(x,z);
                    if(high==255)continue;
                    if(low>high||high>=112)return Verdict.UNKNOWN;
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
            // The writer checks protectedCell before testing the first stable contact.
            // Include that exact bearing cell in the protection interval even though
            // it is never written. A missing bearing already spans to the world floor.
            if(p.getX()<box.minX()||p.getX()>box.maxX()||p.getZ()<box.minZ()||p.getZ()>box.maxZ())return false;
            int guardedBottom=Math.max(c.heightAccessor().getMinBuildHeight(),terrain.bearingBottom(p,sampler)-1);
            return Math.max(guardedBottom,box.minY())<=Math.min(p.getY()-1,box.maxY());
        }
    }
    @Override protected Optional<GenerationStub> findGenerationPoint(GenerationContext c){
        var result=nativeAdmission(c);if(result.isEmpty())return Optional.empty();
        var i=result.get();var builder=new StructurePiecesBuilder();
        for(var p:BadlandsProductionSource.metadata().parts)builder.addPiece(new BadlandsProductionPiece(i,p.order()));
        builder.addPiece(new BadlandsProductionPiece(i,127));
        if(i.adaptiveApproachMode()==3)builder.addPiece(new BadlandsProductionPiece(i,128));
        // Native Structure.generate performs the original biome host test on this actual root datum.
        int x=c.chunkPos().getMiddleBlockX(),z=c.chunkPos().getMiddleBlockZ();
        int y=c.chunkGenerator().getBaseHeight(x,z,Heightmap.Types.WORLD_SURFACE_WG,c.heightAccessor(),c.randomState());
        return Optional.of(new GenerationStub(new BlockPos(x,y,z),Either.right(builder)));
    }
    public static Optional<Instance> loadedInstance(net.minecraft.server.level.ServerLevel level,net.minecraft.world.level.chunk.LevelChunk chunk){
        return BadlandsProductionWitness.loadedInstance(level,chunk);
    }
    public static Optional<Instance> fromStart(StructureStart start){
        if(start==null||!start.isValid()||!(start.getStructure() instanceof BadlandsProductionTown))return Optional.empty();
        var children=start.getPieces();if(children.isEmpty()||!(children.get(0) instanceof BadlandsProductionPiece first))return Optional.empty();
        var i=first.instance();if(i==null||!i.valid()||!i.root().equals(start.getChunkPos()))return Optional.empty();
        if(children.size()!=(i.adaptiveApproachMode()==3?129:128))return Optional.empty();
        for(int n=0;n<children.size();n++){
            if(!(children.get(n) instanceof BadlandsProductionPiece p)||p.order()!=n||!i.equals(p.instance())||!p.canonicalBounds())return Optional.empty();
        }
        return Optional.of(i);
    }
    public static Optional<Instance> fromStored(ChunkPos root,CompoundTag tag){
        if(!tag.contains("Children",Tag.TAG_LIST))return Optional.empty();
        var rows=tag.getList("Children",Tag.TAG_COMPOUND);if(rows.isEmpty())return Optional.empty();
        var base=Instance.read(rows.getCompound(0));if(base.isEmpty())return base;var i=base.get();
        if(!i.root().equals(root)||rows.size()!=(i.adaptiveApproachMode()==3?129:128))return Optional.empty();
        for(int n=0;n<rows.size();n++){
            var row=rows.getCompound(n);
            if(!row.getString("id").equals("riftstrata:badlands_production_piece")||!row.contains("TownPart",Tag.TAG_INT)
                ||row.getInt("TownPart")!=n||!Instance.read(row).filter(i::equals).isPresent()
                ||!Arrays.equals(row.getIntArray("BB"),BadlandsProductionPiece.boundsArray(i,n)))return Optional.empty();
        }
        return base;
    }
}
