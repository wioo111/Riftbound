package dev.riftstrata.world.abyss;

import com.mojang.logging.LogUtils;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.lang.ref.WeakReference;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BubbleColumnBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import org.slf4j.Logger;

/** A finite exact fresh-generation handoff. Source masks never persist into old/reloaded player chunks. */
@Mod.EventBusSubscriber(modid="riftstrata")
public final class MarineFreshSettlement {
    private static final Logger LOG=LogUtils.getLogger();
    private static final DeferredRegister<Feature<?>> FEATURES=DeferredRegister.create(ForgeRegistries.FEATURES,"riftstrata");
    static {FEATURES.register("marine_fresh_settlement",Top::new);}
    public static void register(IEventBus bus){FEATURES.register(bus);}
    private static final int MAX_PENDING=128,MAX_ROWS=262144,MAX_LOCAL=24576,MAX_GRAVITY_LOCAL=8192,MAX_EDITS=384,MAX_GRAVITY_EDITS=64,QUIET=80,MAX_AGE=1200;
    private static final Map<LevelChunkSection,Pending> PENDING=new WeakHashMap<>();
    private static final Map<ServerLevel,ArrayDeque<Ready>> READY=new WeakHashMap<>();
    private record Identity(WeakReference<ServerLevel> level,ChunkPos chunk,Map<Structure,Set<Long>> refs){}
    private static final class Pending {
        final Identity identity;final Set<Long> roots=new HashSet<>();final Int2ObjectOpenHashMap<BlockState> cells=new Int2ObjectOpenHashMap<>();boolean top;
        Pending(Identity identity){this.identity=identity;}
    }
    private static final class Ready {
        final Identity identity;final WeakReference<LevelChunk> chunk;final WeakReference<LevelChunkSection> section;final Int2ObjectOpenHashMap<BlockState> wet;final long born;int quiet;
        Ready(Identity id,LevelChunk chunk,Int2ObjectOpenHashMap<BlockState> wet,long born){identity=id;this.chunk=new WeakReference<>(chunk);section=new WeakReference<>(key(chunk));this.wet=wet;this.born=born;}
    }
    private MarineFreshSettlement(){}
    private static LevelChunkSection key(ChunkAccess c){return c.getSections()[0];}
    private static Map<Structure,Set<Long>> refs(ChunkAccess c){var out=new HashMap<Structure,Set<Long>>();for(var e:c.getAllReferences().entrySet())if(!e.getValue().isEmpty())out.put(e.getKey(),Set.copyOf(e.getValue()));return Map.copyOf(out);}
    private static boolean exact(Identity id,ServerLevel level,ChunkAccess c){return id.level().get()==level&&id.chunk().equals(c.getPos())&&id.refs().equals(refs(c));}
    private static int packed(BlockPos p){return (p.getX()&15)|((p.getZ()&15)<<4)|((p.getY()+2048)<<8);}
    private static BlockPos pos(ChunkPos c,int key){return new BlockPos(c.getMinBlockX()+(key&15),(key>>>8)-2048,c.getMinBlockZ()+((key>>>4)&15));}
    private static boolean sourceWet(BlockState s){return s!=null&&(s.is(Blocks.WATER)||s.is(Blocks.BUBBLE_COLUMN));}
    static synchronized boolean capture(WorldGenRegion region,ProtoChunk proto,long root,Map<BlockPos,BlockState> expected){
        if(proto.getClass()!=ProtoChunk.class||proto.isUpgrading()||proto.isOldNoiseGeneration()||proto.getStatus().isOrAfter(ChunkStatus.FULL)||!proto.getPos().equals(region.getCenter())){MarinePlacementWitness.invalidateNative(proto);return false;}
        var level=region.getLevel();var k=key(proto);var pending=PENDING.get(k);
        if(pending==null){if(PENDING.size()>=MAX_PENDING){LOG.warn("RIFTSTRATA_MARINE_SETTLE_HOLD capacity tile={}",proto.getPos());MarinePlacementWitness.invalidateNative(proto);return false;}pending=new Pending(new Identity(new WeakReference<>(level),proto.getPos(),refs(proto)));PENDING.put(k,pending);}
        if(pending.top||!exact(pending.identity,level,proto)){PENDING.remove(k);LOG.warn("RIFTSTRATA_MARINE_SETTLE_HOLD changed identity tile={}",proto.getPos());MarinePlacementWitness.invalidateNative(proto);return false;}
        int additions=0;
        for(var e:expected.entrySet()){
            var p=e.getKey();var s=e.getValue();if(s.hasBlockEntity())continue;
            if((p.getX()>>4)!=proto.getPos().x||(p.getZ()>>4)!=proto.getPos().z||p.getY()<region.getMinBuildHeight()||p.getY()>=region.getMaxBuildHeight()||p.getY()<-2048||p.getY()>2047){PENDING.remove(k);MarinePlacementWitness.invalidateNative(proto);return false;}
            var old=pending.cells.get(packed(p));if(old==null)additions++;else if(!old.equals(s)){PENDING.remove(k);LOG.warn("RIFTSTRATA_MARINE_SETTLE_HOLD conflicting mask tile={} pos={}",proto.getPos(),p);MarinePlacementWitness.invalidateNative(proto);return false;}
        }
        int total=0;for(var p:PENDING.values())total+=p.cells.size();
        if(pending.cells.size()+additions>MAX_LOCAL||total+additions>MAX_ROWS){PENDING.remove(k);LOG.warn("RIFTSTRATA_MARINE_SETTLE_HOLD row budget tile={}",proto.getPos());MarinePlacementWitness.invalidateNative(proto);return false;}
        pending.roots.add(root);for(var e:expected.entrySet())if(!e.getValue().hasBlockEntity())pending.cells.putIfAbsent(packed(e.getKey()),e.getValue());
        return true;
    }
    private static final class Top extends Feature<NoneFeatureConfiguration>{
        Top(){super(NoneFeatureConfiguration.CODEC);}
        @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> c){
            if(!(c.level() instanceof WorldGenRegion region))return false;
            synchronized(MarineFreshSettlement.class){if(PENDING.isEmpty())return false;}
            var q=region.getCenter();var supplied=region.getChunk(q.x,q.z,ChunkStatus.CARVERS,false);
            if(supplied==null||supplied.getClass()!=ProtoChunk.class||supplied.isUpgrading()||supplied.isOldNoiseGeneration())return false;
            Pending p;synchronized(MarineFreshSettlement.class){p=PENDING.get(key(supplied));if(p==null||p.top)return false;p.top=true;}
            if(!exact(p.identity,region.getLevel(),supplied)||!repair(region,supplied,p.cells,MAX_EDITS,"feature")){synchronized(MarineFreshSettlement.class){PENDING.remove(key(supplied));}MarinePlacementWitness.invalidateNative(supplied);return false;}
            return true;
        }
    }
    private static boolean playerNear(ServerLevel level,ChunkPos c){for(var p:level.players())if(p.isAlive()&&p.getX()>=c.getMinBlockX()-16&&p.getX()<=c.getMaxBlockX()+17&&p.getZ()>=c.getMinBlockZ()-16&&p.getZ()<=c.getMaxBlockZ()+17)return true;return false;}
    private static boolean accepted(BlockState wanted,BlockState actual){return wanted.equals(actual)||MarineAdaptivePiece.wetEquivalent(wanted,actual);}
    private record Edit(BlockPos pos,BlockState old,BlockState wanted){}
    private static boolean replaceable(BlockState wanted,BlockState actual){
        if(actual.hasBlockEntity()||wanted.hasBlockEntity()||actual.is(Blocks.BEDROCK))return false;
        // Intentional authored neighbour-dependent properties (rails, redstone, fences, etc.) remain native.
        if(wanted.getBlock()==actual.getBlock()&&!wanted.is(Blocks.BUBBLE_COLUMN)&&!wanted.is(Blocks.WATER))return false;
        return MarineAdaptivePiece.nativeTerrain(actual)||wanted.is(Blocks.BUBBLE_COLUMN)&&actual.is(Blocks.BUBBLE_COLUMN);
    }
    private static boolean gravityAllowed(BlockState wanted,BlockState actual){
        if(!sourceWet(wanted))return false;
        return actual.is(Blocks.SAND)||actual.is(Blocks.RED_SAND)||actual.is(Blocks.GRAVEL)||wanted.is(Blocks.BUBBLE_COLUMN)&&(actual.is(Blocks.WATER)||actual.is(Blocks.BUBBLE_COLUMN));
    }
    private static boolean base(ChunkAccess chunk,Int2ObjectOpenHashMap<BlockState> mask,int k,BlockState wanted){
        if(!wanted.is(Blocks.BUBBLE_COLUMN))return true;
        for(int i=k-256;i>=0;i-=256){
            var state=mask.get(i);if(state==null)return false;
            var actual=chunk.getBlockState(pos(chunk.getPos(),i));if(actual.hasBlockEntity())return false;
            if(state.is(Blocks.BUBBLE_COLUMN)){if(state.getValue(BubbleColumnBlock.DRAG_DOWN)!=wanted.getValue(BubbleColumnBlock.DRAG_DOWN)||!accepted(state,actual)&&!replaceable(state,actual))return false;continue;}
            return state.is(wanted.getValue(BubbleColumnBlock.DRAG_DOWN)?Blocks.MAGMA_BLOCK:Blocks.SOUL_SAND)&&(actual.equals(state)||replaceable(state,actual));
        }
        return false;
    }
    private static boolean repair(net.minecraft.world.level.WorldGenLevel level,ChunkAccess chunk,Int2ObjectOpenHashMap<BlockState> mask,int cap,String phase){return repair0(chunk,mask,cap,phase,(p,s)->level.setBlock(p,s,18));}
    private static boolean repair(ServerLevel level,ChunkAccess chunk,Int2ObjectOpenHashMap<BlockState> mask,int cap,String phase){return repair0(chunk,mask,cap,phase,(p,s)->level.setBlock(p,s,18));}
    @FunctionalInterface private interface Setter{boolean set(BlockPos p,BlockState s);}
    private static boolean repair0(ChunkAccess chunk,Int2ObjectOpenHashMap<BlockState> mask,int cap,String phase,Setter setter){
        var edits=new ArrayList<Edit>();
        for(var e:mask.int2ObjectEntrySet()){
            var p=pos(chunk.getPos(),e.getIntKey());var wanted=e.getValue();var actual=chunk.getBlockState(p);
            if(accepted(wanted,actual))continue;
            // Same non-fluid authored state can legitimately update neighbour-dependent properties.
            if(wanted.getBlock()==actual.getBlock()&&!wanted.is(Blocks.BUBBLE_COLUMN)&&!wanted.is(Blocks.WATER))continue;
            if(edits.size()>=cap||chunk.getBlockEntity(p)!=null||!replaceable(wanted,actual)||phase.equals("gravity_once")&&!gravityAllowed(wanted,actual)||!base(chunk,mask,e.getIntKey(),wanted)){LOG.warn("RIFTSTRATA_MARINE_SETTLE_HOLD phase={} tile={} pos={} wanted={} actual={}",phase,chunk.getPos(),p,wanted,actual);return false;}
            edits.add(new Edit(p,actual,wanted));
        }
        edits.sort(Comparator.comparingInt(e->e.wanted().is(Blocks.BUBBLE_COLUMN)?2:e.wanted().getFluidState().isEmpty()&&!e.wanted().isAir()?0:1));
        int used=0;
        for(var e:edits){if(!chunk.getBlockState(e.pos()).equals(e.old())||!setter.set(e.pos(),e.wanted())){rollback(setter,edits,used);LOG.warn("RIFTSTRATA_MARINE_SETTLE_HOLD mutation phase={} tile={}",phase,chunk.getPos());return false;}used++;}
        for(var e:edits)if(!accepted(e.wanted(),chunk.getBlockState(e.pos()))){rollback(setter,edits,used);LOG.warn("RIFTSTRATA_MARINE_SETTLE_HOLD readback phase={} tile={}",phase,chunk.getPos());return false;}
        LOG.info("RIFTSTRATA_MARINE_SETTLE_NATIVE phase={} tile={} mask={} edits={}",phase,chunk.getPos(),mask.size(),edits.size());return true;
    }
    private static void rollback(Setter setter,List<Edit> edits,int used){for(int i=used-1;i>=0;i--)setter.set(edits.get(i).pos(),edits.get(i).old());}
    private static Int2ObjectOpenHashMap<BlockState> exposed(Pending p){
        var wet=new Int2ObjectOpenHashMap<BlockState>();int[] keys=p.cells.keySet().toIntArray();java.util.Arrays.sort(keys);
        boolean[] open=new boolean[256];int[] previous=new int[256];java.util.Arrays.fill(previous,Integer.MAX_VALUE);
        for(int i=keys.length-1;i>=0;i--){
            int k=keys[i],col=k&255;var state=p.cells.get(k);
            if(!sourceWet(state))continue;
            boolean exposed=previous[col]==k+256?open[col]:p.cells.get(k+256)==null;
            previous[col]=k;open[col]=exposed;if(!exposed)continue;
            wet.put(k,state);
            if(state.is(Blocks.BUBBLE_COLUMN)){var below=p.cells.get(k-256);if(below!=null&&(below.is(Blocks.SOUL_SAND)||below.is(Blocks.MAGMA_BLOCK)))wet.put(k-256,below);}
            if(wet.size()>MAX_GRAVITY_LOCAL)return null;
        }
        return wet;
    }
    @SubscribeEvent public static synchronized void onLoad(ChunkEvent.Load event){
        if(!(event.getLevel() instanceof ServerLevel level)||!(event.getChunk() instanceof LevelChunk chunk)||!level.getServer().isSameThread())return;
        Pending p=PENDING.remove(key(chunk));if(p==null)return;
        if(!event.isNewChunk()||!p.top||!exact(p.identity,level,chunk)){MarinePlacementWitness.invalidateNative(chunk);return;}
        if(playerNear(level,chunk.getPos())){LOG.info("RIFTSTRATA_MARINE_SETTLE_SKIP_PLAYER phase=load tile={}",chunk.getPos());MarinePlacementWitness.invalidateNative(chunk);return;}
        if(!repair(level,chunk,p.cells,MAX_EDITS,"new_chunk")){MarinePlacementWitness.invalidateNative(chunk);return;}
        var wet=exposed(p);if(wet==null){LOG.warn("RIFTSTRATA_MARINE_SETTLE_HOLD gravity mask budget tile={}",chunk.getPos());MarinePlacementWitness.invalidateNative(chunk);return;}if(wet.isEmpty())return;
        var q=READY.computeIfAbsent(level,l->new ArrayDeque<>());int rows=0;for(var r:q)rows+=r.wet.size();
        if(q.size()>=MAX_PENDING||rows+wet.size()>131072){LOG.warn("RIFTSTRATA_MARINE_SETTLE_HOLD gravity queue budget tile={}",chunk.getPos());MarinePlacementWitness.invalidateNative(chunk);return;}
        q.addLast(new Ready(p.identity,chunk,wet,level.getGameTime()));
    }
    private static boolean flight(ServerLevel level,Ready r){
        var c=r.identity.chunk();var bounds=new AABB(c.getMinBlockX(),level.getMinBuildHeight(),c.getMinBlockZ(),c.getMaxBlockX()+1,level.getMaxBuildHeight(),c.getMaxBlockZ()+1);
        int[] lowest=new int[256];java.util.Arrays.fill(lowest,Integer.MAX_VALUE);
        for(int k:r.wet.keySet())lowest[k&255]=Math.min(lowest[k&255],pos(c,k).getY());
        for(var e:level.getEntitiesOfClass(FallingBlockEntity.class,bounds)){
            var p=e.blockPosition();if(p.getY()>=lowest[packed(p)&255])return true;
        }
        return false;
    }
    @SubscribeEvent public static synchronized void tick(TickEvent.LevelTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!(e.level instanceof ServerLevel level))return;var q=READY.get(level);if(q==null)return;
        int budget=q.size(),due=0;for(int i=0;i<budget;i++){
            var r=q.removeFirst();var chunk=r.chunk.get();var c=r.identity.chunk();
            if(chunk==null||r.section.get()!=key(chunk)||level.getChunkSource().getChunkNow(c.x,c.z)!=chunk)continue;
            if(level.getGameTime()-r.born>MAX_AGE){MarinePlacementWitness.invalidateNative(chunk);continue;}
            if(playerNear(level,c)){LOG.info("RIFTSTRATA_MARINE_SETTLE_SKIP_PLAYER phase=gravity tile={}",c);MarinePlacementWitness.invalidateNative(chunk);continue;}
            if(level.isPositionEntityTicking(new BlockPos(c.getMiddleBlockX(),level.getSeaLevel(),c.getMiddleBlockZ())))r.quiet++;else r.quiet=0;
            if(r.quiet<QUIET||due>=8){q.addLast(r);continue;}due++;
            if(!exact(r.identity,level,chunk)){MarinePlacementWitness.invalidateNative(chunk);continue;}
            if(flight(level,r)){LOG.warn("RIFTSTRATA_MARINE_SETTLE_HOLD phase=gravity falling in flight tile={}",c);MarinePlacementWitness.invalidateNative(chunk);continue;}
            if(!repair(level,chunk,r.wet,MAX_GRAVITY_EDITS,"gravity_once"))MarinePlacementWitness.invalidateNative(chunk);
        }
        if(q.isEmpty())READY.remove(level);
    }
    @SubscribeEvent public static synchronized void onUnload(ChunkEvent.Unload e){if(e.getLevel() instanceof ServerLevel level){PENDING.remove(key(e.getChunk()));var q=READY.get(level);if(q!=null){q.removeIf(r->{if(r.chunk.get()==e.getChunk()){MarinePlacementWitness.invalidateNative(e.getChunk());return true;}return false;});if(q.isEmpty())READY.remove(level);}}}
    @SubscribeEvent public static synchronized void onLevelUnload(LevelEvent.Unload e){if(e.getLevel() instanceof ServerLevel level){READY.remove(level);PENDING.values().removeIf(p->p.identity.level().get()==level);}}
    private static synchronized void playerEdit(ServerLevel level,BlockPos p){var q=READY.get(level);if(q==null)return;var c=new ChunkPos(p);q.removeIf(r->{if(Math.abs(r.identity.chunk().x-c.x)<=1&&Math.abs(r.identity.chunk().z-c.z)<=1){var active=r.chunk.get();if(active!=null)MarinePlacementWitness.invalidateNative(active);return true;}return false;});if(q.isEmpty())READY.remove(level);}
    @SubscribeEvent public static void place(BlockEvent.EntityPlaceEvent e){if(e.getLevel() instanceof ServerLevel level&&e.getEntity() instanceof Player)playerEdit(level,e.getPos());}
    @SubscribeEvent public static void broken(BlockEvent.BreakEvent e){if(e.getLevel() instanceof ServerLevel level)playerEdit(level,e.getPos());}
    @SubscribeEvent public static void interact(PlayerInteractEvent.RightClickBlock e){if(e.getLevel() instanceof ServerLevel level)playerEdit(level,e.getPos());}
    public static synchronized int pending(ServerLevel level){var q=READY.get(level);return q==null?0:q.size();}
}
