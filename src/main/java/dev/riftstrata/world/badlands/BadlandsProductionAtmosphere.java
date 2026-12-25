package dev.riftstrata.world.badlands;

import com.google.gson.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.*;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.TripWireHookBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Original 14 point-audio and state chains, owned by the actual loaded native town instance.
 * No forced chunks, no ordinary world scan, no command placement and no speculative reward event.
 * Called once by the existing WorldEvents END phase. */
@Mod.EventBusSubscriber(modid="riftstrata")
public final class BadlandsProductionAtmosphere {
    private static final String KEY="riftstrata_badlands_production_atmosphere";
    private static final BlockPos CACHE=new BlockPos(110,10,8),ALARM=new BlockPos(109,35,121);
    private static final List<String> NAMES=List.of("approach","gate","window","saloon","alarm","court","cells","chapel","station","mine","bridge","pit","hall","cache");
    private static final Set<String> SOUNDS=Set.of("wind","bell","chain","creak","drip","step","latch","stone");
    private static final int READY_WAIT=200;
    private static final org.slf4j.Logger LOG=com.mojang.logging.LogUtils.getLogger();
    private record Cue(int tick,String sound,BlockPos block){}
    private record Edit(int bit,int tick,BlockPos block,BlockState expected,BlockState replacement){}
    private record Event(int id,String name,AABB area,List<Cue> cues,List<Edit> edits,int spawnTick,int spawnCount,int commitTick,int lastTick){}
    private static final class Definition {
        final List<Event> events;final Map<BlockPos,Integer> editBits;
        Definition()throws Exception{
            JsonObject root;
            try(var in=BadlandsProductionAtmosphere.class.getResourceAsStream("/data/riftstrata/badlands_production/integration.json")){
                if(in==null)throw new IOException("missing production atmosphere source");
                root=JsonParser.parseString(new String(in.readAllBytes(),StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonObject("areas");
            }
            if(!root.keySet().equals(Set.copyOf(NAMES)))throw new IOException("area roster");
            var all=new ArrayList<Event>();var bits=new HashMap<BlockPos,Integer>();int cues=0,edits=0,spawns=0;
            for(int id=0;id<NAMES.size();id++){
                String name=NAMES.get(id);var obj=root.getAsJsonObject(name);var bounds=obj.getAsJsonArray("bounds_inclusive");
                BlockPos lo=pos(bounds.get(0).getAsJsonArray()),hi=pos(bounds.get(1).getAsJsonArray());
                var box=new AABB(lo.getX(),lo.getY(),lo.getZ(),hi.getX()+1,hi.getY()+1,hi.getZ()+1);
                var point=new ArrayList<Cue>();var changes=new ArrayList<Edit>();int last=0,commit=0;
                for(var row:obj.getAsJsonArray("cues")){
                    var r=row.getAsJsonObject();int t=r.get("tick").getAsInt();String sound=r.get("sound").getAsString();
                    if(t<0||t>200||!SOUNDS.contains(sound))throw new IOException("cue");point.add(new Cue(t,sound,pos(r.getAsJsonArray("block"))));cues++;last=Math.max(last,t);
                }
                for(var row:obj.getAsJsonArray("edits")){
                    var r=row.getAsJsonObject();int t=r.get("tick").getAsInt();BlockPos at=pos(r.getAsJsonArray("block"));
                    int b=edits++;if(bits.put(at,b)!=null||t<0||t>200)throw new IOException("duplicate conditional edit");
                    changes.add(new Edit(b,t,at,state(r.get("expected").getAsString()),state(r.get("replacement").getAsString())));
                    last=Math.max(last,t);commit=Math.max(commit,t);
                }
                int spawn=obj.get("spawn_tick").isJsonNull()?-1:obj.get("spawn_tick").getAsInt(),count=obj.getAsJsonArray("spawn_feet").size();
                if(count>4||(count>0)!=(spawn>=0))throw new IOException("spawn timeline");spawns+=count;
                commit=Math.max(commit,spawn);last=Math.max(last,spawn);all.add(new Event(id,name,box,List.copyOf(point),List.copyOf(changes),spawn,count,commit,last));
            }
            if(cues!=45||edits!=14||spawns!=21)throw new IOException("exact 14/45/14/21 source");
            events=List.copyOf(all);editBits=Map.copyOf(bits);
        }
    }
    private static class Source {
        static final Definition DEF=load();
        private static Definition load(){try{return new Definition();}catch(Exception e){throw new IllegalStateException("Invalid published Badlands atmosphere",e);}}
    }
    private static BlockPos pos(JsonArray row){if(row.size()!=3)throw new IllegalArgumentException("local coordinate");return new BlockPos(row.get(0).getAsInt(),row.get(1).getAsInt(),row.get(2).getAsInt());}
    private static BlockState state(String raw)throws Exception{
        var p=raw.split(":",2);String name=p[0].equals("wither_skeleton_skull")?"skeleton_skull":p[0];
        return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(),"minecraft:"+name+(p.length==2?"["+p[1]+"]":""),false).blockState();
    }
    /** Sparse slots: untouched chains allocate no counters. The instance receipt survives unload and restart. */
    private static final class Slot {
        int elapsed,done,occupiedRetries;
        boolean committed,complete;
        final int[] due,wait;
        Slot(int n){due=new int[n];wait=new int[n];}
        CompoundTag save(int id){
            var n=new CompoundTag();n.putInt("Id",id);n.putInt("Elapsed",elapsed);n.putBoolean("Committed",committed);n.putBoolean("Complete",complete);
            n.putInt("Done",done);n.putInt("OccupiedRetry",occupiedRetries);n.putIntArray("Due",due);n.putIntArray("Waiting",wait);return n;
        }
        static Slot read(CompoundTag n,Event e){
            var s=new Slot(e.spawnCount());s.elapsed=n.getInt("Elapsed");s.committed=n.getBoolean("Committed");s.complete=n.getBoolean("Complete");
            int mask=(1<<e.spawnCount())-1;s.done=n.getInt("Done");s.occupiedRetries=n.getInt("OccupiedRetry");
            var due=n.getIntArray("Due");var wait=n.getIntArray("Waiting");
            if(s.elapsed<0||s.elapsed>1000||(s.done&~mask)!=0||(s.occupiedRetries&~mask)!=0||due.length!=s.due.length||wait.length!=s.wait.length)return null;
            for(int i=0;i<due.length;i++)if(due[i]<0||due[i]>1000||wait[i]<0||wait[i]>READY_WAIT)return null;
            System.arraycopy(due,0,s.due,0,due.length);System.arraycopy(wait,0,s.wait,0,wait.length);
            // Interrupted warning before anything has latched may be encountered again.
            if(!s.committed&&!s.complete)return null;
            return s;
        }
    }
    private static final class TownState {
        final BadlandsProductionTown.Instance i;final Map<Integer,Slot> slots=new HashMap<>();int touched;boolean reward;
        TownState(BadlandsProductionTown.Instance i){this.i=i;}
        CompoundTag save(){var n=i.save();n.putInt("Touched",touched);n.putBoolean("Reward",reward);var list=new ListTag();
            slots.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(e->list.add(e.getValue().save(e.getKey())));n.put("Slots",list);return n;}
    }
    private static final class Data extends net.minecraft.world.level.saveddata.SavedData {
        final Map<Long,TownState> towns=new HashMap<>();final Set<Long> previouslyActive=new HashSet<>();
        static Data load(CompoundTag root){var d=new Data();
            for(var raw:root.getList("Towns",Tag.TAG_COMPOUND)){
                var n=(CompoundTag)raw;var i=BadlandsProductionTown.Instance.read(n);if(i.isEmpty())continue;
                var s=new TownState(i.get());s.touched=n.getInt("Touched")&((1<<14)-1);s.reward=n.getBoolean("Reward");
                for(var row:n.getList("Slots",Tag.TAG_COMPOUND)){
                    var tag=(CompoundTag)row;int id=tag.getInt("Id");if(id<0||id>=14||s.slots.containsKey(id))continue;
                    Slot slot=Slot.read(tag,Source.DEF.events.get(id));if(slot!=null)s.slots.put(id,slot);
                }
                d.towns.putIfAbsent(i.get().root().toLong(),s);
            }return d;
        }
        @Override public CompoundTag save(CompoundTag n){var rows=new ListTag();towns.values().stream().sorted(Comparator.comparingLong(t->t.i.root().toLong())).forEach(t->rows.add(t.save()));n.put("Towns",rows);return n;}
    }
    private static Data data(ServerLevel level){return level.getDataStorage().computeIfAbsent(Data::load,Data::new,KEY);}
    private static boolean survival(ServerPlayer p){return p.isAlive()&&p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL;}
    private static Optional<BadlandsProductionTown.Instance> localInstance(ServerLevel level,BlockPos pos){
        var chunk=level.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4);
        return chunk==null?Optional.empty():BadlandsProductionTown.loadedInstance(level,chunk);
    }
    private static boolean owns(ServerLevel level,BadlandsProductionTown.Instance i,BlockPos p){return localInstance(level,p).filter(i::equals).isPresent();}
    private static TownState town(Data d,BadlandsProductionTown.Instance i,boolean create){
        var t=d.towns.get(i.root().toLong());if(t!=null)return t.i.equals(i)?t:null;
        if(!create)return null;t=new TownState(i);d.towns.put(i.root().toLong(),t);d.setDirty();return t;
    }
    public static void onRewardTaken(ServerPlayer p,BadlandsProductionTown.Instance i,BlockPos chest){
        if(!survival(p)||!i.world(CACHE).equals(chest)||!owns(p.serverLevel(),i,chest)||p.distanceToSqr(Vec3.atCenterOf(chest))>64)return;
        Data d=data(p.serverLevel());var t=town(d,i,true);if(t!=null&&!t.reward){t.reward=true;d.setDirty();LOG.info("RIFTSTRATA_BADLANDS_REWARD root={} chest={}",i.root(),chest);}
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void onBreak(BlockEvent.BreakEvent e){if(e.getPlayer() instanceof ServerPlayer p)touch(p,e.getPos());}
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void onPlace(BlockEvent.EntityPlaceEvent e){
        if(!(e.getEntity() instanceof ServerPlayer p))return;
        touch(p,e.getPos());
        if(e instanceof BlockEvent.EntityMultiPlaceEvent multi)for(var snapshot:multi.getReplacedBlockSnapshots())touch(p,snapshot.getPos());
    }
    private static void touch(ServerPlayer p,BlockPos w){
        var level=p.serverLevel();var found=localInstance(level,w);if(found.isEmpty())return;var i=found.get();
        Integer bit=Source.DEF.editBits.get(i.local(w));if(bit==null)return;
        var d=data(level);var t=town(d,i,true);if(t!=null){t.touched|=1<<bit;d.setDirty();}
    }
    private static boolean gaze(ServerPlayer p,BadlandsProductionTown.Instance i){
        var level=p.serverLevel();boolean lit=false;
        for(int x:new int[]{90,94}){
            var q=i.world(new BlockPos(x,43,125));if(owns(level,i,q)&&level.getBlockState(q).is(Blocks.SHROOMLIGHT))lit=true;
        }
        if(!lit)return false;Vec3 eye=p.getEyePosition(),look=p.getLookAngle();
        for(int y:new int[]{41,42,43}){
            var q=i.world(new BlockPos(92,y,127));if(!owns(level,i,q))continue;
            var block=level.getBlockState(q);if(!block.is(y==43?Blocks.SKELETON_SKULL:Blocks.BLACK_WOOL))continue;
            Vec3 dest=Vec3.atCenterOf(q),delta=dest.subtract(eye);double dist=delta.length();
            if(dist<.01||dist>32||look.dot(delta.scale(1/dist))<Math.cos(Math.toRadians(30)))continue;
            boolean loaded=true;for(int n=0;n<=Math.ceil(dist);n++){var a=BlockPos.containing(eye.add(delta.scale(Math.min(1,n/dist))));if(level.getChunkSource().getChunkNow(a.getX()>>4,a.getZ()>>4)==null){loaded=false;break;}}
            if(!loaded)continue;
            var hit=level.clip(new ClipContext(eye,dest,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
            if(hit.getType()==HitResult.Type.BLOCK&&hit.getBlockPos().equals(q))return true;
        }return false;
    }
    private static boolean trigger(Event e,ServerPlayer p,BadlandsProductionTown.Instance i,TownState s){
        if(!i.world(e.area()).intersects(p.getBoundingBox()))return false;
        if(e.name().equals("cache"))return s!=null&&s.reward;
        if(e.name().equals("alarm")){var q=i.world(ALARM);if(!owns(p.serverLevel(),i,q))return false;var b=p.serverLevel().getBlockState(q);return b.is(Blocks.TRIPWIRE_HOOK)&&b.getValue(TripWireHookBlock.POWERED);}
        if(e.name().equals("window"))return gaze(p,i);
        return true;
    }
    private static void sound(ServerLevel level,BadlandsProductionTown.Instance i,Cue cue){
        var q=i.world(cue.block());if(!owns(level,i,q))return;
        var registered=BuiltInRegistries.SOUND_EVENT.getHolder(ResourceKey.create(Registries.SOUND_EVENT,new ResourceLocation("riftstrata","badlands."+cue.sound())));
        if(registered.isEmpty())return;
        double x=q.getX()+.5,y=q.getY()+.5,z=q.getZ()+.5;float volume=cue.sound().equals("wind")||cue.sound().equals("bell")?2.1f:1.6f;
        double radius=16*volume;
        for(var p:level.players())if(survival(p)&&p.distanceToSqr(x,y,z)<=radius*radius)
            p.connection.send(new ClientboundSoundPacket(registered.get(),SoundSource.AMBIENT,x,y,z,volume,1.0f,level.getGameTime()^q.asLong()));
    }
    private static void edit(ServerLevel level,TownState s,Event e,int tick){
        var rows=e.edits().stream().filter(q->q.tick()==tick).toList();if(rows.isEmpty())return;
        // Every expected cell in a group must still be original, locally witnessed and untouched before ANY write.
        for(var r:rows){
            var q=s.i.world(r.block());var expected=r.expected().rotate(s.i.rotation());
            if((s.touched&(1<<r.bit()))!=0||!owns(level,s.i,q)||!level.getBlockState(q).equals(expected)){
                LOG.info("RIFTSTRATA_BADLANDS_EDIT_SKIPPED root={} event={} tick={} cell={}",s.i.root(),e.name(),tick,q);return;}
        }
        for(var r:rows)level.setBlock(s.i.world(r.block()),r.replacement().rotate(s.i.rotation()),3);
    }
    private static void advance(ServerLevel level,Data d,TownState t,Event e,Slot s){
        int time=s.elapsed;
        // Establish readiness of the entire initial authored site group before any site
        // is attempted. This preserves the original one occupied retry timing (+60 ticks).
        if(e.spawnCount()>0&&time==e.spawnTick()){
            boolean waiting=false;
            for(int site=0;site<e.spawnCount();site++){
                int bit=1<<site;if((s.done&bit)!=0||(s.occupiedRetries&bit)!=0)continue;
                if(BadlandsProductionEncounters.awaitingEntityTicks(level,t.i,e.name(),site)){
                    if(++s.wait[site]>=READY_WAIT){s.done|=bit;s.committed=true;LOG.info("RIFTSTRATA_BADLANDS_SITE_READINESS_HOLD root={} event={} site={}",t.i.root(),e.name(),site);}
                    else waiting=true;
                }
            }
            if(waiting){d.setDirty();return;}
        }
        boolean awaitingInitial=false;
        // Native readiness is distinct from occupied. At the authored spawn offset,
        // keep the timeline at that exact offset until every initial site has a real
        // disposition (or the finite readiness HOLD). Never repeat a cue/edit while waiting.
        if(e.spawnCount()>0&&time>=e.spawnTick())for(int site=0;site<e.spawnCount();site++){
            int bit=1<<site;if((s.done&bit)!=0||time<s.due[site])continue;
            boolean initial=(s.occupiedRetries&bit)==0&&time==e.spawnTick();
            var outcome=BadlandsProductionEncounters.attempt(level,t.i,e.name(),site);
            switch(outcome){
                case RETRY_NOT_READY -> {
                    if(++s.wait[site]>=READY_WAIT){s.done|=bit;s.committed=true;LOG.info("RIFTSTRATA_BADLANDS_SITE_READINESS_HOLD root={} event={} site={}",t.i.root(),e.name(),site);}
                    else if(initial)awaitingInitial=true;
                    else s.due[site]=time+1;
                }
                case RETRY_OCCUPIED -> {
                    if((s.occupiedRetries&bit)!=0){s.done|=bit;s.committed=true;}
                    else{s.occupiedRetries|=bit;s.due[site]=time+60;s.wait[site]=0;s.committed=true;}
                }
                case SPAWNED,SKIP -> {s.done|=bit;s.committed=true;}
            }
        }
        if(awaitingInitial){d.setDirty();return;}
        for(var cue:e.cues())if(cue.tick()==time)sound(level,t.i,cue);
        edit(level,t,e,time);
        if(e.spawnCount()==0&&time>=e.commitTick())s.committed=true;
        if(time>=e.lastTick()&&s.done==((1<<e.spawnCount())-1)){s.complete=true;s.committed=true;}
        s.elapsed=Math.min(1000,time+1);d.setDirty();
    }
    /** Existing server-level END dispatch only; active work is proportional to nearby live survival players. */
    public static void tick(ServerLevel level){
        if(!level.dimension().equals(Level.OVERWORLD))return;
        var d=data(level);var seen=new HashMap<Long,List<ServerPlayer>>();var instances=new HashMap<Long,BadlandsProductionTown.Instance>();
        for(var p:level.players())if(survival(p)){
            var i=localInstance(level,p.blockPosition());if(i.isEmpty())continue;long root=i.get().root().toLong();
            if(instances.putIfAbsent(root,i.get())!=null&&!instances.get(root).equals(i.get()))continue;
            seen.computeIfAbsent(root,k->new ArrayList<>()).add(p);
        }
        for(long root:d.previouslyActive)if(!seen.containsKey(root)){
            var t=d.towns.get(root);
            if(t!=null){
                if(t.slots.entrySet().removeIf(q->!q.getValue().committed&&!q.getValue().complete))d.setDirty();
                // Original retry has a live nearby survival owner; leaving the instance
                // must not defer an already-latched encounter into a later revisit.
                for(var entry:t.slots.entrySet()){
                    var s=entry.getValue();var e=Source.DEF.events.get(entry.getKey());
                    int all=(1<<e.spawnCount())-1;
                    if(s.committed&&s.done!=all){s.done=all;d.setDirty();}
                }
            }
        }
        d.previouslyActive.clear();d.previouslyActive.addAll(seen.keySet());
        for(var row:seen.entrySet()){
            var i=instances.get(row.getKey());var t=town(d,i,false);
            for(var e:Source.DEF.events){
                Slot slot=t==null?null:t.slots.get(e.id());
                if(slot==null){
                    if((level.getGameTime()&1L)!=0&&!e.name().equals("alarm")&&!e.name().equals("cache"))continue;
                    boolean start=false;for(var p:row.getValue())if(trigger(e,p,i,t)){start=true;break;}
                    if(!start)continue;t=town(d,i,true);if(t==null)break;slot=new Slot(e.spawnCount());t.slots.put(e.id(),slot);
                    LOG.info("RIFTSTRATA_BADLANDS_CHAIN root={} event={}",i.root(),e.name());
                }
                if(!slot.complete)advance(level,d,t,e,slot);
            }
        }
    }
}
