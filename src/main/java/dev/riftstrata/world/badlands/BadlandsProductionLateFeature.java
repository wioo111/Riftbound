package dev.riftstrata.world.badlands;

import com.mojang.serialization.Codec;
import java.lang.ref.WeakReference;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Exact native source-mask convergence after ordinary decorations.
 * First phase runs only in supplied fresh ProtoChunk. The optional final boundary phase
 * belongs to the same already-generated new chunk and immutable prior local provenance.
 * Never acquire a neighbor chunk or repair an old/live player-built town. */
@Mod.EventBusSubscriber(modid="riftstrata")
public final class BadlandsProductionLateFeature extends Feature<NoneFeatureConfiguration> {
    private static final org.slf4j.Logger LOG=com.mojang.logging.LogUtils.getLogger();
    private static final int TOP_CAP=2048,MAX_PENDING=64,MAX_PER_TICK=8,MAX_WRITES_PER_TICK=512;
    // An individual first-load transaction may consume the full already
    // bounded per-tick budget. Never split an atomic correction across an
    // exposure boundary. Actual native decoration can change >128 cells.
    private static final int LOAD_CAP=MAX_WRITES_PER_TICK;
    private static final Set<String> CONNECTION=Set.of("north","east","south","west","up","shape","powered","attached","open","in_wall");
    private static final Map<LevelChunkSection,Receipt> completed=Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<ServerLevel,ArrayDeque<Ready>> pending=Collections.synchronizedMap(new WeakHashMap<>());
    private record Change(BlockPos pos,BlockState before,BlockState target){}
    private record Bearing(int low,int high){}
    private static long column(BlockPos p){return ChunkPos.asLong(p.getX(),p.getZ());}
    private record Plan(List<Change> edits,Map<BlockPos,BlockState> snapshot,int checked,Map<Long,Bearing> bearings){}
    private record Receipt(BadlandsProductionWitness.Witness initial,List<BoundingBox> foreign,Map<Structure,Set<Long>> references,
                           Set<BlockPos> approachCells,Map<Long,Bearing> bearings,java.util.concurrent.atomic.AtomicInteger externalBlocked){}
    private record Ready(WeakReference<LevelChunk> chunk,Receipt receipt,Plan plan,long tick){}
    public BadlandsProductionLateFeature(){super(NoneFeatureConfiguration.CODEC);}
    public BadlandsProductionLateFeature(Codec<NoneFeatureConfiguration> codec){super(codec);}
    private static boolean fresh(ChunkAccess c){return c!=null&&c.getClass()==ProtoChunk.class&&!c.isUpgrading()&&!c.isOldNoiseGeneration()&&!c.getStatus().isOrAfter(ChunkStatus.FEATURES);}
    private static Map<Structure,Set<Long>> refs(ChunkAccess c){
        var out=new HashMap<Structure,Set<Long>>();
        for(var e:c.getAllReferences().entrySet()){var rows=new HashSet<Long>();for(long v:e.getValue())rows.add(v);out.put(e.getKey(),Set.copyOf(rows));}
        return Map.copyOf(out);
    }
    private static boolean sameRefs(ChunkAccess chunk,Map<Structure,Set<Long>> expected){
        var actual=chunk.getAllReferences();if(actual.size()!=expected.size())return false;
        for(var e:actual.entrySet()){
            var wanted=expected.get(e.getKey());if(wanted==null||wanted.size()!=e.getValue().size())return false;
            for(long root:e.getValue())if(!wanted.contains(root))return false;
        }
        return true;
    }
    private static List<BoundingBox> copy(List<BoundingBox> rows){
        return rows.stream().map(b->new BoundingBox(b.minX(),b.minY(),b.minZ(),b.maxX(),b.maxY(),b.maxZ())).toList();
    }
    private static boolean boundary(BlockPos p){int x=p.getX()&15,z=p.getZ()&15;return x<2||x>13||z<2||z>13;}
    private static boolean natural(BlockState s){
        if(!BuiltInRegistries.BLOCK.getKey(s.getBlock()).getNamespace().equals("minecraft")||!BadlandsProductionPiece.adaptiveReplaceable(s))return false;
        return !s.is(BlockTags.LEAVES)||!s.hasProperty(BlockStateProperties.PERSISTENT)||!s.getValue(BlockStateProperties.PERSISTENT);
    }
    private static boolean connectedEquivalent(BlockState now,BlockState expected){
        if(now.getBlock()!=expected.getBlock()||!now.getFluidState().equals(expected.getFluidState()))return false;
        for(var key:expected.getProperties())if(!CONNECTION.contains(key.getName())&&!Objects.equals(now.getValues().get(key),expected.getValues().get(key)))return false;
        return true;
    }
    private static void need(boolean ok,String message){if(!ok)throw new IllegalStateException(message);}
    private static final class Builder {
        final ChunkAccess chunk;final Receipt receipt;final boolean border;final int cap;
        final Map<BlockPos,Change> edits=new LinkedHashMap<>();final Map<BlockPos,BlockState> snapshot=new LinkedHashMap<>();
        final Map<Long,Bearing> bearings=new HashMap<>();
        int checked;
        Builder(ChunkAccess chunk,Receipt receipt,boolean border,int cap){this.chunk=chunk;this.receipt=receipt;this.border=border;this.cap=cap;}
        boolean in(BlockPos p){return new ChunkPos(p).equals(chunk.getPos())&&(!border||boundary(p));}
        void check(BlockPos p,BlockState expected,BlockPos local){
            if(!in(p))return;checked++;
            var now=chunk.getBlockState(p);
            if(now.equals(expected)||connectedEquivalent(now,expected)){
                if(expected.hasBlockEntity()){
                    var be=chunk.getBlockEntity(p);
                    var tag=be==null?chunk.getBlockEntityNbt(p):be.saveWithFullMetadata();
                    need(tag!=null,"source block entity missing "+p);
                    var loot=BadlandsProductionSource.productionLoot(local);
                    if(loot.isPresent())need(tag.getString("LootTable").equals(loot.get().toString()),"source cache identity changed "+p);
                }
                return;
            }
            need(!expected.hasBlockEntity(),"source block entity must not be recreated "+p);
            need(!BadlandsProductionPiece.protectedCell(chunk,p,receipt.foreign()),"protected source delta "+p);
            // A native waterlogged attachment keeps its actual connection/orientation.
            if(now.getBlock()==expected.getBlock()&&now.hasProperty(BlockStateProperties.WATERLOGGED)&&now.getValue(BlockStateProperties.WATERLOGGED)
                &&expected.hasProperty(BlockStateProperties.WATERLOGGED)&&!expected.getValue(BlockStateProperties.WATERLOGGED)){
                var dry=now.setValue(BlockStateProperties.WATERLOGGED,false);
                need(connectedEquivalent(dry,expected),"changed native attachment identity "+p);
                add(p,now,dry);return;
            }
            need(natural(now),"non-natural source delta "+p+" "+now);
            add(p,now,expected);
        }
        void add(BlockPos p,BlockState now,BlockState target){
            if(now.equals(target))return;
            var prev=edits.putIfAbsent(p,new Change(p,now,target));
            need(prev==null||prev.before().equals(now)&&prev.target().equals(target),"conflicting exact typed operations "+p);
            snapshot.putIfAbsent(p,now);
            need(edits.size()<=cap,"local actual write budget "+cap);
        }
        void footing(BlockPos bottom,int oldFoot,BadlandsProductionSource.Tile tile,BlockState[] palette){
            if(!in(bottom))return;
            need(oldFoot<bottom.getY()&&oldFoot>=chunk.getMinBuildHeight(),"invalid initial footing");
            int stableY=bottom.getY()-1;
            var chain=new ArrayList<BlockPos>();var guards=new ArrayList<BlockPos>();
            for(;stableY>=chunk.getMinBuildHeight();stableY--){
                var q=bottom.atY(stableY);var old=chunk.getBlockState(q);checked++;
                need(!BadlandsProductionPiece.protectedCell(chunk,q,receipt.foreign()),"protected footing "+q);
                guards.add(q);
                // A full authored fill above the pre-write natural contact is
                // part of the support column, not a new native foundation.
                if(BadlandsProductionPiece.stable(old,q)){if(stableY<=oldFoot)break;else continue;}
                need(natural(old),"non-native footing change "+q+" "+old);
                chain.add(q);
            }
            need(stableY>=chunk.getMinBuildHeight(),"no rooted final footing "+bottom);
            bearings.put(column(bottom),new Bearing(stableY,bottom.getY()-1));
            // Exact grounded falling sediment is physically safe; do not replace stable natural land
            // or add arbitrary pillars if the earlier contact still supports the source.
            boolean gap=false;
            for(var q:chain)if(!(chunk.getBlockState(q).getBlock() instanceof FallingBlock))gap=true;
            if(!gap)return;
            for(var q:guards)snapshot.put(q,chunk.getBlockState(q));
            for(var q:chain){
                var old=chunk.getBlockState(q);snapshot.put(q,old);
                var l=receipt.initial().instance().local(q);BlockState target=BadlandsProductionPiece.STRATUM;
                if(tile!=null&&l.getY()>=0&&l.getY()<112){
                    var source=palette[tile.state(l.getX(),l.getY(),l.getZ())];
                    if(BadlandsProductionPiece.stable(source,q))target=source;
                }
                add(q,old,target);
            }
        }
        Plan done(){return new Plan(List.copyOf(edits.values()),Map.copyOf(snapshot),checked,Map.copyOf(bearings));}
    }
    private static Plan plan(ChunkAccess chunk,Receipt receipt,boolean border,int cap)throws Exception{
        var i=receipt.initial().instance();var b=new Builder(chunk,receipt,border,cap);
        var c=chunk.getPos();var local=i.local(new BlockPos(c.getMiddleBlockX(),i.origin().getY(),c.getMiddleBlockZ()));
        boolean authored=local.getX()>=0&&local.getX()<224&&local.getZ()>=0&&local.getZ()<224;
        BadlandsProductionSource.Tile tile=null;BlockState[] palette=BadlandsProductionSource.states(i.rotation());
        if(authored){
            int lx=local.getX()&~15,lz=local.getZ()&~15;tile=BadlandsProductionSource.tile(lx,lz);
            for(int x=lx;x<lx+16;x++)for(int z=lz;z<lz+16;z++){
                int lo=BadlandsProductionSource.metadata().lower(x,z),hi=BadlandsProductionSource.metadata().upper(x,z);
                if(hi==255)continue;
                for(int y=lo;y<=hi+3;y++){
                    var q=new BlockPos(x,y,z);var p=i.world(q);
                    b.check(p,y<112?palette[tile.state(x,y,z)]:Blocks.AIR.defaultBlockState(),q);
                }
            }
        }else{
            for(var row:BadlandsAdaptiveApproach.plan(i).cells()){var q=row.local();b.check(i.world(q),row.state().rotate(i.rotation()),q);}
        }
        for(var e:receipt.initial().footings().entrySet()){
            var previous=receipt.bearings().get(column(e.getKey()));
            b.footing(e.getKey(),previous==null?e.getValue():Math.min(e.getValue(),previous.low()),tile,palette);
        }
        return b.done();
    }
    private static boolean unchanged(ChunkAccess chunk,Plan p,Receipt r){
        for(var e:p.snapshot().entrySet())if(!chunk.getBlockState(e.getKey()).equals(e.getValue()))return false;
        for(var e:p.edits())if(BadlandsProductionPiece.protectedCell(chunk,e.pos(),r.foreign()))return false;
        return true;
    }
    private static List<Change> ordered(Plan p){
        var list=new ArrayList<>(p.edits());list.sort(Comparator.comparingInt(q->q.target().isAir()?1:
            q.target().isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE,q.pos())?0:2));return list;
    }
    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx){
        if(!(ctx.level() instanceof WorldGenRegion region)||!Level.OVERWORLD.equals(region.getLevel().dimension()))return false;
        var center=region.getCenter();if(!new ChunkPos(ctx.origin()).equals(center))return false;
        var chunk=region.getChunk(center.x,center.z,ChunkStatus.CARVERS,false);if(!fresh(chunk))return false;
        var found=BadlandsProductionWitness.localWitness(region.getLevel(),chunk);
        if(found.isEmpty()||!found.get().fresh())return false;
        var w=found.get();var foreign=new ArrayList<BoundingBox>();
        if(!BadlandsProductionPiece.clearForeign(region,chunk,w.instance(),foreign))return false;
        var local=w.instance().local(new BlockPos(center.getMiddleBlockX(),w.instance().origin().getY(),center.getMiddleBlockZ()));
        Set<BlockPos> approachCells=Set.of();
        if(local.getX()<0||local.getX()>=224||local.getZ()<0||local.getZ()>=224){
            var route=new HashSet<BlockPos>();
            for(var cell:BadlandsAdaptiveApproach.plan(w.instance()).cells()){
                var p=w.instance().world(cell.local());if(new ChunkPos(p).equals(center))route.add(p);
            }
            approachCells=Set.copyOf(route);
        }
        var r=new Receipt(w,copy(foreign),refs(chunk),approachCells,Map.of(),new java.util.concurrent.atomic.AtomicInteger());var applied=new ArrayList<Change>();
        try{
            var p=plan(chunk,r,false,TOP_CAP);
            need(unchanged(chunk,p,r),"initial late snapshot changed");
            for(var e:p.edits())need(region.ensureCanWrite(e.pos()),"native late write bounds "+e.pos());
            for(var e:ordered(p)){
                var now=chunk.getBlockState(e.pos());if(now.equals(e.target()))continue;
                need(now.equals(e.before()),"native late snapshot changed at "+e.pos());
                region.setBlock(e.pos(),e.target(),2);applied.add(e);
                need(chunk.getBlockState(e.pos()).equals(e.target()),"native late setter "+e.pos());
                if(!e.target().isAir()&&!e.target().isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE,e.pos()))chunk.markPosForPostprocessing(e.pos());
            }
            for(var e:applied)need(chunk.getBlockState(e.pos()).equals(e.target()),"native late readback "+e.pos());
            if(!applied.isEmpty())need(plan(chunk,r,false,TOP_CAP).edits().isEmpty(),"late final source/footing still divergent");
            var protection=new Receipt(w,r.foreign(),r.references(),r.approachCells(),p.bearings(),r.externalBlocked());
            BadlandsProductionWitness.noteLate(chunk,w);
            var k=BadlandsProductionWitness.key(chunk);if(k!=null)completed.put(k,protection);
            LOG.info("RIFTSTRATA_BADLANDS_LATE_READBACK root={} chunk={} checked={} edits={}",w.instance().root(),center,p.checked(),applied.size());
            return !applied.isEmpty();
        }catch(Exception invalid){
            for(int j=applied.size()-1;j>=0;j--){var e=applied.get(j);if(chunk.getBlockState(e.pos()).equals(e.target()))region.setBlock(e.pos(),e.before(),2);}
            LOG.warn("RIFTSTRATA_BADLANDS_LATE_HOLD root={} chunk={} reason={}",w.instance().root(),center,invalid.toString());return false;
        }
    }
    /** For the existing WorldGenRegion only: another chunk's late native
     * decorator must not overwrite this fresh, exact already-verified writer.
     * No live LevelChunk or old saved chunk, no acquiring another chunk. */
    public static boolean protectsExternalWrite(ServerLevel level,ChunkAccess target,BlockPos pos,BlockState proposed){
        if(target==null||target.getClass()!=ProtoChunk.class||target.isUpgrading()||target.isOldNoiseGeneration()
                ||!target.getStatus().isOrAfter(ChunkStatus.FEATURES)||target.getStatus().isOrAfter(ChunkStatus.FULL)
                ||pos.getY()<target.getMinBuildHeight()||pos.getY()>=target.getMaxBuildHeight()||!target.getPos().equals(new ChunkPos(pos)))return false;
        var k=BadlandsProductionWitness.key(target);var r=k==null?null:completed.get(k);if(r==null)return false;
        var i=r.initial().instance();var local=i.local(pos);boolean owned=false;
        if(local.getX()>=0&&local.getX()<224&&local.getZ()>=0&&local.getZ()<224){
            int low=BadlandsProductionSource.metadata().lower(local.getX(),local.getZ());
            int high=BadlandsProductionSource.metadata().upper(local.getX(),local.getZ());
            if(high!=255){
                owned=local.getY()>=low&&local.getY()<=high+3;
            }
        }else owned=r.approachCells().contains(pos);
        var bearing=r.bearings().get(column(pos));
        if(!owned&&bearing!=null&&pos.getY()<=bearing.high())
            owned=pos.getY()>bearing.low()||pos.getY()==bearing.low()&&!BadlandsProductionPiece.stable(proposed,pos);
        if(!owned)return false;
        // Same ordinary state is harmless; never allow a repeated block-entity
        // placement to reset an existing source container's NBT.
        var now=target.getBlockState(pos);
        if(!now.hasBlockEntity()&&now.equals(proposed))return false;
        if(r.foreign().stream().anyMatch(box->box.isInside(pos)))return false;
        if(!sameRefs(target,r.references())||BadlandsProductionWitness.localWitness(level,target)
                .filter(w->w.fresh()&&w.lateVerified()&&w.instance().equals(i)).isEmpty())return false;
        if(r.externalBlocked().incrementAndGet()==1)LOG.info("RIFTSTRATA_BADLANDS_EXTERNAL_GUARD root={} chunk={} first={}",i.root(),target.getPos(),pos);
        return true;
    }
    private static boolean playersNear(ServerLevel level,ChunkPos chunk){
        int x=chunk.getMinBlockX(),z=chunk.getMinBlockZ();
        for(var p:level.players())if(p.getX()>=x-16&&p.getX()<=x+32&&p.getZ()>=z-16&&p.getZ()<=z+32)return true;
        return false;
    }
    @SubscribeEvent public static void freshLoad(ChunkEvent.Load e){
        if(!e.isNewChunk()||!(e.getLevel() instanceof ServerLevel level)||!(e.getChunk() instanceof LevelChunk chunk))return;
        var k=BadlandsProductionWitness.key(chunk);if(k==null)return;var r=completed.remove(k);if(r==null)return;
        if(r.externalBlocked().get()>0)LOG.info("RIFTSTRATA_BADLANDS_EXTERNAL_GUARD_TOTAL chunk={} blocked={}",chunk.getPos(),r.externalBlocked().get());
        boolean near=playersNear(level,chunk.getPos()),sameRefs=refs(chunk).equals(r.references());
        boolean sameWitness=BadlandsProductionWitness.localWitness(level,chunk).filter(w->w.instance().equals(r.initial().instance())&&w.lateVerified()).isPresent();
        if(near||!sameRefs||!sameWitness){
            LOG.info("RIFTSTRATA_BADLANDS_FIRST_LOAD_SKIPPED root={} chunk={} reason=exposure_or_identity near={} sameRefs={} sameWitness={}",r.initial().instance().root(),chunk.getPos(),near,sameRefs,sameWitness);return;
        }
        try{
            // Native adjacent ore and cave features can reach past a two-block
            // border. Recheck the complete exact authored mask of this still
            // fresh unexposed chunk, not merely its rim.
            var p=plan(chunk,r,false,LOAD_CAP);if(p.edits().isEmpty())return;
            synchronized(pending){
                var q=pending.computeIfAbsent(level,v->new ArrayDeque<>());
                if(q.size()>=MAX_PENDING){LOG.warn("RIFTSTRATA_BADLANDS_FIRST_LOAD_HOLD chunk={} pending cap",chunk.getPos());return;}
                q.addLast(new Ready(new WeakReference<>(chunk),r,p,level.getGameTime()));
            }
        }catch(Exception invalid){LOG.warn("RIFTSTRATA_BADLANDS_FIRST_LOAD_HOLD chunk={} reason={}",chunk.getPos(),invalid.toString());}
    }
    /** Existing main-thread world dispatch, bounded exact loaded identity only. */
    public static void tick(ServerLevel level){
        if(!Level.OVERWORLD.equals(level.dimension()))return;
        int remaining=MAX_WRITES_PER_TICK;
        for(int n=0;n<MAX_PER_TICK;n++){
            Ready ready;
            synchronized(pending){var q=pending.get(level);if(q==null||q.isEmpty()){pending.remove(level);return;}ready=q.removeFirst();}
            var chunk=ready.chunk().get();var r=ready.receipt();var p=ready.plan();
            if(chunk==null||level.getGameTime()-ready.tick()>2||level.getGameTime()<ready.tick()
                ||playersNear(level,chunk.getPos())||!refs(chunk).equals(r.references())
                ||level.getChunkSource().getChunkNow(chunk.getPos().x,chunk.getPos().z)!=chunk
                ||BadlandsProductionWitness.localWitness(level,chunk).filter(w->w.instance().equals(r.initial().instance())&&w.lateVerified()).isEmpty()
                ||!unchanged(chunk,p,r)){
                LOG.info("RIFTSTRATA_BADLANDS_FIRST_LOAD_SKIPPED root={} chunk={} reason=age_identity_snapshot_or_budget",r.initial().instance().root(),r.initial().chunk());continue;
            }
            if(p.edits().size()>remaining){
                // This transaction fits the next tick. Revalidate the original
                // immutable snapshot, age, player exposure and identity before
                // any write. The existing deadline makes backlog fail closed.
                synchronized(pending){pending.computeIfAbsent(level,v->new ArrayDeque<>()).addFirst(ready);}
                return;
            }
            var applied=new ArrayList<Change>();
            try{
                for(var edit:ordered(p)){
                    need(chunk.getBlockState(edit.pos()).equals(edit.before()),"first load changed source "+edit.pos());
                    chunk.setBlockState(edit.pos(),edit.target(),false);applied.add(edit);
                    need(chunk.getBlockState(edit.pos()).equals(edit.target()),"first load actual setter "+edit.pos());
                    level.getChunkSource().blockChanged(edit.pos());
                }
                chunk.setUnsaved(true);remaining-=applied.size();
                LOG.info("RIFTSTRATA_BADLANDS_FIRST_LOAD_READBACK root={} chunk={} checked={} edits={}",r.initial().instance().root(),chunk.getPos(),p.checked(),applied.size());
            }catch(Exception invalid){
                for(int j=applied.size()-1;j>=0;j--){var edit=applied.get(j);if(chunk.getBlockState(edit.pos()).equals(edit.target())){chunk.setBlockState(edit.pos(),edit.before(),false);level.getChunkSource().blockChanged(edit.pos());}}
                remaining-=applied.size();
                LOG.warn("RIFTSTRATA_BADLANDS_FIRST_LOAD_HOLD chunk={} reason={}",chunk.getPos(),invalid.toString());
            }
        }
    }
}
