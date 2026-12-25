package dev.riftstrata.world.badlands;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pieces.*;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/** New native piece format. Old jigsaw children continue their original normal save reader.
 * Each 32x32 source group has exactly one local writer for all its authored vertical sections.
 * All preflight requirements for the supplied fresh chunk are evaluated before the first write. */
public final class BadlandsProductionPiece extends StructurePiece {
    private static final DeferredRegister<StructurePieceType> TYPES=DeferredRegister.create(Registries.STRUCTURE_PIECE,"riftstrata");
    private static final RegistryObject<StructurePieceType> TYPE=TYPES.register("badlands_production_piece",()->BadlandsProductionPiece::new);
    private static final ResourceLocation STRUCTURE=new ResourceLocation("riftstrata","wild_badlands_settlement");
    static final BlockState STRATUM=Blocks.SMOOTH_RED_SANDSTONE.defaultBlockState(),AIR=Blocks.AIR.defaultBlockState();
    private final BadlandsProductionTown.Instance instance;
    private final int order;
    public static void register(IEventBus bus){TYPES.register(bus);}
    public BadlandsProductionPiece(BadlandsProductionTown.Instance instance,int order){
        super(TYPE.get(),0,bounds(instance,order));this.instance=instance;this.order=order;
    }
    private BadlandsProductionPiece(StructurePieceSerializationContext c,CompoundTag t){
        super(TYPE.get(),t);
        instance=BadlandsProductionTown.Instance.read(t).orElse(null);
        order=t.contains("TownPart",Tag.TAG_INT)?t.getInt("TownPart"):-1;
    }
    public BadlandsProductionTown.Instance instance(){return instance;}
    public int order(){return order;}
    static BoundingBox bounds(BadlandsProductionTown.Instance i,int order){
        if(order>=0&&order<127){
            var p=BadlandsProductionSource.metadata().parts.get(order);
            return i.worldBox(p.x(),p.y(),p.z(),p.dx(),p.dy(),p.dz());
        }
        if(order==127||order==128&&i.adaptiveApproachMode()==3){
            int lo=Math.min(34,i.adaptiveApproachEnd()),hi=Math.max(34,i.adaptiveApproachEnd())+3;
            return i.worldBox(64,lo,order==127?224:240,16,hi-lo+1,16);
        }
        throw new IllegalArgumentException("badlands piece order "+order);
    }
    static int[] boundsArray(BadlandsProductionTown.Instance i,int order){
        var b=bounds(i,order);return new int[]{b.minX(),b.minY(),b.minZ(),b.maxX(),b.maxY(),b.maxZ()};
    }
    public boolean canonicalBounds(){
        if(instance==null||!instance.valid()||order<0||order>128||order==128&&instance.adaptiveApproachMode()!=3)return false;
        var b=getBoundingBox();return Arrays.equals(boundsArray(instance,order),new int[]{b.minX(),b.minY(),b.minZ(),b.maxX(),b.maxY(),b.maxZ()});
    }
    @Override protected void addAdditionalSaveData(StructurePieceSerializationContext c,CompoundTag t){
        if(instance==null||!canonicalBounds())return;
        t.merge(instance.save());t.putInt("TownPart",order);
    }
    public static boolean stable(BlockState s,BlockPos pos){
        if(!s.getFluidState().isEmpty()||s.hasBlockEntity()||s.getBlock() instanceof FallingBlock
            ||!s.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE,pos))return false;
        return s.is(Blocks.BEDROCK)||geological(s);
    }
    static boolean geological(BlockState s){
        return s.is(BlockTags.BASE_STONE_OVERWORLD)||s.is(BlockTags.DIRT)||s.is(BlockTags.TERRACOTTA)
            ||s.is(Blocks.RED_SANDSTONE)||s.is(Blocks.SANDSTONE)||s.is(Blocks.SMOOTH_RED_SANDSTONE)
            ||s.is(Blocks.SMOOTH_SANDSTONE)||s.is(Blocks.TUFF)||s.is(Blocks.CALCITE)||s.is(Blocks.CLAY)
            ||s.is(Blocks.MAGMA_BLOCK)||s.is(Blocks.PACKED_MUD)||s.is(Blocks.COARSE_DIRT)||s.is(Blocks.MUD)||s.is(Blocks.GRAVEL)||s.is(Blocks.SAND)||s.is(Blocks.RED_SAND)
            ||s.is(Blocks.COAL_ORE)||s.is(Blocks.DEEPSLATE_COAL_ORE)||s.is(Blocks.IRON_ORE)||s.is(Blocks.DEEPSLATE_IRON_ORE)
            ||s.is(Blocks.GOLD_ORE)||s.is(Blocks.DEEPSLATE_GOLD_ORE)||s.is(Blocks.COPPER_ORE)||s.is(Blocks.DEEPSLATE_COPPER_ORE)
            ||s.is(Blocks.REDSTONE_ORE)||s.is(Blocks.DEEPSLATE_REDSTONE_ORE)||s.is(Blocks.LAPIS_ORE)||s.is(Blocks.DEEPSLATE_LAPIS_ORE)
            ||s.is(Blocks.DIAMOND_ORE)||s.is(Blocks.DEEPSLATE_DIAMOND_ORE)||s.is(Blocks.EMERALD_ORE)||s.is(Blocks.DEEPSLATE_EMERALD_ORE);
    }
    public static boolean adaptiveReplaceable(BlockState s){
        if(s.hasBlockEntity()||s.is(Blocks.BEDROCK))return false;
        return s.isAir()||geological(s)||s.is(BlockTags.LOGS)||s.is(BlockTags.LEAVES)
            ||s.is(Blocks.WATER)||s.is(Blocks.LAVA)||s.is(Blocks.SEAGRASS)||s.is(Blocks.TALL_SEAGRASS)
            ||s.is(Blocks.KELP)||s.is(Blocks.KELP_PLANT)||s.is(Blocks.GRASS)||s.is(Blocks.TALL_GRASS)
            ||s.is(Blocks.DEAD_BUSH)||s.is(Blocks.CACTUS)||s.is(Blocks.VINE)||s.is(Blocks.GLOW_LICHEN)
            ||s.is(Blocks.SNOW)||s.is(Blocks.SNOW_BLOCK)||s.is(Blocks.ICE)||s.is(Blocks.PACKED_ICE)
            ||s.is(Blocks.POINTED_DRIPSTONE)||s.is(Blocks.DRIPSTONE_BLOCK)||s.is(Blocks.MOSS_BLOCK)||s.is(Blocks.MOSS_CARPET)
            ||s.is(Blocks.HANGING_ROOTS)||s.is(Blocks.ROOTED_DIRT)||s.is(Blocks.AZALEA)||s.is(Blocks.FLOWERING_AZALEA)
            ||s.is(Blocks.BROWN_MUSHROOM)||s.is(Blocks.RED_MUSHROOM)||s.is(Blocks.BROWN_MUSHROOM_BLOCK)
            ||s.is(Blocks.RED_MUSHROOM_BLOCK)||s.is(Blocks.MUSHROOM_STEM)||s.is(Blocks.MANGROVE_ROOTS)||s.is(Blocks.MUDDY_MANGROVE_ROOTS)
            ||s.is(Blocks.SHROOMLIGHT)||s.is(BlockTags.FLOWERS)||s.is(Blocks.FERN)||s.is(Blocks.LARGE_FERN)
            ||s.is(Blocks.SUGAR_CANE)||s.is(Blocks.BAMBOO)||s.is(Blocks.BAMBOO_SAPLING)||s.is(Blocks.LILY_PAD)||s.is(Blocks.SWEET_BERRY_BUSH)
            ||s.is(Blocks.CAVE_VINES)||s.is(Blocks.CAVE_VINES_PLANT)||s.is(Blocks.SPORE_BLOSSOM)||s.is(Blocks.SMALL_DRIPLEAF)
            ||s.is(Blocks.BIG_DRIPLEAF)||s.is(Blocks.BIG_DRIPLEAF_STEM)||s.is(Blocks.POWDER_SNOW)||s.is(Blocks.BLUE_ICE)
            ||s.is(Blocks.INFESTED_STONE)||s.is(Blocks.INFESTED_DEEPSLATE);
    }
    private static void hold(ChunkPos chunk,BadlandsProductionTown.Instance i,String reason){
        com.mojang.logging.LogUtils.getLogger().warn("RIFTSTRATA_BADLANDS_PRODUCTION_HOLD root={} chunk={} reason={}",i.root(),chunk,reason);
    }
    static boolean clearForeign(WorldGenRegion region,ChunkAccess chunk,BadlandsProductionTown.Instance i,List<BoundingBox> foreign){
        var key=region.registryAccess().registryOrThrow(Registries.STRUCTURE).get(STRUCTURE);
        if(key==null)return false;
        var own=chunk.getAllReferences().get(key);
        if(own==null||!own.contains(i.root().toLong())||!region.hasChunk(i.root().x,i.root().z))return false;
        var ownerRoot=region.getChunk(i.root().x,i.root().z,ChunkStatus.STRUCTURE_STARTS,false);
        if(ownerRoot==null||!BadlandsProductionTown.fromStart(ownerRoot.getAllStarts().get(key)).filter(i::equals).isPresent())return false;
        // WorldGenRegion only preprovided STRUCTURE_STARTS metadata, never world blocks in external chunks.
        for(var e:chunk.getAllReferences().entrySet())for(long l:e.getValue()){
            var q=new ChunkPos(l);if(e.getKey()==key&&q.equals(i.root()))continue;
            if(!region.hasChunk(q.x,q.z))return false;
            var owner=region.getChunk(q.x,q.z,ChunkStatus.STRUCTURE_STARTS,false);
            if(owner==null)return false;
            var start=owner.getAllStarts().get(e.getKey());
            if(start==null||!start.isValid())return false;
            for(var p:start.getPieces())foreign.add(p.getBoundingBox());
        }
        for(var e:chunk.getAllStarts().entrySet()){
            if(e.getKey()==key&&chunk.getPos().equals(i.root()))continue;
            if(e.getValue().isValid())for(var p:e.getValue().getPieces())foreign.add(p.getBoundingBox());
        }
        return true;
    }
    static boolean protectedCell(ChunkAccess chunk,BlockPos p,List<BoundingBox> foreign){
        if(chunk.getBlockEntityNbt(p)!=null||chunk.getBlockEntity(p)!=null)return true;
        for(var b:foreign)if(b.isInside(p))return true;
        return false;
    }
    private record Column(int x,int z,int lower,int upper,int foot){}
    private static void write(WorldGenRegion region,ChunkAccess supplied,BlockPos w,BlockState s){
        if(supplied.getBlockState(w).equals(s))return;
        if(!region.setBlock(w,s,2))throw new IllegalStateException("native write failed "+w);
        if(!s.isAir()&&!s.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE,w))supplied.markPosForPostprocessing(w);
    }
    private static boolean preflight(ChunkAccess supplied,BlockPos w,BlockState target,List<BoundingBox> foreign){
        var old=supplied.getBlockState(w);
        return !protectedCell(supplied,w,foreign)&&(old.equals(target)||adaptiveReplaceable(old));
    }
    @Override public void postProcess(WorldGenLevel level,StructureManager structures,ChunkGenerator generator,RandomSource random,BoundingBox writable,ChunkPos chunk,BlockPos start){
        if(!(level instanceof WorldGenRegion region)||!canonicalBounds()||!region.getCenter().equals(chunk))return;
        if(order<127){
            var p=BadlandsProductionSource.metadata().parts.get(order);
            // Exact first source part in the horizontal group is sole local writer.
            var group=BadlandsProductionSource.metadata().horizontal.get((p.x()/32)*7+p.z()/32);
            if(group.get(0).order()!=order)return;
        }
        var supplied=region.getChunk(chunk.x,chunk.z,ChunkStatus.CARVERS,false);
        if(supplied==null||supplied.getClass()!=ProtoChunk.class||supplied.isUpgrading()||supplied.isOldNoiseGeneration()
            ||supplied.getStatus().isOrAfter(ChunkStatus.FEATURES))return;
        var foreign=new ArrayList<BoundingBox>();
        if(!clearForeign(region,supplied,instance,foreign)){hold(chunk,instance,"missing or ambiguous native structure metadata");return;}
        try{
            var footings=new HashMap<BlockPos,Integer>();
            boolean success=order<127?source(region,supplied,writable,foreign,footings):approach(region,supplied,writable,foreign,footings);
            if(success){
                BadlandsProductionWitness.note(region.getLevel(),supplied,instance,footings);
                com.mojang.logging.LogUtils.getLogger().info("RIFTSTRATA_BADLANDS_PRODUCTION_WRITE root={} chunk={} order={}",instance.root(),chunk,order);
            }
        }catch(Exception e){hold(chunk,instance,e.toString());}
    }
    private boolean source(WorldGenRegion region,ChunkAccess supplied,BoundingBox writable,List<BoundingBox> foreign,Map<BlockPos,Integer> footings)throws Exception{
        var c=supplied.getPos();BlockPos a=instance.local(new BlockPos(c.getMinBlockX(),instance.origin().getY(),c.getMinBlockZ()));
        int lx=a.getX()&~15,lz=a.getZ()&~15;
        var tile=BadlandsProductionSource.tile(lx,lz);var states=BadlandsProductionSource.states(instance.rotation());
        var columns=new ArrayList<Column>(256);int min=region.getMinBuildHeight(),max=region.getMaxBuildHeight();
        for(int x=lx;x<lx+16;x++)for(int z=lz;z<lz+16;z++){
            int high=BadlandsProductionSource.metadata().upper(x,z),lower=BadlandsProductionSource.metadata().lower(x,z);
            if(high==255)continue;
            // Derived offline from exact grid: hidden basal geology only, at least four retained
            // courses and every source-exposed side/cavity retained. Validate loaded rows.
            if(lower>high||high>=112||tile.state(x,high,z)==0)throw new IllegalStateException("source column mask");
            for(int y=0;y<lower;y++)if(tile.state(x,y,z)==0||!geological(states[tile.state(x,y,z)]))throw new IllegalStateException("non-geological source trim");
            BlockPos bottom=instance.world(new BlockPos(x,lower,z));
            int naturalTop=region.getHeight(Heightmap.Types.WORLD_SURFACE_WG,bottom.getX(),bottom.getZ())-instance.origin().getY();
            int upper=Math.min(max-1-instance.origin().getY(),Math.max(high+3,naturalTop));
            int footing=bottom.getY()-1;
            while(footing>=min){
                var q=bottom.atY(footing);var old=supplied.getBlockState(q);
                if(protectedCell(supplied,q,foreign)){hold(c,instance,"protected footing "+q);return false;}
                if(stable(old,q))break;
                if(!adaptiveReplaceable(old)){hold(c,instance,"protected natural support "+q+" "+old);return false;}
                footing--;
            }
            if(footing<min){hold(c,instance,"no actual rooted contact "+bottom);return false;}
            for(int wy=footing+1;wy<bottom.getY();wy++)if(!writable.isInside(bottom.atY(wy))||!preflight(supplied,bottom.atY(wy),STRATUM,foreign)){hold(c,instance,"foundation conflict "+bottom.atY(wy));return false;}
            for(int y=lower;y<=upper;y++){
                var q=instance.world(new BlockPos(x,y,z));var target=y<112?states[tile.state(x,y,z)]:AIR;
                if(!writable.isInside(q)||!preflight(supplied,q,target,foreign)){hold(c,instance,"typed conflict "+q+" "+supplied.getBlockState(q));return false;}
            }
            columns.add(new Column(x,z,lower,upper,footing));footings.put(bottom,footing);
        }
        // All actual local operations were preflighted before mutation. First foundation/full solid and clear air,
        // then supported attachments, then containers (native postprocess handles neighbor shape connections).
        for(var col:columns){
            var bottom=instance.world(new BlockPos(col.x(),col.lower(),col.z()));
            for(int y=col.foot()+1;y<bottom.getY();y++){
                int localY=y-instance.origin().getY();
                BlockState fill=localY>=0?states[tile.state(col.x(),localY,col.z())]:STRATUM;
                write(region,supplied,bottom.atY(y),stable(fill,bottom.atY(y))?fill:STRATUM);
            }
            for(int y=col.lower();y<=col.upper();y++){
                var q=instance.world(new BlockPos(col.x(),y,col.z()));var s=y<112?states[tile.state(col.x(),y,col.z())]:AIR;
                if(s.isAir()||s.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE,q)&&!s.hasBlockEntity())write(region,supplied,q,s);
            }
        }
        for(var col:columns)for(int y=col.lower();y<=Math.min(111,col.upper());y++){
            var local=new BlockPos(col.x(),y,col.z());var q=instance.world(local);var s=states[tile.state(col.x(),y,col.z())];
            if(!s.isAir()&&(!s.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE,q)||s.hasBlockEntity()))write(region,supplied,q,s);
            var loot=BadlandsProductionSource.productionLoot(local);
            if(loot.isPresent()){
                if(!(region.getBlockEntity(q) instanceof RandomizableContainerBlockEntity be))throw new IllegalStateException("native container missing "+q);
                be.setLootTable(loot.get(),region.getSeed()^q.asLong());be.setChanged();
                if(be instanceof net.minecraft.world.level.block.entity.ChestBlockEntity chest)BadlandsRewardTransfer.mark(chest,instance);
            }
        }
        return true;
    }
    private boolean approach(WorldGenRegion region,ChunkAccess supplied,BoundingBox writable,List<BoundingBox> foreign,Map<BlockPos,Integer> footings){
        var plan=BadlandsAdaptiveApproach.plan(instance);
        var changes=new LinkedHashMap<BlockPos,BlockState>();var lowest=new HashMap<Long,BlockPos>();
        for(var row:plan.cells()){
            var q=instance.world(row.local());if(!new ChunkPos(q).equals(supplied.getPos()))continue;
            changes.put(q,row.state().rotate(instance.rotation()));
            if(row.foundation())lowest.merge(BlockPos.asLong(q.getX(),0,q.getZ()),q,(a,b)->a.getY()<b.getY()?a:b);
        }
        for(var bottom:lowest.values()){
            int y=bottom.getY()-1;
            while(y>=region.getMinBuildHeight()){
                var p=bottom.atY(y);var before=supplied.getBlockState(p);
                if(protectedCell(supplied,p,foreign)){hold(supplied.getPos(),instance,"approach protected bearing "+p);return false;}
                if(stable(before,p))break;
                if(changes.containsKey(p)||!adaptiveReplaceable(before)){hold(supplied.getPos(),instance,"approach unsupported "+p);return false;}
                changes.put(p,STRATUM);y--;
            }
            if(y<region.getMinBuildHeight()){hold(supplied.getPos(),instance,"approach no rooted bearing "+bottom);return false;}
            footings.put(bottom,y);
        }
        for(var e:changes.entrySet())if(!writable.isInside(e.getKey())||!preflight(supplied,e.getKey(),e.getValue(),foreign)){
            hold(supplied.getPos(),instance,"approach protected "+e.getKey());return false;}
        for(var e:changes.entrySet())if(e.getValue().isAir()||e.getValue().isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE,e.getKey()))write(region,supplied,e.getKey(),e.getValue());
        for(var e:changes.entrySet())if(!e.getValue().isAir()&&!e.getValue().isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE,e.getKey()))write(region,supplied,e.getKey(),e.getValue());
        return true;
    }
}
