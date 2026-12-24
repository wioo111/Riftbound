package privateqa.coalesce271;

import com.mojang.authlib.GameProfile;
import dev.riftstrata.world.wayfinding.Wayfinding;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.lang.reflect.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.*;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;

/** Controlled in-memory cached-AREA timing; no fake chunks, structures or proof. */
@Mod("coalesce271qa")
public final class Coalesce271Probe {
    private static final ResourceLocation[] OTHER_TARGETS = Arrays.stream(new String[]{
        "far_rift_village","far_rift_whale","far_rift_shipyard","far_rift_observatory","far_rift_airstone","far_rift_relay"})
        .map(n -> new ResourceLocation("riftstrata",n)).toArray(ResourceLocation[]::new);
    private static final ResourceLocation TARGET = new ResourceLocation(System.getProperty("rift271.target", "riftstrata:far_rift_palace"));
    private static final boolean FIXED=Boolean.getBoolean("rift271.expectFixed");
    private static final int ROOT_X=Integer.getInteger("rift271.rootX",Integer.MIN_VALUE);
    private static final int ROOT_Z=Integer.getInteger("rift271.rootZ",Integer.MIN_VALUE);
    private static final int PLAYER_X=Integer.getInteger("rift271.playerX",Integer.MIN_VALUE);
    private static final int PLAYER_Y=Integer.getInteger("rift271.playerY",Integer.MIN_VALUE);
    private static final int PLAYER_Z=Integer.getInteger("rift271.playerZ",Integer.MIN_VALUE);
    private static final UUID OBSERVER=UUID.fromString("271c0a1e-0000-4000-8000-000000000001");
    private ServerLevel level;
    private ServerPlayer witness;
    private EmbeddedChannel channel;
    private BlockPos origin;
    private Object state,key;
    private int stage,ticks;
    private long injectedTick;
    private int largestQueue,largestActive,peakOrphan;
    public Coalesce271Probe() {
        if(Boolean.getBoolean("rift271.native")) {
            MinecraftForge.EVENT_BUS.addListener(this::start);
            MinecraftForge.EVENT_BUS.addListener(this::tick);
        }
    }
    private static void log(String line){System.out.println("NATIVE_COALESCE271 "+line);}
    private static void need(boolean ok,String message){if(!ok)throw new IllegalStateException(message);}
    private static Object field(Object value,String name)throws ReflectiveOperationException {
        var f=(value instanceof Class<?> c?c:value.getClass()).getDeclaredField(name);f.setAccessible(true);
        return f.get(value instanceof Class<?>?null:value);
    }
    private static Object call(Class<?> type,Object receiver,String name,Class<?>[] args,Object... values)throws ReflectiveOperationException{
        var m=type.getDeclaredMethod(name,args);m.setAccessible(true);return m.invoke(receiver,values);
    }
    @SuppressWarnings("unchecked")
    private Map<Object,Object> active()throws ReflectiveOperationException{return (Map<Object,Object>)field(state,"active");}
    @SuppressWarnings("unchecked")
    private ArrayDeque<Object> queue()throws ReflectiveOperationException{return (ArrayDeque<Object>)field(state,"queue");}
    private int countKey(Object k)throws ReflectiveOperationException{
        int count=0;for(Object job:queue())if(k.equals(field(job,"key")))count++;return count;
    }
    private int orphanCount()throws ReflectiveOperationException{
        int count=0;for(Object job:queue())if(active().get(field(job,"key"))!=job)count++;return count;
    }
    private void start(ServerStartedEvent e) {
        try {
            var s=e.getServer();
            need(s.getWorldPath(LevelResource.ROOT).normalize().getFileName().toString().equals("Coalesce271Synthetic"),"private named world only");
            level=s.getLevel(dev.riftstrata.world.farrift.FarRiftPortal.DIMENSION);need(level!=null,"actual Far Rift dimension");need(level.getSeed()==Long.getLong("rift271.seed",Long.MIN_VALUE),"seed pin");
            need(level.getForcedChunks().isEmpty(),"no forced chunks");
            need(ROOT_X!=Integer.MIN_VALUE&&ROOT_Z!=Integer.MIN_VALUE&&PLAYER_X!=Integer.MIN_VALUE&&PLAYER_Y!=Integer.MIN_VALUE&&PLAYER_Z!=Integer.MIN_VALUE,"explicit fixture coordinates");
            witness=new ServerPlayer(s,level,new GameProfile(OBSERVER,"Coalesce271QA"));
            var c=new Connection(PacketFlow.SERVERBOUND);
            channel=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);channel.runPendingTasks();
            s.getPlayerList().placeNewPlayer(c,witness);s.getConnection().getConnections().add(c);
            // Ordinary private observer, no fake structure or tickets; command placement is declared.
            witness.setGameMode(GameType.CREATIVE);
            witness.teleportTo(level,PLAYER_X+.5,PLAYER_Y,PLAYER_Z+.5,0,0);
            level.getChunkSource().move(witness);
            origin=new BlockPos(PLAYER_X,PLAYER_Y,PLAYER_Z);
            stage=1;
            log("START controlled Creative witness; no production storage injection; root="+ROOT_X+","+ROOT_Z+" origin="+origin+" target="+TARGET);
        } catch(Throwable t){hold(t);}
    }
    private void drain(){
        channel.runPendingTasks();Object packet;
        while((packet=channel.readOutbound())!=null)try{
            if(packet instanceof ClientboundPlayerPositionPacket pos)
                witness.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(pos.getId()));
            else if(packet instanceof ClientboundKeepAlivePacket ping)
                witness.connection.handleKeepAlive(new ServerboundKeepAlivePacket(ping.getId()));
        }finally{ReferenceCountUtil.release(packet);}
    }
    private void tick(TickEvent.ServerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||stage==0)return;
        try{
            witness.doTick();drain();ticks++;
            need(ticks<3200,"bounded deadline");
            need(level.getForcedChunks().isEmpty(),"no force tickets");
            if(ticks%20==0){
                witness.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(witness.getX(),witness.getY(),witness.getZ(),witness.onGround()));
                level.getChunkSource().move(witness);
            }
            if(stage==1){prepare();return;}
            largestQueue=Math.max(largestQueue,queue().size());largestActive=Math.max(largestActive,active().size());
            peakOrphan=Math.max(peakOrphan,orphanCount());
            if(ticks%40==0)log("PROGRESS tick="+ticks+" active="+active().size()+" queue="+queue().size()+" orphan="+orphanCount());
            if(!FIXED&& !active().containsKey(key) && countKey(key)>0){
                log("A_REPRODUCED native first completion removed its index but "+countKey(key)+" queued same-key jobs remain; elapsed="+(level.getGameTime()-injectedTick));
                finish();return; // Do not waste time draining intentionally orphaned duplicates.
            }
            if(FIXED){
                need(active().size()<=6&&queue().size()<=6&&orphanCount()==0,"bounded identity at every native tick");
                if(active().isEmpty()&&queue().isEmpty()){
                    var result=Wayfinding.resolve(level,origin,TARGET);
                    need(result.position()!=null&&(result.status()==Wayfinding.Status.ENTRANCE||"generated_structure_area".equals(result.evidence())),"normal real target resolved after completion: "+result);
                    log("B_PASS native all six drained with no orphan; largestActive="+largestActive+" largestQueue="+largestQueue+" peakOrphan="+peakOrphan+" result="+result+" elapsed="+(level.getGameTime()-injectedTick));
                    finish();return;
                }
            }
        }catch(Throwable t){hold(t);}
    }
    private void prepare()throws Exception {
        var natural=level.getChunkSource().getChunkNow(ROOT_X,ROOT_Z);
        if(natural==null)return;
        need(level.getChunkSource().getChunkNow(PLAYER_X>>4,PLAYER_Z>>4)!=null,"observed stand loaded");
        need(level.getBlockState(origin.below()).is(net.minecraft.world.level.block.Blocks.SEA_LANTERN)
                &&level.getBlockState(origin).isAir()&&level.getBlockState(origin.above()).isAir(),"unchanged natural palace lamp and two-high stand");
        var tc=Class.forName("dev.riftstrata.world.wayfinding.WayfindingTargets");
        var spec=call(tc,null,"get",new Class[]{ResourceLocation.class},TARGET);
        need(spec!=null,"catalog target exists");
        var id=(ResourceLocation)call(spec.getClass(),spec,"structure",new Class[]{});
        var setId=(ResourceLocation)call(spec.getClass(),spec,"set",new Class[]{});
        int y=(Integer)call(spec.getClass(),spec,"sampleY",new Class[]{});
        need(id!=null&&setId!=null,"structural target");
        var type=level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(id);
        var actual=natural.getStartForStructure(type);
        need(actual!=null&&actual.isValid()&&actual.getChunkPos().equals(natural.getPos())&&!actual.getPieces().isEmpty(),"actual natural FULL root");
        var set=level.registryAccess().registryOrThrow(Registries.STRUCTURE_SET).get(setId);
        need(set!=null&&set.placement() instanceof RandomSpreadStructurePlacement,"real random-spread set");
        var placement=(RandomSpreadStructurePlacement)set.placement();
        var coordinate=placement.getPotentialStructureChunk(level.getSeed(),ROOT_X,ROOT_Z);
        need(coordinate.equals(natural.getPos()),"actual root equals authentic placement lattice");
        need(Math.abs((origin.getX()>>4)-ROOT_X)<=5&&Math.abs((origin.getZ()>>4)-ROOT_Z)<=5,"normal bounded local search covers root");
        var pre=Wayfinding.resolve(level,origin,TARGET);
        need(pre.status()==Wayfinding.Status.UNAVAILABLE&&"not_requested".equals(pre.evidence()),"clean same target cache/directory: "+pre);
        var states=(Map<?,?>)field(Wayfinding.class,"LEVELS");state=states.get(level);need(state!=null,"actual level state");
        need(active().isEmpty()&&queue().isEmpty(),"no unrelated jobs");
        Class<?> k=Class.forName("dev.riftstrata.world.wayfinding.Wayfinding$Key");
        key=call(k,null,"forOrigin",new Class[]{ResourceLocation.class,BlockPos.class},TARGET,origin);
        var rootPos=natural.getPos();
        var candidate=new BlockPos(rootPos.getMiddleBlockX(),y,rootPos.getMiddleBlockZ());
        need(level.getWorldBorder().isWithinBounds(candidate),"candidate inside original border");
        // The *only* injected state: same native cache writer with prior coarse result
        // and real lattice coordinate. It simulates a not-yet-index-cleared load timing,
        // never writes a verified directory entry, structure, terrain or world file.
        var area=new Wayfinding.Result(Wayfinding.Status.AREA,level.dimension(),candidate,"placement_candidate");
        injectedTick=level.getGameTime();
        call(Wayfinding.class,null,"remember",new Class[]{state.getClass(),k,Wayfinding.Result.class,long.class},state,key,area,injectedTick+1600L);
        need(area.equals(Wayfinding.resolve(level,origin,TARGET)),"controlled still-valid coarse cache");
        log("REAL_FULL root="+rootPos+" structure="+id+" pieceCount="+actual.getPieces().size()+" priorArea="+area+" seed="+level.getSeed()+" no_force=true");
        for(int i=0;i<50;i++)need("pending".equals(Wayfinding.request(level,origin,TARGET).evidence()),"same-tick repeated native request "+i);
        need(countKey(key)==(FIXED?1:50)&&active().size()==1,"expected same-key queue count");
        log("REPEATED fifty real calls active="+active().size()+" queue="+queue().size()+" orphan="+orphanCount());
        for(int i=0;i<5;i++)need("pending".equals(Wayfinding.request(level,origin,OTHER_TARGETS[i]).evidence()),"other independent catalog key "+i);
        need("queue_full".equals(Wayfinding.request(level,origin,OTHER_TARGETS[5]).evidence()),"seventh genuinely denied");
        need(active().size()==6&&queue().size()==(FIXED?6:55),"all actual independent keys plus duplicate queue");
        need(area.equals(Wayfinding.resolve(level,origin,TARGET)),"old coarse cache remains intact");
        largestQueue=queue().size();largestActive=active().size();peakOrphan=orphanCount();
        log("ADMISSION active="+largestActive+" queue="+largestQueue+" orphan="+peakOrphan+" seventh=queue_full coarse_retained=true");
        stage=2;
    }
    private void hold(Throwable t){log("HOLD "+t);finish();}
    private void finish(){
        stage=0;
        if(witness!=null){level.getServer().getPlayerList().remove(witness);witness=null;}
        if(channel!=null){channel.finishAndReleaseAll();channel=null;}
        log("STOP_NOW");
    }
}
