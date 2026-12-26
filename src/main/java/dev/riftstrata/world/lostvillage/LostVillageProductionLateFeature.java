package dev.riftstrata.world.lostvillage;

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
import net.minecraft.world.level.block.entity.BlockEntity;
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
public final class LostVillageProductionLateFeature extends Feature<NoneFeatureConfiguration> {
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
    private record Plan(List<Change> edits,Map<BlockPos,BlockState> snapshot,int checked,Map<Long,Bearing> bearings){}
    private record Bearing(int low,int high){}
    private record Receipt(LostVillageProductionWitness.Witness initial,List<BoundingBox> foreign,Map<Structure,Set<Long>> references,
                           Map<Long,Bearing> bearings,Set<BlockPos> routeCells,java.util.concurrent.atomic.AtomicInteger externalBlocked){}
    private static long column(BlockPos p){return BlockPos.asLong(p.getX(),0,p.getZ());}
    private record Ready(WeakReference<LevelChunk> chunk,Receipt receipt,Plan plan,long tick){}
    public LostVillageProductionLateFeature(){super(NoneFeatureConfiguration.CODEC);}
    public LostVillageProductionLateFeature(Codec<NoneFeatureConfiguration> codec){super(codec);}
    private static boolean fresh(ChunkAccess c){return c!=null&&c.getClass()==ProtoChunk.class&&!c.isUpgrading()&&!c.isOldNoiseGeneration()&&!c.getStatus().isOrAfter(ChunkStatus.FEATURES);}
    private static Map<Structure,Set<Long>> refs(ChunkAccess c){
        var out=new HashMap<Structure,Set<Long>>();
        for(var e:c.getAllReferences().entrySet()){var rows=new HashSet<Long>();for(long v:e.getValue())rows.add(v);out.put(e.getKey(),Set.copyOf(rows));}
        return Map.copyOf(out);
    }
    /** Exact direct refs equality, no temporary maps for the native write hot path. */
    private static boolean sameRefs(ChunkAccess target,Map<Structure,Set<Long>> expected){
        var actual=target.getAllReferences();
        if(actual.size()!=expected.size())return false;
        for(var e:actual.entrySet()){
            var match=expected.get(e.getKey());if(match==null||match.size()!=e.getValue().size())return false;
            for(long ref:e.getValue())if(!match.contains(ref))return false;
        }return true;
    }
    private static boolean authoredColumn(LostVillageProductionStructure.Instance i,BlockPos local){
        return local.getX()>=0&&local.getX()<144&&local.getZ()>=0&&local.getZ()<144;
    }
    private static Receipt withActualProtection(ChunkAccess target,Receipt receipt,Plan plan){
        // Retain the exact stable native contact discovered BEFORE filling,
        // including an extension below the earlier contact. A re-scan after
        // fill would stop at our own masonry and lose the actual bearing.
        var bearings=plan.bearings();
        need(bearings.size()==receipt.initial().footings().size(),"incomplete actual protected bearings");
        for(var old:receipt.initial().footings().entrySet()){
            var bottom=old.getKey();var b=bearings.get(column(bottom));
            need(b!=null&&b.low()<=old.getValue()&&b.high()==bottom.getY()-1&&LostVillageProductionPiece.stable(target.getBlockState(bottom.atY(b.low())),bottom.atY(b.low())),"missing actual protected bearing "+bottom);
        }
        var i=receipt.initial().instance();var at=i.local(new BlockPos(target.getPos().getMiddleBlockX(),i.origin().getY(),target.getPos().getMiddleBlockZ()));
        var route=new HashSet<BlockPos>();
        if(!authoredColumn(i,at))for(var c:LostVillageApproach.plan(i).cells()){
            var q=i.world(c.local());if(new ChunkPos(q).equals(target.getPos()))route.add(q);
        }
        return new Receipt(receipt.initial(),receipt.foreign(),receipt.references(),bearings,Set.copyOf(route),receipt.externalBlocked());
    }
    /** Called only for external-center WorldGenRegion.setBlock, with that exact
     * already-supplied target. Do not acquire any world or neighbor chunk.
     * Completed receipts are weak section keys, removed on first FULL load. */
    public static boolean protectsExternalWrite(ServerLevel level,ChunkAccess target,BlockPos pos,BlockState proposed){
        if(target==null||target.getClass()!=ProtoChunk.class||target.isUpgrading()||target.isOldNoiseGeneration()||
            target.getStatus().isOrAfter(ChunkStatus.FULL)||!new ChunkPos(pos).equals(target.getPos())||
            pos.getY()<target.getMinBuildHeight()||pos.getY()>=target.getMaxBuildHeight())return false;
        var key=LostVillageProductionWitness.key(target);var receipt=key==null?null:completed.get(key);
        if(receipt==null||!receipt.initial().chunk().equals(target.getPos()))return false;
        var instance=receipt.initial().instance();var q=instance.local(pos);
        boolean owned=false;
        if(authoredColumn(instance,q)){
            int low=LostVillageProductionSource.metadata().lower(q.getX(),q.getZ());
            int high=LostVillageProductionSource.metadata().upper(q.getX(),q.getZ());
            owned=high!=255&&q.getY()>=low&&q.getY()<=high+3;
        }else owned=receipt.routeCells().contains(pos);
        var bearing=receipt.bearings().get(column(pos));
        if(!owned&&bearing!=null)owned=pos.getY()<=bearing.high()&&(pos.getY()>bearing.low()||pos.getY()==bearing.low()&&!LostVillageProductionPiece.stable(proposed,pos));
        if(!owned)return false;
        var witness=LostVillageProductionWitness.localWitness(level,target);
        if(witness.isEmpty()||!witness.get().fresh()||!witness.get().lateVerified()||!witness.get().instance().equals(instance)
            ||!sameRefs(target,receipt.references()))return false;
        // No prospective foreign write can be suppressed solely by our source
        // reservation. Actual previously protected foreign boxes still win.
        for(var box:receipt.foreign())if(box.isInside(pos))return false;
        var before=target.getBlockState(pos);
        // An identical external BE placement is not a no-op: the native
        // setter may reset its pending authored loot/interaction data.
        if(!before.hasBlockEntity()&&before.equals(proposed))return false;
        if(receipt.externalBlocked().incrementAndGet()==1)
            LOG.info("RIFTSTRATA_LOST_VILLAGE_EXTERNAL_GUARD root={} chunk={} first={}",instance.root(),target.getPos(),pos);
        return true;
    }
    private static List<BoundingBox> copy(List<BoundingBox> rows){
        return rows.stream().map(b->new BoundingBox(b.minX(),b.minY(),b.minZ(),b.maxX(),b.maxY(),b.maxZ())).toList();
    }
    private static boolean boundary(BlockPos p){int x=p.getX()&15,z=p.getZ()&15;return x<2||x>13||z<2||z>13;}
    private static boolean natural(BlockState s){
        if(!BuiltInRegistries.BLOCK.getKey(s.getBlock()).getNamespace().equals("minecraft")||!LostVillageProductionPiece.adaptiveReplaceable(s))return false;
        return !s.is(BlockTags.LEAVES)||!s.hasProperty(BlockStateProperties.PERSISTENT)||!s.getValue(BlockStateProperties.PERSISTENT);
    }
    private static boolean connectedEquivalent(BlockState now,BlockState expected){
        if(now.getBlock()!=expected.getBlock()||!now.getFluidState().equals(expected.getFluidState()))return false;
        for(var key:expected.getProperties())if(!CONNECTION.contains(key.getName())&&!Objects.equals(now.getValues().get(key),expected.getValues().get(key)))return false;
        return true;
    }
    /** Authored persistent oak leaves do not decay at any native distance.
     * TreeFeature and LeavesBlock's scheduled tick may recalculate precisely
     * that property, with unchanged block identity, persistence and fluid.
     * This is read-only source acceptance, never a replacement permission. */
    static boolean persistentOakDistanceEquivalent(BlockState now,BlockState expected){
        return now.is(Blocks.OAK_LEAVES)&&expected.is(Blocks.OAK_LEAVES)
            &&now.getValue(LeavesBlock.PERSISTENT)&&expected.getValue(LeavesBlock.PERSISTENT)
            &&now.equals(expected.setValue(LeavesBlock.DISTANCE,now.getValue(LeavesBlock.DISTANCE)));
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
            if(now.equals(expected)||connectedEquivalent(now,expected)||persistentOakDistanceEquivalent(now,expected)){
                if(expected.hasBlockEntity()){
                    var be=chunk.getBlockEntity(p);
                    var tag=be==null?chunk.getBlockEntityNbt(p):be.saveWithFullMetadata();
                    need(tag!=null,"source block entity missing "+p);
                    var loot=LostVillageProductionSource.metadata().caches.get(local);
                    if(loot!=null)need(tag.getString("LootTable").equals(loot.table().toString()),"source cache identity changed "+p);
                    var deposit=LostVillageProductionSource.metadata().archaeology.get(local);
                    if(deposit!=null)need(LostVillageProductionPiece.validArchaeologyTag(tag,deposit.table())
                        &&chunk.getBlockState(p.below()).is(Blocks.MOSSY_COBBLESTONE),"authored unopened archaeology identity changed "+p);

                    var markers=LostVillageProductionSource.metadata().markers;
                    if(local.equals(markers.get("forge_cage")))need(LostVillageProductionPiece.validForgeTag(tag),"authored forge cage identity changed "+p);
                    if(local.equals(markers.get("sign")))need(LostVillageProductionPiece.validBoardTag(tag),"authored sign identity changed "+p);
                }
                return;
            }
            need(!expected.hasBlockEntity(),"source block entity must not be recreated "+p);
            if(LostVillageProductionPiece.protectedCell(chunk,p,receipt.foreign())){
                logProtectedSourceDelta(p,local,now,expected);
                throw new IllegalStateException("protected source delta "+p);
            }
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
        /** Failure-only diagnostic. Direct existing maps are read; do not use
         * LevelChunk.getBlockEntity (may instantiate pending data), world
         * registry lookup, neighbor reads, or serialize any block entity. */
        void logProtectedSourceDelta(BlockPos p,BlockPos local,BlockState now,BlockState expected){
            try{
                var nbt=chunk.getBlockEntityNbt(p);
                BlockEntity be=chunk instanceof ProtoChunk proto?proto.getBlockEntities().get(p)
                    :chunk instanceof LevelChunk level?level.getBlockEntities().get(p):null;
                var matching=receipt.foreign().stream().filter(b->b.isInside(p)).toList();
                var refs=receipt.references().entrySet().stream().map(e->e.getKey().getClass().getSimpleName()+
                    e.getValue().stream().sorted().map(v->new ChunkPos(v).toString()).toList()).sorted().toList();
                LOG.warn("RIFTSTRATA_LOST_VILLAGE_PROTECTED_SOURCE_DETAIL root={} chunk={} local={} pos={} expected={} actual={} phase={} border={} status={} chunkClass={} upgrading={} oldNoise={} pendingBe={} pendingBeId={} existingBe={} existingBeId={} foreignCount={} foreignBoxes={} initialRefs={}",
                    receipt.initial().instance().root(),chunk.getPos(),local,p,expected,now,
                    chunk instanceof ProtoChunk?"top_layer":"first_load",border,chunk.getStatus(),chunk.getClass().getSimpleName(),
                    chunk.isUpgrading(),chunk.isOldNoiseGeneration(),nbt!=null,nbt==null?"none":nbt.getString("id"),be!=null,
                    be==null?"none":BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(be.getType()),matching.size(),matching.stream().limit(8).toList(),refs);
            }catch(RuntimeException diagnostic){
                // The original protected-cell HOLD is authoritative, even if a
                // diagnostic cannot be constructed for a custom native type.
                LOG.warn("RIFTSTRATA_LOST_VILLAGE_PROTECTED_SOURCE_DETAIL_UNAVAILABLE root={} chunk={} pos={} reason={}",
                    receipt.initial().instance().root(),chunk.getPos(),p,diagnostic.getClass().getSimpleName());
            }
        }
        void add(BlockPos p,BlockState now,BlockState target){
            if(now.equals(target))return;
            var prev=edits.putIfAbsent(p,new Change(p,now,target));
            need(prev==null||prev.before().equals(now)&&prev.target().equals(target),"conflicting exact typed operations "+p);
            snapshot.putIfAbsent(p,now);
            need(edits.size()<=cap,"local actual write budget "+cap);
        }
        void footing(BlockPos bottom,int oldFoot,LostVillageProductionSource.Tile tile,BlockState[] palette){
            if(!in(bottom))return;
            need(oldFoot<bottom.getY()&&oldFoot>=chunk.getMinBuildHeight(),"invalid initial footing");
            int stableY=bottom.getY()-1;
            var chain=new ArrayList<BlockPos>();var guard=new ArrayList<BlockPos>();
            for(;stableY>=chunk.getMinBuildHeight();stableY--){
                var q=bottom.atY(stableY);var old=chunk.getBlockState(q);checked++;
                need(!LostVillageProductionPiece.protectedCell(chunk,q,receipt.foreign()),"protected footing "+q);
                // The originally proven native contact is the lower bound, not
                // the first authored fill cell immediately below the floor.
                guard.add(q);
                if(LostVillageProductionPiece.stable(old,q)){if(stableY<=oldFoot)break;else continue;}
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
            for(var q:guard)snapshot.put(q,chunk.getBlockState(q));
            for(var q:chain){
                var old=chunk.getBlockState(q);snapshot.put(q,old);
                var l=receipt.initial().instance().local(q);BlockState target=LostVillageProductionPiece.STRATUM;
                if(tile!=null&&l.getY()>=0&&l.getY()<64){
                    var source=palette[tile.state(l.getX(),l.getY(),l.getZ())];
                    if(LostVillageProductionPiece.stable(source,q))target=source;
                }
                add(q,old,target);
            }
        }
        Plan done(){return new Plan(List.copyOf(edits.values()),Map.copyOf(snapshot),checked,Map.copyOf(bearings));}
    }
    private static Plan plan(ChunkAccess chunk,Receipt receipt,boolean border,int cap)throws Exception{
        var i=receipt.initial().instance();var b=new Builder(chunk,receipt,border,cap);
        var c=chunk.getPos();var local=i.local(new BlockPos(c.getMiddleBlockX(),i.origin().getY(),c.getMiddleBlockZ()));
        boolean authored=local.getX()>=0&&local.getX()<144&&local.getZ()>=0&&local.getZ()<144;
        LostVillageProductionSource.Tile tile=null;BlockState[] palette=LostVillageProductionSource.states(i.rotation());
        if(authored){
            int lx=local.getX()&~15,lz=local.getZ()&~15;tile=LostVillageProductionSource.tile(lx,lz);
            for(int x=lx;x<lx+16;x++)for(int z=lz;z<lz+16;z++){
                int lo=LostVillageProductionSource.metadata().lower(x,z),hi=LostVillageProductionSource.metadata().upper(x,z);
                if(hi==255)continue;
                for(int y=lo;y<=hi+3;y++){
                    var q=new BlockPos(x,y,z);var p=i.world(q);
                    b.check(p,y<64?palette[tile.state(x,y,z)]:Blocks.AIR.defaultBlockState(),q);
                }
            }
        }else{
            for(var row:LostVillageApproach.plan(i).cells()){var q=row.local();b.check(i.world(q),row.state().rotate(i.rotation()),q);}
        }
        for(var e:receipt.initial().footings().entrySet()){
            var previous=receipt.bearings().get(column(e.getKey()));
            b.footing(e.getKey(),previous==null?e.getValue():Math.min(e.getValue(),previous.low()),tile,palette);
        }
        return b.done();
    }
    private static boolean unchanged(ChunkAccess chunk,Plan p,Receipt r){
        for(var e:p.snapshot().entrySet())if(!chunk.getBlockState(e.getKey()).equals(e.getValue()))return false;
        for(var e:p.edits())if(LostVillageProductionPiece.protectedCell(chunk,e.pos(),r.foreign()))return false;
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
        var found=LostVillageProductionWitness.localWitness(region.getLevel(),chunk);
        if(found.isEmpty()||!found.get().fresh())return false;
        var w=found.get();var foreign=new ArrayList<BoundingBox>();
        if(!LostVillageProductionPiece.clearForeign(region,chunk,w.instance(),foreign))return false;
        var r=new Receipt(w,copy(foreign),refs(chunk),Map.of(),Set.of(),new java.util.concurrent.atomic.AtomicInteger());var applied=new ArrayList<Change>();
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
            var protectedReceipt=withActualProtection(chunk,r,p);
            LostVillageProductionWitness.noteLate(chunk,w);
            var k=LostVillageProductionWitness.key(chunk);if(k!=null)completed.put(k,protectedReceipt);
            LOG.info("RIFTSTRATA_LOST_VILLAGE_LATE_READBACK root={} chunk={} checked={} edits={}",w.instance().root(),center,p.checked(),applied.size());
            return !applied.isEmpty();
        }catch(Exception invalid){
            for(int j=applied.size()-1;j>=0;j--){var e=applied.get(j);if(chunk.getBlockState(e.pos()).equals(e.target()))region.setBlock(e.pos(),e.before(),2);}
            LOG.warn("RIFTSTRATA_LOST_VILLAGE_LATE_HOLD root={} chunk={} reason={}",w.instance().root(),center,invalid.toString());return false;
        }
    }
    private static boolean playersNear(ServerLevel level,ChunkPos chunk){
        int x=chunk.getMinBlockX(),z=chunk.getMinBlockZ();
        for(var p:level.players())if(p.getX()>=x-16&&p.getX()<=x+32&&p.getZ()>=z-16&&p.getZ()<=z+32)return true;
        return false;
    }
    @SubscribeEvent public static void freshLoad(ChunkEvent.Load e){
        if(!e.isNewChunk()||!(e.getLevel() instanceof ServerLevel level)||!(e.getChunk() instanceof LevelChunk chunk))return;
        var k=LostVillageProductionWitness.key(chunk);if(k==null)return;var r=completed.remove(k);if(r==null)return;
        if(r.externalBlocked().get()>0)LOG.info("RIFTSTRATA_LOST_VILLAGE_EXTERNAL_GUARD_TOTAL chunk={} blocked={}",chunk.getPos(),r.externalBlocked().get());
        boolean near=playersNear(level,chunk.getPos()),sameRefs=refs(chunk).equals(r.references());
        boolean sameWitness=LostVillageProductionWitness.localWitness(level,chunk).filter(w->w.instance().equals(r.initial().instance())&&w.lateVerified()).isPresent();
        if(near||!sameRefs||!sameWitness){
            LOG.info("RIFTSTRATA_LOST_VILLAGE_FIRST_LOAD_SKIPPED root={} chunk={} reason=exposure_or_identity near={} sameRefs={} sameWitness={}",r.initial().instance().root(),chunk.getPos(),near,sameRefs,sameWitness);return;
        }
        try{
            // Native adjacent ore and cave features can reach past a two-block
            // border. Recheck the complete exact authored mask of this still
            // fresh unexposed chunk, not merely its rim.
            var p=plan(chunk,r,false,LOAD_CAP);if(p.edits().isEmpty())return;
            synchronized(pending){
                var q=pending.computeIfAbsent(level,v->new ArrayDeque<>());
                if(q.size()>=MAX_PENDING){LOG.warn("RIFTSTRATA_LOST_VILLAGE_FIRST_LOAD_HOLD chunk={} pending cap",chunk.getPos());return;}
                q.addLast(new Ready(new WeakReference<>(chunk),r,p,level.getGameTime()));
            }
        }catch(Exception invalid){LOG.warn("RIFTSTRATA_LOST_VILLAGE_FIRST_LOAD_HOLD chunk={} reason={}",chunk.getPos(),invalid.toString());}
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
                ||LostVillageProductionWitness.localWitness(level,chunk).filter(w->w.instance().equals(r.initial().instance())&&w.lateVerified()).isEmpty()
                ||!unchanged(chunk,p,r)){
                LOG.info("RIFTSTRATA_LOST_VILLAGE_FIRST_LOAD_SKIPPED root={} chunk={} reason=age_identity_snapshot_or_budget",r.initial().instance().root(),r.initial().chunk());continue;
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
                LOG.info("RIFTSTRATA_LOST_VILLAGE_FIRST_LOAD_READBACK root={} chunk={} checked={} edits={}",r.initial().instance().root(),chunk.getPos(),p.checked(),applied.size());
            }catch(Exception invalid){
                for(int j=applied.size()-1;j>=0;j--){var edit=applied.get(j);if(chunk.getBlockState(edit.pos()).equals(edit.target())){chunk.setBlockState(edit.pos(),edit.before(),false);level.getChunkSource().blockChanged(edit.pos());}}
                remaining-=applied.size();
                LOG.warn("RIFTSTRATA_LOST_VILLAGE_FIRST_LOAD_HOLD chunk={} reason={}",chunk.getPos(),invalid.toString());
            }
        }
    }
}
