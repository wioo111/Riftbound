package dev.riftstrata.world.abyss;

import com.mojang.logging.LogUtils;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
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
    private static final int MAX_PENDING=128,MAX_ROWS=262144,MAX_LOCAL=24576,MAX_GRAVITY_LOCAL=8192,MAX_CONTACTS_LOCAL=512,MAX_EDITS=384,MAX_GRAVITY_EDITS=64,QUIET=80,MAX_AGE=1200,MAX_GRAVITY_LIFETIME=6000;
    private static final Map<LevelChunkSection,Pending> PENDING=new WeakHashMap<>();
    private static final Map<ServerLevel,ArrayDeque<Ready>> READY=new WeakHashMap<>();
    private static final Map<ServerLevel,Ready> ACTIVE=new WeakHashMap<>();
    private enum Stage { NEW_CHUNK, GRAVITY }
    private record Identity(WeakReference<ServerLevel> level,ChunkPos chunk,Map<Structure,Set<Long>> refs){}
    private record Owner(Structure structure,long root){}
    private static final class Pending {
        final Identity identity;final Set<Owner> owners=new HashSet<>();final Int2ObjectOpenHashMap<BlockState> cells=new Int2ObjectOpenHashMap<>();final BitSet authored=new BitSet(),occupied=new BitSet();final Int2LongOpenHashMap contacts=new Int2LongOpenHashMap();boolean top;
        Pending(Identity identity){this.identity=identity;}
    }
    private static final class Ready {
        final Identity identity;final WeakReference<LevelChunk> chunk;final WeakReference<LevelChunkSection> section;
        final Int2ObjectOpenHashMap<BlockState> cells;final long born;final Stage stage;final Set<Owner> owners;final BitSet authored,occupied;final Int2LongOpenHashMap contacts;
        int quiet,activeTicks;long observedTick=Long.MIN_VALUE,nextFootingAttempt=Long.MIN_VALUE;boolean footingWaitLogged;volatile boolean canceled;
        /** Count unique real world game ticks only. A queue revisit in the
         * same END never advances quiet/active twice; any unavailable or
         * skipped tick interrupts the actual consecutive gravity settle. */
        void observeGravity(long now,boolean ticking){
            if(observedTick==now){if(!ticking)quiet=0;return;}
            if(observedTick==Long.MIN_VALUE||now!=observedTick+1||!ticking)quiet=0;
            observedTick=now;
            if(ticking){activeTicks++;quiet++;}
        }
        Ready(Identity id,LevelChunk chunk,Int2ObjectOpenHashMap<BlockState> cells,long born,Stage stage,Set<Owner> owners,BitSet authored,BitSet occupied,Int2LongOpenHashMap contacts){
            identity=id;this.chunk=new WeakReference<>(chunk);section=new WeakReference<>(key(chunk));this.cells=cells;this.born=born;this.stage=stage;this.owners=owners;this.authored=authored;this.occupied=occupied;this.contacts=contacts;
        }
    }
    /** Both the queued and in-flight full mask count against the original
     * pending budget; handing off an entry never increases that budget. */
    private static int fullEntries(){
        int n=PENDING.size();for(var q:READY.values())for(var r:q)if(r.stage==Stage.NEW_CHUNK)n++;
        for(var r:ACTIVE.values())if(r.stage==Stage.NEW_CHUNK)n++;return n;
    }
    private static long fullRows(){
        long n=0;for(var p:PENDING.values())n+=p.cells.size()+p.contacts.size();
        for(var q:READY.values())for(var r:q)if(r.stage==Stage.NEW_CHUNK)n+=r.cells.size()+r.contacts.size();
        for(var r:ACTIVE.values())if(r.stage==Stage.NEW_CHUNK)n+=r.cells.size()+r.contacts.size();return n;
    }
    private MarineFreshSettlement(){}
    private static LevelChunkSection key(ChunkAccess c){return c.getSections()[0];}
    private static Map<Structure,Set<Long>> refs(ChunkAccess c){var out=new HashMap<Structure,Set<Long>>();for(var e:c.getAllReferences().entrySet())if(!e.getValue().isEmpty())out.put(e.getKey(),Set.copyOf(e.getValue()));return Map.copyOf(out);}
    private static boolean exact(Identity id,ServerLevel level,ChunkAccess c){
        if(id.level().get()!=level||!id.chunk().equals(c.getPos()))return false;
        int n=0;for(var e:c.getAllReferences().entrySet()){
            if(e.getValue().isEmpty())continue;n++;
            var current=id.refs().get(e.getKey());
            if(current==null||current.size()!=e.getValue().size())return false;
            for(long v:e.getValue())if(!current.contains(v))return false;
        }
        return n==id.refs().size();
    }
    private static int packed(BlockPos p){return (p.getX()&15)|((p.getZ()&15)<<4)|((p.getY()+2048)<<8);}
    private static BlockPos pos(ChunkPos c,int key){return new BlockPos(c.getMinBlockX()+(key&15),(key>>>8)-2048,c.getMinBlockZ()+((key>>>4)&15));}
    private static boolean sourceWet(BlockState s){return s!=null&&(s.is(Blocks.WATER)||s.is(Blocks.BUBBLE_COLUMN));}
    private static int sourceIndex(ChunkAccess chunk,BlockPos p){
        int y=p.getY()-chunk.getMinBuildHeight();
        if(y<0||y>=chunk.getHeight()||chunk.getHeight()>384||!new ChunkPos(p).equals(chunk.getPos()))return -1;
        return (y<<8)|(p.getX()&15)|((p.getZ()&15)<<4);
    }
    static synchronized boolean capture(WorldGenRegion region,ProtoChunk proto,Structure owner,long root,Map<BlockPos,BlockState> expected,List<BlockPos> authored,boolean city,List<MarineFreshFooting.Anchor> contacts){
        if(owner==null||proto.getClass()!=ProtoChunk.class||proto.isUpgrading()||proto.isOldNoiseGeneration()||proto.getStatus().isOrAfter(ChunkStatus.FULL)||!proto.getPos().equals(region.getCenter())){MarinePlacementWitness.invalidateNative(proto);return false;}
        var level=region.getLevel();var k=key(proto);var pending=PENDING.get(k);
        if(pending==null){if(fullEntries()>=MAX_PENDING){LOG.warn("RIFTSTRATA_MARINE_SETTLE_HOLD capacity tile={}",proto.getPos());MarinePlacementWitness.invalidateNative(proto);return false;}pending=new Pending(new Identity(new WeakReference<>(level),proto.getPos(),refs(proto)));PENDING.put(k,pending);}
        if(pending.top||!exact(pending.identity,level,proto)){PENDING.remove(k);LOG.warn("RIFTSTRATA_MARINE_SETTLE_HOLD changed identity tile={}",proto.getPos());MarinePlacementWitness.invalidateNative(proto);return false;}
        int additions=0;
        for(var e:expected.entrySet()){
            var p=e.getKey();var s=e.getValue();if(s.hasBlockEntity())continue;
            if((p.getX()>>4)!=proto.getPos().x||(p.getZ()>>4)!=proto.getPos().z||p.getY()<region.getMinBuildHeight()||p.getY()>=region.getMaxBuildHeight()||p.getY()<-2048||p.getY()>2047){PENDING.remove(k);MarinePlacementWitness.invalidateNative(proto);return false;}
            var old=pending.cells.get(packed(p));if(old==null)additions++;else if(!old.equals(s)){PENDING.remove(k);LOG.warn("RIFTSTRATA_MARINE_SETTLE_HOLD conflicting mask tile={} pos={}",proto.getPos(),p);MarinePlacementWitness.invalidateNative(proto);return false;}
        }
        var newContacts=new Int2LongOpenHashMap();
        for(var a:contacts){
            int fk=MarineFreshFooting.packed(a.floor());long d=MarineFreshFooting.descriptor(a);
            var bp=new BlockPos(a.floor().getX(),a.contactY(),a.floor().getZ());
            if(!city||d<0||sourceIndex(proto,a.floor())<0||!a.floorState().equals(expected.get(a.floor()))||!a.floorState().equals(proto.getBlockState(a.floor()))||MarineFreshSettlement.hasBE(proto,a.floor())||a.contactY()<proto.getMinBuildHeight()||!a.originalBed().equals(proto.getBlockState(bp))||!MarineAdaptivePiece.nativeBed(a.originalBed(),bp)||hasBE(proto,bp)||pending.contacts.containsKey(fk)&&pending.contacts.get(fk)!=d||newContacts.containsKey(fk)&&newContacts.get(fk)!=d){PENDING.remove(k);MarinePlacementWitness.invalidateNative(proto);return false;}
            if(!pending.contacts.containsKey(fk)&&!newContacts.containsKey(fk)){additions++;newContacts.put(fk,d);}
        }
        if(pending.contacts.size()+newContacts.size()>MAX_CONTACTS_LOCAL||pending.cells.size()+pending.contacts.size()+additions>MAX_LOCAL||fullRows()+additions>MAX_ROWS){PENDING.remove(k);LOG.warn("RIFTSTRATA_MARINE_SETTLE_HOLD row budget tile={}",proto.getPos());MarinePlacementWitness.invalidateNative(proto);return false;}
        if(!MarinePlacementWitness.beginNative(proto)){PENDING.remove(k);return false;}
        pending.owners.add(new Owner(owner,root));
        if((!pending.contacts.isEmpty()||!contacts.isEmpty())&&pending.owners.size()!=1){PENDING.remove(k);MarinePlacementWitness.invalidateNative(proto);return false;}
        for(var e:expected.entrySet()){
            if(!e.getValue().hasBlockEntity())pending.cells.putIfAbsent(packed(e.getKey()),e.getValue());
            // Occupied includes source BEs, exact AIR and all sibling extras/fills.
            if(city){int i=sourceIndex(proto,e.getKey());if(i<0){PENDING.remove(k);MarinePlacementWitness.invalidateNative(proto);return false;}pending.occupied.set(i);}
        }
        pending.contacts.putAll(newContacts);
        for(var p:authored){int i=sourceIndex(proto,p);var state=expected.get(p);if(i>=0&&state!=null&&!state.hasBlockEntity())pending.authored.set(i);}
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
            if(!exact(p.identity,region.getLevel(),supplied)||!repair(region,supplied,p,MAX_EDITS,"feature")){synchronized(MarineFreshSettlement.class){PENDING.remove(key(supplied));}MarinePlacementWitness.invalidateNative(supplied);return false;}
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
    static boolean hasBE(ChunkAccess chunk,BlockPos p){
        if(chunk.getBlockEntityNbt(p)!=null)return true;
        if(chunk instanceof ProtoChunk proto)return proto.getBlockEntities().containsKey(p);
        if(chunk instanceof LevelChunk level)return level.getBlockEntities().containsKey(p);
        return true;
    }
    private static MarineFreshFooting.Protection foreignStatus(ServerLevel level,WorldGenRegion region,ChunkAccess local,Set<Owner> owners,BlockPos p){
        // Every source cell was already individually preflighted against the
        // canonical native foreign geometry. The extra geology exception
        // rechecks current actual foreign boxes without loading their roots.
        int references=0,pieces=0;boolean unknown=false;
        for(var e:local.getAllReferences().entrySet())for(long root:e.getValue()){
            if(owners.contains(new Owner(e.getKey(),root)))continue;if(++references>96)return MarineFreshFooting.Protection.UNKNOWN;
            int x=ChunkPos.getX(root),z=ChunkPos.getZ(root);ChunkAccess supplied;
            if(region!=null){if(!region.hasChunk(x,z)){unknown=true;continue;}supplied=region.getChunk(x,z,ChunkStatus.STRUCTURE_STARTS,false);}
            else supplied=level.getChunkSource().getChunkNow(x,z);
            if(supplied==null){unknown=true;continue;}var st=supplied.getStartForStructure(e.getKey());
            if(st==null||!st.isValid()||st.getChunkPos().toLong()!=root){unknown=true;continue;}
            for(var part:st.getPieces()){if(++pieces>2048)return MarineFreshFooting.Protection.UNKNOWN;if(part.getBoundingBox().isInside(p))return MarineFreshFooting.Protection.CONFLICT;}
        }
        for(var e:local.getAllStarts().entrySet())if(e.getValue().isValid()&&!owners.contains(new Owner(e.getKey(),local.getPos().toLong())))
            for(var part:e.getValue().getPieces()){if(++pieces>2048)return MarineFreshFooting.Protection.UNKNOWN;if(part.getBoundingBox().isInside(p))return MarineFreshFooting.Protection.CONFLICT;}
        return owners.isEmpty()?MarineFreshFooting.Protection.CONFLICT:unknown?MarineFreshFooting.Protection.UNKNOWN:MarineFreshFooting.Protection.CLEAR;
    }
    private static boolean noForeign(ServerLevel level,WorldGenRegion region,ChunkAccess local,Set<Owner> owners,BlockPos p){return foreignStatus(level,region,local,owners,p)==MarineFreshFooting.Protection.CLEAR;}
    private static boolean sourceGeode(ServerLevel level,WorldGenRegion region,ChunkAccess chunk,Set<Owner> owners,BitSet authored,BlockPos p,BlockState actual){
        try{
            int i=sourceIndex(chunk,p);
            return owners.size()==1&&i>=0&&authored.get(i)&&MarineFreshGeology.late(level,chunk,p,actual)&&noForeign(level,region,chunk,owners,p);
        }catch(RuntimeException unavailable){return false;}
    }
    private static boolean base(ChunkAccess chunk,Int2ObjectOpenHashMap<BlockState> mask,int k,BlockState wanted,java.util.function.BiPredicate<BlockPos,BlockState> geology){
        if(!wanted.is(Blocks.BUBBLE_COLUMN))return true;
        for(int i=k-256;i>=0;i-=256){
            var state=mask.get(i);if(state==null)return false;
            var p=pos(chunk.getPos(),i);var actual=chunk.getBlockState(p);if(actual.hasBlockEntity()||hasBE(chunk,p))return false;
            if(state.is(Blocks.BUBBLE_COLUMN)){if(state.getValue(BubbleColumnBlock.DRAG_DOWN)!=wanted.getValue(BubbleColumnBlock.DRAG_DOWN)||!accepted(state,actual)&&!replaceable(state,actual)&&!geology.test(p,actual))return false;continue;}
            return state.is(wanted.getValue(BubbleColumnBlock.DRAG_DOWN)?Blocks.MAGMA_BLOCK:Blocks.SOUL_SAND)&&(actual.equals(state)||replaceable(state,actual)||geology.test(p,actual));
        }
        return false;
    }
    private enum Apply { OK, HOLD, DEFER, DEFER_FOOTING }
    private static boolean repair(WorldGenRegion region,ChunkAccess chunk,Pending pending,int cap,String phase){
        return repair0(region.getLevel(),chunk,pending.cells,cap,phase,()->true,(p,s)->region.setBlock(p,s,18),
            (p,state)->sourceGeode(region.getLevel(),region,chunk,pending.owners,pending.authored,p,state),
            pending.contacts,pending.occupied,p->MarineFreshFooting.Protection.CLEAR)==Apply.OK;
    }
    private static boolean adjacentFull(ServerLevel level,ChunkPos c){
        // Native LevelChunk callbacks/lighting can inspect adjacent block
        // states even with known-shape flags. Only actual edits need an
        // already resident 3x3; never acquire an unloaded dependency.
        for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)
            if(level.getChunkSource().getChunkNow(c.x+x,c.z+z)==null)return false;
        return true;
    }
    private static Apply repairLoaded(ServerLevel level,LevelChunk chunk,Ready r,int cap,String phase){
        var c=chunk.getPos();
        java.util.function.BooleanSupplier canWrite=()->!r.canceled&&level.getChunkSource().getChunkNow(c.x,c.z)==chunk
            &&r.section.get()==key(chunk)&&exact(r.identity,level,chunk)&&!playerNear(level,c)&&adjacentFull(level,c);
        return repair0(level,chunk,r.cells,cap,phase,canWrite,(p,s)->canWrite.getAsBoolean()&&level.setBlock(p,s,18),
            (p,state)->r.stage==Stage.NEW_CHUNK&&sourceGeode(level,null,chunk,r.owners,r.authored,p,state),
            r.contacts,r.occupied,p->r.stage!=Stage.GRAVITY?MarineFreshFooting.Protection.CLEAR:r.owners.size()==1?foreignStatus(level,null,chunk,r.owners,p):MarineFreshFooting.Protection.CONFLICT);
    }
    @FunctionalInterface private interface Setter{boolean set(BlockPos p,BlockState s);}
    private static Apply repair0(ServerLevel level,ChunkAccess chunk,Int2ObjectOpenHashMap<BlockState> mask,int cap,String phase,
                                 java.util.function.BooleanSupplier canWrite,Setter setter,java.util.function.BiPredicate<BlockPos,BlockState> geology,
                                 Int2LongOpenHashMap contacts,BitSet occupied,java.util.function.Function<BlockPos,MarineFreshFooting.Protection> extensionSafe){
        var edits=new ArrayList<Edit>();int geodeEdits=0;
        for(var e:mask.int2ObjectEntrySet()){
            var p=pos(chunk.getPos(),e.getIntKey());var wanted=e.getValue();var actual=chunk.getBlockState(p);
            // This mask explicitly excludes authored BEs. Pending or live
            // native BEs in its cells always remain protected, even for an
            // apparently matching block state.
            if(actual.hasBlockEntity()||hasBE(chunk,p)){
                LOG.warn("RIFTSTRATA_MARINE_SETTLE_HOLD phase={} tile={} pos={} protected BE wanted={} actual={}",phase,chunk.getPos(),p,wanted,actual);return Apply.HOLD;
            }
            if(accepted(wanted,actual))continue;
            // Same non-fluid authored state can legitimately update neighbour-dependent properties.
            if(wanted.getBlock()==actual.getBlock()&&!wanted.is(Blocks.BUBBLE_COLUMN)&&!wanted.is(Blocks.WATER))continue;
            boolean ordinary=replaceable(wanted,actual),provedGeode=!ordinary&&!phase.equals("gravity_once")&&geology.test(p,actual);
            if(edits.size()>=cap||!ordinary&&!provedGeode||phase.equals("gravity_once")&&!gravityAllowed(wanted,actual)||!base(chunk,mask,e.getIntKey(),wanted,geology)){
                LOG.warn("RIFTSTRATA_MARINE_SETTLE_HOLD phase={} tile={} pos={} wanted={} actual={}",phase,chunk.getPos(),p,wanted,actual);return Apply.HOLD;
            }
            if(provedGeode)geodeEdits++;edits.add(new Edit(p,actual,wanted));
        }
        boolean finalFooting=phase.equals("gravity_once");
        // TOP/NEW inspect the same captured contacts after the ordinary mask's
        // hypothetical accepted writes; only the final consecutive quiet stage
        // may add bounded exact column extensions to this same transaction.
        var footing=MarineFreshFooting.inspect(level,chunk,contacts,occupied,p->{var state=mask.get(packed(p));return state==null?chunk.getBlockState(p):state;},extensionSafe,Set.of(),finalFooting?cap-edits.size():MAX_GRAVITY_EDITS);
        if(footing!=null&&footing.defer())return Apply.DEFER_FOOTING;
        if(footing==null){LOG.warn("RIFTSTRATA_MARINE_SETTLE_HOLD phase={} tile={} footing contact",phase,chunk.getPos());return Apply.HOLD;}
        var ownRepair=new HashSet<BlockPos>();
        if(finalFooting){
            var support=new ArrayList<Edit>();for(var e:footing.edits()){if(!ownRepair.add(e.pos())||mask.containsKey(packed(e.pos()))){LOG.warn("RIFTSTRATA_MARINE_SETTLE_HOLD overlapping footing tile={} pos={}",chunk.getPos(),e.pos());return Apply.HOLD;}support.add(new Edit(e.pos(),e.old(),e.fill()));}
            // Prepend bottom-up support extensions; stable sort retains their
            // order within the masonry category of the single transaction.
            edits.addAll(0,support);
        }
        if(!edits.isEmpty()&&!canWrite.getAsBoolean())return Apply.DEFER;
        edits.sort(Comparator.comparingInt(e->e.wanted().is(Blocks.BUBBLE_COLUMN)?2:e.wanted().getFluidState().isEmpty()&&!e.wanted().isAir()?0:1));
        int used=0;
        try{
            for(var e:edits){
                if(!chunk.getBlockState(e.pos()).equals(e.old())||hasBE(chunk,e.pos())){
                    rollback(chunk,setter,edits,used);LOG.warn("RIFTSTRATA_MARINE_SETTLE_HOLD mutation phase={} tile={}",phase,chunk.getPos());return Apply.HOLD;
                }
                // Include this attempt in rollback even if native setter throws after mutation.
                used++;
                if(!setter.set(e.pos(),e.wanted())){
                    rollback(chunk,setter,edits,used);LOG.warn("RIFTSTRATA_MARINE_SETTLE_HOLD mutation phase={} tile={}",phase,chunk.getPos());return Apply.HOLD;
                }
            }
            for(var e:edits)if(!accepted(e.wanted(),chunk.getBlockState(e.pos()))){
                rollback(chunk,setter,edits,used);LOG.warn("RIFTSTRATA_MARINE_SETTLE_HOLD readback phase={} tile={}",phase,chunk.getPos());return Apply.HOLD;
            }
            var readback=MarineFreshFooting.inspect(level,chunk,contacts,occupied,chunk::getBlockState,extensionSafe,ownRepair,finalFooting?cap:MAX_GRAVITY_EDITS);
            if(readback==null||readback.defer()||finalFooting&&!readback.edits().isEmpty()){
                rollback(chunk,setter,edits,used);LOG.warn("RIFTSTRATA_MARINE_SETTLE_HOLD footing readback phase={} tile={}",phase,chunk.getPos());return Apply.HOLD;
            }
            if(!contacts.isEmpty())LOG.info("RIFTSTRATA_MARINE_FOOTING_NATIVE phase={} tile={} contacts={} rootedGravel={} rootedGeode={} edited={} pending={}",phase,chunk.getPos(),contacts.size(),readback.rootedGravel(),readback.rootedGeode(),ownRepair.size(),readback.edits().size());
        }catch(RuntimeException invalid){
            rollback(chunk,setter,edits,used);LOG.warn("RIFTSTRATA_MARINE_SETTLE_HOLD mutation exception phase={} tile={}",phase,chunk.getPos(),invalid);return Apply.HOLD;
        }
        if(geodeEdits>0)LOG.info("RIFTSTRATA_MARINE_NATIVE_GEOLOGY phase={} tile={} geode={}",phase,chunk.getPos(),geodeEdits);
        LOG.info("RIFTSTRATA_MARINE_SETTLE_NATIVE phase={} tile={} mask={} edits={}",phase,chunk.getPos(),mask.size(),edits.size());return Apply.OK;
    }
    private static void rollback(ChunkAccess chunk,Setter setter,List<Edit> edits,int used){
        for(int i=used-1;i>=0;i--){var e=edits.get(i);
            try{
                var actual=chunk.getBlockState(e.pos());if(actual.equals(e.old()))continue;
                if(!actual.equals(e.wanted())||hasBE(chunk,e.pos())||!setter.set(e.pos(),e.old())||!chunk.getBlockState(e.pos()).equals(e.old()))
                    LOG.warn("RIFTSTRATA_MARINE_SETTLE_HOLD rollback tile={} pos={}",chunk.getPos(),e.pos());
            }catch(RuntimeException invalid){LOG.warn("RIFTSTRATA_MARINE_SETTLE_HOLD rollback exception tile={} pos={}",chunk.getPos(),e.pos(),invalid);}
        }
    }
    private static Int2ObjectOpenHashMap<BlockState> exposed(Int2ObjectOpenHashMap<BlockState> cells){
        var wet=new Int2ObjectOpenHashMap<BlockState>();int[] keys=cells.keySet().toIntArray();java.util.Arrays.sort(keys);
        boolean[] open=new boolean[256];int[] previous=new int[256];java.util.Arrays.fill(previous,Integer.MAX_VALUE);
        for(int i=keys.length-1;i>=0;i--){
            int k=keys[i],col=k&255;var state=cells.get(k);
            if(!sourceWet(state))continue;
            boolean exposed=previous[col]==k+256?open[col]:cells.get(k+256)==null;
            previous[col]=k;open[col]=exposed;if(!exposed)continue;
            wet.put(k,state);
            if(state.is(Blocks.BUBBLE_COLUMN)){var below=cells.get(k-256);if(below!=null&&(below.is(Blocks.SOUL_SAND)||below.is(Blocks.MAGMA_BLOCK)))wet.put(k-256,below);}
            if(wet.size()>MAX_GRAVITY_LOCAL)return null;
        }
        return wet;
    }
    @SubscribeEvent public static void onLoad(ChunkEvent.Load event){
        if(!(event.getLevel() instanceof ServerLevel level)||!(event.getChunk() instanceof LevelChunk chunk)||!level.getServer().isSameThread())return;
        // Native load is inside the ChunkMap FULL future. No world read,
        // setter, neighbour update or synchronous chunk request here.
        synchronized(MarineFreshSettlement.class){if(!PENDING.containsKey(key(chunk)))return;}
        var near=playerNear(level,chunk.getPos());long born=level.getGameTime();Pending p;boolean queued=false;
        synchronized(MarineFreshSettlement.class){
            p=PENDING.remove(key(chunk));if(p==null)return;
            if(event.isNewChunk()&&p.top&&exact(p.identity,level,chunk)&&!near){
                READY.computeIfAbsent(level,l->new ArrayDeque<>()).addLast(new Ready(p.identity,chunk,p.cells,born,Stage.NEW_CHUNK,Set.copyOf(p.owners),p.authored,p.occupied,p.contacts));queued=true;
            }
        }
        if(!queued){
            if(near)LOG.info("RIFTSTRATA_MARINE_SETTLE_SKIP_PLAYER phase=load tile={}",chunk.getPos());
            else LOG.warn("RIFTSTRATA_MARINE_SETTLE_HOLD phase=load identity tile={}",chunk.getPos());
            MarinePlacementWitness.invalidateNative(chunk);
        }
    }
    private static boolean flight(ServerLevel level,Ready r){
        var c=r.identity.chunk();var bounds=new AABB(c.getMinBlockX(),level.getMinBuildHeight(),c.getMinBlockZ(),c.getMaxBlockX()+1,level.getMaxBuildHeight(),c.getMaxBlockZ()+1);
        int[] lowest=new int[256];java.util.Arrays.fill(lowest,Integer.MAX_VALUE);
        for(int k:r.cells.keySet())lowest[k&255]=Math.min(lowest[k&255],pos(c,k).getY());
        for(int k:r.contacts.keySet())lowest[k&255]=Math.min(lowest[k&255],MarineFreshFooting.contact(r.contacts.get(k))-MarineFreshFooting.REACH);
        for(var e:level.getEntitiesOfClass(FallingBlockEntity.class,bounds)){
            var p=e.blockPosition();if(p.getY()>=lowest[packed(p)&255])return true;
        }
        return false;
    }
    private static void invalidateReady(Ready r){
        var section=r.section.get();if(section==null)return;
        var chunk=r.chunk.get();
        // Never invalidate the new section of a stale/rebound chunk object.
        if(chunk!=null&&key(chunk)==section)MarinePlacementWitness.invalidateNative(chunk);
        else MarinePlacementWitness.invalidateProvisionalSection(section);
    }
    private record Step(Ready next,boolean used,boolean publish){
        Step(Ready next,boolean used){this(next,used,false);}
    }
    private static Step advance(ServerLevel level,Ready r,boolean allowed){
        var chunk=r.chunk.get();var c=r.identity.chunk();
        if(chunk==null){invalidateReady(r);return new Step(null,false);}
        if(r.canceled||r.section.get()!=key(chunk)||!exact(r.identity,level,chunk)){
            invalidateReady(r);return new Step(null,false);
        }
        long now=level.getGameTime(),age=now-r.born;
        // Preserve the original initial FULL deadline. Gravity may become
        // resident outside simulation distance: its active budget counts real
        // ticking time, with a separate absolute finite lifetime from load.
        if(age<0||r.stage==Stage.NEW_CHUNK&&age>MAX_AGE||r.stage==Stage.GRAVITY&&age>MAX_GRAVITY_LIFETIME){
            LOG.warn("RIFTSTRATA_MARINE_SETTLE_HOLD phase={} expiry tile={} age={} active={} quiet={} reason={}",r.stage,c,age,r.activeTicks,r.quiet,r.stage==Stage.GRAVITY?"dormant_deadline":"initial_deadline");
            invalidateReady(r);return new Step(null,false);
        }
        var actual=level.getChunkSource().getChunkNow(c.x,c.z);
        // The load event may precede publication of the FULL future.
        // Wait finitely for this already-supplied identity, never request it.
        if(actual==null){if(r.stage==Stage.GRAVITY)r.observeGravity(now,false);return new Step(r,false);}
        if(actual!=chunk||chunk.isUpgrading()||chunk.isOldNoiseGeneration()){
            invalidateReady(r);return new Step(null,false);
        }
        if(playerNear(level,c)){
            LOG.info("RIFTSTRATA_MARINE_SETTLE_SKIP_PLAYER phase={} tile={}",r.stage,c);
            invalidateReady(r);return new Step(null,false);
        }
        if(r.stage==Stage.GRAVITY){
            r.observeGravity(now,level.isPositionEntityTicking(new BlockPos(c.getMiddleBlockX(),level.getSeaLevel(),c.getMiddleBlockZ())));
            if(r.activeTicks>MAX_AGE){LOG.warn("RIFTSTRATA_MARINE_SETTLE_HOLD phase=GRAVITY expiry tile={} age={} active={} quiet={} reason=active_budget",c,age,r.activeTicks,r.quiet);invalidateReady(r);return new Step(null,false);}
            if(r.quiet<QUIET)return new Step(r,false);
        }
        if(!allowed||now<r.nextFootingAttempt)return new Step(r,false);
        if(r.stage==Stage.GRAVITY&&flight(level,r)){
            LOG.warn("RIFTSTRATA_MARINE_SETTLE_HOLD phase=gravity falling in flight tile={}",c);invalidateReady(r);return new Step(null,true);
        }
        var result=repairLoaded(level,chunk,r,r.stage==Stage.NEW_CHUNK?MAX_EDITS:MAX_GRAVITY_EDITS,r.stage==Stage.NEW_CHUNK?"new_chunk":"gravity_once");
        if(result==Apply.DEFER||result==Apply.DEFER_FOOTING){
            if(!r.contacts.isEmpty())r.nextFootingAttempt=now+20;
            if(result==Apply.DEFER_FOOTING&&!r.footingWaitLogged){r.footingWaitLogged=true;LOG.info("RIFTSTRATA_MARINE_FOOTING_WAIT tile={} age={} reason=foreign_reference_unavailable",c,age);}
            return new Step(r,true);
        }
        if(result==Apply.HOLD||r.canceled||level.getChunkSource().getChunkNow(c.x,c.z)!=chunk||!exact(r.identity,level,chunk)){
            invalidateReady(r);return new Step(null,true);
        }
        if(r.stage==Stage.GRAVITY){
            LOG.info("RIFTSTRATA_MARINE_GRAVITY_READBACK tile={} age={} active={} quiet={}",c,age,r.activeTicks,r.quiet);
            return new Step(null,true,true);
        }
        var wet=exposed(r.cells);
        if(wet==null||wet.size()+r.contacts.size()>MAX_GRAVITY_LOCAL){
            LOG.warn("RIFTSTRATA_MARINE_SETTLE_HOLD gravity mask budget tile={}",c);invalidateReady(r);return new Step(null,true);
        }
        if(wet.isEmpty()&&r.contacts.isEmpty())return new Step(null,true,true);
        return new Step(new Ready(r.identity,chunk,wet,r.born,Stage.GRAVITY,r.contacts.isEmpty()?Set.of():r.owners,new BitSet(),r.contacts.isEmpty()?new BitSet():r.occupied,r.contacts),true);
    }
    private static synchronized Ready take(ServerLevel level){
        var q=READY.get(level);if(q==null||q.isEmpty()||ACTIVE.containsKey(level))return null;
        var r=q.removeFirst();if(q.isEmpty())READY.remove(level);ACTIVE.put(level,r);return r;
    }
    private static synchronized boolean finish(ServerLevel level,Ready old,Ready next){
        if(ACTIVE.get(level)!=old)return false;
        ACTIVE.remove(level);if(old.canceled)return false;if(next==null)return true;
        if(next.stage==Stage.GRAVITY&&old.stage!=Stage.GRAVITY){
            var q=READY.get(level);int n=0,rows=0;if(q!=null)for(var r:q)if(r.stage==Stage.GRAVITY){n++;rows+=r.cells.size()+r.contacts.size();}
            if(n>=MAX_PENDING||rows+next.cells.size()+next.contacts.size()>131072)return false;
        }
        READY.computeIfAbsent(level,l->new ArrayDeque<>()).addLast(next);return true;
    }
    @SubscribeEvent public static void tick(TickEvent.LevelTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!(e.level instanceof ServerLevel level)||!level.getServer().isSameThread())return;
        int budget;synchronized(MarineFreshSettlement.class){var q=READY.get(level);budget=q==null?0:q.size();}
        int due=0;for(int i=0;i<budget;i++){
            var r=take(level);if(r==null)break;Step step=new Step(null,false);
            try{step=advance(level,r,due<8);}
            catch(RuntimeException unavailable){invalidateReady(r);LOG.warn("RIFTSTRATA_MARINE_SETTLE_HOLD END exception tile={}",r.identity.chunk(),unavailable);}
            finally{
                if(!finish(level,r,step.next())){
                    invalidateReady(r);
                    LOG.warn("RIFTSTRATA_MARINE_SETTLE_HOLD canceled or gravity queue budget tile={}",r.identity.chunk());
                }else if(step.publish()){
                    var chunk=r.chunk.get();if(chunk!=null&&r.section.get()==key(chunk))MarinePlacementWitness.completeNative(chunk);else invalidateReady(r);
                }
            }
            if(step.used())due++;
        }
    }
    private static void cancel(Ready r,List<Ready> changed){
        r.canceled=true;changed.add(r);
    }
    @SubscribeEvent public static void onUnload(ChunkEvent.Unload e){
        if(!(e.getLevel() instanceof ServerLevel level))return;var chunk=e.getChunk();var changed=new ArrayList<Ready>();boolean pending;
        synchronized(MarineFreshSettlement.class){
            pending=PENDING.remove(key(chunk))!=null;
            var q=READY.get(level);if(q!=null){q.removeIf(r->{if(r.chunk.get()==chunk){cancel(r,changed);return true;}return false;});if(q.isEmpty())READY.remove(level);}
            var active=ACTIVE.get(level);if(active!=null&&active.chunk.get()==chunk)cancel(active,changed);
        }
        if(pending)MarinePlacementWitness.invalidateNative(chunk);
        for(var r:changed)invalidateReady(r);
    }
    @SubscribeEvent public static void onLevelUnload(LevelEvent.Unload e){
        if(!(e.getLevel() instanceof ServerLevel level))return;var changed=new ArrayList<Ready>();var sections=new ArrayList<LevelChunkSection>();
        synchronized(MarineFreshSettlement.class){
            var q=READY.remove(level);if(q!=null)for(var r:q)cancel(r,changed);
            var active=ACTIVE.remove(level);if(active!=null)cancel(active,changed);
            PENDING.entrySet().removeIf(p->{if(p.getValue().identity.level().get()==level){sections.add(p.getKey());return true;}return false;});
        }
        for(var section:sections)MarinePlacementWitness.invalidateProvisionalSection(section);
        for(var r:changed)invalidateReady(r);
    }
    private static void playerEdit(ServerLevel level,BlockPos pos){
        var c=new ChunkPos(pos);var changed=new ArrayList<Ready>();
        java.util.function.Predicate<Ready> nearby=r->Math.abs(r.identity.chunk().x-c.x)<=1&&Math.abs(r.identity.chunk().z-c.z)<=1;
        synchronized(MarineFreshSettlement.class){
            var q=READY.get(level);if(q!=null){q.removeIf(r->{if(nearby.test(r)){cancel(r,changed);return true;}return false;});if(q.isEmpty())READY.remove(level);}
            var active=ACTIVE.get(level);if(active!=null&&nearby.test(active))cancel(active,changed);
        }
        for(var r:changed)invalidateReady(r);
    }
    @SubscribeEvent public static void place(BlockEvent.EntityPlaceEvent e){if(e.getLevel() instanceof ServerLevel level&&e.getEntity() instanceof Player)playerEdit(level,e.getPos());}
    @SubscribeEvent public static void broken(BlockEvent.BreakEvent e){if(e.getLevel() instanceof ServerLevel level)playerEdit(level,e.getPos());}
    @SubscribeEvent public static void interact(PlayerInteractEvent.RightClickBlock e){if(e.getLevel() instanceof ServerLevel level)playerEdit(level,e.getPos());}
    public static synchronized int pending(ServerLevel level){var q=READY.get(level);return(q==null?0:q.size())+(ACTIVE.containsKey(level)?1:0);}
}
