package privateqa.district;

import com.google.gson.*;
import com.mojang.authlib.GameProfile;
import dev.riftstrata.world.abyss.MarineAdaptivePiece;
import dev.riftstrata.world.abyss.MarineFreshSettlement;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.*;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;

/** One immutable regression case only; native start, no alternate seed/root, no structure placement.
 * Never installs in src/main. Source-typed full-map checks run independently after the server quits. */
final class MarineDonor {
    static final long SEED=7105814753089342048L;static final ChunkPos ROOT=new ChunkPos(-456,486);
    static final UUID ID=UUID.fromString("337d0000-0000-4000-8000-00000000d001");
    ServerLevel level;ServerPlayer actor;Connection conn;EmbeddedChannel wire;Structure target;
    final List<ChunkPos> footprint=new ArrayList<>();int ticks,observed,stage=-1,stageSince,completionSince; final Map<ChunkPos,Integer> quiet=new HashMap<>(); final Set<ChunkPos> completed=new HashSet<>(); final String layout=System.getProperty("districtcombat.layout","");Path result;
    long clock;BlockPos first;boolean active,verified;
    MarineDonor(){var bus=MinecraftForge.EVENT_BUS;bus.addListener(this::start);bus.addListener(this::tick);}
    static void need(boolean n,String m){if(!n)throw new IllegalStateException(m);}
    static void log(String s){System.out.println("MARINE_DONOR "+s);}
    void start(ServerStartedEvent ev){try{
        var srv=ev.getServer();level=srv.overworld();var world=srv.getWorldPath(LevelResource.ROOT).toRealPath();var marker=world.resolveSibling("marine-donor-authorized");
        need(world.getFileName().toString().equals("RiftSeaDonor")&&marker.toRealPath().getParent().equals(world.getParent())&&Files.readString(marker).equals("new private fixed marine donor\n"),"private QA folder only");
        result=world.resolveSibling("donor-warm.json");need(!Files.exists(result)&&level.getSeed()==SEED&&level.players().isEmpty()&&!Files.exists(world.resolve("playerdata/"+ID+".dat")),"fixed fresh world and actor");
        var id=new ResourceLocation("riftstrata","abyss_trench");target=level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(id);
        var set=level.registryAccess().registryOrThrow(Registries.STRUCTURE_SET).get(id);var chunks=level.getChunkSource();var g=chunks.getGenerator();
        need(target!=null&&set!=null&&set.structures().size()==1&&set.structures().get(0).weight()==1&&set.structures().get(0).structure().value()==target&&set.placement() instanceof RandomSpreadStructurePlacement,"real singleton");
        var spread=(RandomSpreadStructurePlacement)set.placement();need(spread.spacing()==40&&spread.separation()==15&&spread.getPotentialStructureChunk(SEED,ROOT.x,ROOT.z).equals(ROOT)&&spread.isStructureChunk(chunks.getGeneratorState(),ROOT.x,ROOT.z),"fixed R18 root is no longer admitted by production placement");
        var st=target.generate(level.registryAccess(),g,g.getBiomeSource(),chunks.randomState(),level.getStructureManager(),SEED,ROOT,0,level,target.biomes()::contains);
        need(st.isValid()&&st.getStructure()==target&&st.getChunkPos().equals(ROOT)&&MarineAdaptivePiece.completeAbyss(st),"fixed production start unavailable; never substitute a seed");
        need(Set.of("full","compact").contains(layout)&&((MarineAdaptivePiece)st.getPieces().get(1)).asset().getPath().endsWith("_full")==layout.equals("full"),"requested exact geometry revision");
        var setFoot=new TreeSet<ChunkPos>(Comparator.comparingInt((ChunkPos q)->q.x).thenComparingInt(q->q.z));
        for(var p:st.getPieces()){var b=p.getBoundingBox();for(int x=b.minX()>>4;x<=b.maxX()>>4;x++)for(int z=b.minZ()>>4;z<=b.maxZ()>>4;z++){need(Math.max(Math.abs(x-ROOT.x),Math.abs(z-ROOT.z))<=8,"native reference radius");setFoot.add(new ChunkPos(x,z));}}
        need(setFoot.size()>20&&setFoot.size()<=289&&setFoot.contains(ROOT),"bounded actual footprint");footprint.add(ROOT);setFoot.remove(ROOT);footprint.addAll(setFoot);
        first=((MarineAdaptivePiece)st.getPieces().get(0)).getPosition();for(var q:footprint){need(chunks.getChunkNow(q.x,q.z)==null,"no pre-existing target FULL");log("DETACHED_TILE "+q.x+","+q.z);}
        log("DETACHED start=62 root=-456,486 tiles="+footprint.size()+" origin="+first+" signed candidate retained; warm generation follows");actor=new ServerPlayer(srv,level,new GameProfile(ID,"MarineSourceQA"));
        conn=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(conn);conn.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();srv.getPlayerList().placeNewPlayer(conn,actor);srv.getConnection().getConnections().add(conn);actor.setGameMode(GameType.CREATIVE);actor.getAbilities().flying=true;actor.onUpdateAbilities();
        clock=level.getGameTime();active=true;next();
    }catch(Throwable t){hold(t);}}
    void next(){while(++stage<footprint.size()&&completed.contains(footprint.get(stage))){}if(stage>=footprint.size()){verified=true;completionSince=ticks;return;}
        var q=footprint.get(stage);stageSince=ticks;log("ordinary creative observer ticket "+q.x+","+q.z);
        // Keep the spectator at least two chunk-widths off the inspected source so the production repair's player inhibition remains real.
        actor.teleportTo(level,q.getMiddleBlockX()+32.5,level.getMaxBuildHeight()-8,q.getMiddleBlockZ()+.5,Set.of(),0,0);level.getChunkSource().move(actor);
    }
    void pump(){wire.runPendingTasks();wire.runScheduledPendingTasks();Object m;for(int i=0;i<4096&&(m=wire.readOutbound())!=null;i++)try{
        if(m instanceof ClientboundKeepAlivePacket p)actor.connection.handleKeepAlive(new ServerboundKeepAlivePacket(p.getId()));
        if(m instanceof ClientboundPlayerPositionPacket p)actor.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(p.getId()));
    }finally{ReferenceCountUtil.release(m);}}
    void tick(TickEvent.ServerTickEvent ev){if(!active||ev.phase!=TickEvent.Phase.END)return;try{
        ticks++;need(ticks<24000,"fixed native budget exhausted");for(var w:level.getServer().getAllLevels())need(w.getForcedChunks().isEmpty(),"forced native chunk in "+w.dimension().location());pump();
        if(ticks%10==0)actor.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(actor.getX(),actor.getY(),actor.getZ(),false));
        if(verified){need(ticks-completionSince<1400,"native fresh settlement did not drain");if(ticks%40==0)log("HEARTBEAT final_pending="+MarineFreshSettlement.pending(level)+" ticks="+ticks);if(ticks%20!=0||MarineFreshSettlement.pending(level)>0)return;var srv=level.getServer();srv.getConnection().getConnections().remove(conn);srv.getPlayerList().remove(actor);wire.finishAndReleaseAll();srv.saveEverything(true,true,true);
            var r=new JsonObject();r.addProperty("seed",SEED);r.addProperty("layout",layout);r.addProperty("startPieces",62);r.addProperty("ticks",ticks);r.addProperty("clockSpan",level.getGameTime()-clock);r.addProperty("checked",observed);
            var list=new JsonArray();for(var q:footprint){var p=new JsonArray();p.add(q.x);p.add(q.z);list.add(p);}r.add("footprint",list);
            var pos=new JsonArray();pos.add(first.getX());pos.add(first.getY());pos.add(first.getZ());r.add("origin",pos);Files.writeString(result,r.toString(),StandardOpenOption.CREATE_NEW);
            active=false;log("WARM_ONLY controlled creative ordinary-ticket natural generation; independent stopped-save read required");srv.halt(false);return;}
        if(ticks%40==0){var q=footprint.get(stage);log("HEARTBEAT tick="+ticks+" visited="+completed.size()+" active="+q+" full="+(level.getChunkSource().getChunkNow(q.x,q.z)!=null)+" entityTicking="+level.isPositionEntityTicking(new BlockPos(q.getMiddleBlockX(),level.getSeaLevel(),q.getMiddleBlockZ()))+" settlePending="+MarineFreshSettlement.pending(level));}
        need(ticks-stageSince<600,"actual ordinary ticket did not yield native FULL+entity ticks in 600 game ticks for "+footprint.get(stage));
        for(var q:footprint){if(completed.contains(q))continue;var live=level.getChunkSource().getChunkNow(q.x,q.z);
            if(live==null||!level.isPositionEntityTicking(new BlockPos(q.getMiddleBlockX(),level.getSeaLevel(),q.getMiddleBlockZ()))){quiet.remove(q);continue;}
            if(quiet.merge(q,1,Integer::sum)<100)continue;inspect(q,live);completed.add(q);}
        if(completed.contains(footprint.get(stage)))next();
    }catch(Throwable t){hold(t);}}
    void inspect(ChunkPos q,net.minecraft.world.level.chunk.LevelChunk live){
        if(q.equals(ROOT)){var start=live.getStartForStructure(target);need(start!=null&&MarineAdaptivePiece.completeAbyss(start)&&((MarineAdaptivePiece)start.getPieces().get(0)).getPosition().equals(first),"actual generated own root and roster");}
        else need(live.getReferencesForStructure(target).contains(ROOT.toLong()),"missing native reference in "+q);
        // Independent source-derived root return witness. Native drag and base directions are gameplay, not just colors.
        for(int x:new int[]{14,16}){var base=first.offset(x,16,21);if(!new ChunkPos(base).equals(q))continue;
            var floor=live.getBlockState(base);need(floor.is(x==14?Blocks.SOUL_SAND:Blocks.MAGMA_BLOCK),"return pump base "+base+" actual="+floor);
            for(int y=17;y<=25;y++){var pos=first.offset(x,y,21);var s=live.getBlockState(pos);need(s.is(Blocks.BUBBLE_COLUMN)&&s.getValue(BubbleColumnBlock.DRAG_DOWN)==(x==16),"return column "+pos+" actual="+s);}}
        observed++;log("FULL "+q.x+","+q.z+" ordinaryTicket=1 entityTicking=100");
    }
    void hold(Throwable t){t.printStackTrace(System.out);active=false;log("HOLD "+t);if(level!=null)level.getServer().halt(false);else throw new IllegalStateException(t);}
}
