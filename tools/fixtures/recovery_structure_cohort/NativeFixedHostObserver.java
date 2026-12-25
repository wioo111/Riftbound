package privateqa.structurecohort;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.*;
import net.minecraft.network.*;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.level.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;

/** Private test only. Normal spectator tickets for physical/cold generation,
 * not survival movement. Fixed negative roots are generated and retained too. */
@Mod("privateqa_structurecohort")
public final class NativeFixedHostObserver {
    private final String mode=System.getProperty("cohort.mode","");
    private final int index=Integer.getInteger("cohort.index",-1);
    private FirstHostCohort.Family family;
    private FirstHostCohort.Outcome expected;
    private String expectedDigest,expectedMember;
    private ServerLevel w;
    private ChunkPos root,tile;
    private Structure actualMember;
    private ServerPlayer actor;private Connection connection;private EmbeddedChannel wire;
    private final ArrayDeque<ChunkPos> pending=new ArrayDeque<>();
    private final Set<ChunkPos> expectedTiles=new HashSet<>(),full=new HashSet<>();
    private final Comparator<ChunkPos> order=Comparator.comparingInt((ChunkPos q)->q.x).thenComparingInt(q->q.z);
    private int ticks,settled=-1;
    private boolean running;
    public NativeFixedHostObserver(){if(Set.of("detached","physical","cold").contains(mode)){MinecraftForge.EVENT_BUS.addListener(this::start);MinecraftForge.EVENT_BUS.addListener(this::tick);}}
    private static void log(String row){System.out.println("STRUCTURE_COHORT "+row);}
    private static void need(boolean flag,String msg){if(!flag)throw new IllegalStateException(msg);}
    private static String canonical(Tag t){
        if(t instanceof CompoundTag c){var b=new StringBuilder("{");for(String k:new TreeSet<>(c.getAllKeys()))b.append(k.length()).append(':').append(k).append('=').append(canonical(c.get(k))).append(';');return b.append('}').toString();}
        if(t instanceof ListTag l){var b=new StringBuilder("[");for(Tag v:l)b.append(canonical(v)).append(';');return b.append(']').toString();}
        return t.toString();
    }
    private boolean noForce(){for(var level:w.getServer().getAllLevels())if(!level.getForcedChunks().isEmpty())return false;return true;}
    private record Identity(String digest,Set<ChunkPos> tiles,int pieces){}
    private Identity identity(StructureStart start)throws Exception{
        var root=start.getChunkPos();var ctx=StructurePieceSerializationContext.fromLevel(w);var b=new StringBuilder();
        var tiles=new TreeSet<ChunkPos>(order);tiles.add(root);
        need(start.isValid()&&!start.getPieces().isEmpty()&&start.getPieces().size()<=512,"bounded native pieces");
        for(var p:start.getPieces()){
            var box=p.getBoundingBox();b.append(canonical(p.createTag(ctx))).append('\n');
            for(int x=box.minX()>>4;x<=box.maxX()>>4;x++)for(int z=box.minZ()>>4;z<=box.maxZ()>>4;z++){
                need(Math.max(Math.abs(x-root.x),Math.abs(z-root.z))<=8,"native reference reach");tiles.add(new ChunkPos(x,z));
            }
        }
        String digest=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(b.toString().getBytes(StandardCharsets.UTF_8)));
        return new Identity(digest,tiles,start.getPieces().size());
    }
    private void emit(Identity id){for(ChunkPos q:id.tiles())log("FOOTPRINT chunk="+q.x+","+q.z);}
    private String name(Structure member){return Objects.requireNonNull(w.registryAccess().registryOrThrow(Registries.STRUCTURE).getKey(member)).toString();}
    private void detached()throws Exception{
        var selection=FirstHostCohort.select(w,family,index,NativeFixedHostObserver::log);
        if(selection.start()!=null){
            var id=identity(selection.start());
            for(ChunkPos q:id.tiles())need(w.getChunkSource().getChunkNow(q.x,q.z)==null,"detached native footprint unloaded");
            emit(id);log("DETACHED_NATIVE root="+selection.root().x+","+selection.root().z+" member="+name(selection.start().getStructure())+" pieces="+id.pieces()+" digest="+id.digest());
        }
        if(selection.root()!=null){
            log("FIXED_ROOT root="+selection.root().x+","+selection.root().z);
            if(selection.start()==null)log("FOOTPRINT chunk="+selection.root().x+","+selection.root().z);
        }
        need(noForce(),"no detached force");
        log("RESULT outcome="+selection.outcome()+" examined="+selection.examined()+" noReplacement=true");
        finish();
    }
    private void start(ServerStartedEvent event){
        try{
            family=FirstHostCohort.Family.valueOf(System.getProperty("cohort.family",""));
            String dim=family==FirstHostCohort.Family.FAR_RIFT?"riftstrata:far_rift":"minecraft:overworld";
            var s=event.getServer();var path=s.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
            need(path.getFileName().toString().equals("StructureCohortSynthetic")&&path.toRealPath().equals(path),"private world path");
            var sentinel=path.resolveSibling("structure-cohort-private");
            need(Files.isRegularFile(sentinel)&&!Files.isSymbolicLink(sentinel)&&Files.readString(sentinel).strip().equals("private fixed structure cohort QA"),"private sentinel");
            for(var level:s.getAllLevels()){
                need(level.getForcedChunks().isEmpty()&&level.players().isEmpty(),"no preexisting actor or force");
                if(level.dimension().location().toString().equals(dim))w=level;
                log("NOFORCE dimension="+level.dimension().location());
            }
            need(w!=null&&FirstHostCohort.seedMatches(index,w.getSeed()),"actual fixed seed/dimension");log("START family="+family+" index="+index+" seed="+w.getSeed()+" dimension="+dim+" mode="+mode);
            if(mode.equals("detached")){detached();return;}
            root=new ChunkPos(Integer.parseInt(System.getProperty("cohort.rootX")),Integer.parseInt(System.getProperty("cohort.rootZ")));
            expected=FirstHostCohort.Outcome.valueOf(System.getProperty("cohort.expectedOutcome"));
            need(expected!=FirstHostCohort.Outcome.NO_HOST,"no physical root for no host");
            expectedDigest=System.getProperty("cohort.expectedDigest","");expectedMember=System.getProperty("cohort.expectedMember","");
            boolean winner=expected==FirstHostCohort.Outcome.DETACHED_TARGET||expected==FirstHostCohort.Outcome.OTHER_MEMBER;
            need(winner==expectedDigest.matches("[a-f0-9]{64}")&&winner==!expectedMember.isEmpty(),"exact prior detached member identity");
            for(String line:Files.readAllLines(path.resolveSibling("footprint.tsv"))){
                if(line.isBlank())continue;var a=line.split("\t",-1);need(a.length==2,"prior footprint row");
                var q=new ChunkPos(Integer.parseInt(a[0]),Integer.parseInt(a[1]));
                need(Math.max(Math.abs(q.x-root.x),Math.abs(q.z-root.z))<=8&&expectedTiles.add(q),"exact unique prior footprint");
            }
            need(expectedTiles.contains(root)&&expectedTiles.size()<=289&& (winner||expectedTiles.size()==1),"bounded prior footprint");
            if(mode.equals("physical"))for(var q:expectedTiles)need(w.getChunkSource().getChunkNow(q.x,q.z)==null,"prior root footprint already loaded");
            // Only this controlled observer receives ordinary player tickets.
            UUID uid=UUID.fromString(mode.equals("cold")?"d2200000-2026-4000-8000-000000000452":"d2200000-2026-4000-8000-000000000451");
            need(!Files.exists(s.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(uid+".dat")),"distinct virgin actor");
            actor=new ServerPlayer(s,w,new GameProfile(uid,"StructureCohortQA"));connection=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(connection);connection.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();
            s.getPlayerList().placeNewPlayer(connection,actor);s.getConnection().getConnections().add(connection);actor.setGameMode(GameType.SPECTATOR);
            need(actor.getInventory().isEmpty(),"no supplied inventory");
            pending.add(root);expectedTiles.stream().filter(q->!q.equals(root)).sorted(order).forEach(pending::add);running=true;next();
        }catch(Throwable t){hold(t);}
    }
    private void next(){
        tile=pending.poll();settled=-1;
        if(tile==null){need(full.equals(expectedTiles),"all exact native footprint FULL");log("PHYSICAL_COMPLETE root="+root.x+","+root.z+" expected="+expected+" chunks="+full.size()+" controlledSpectator=true");finish();return;}
        actor.teleportTo(w,tile.getMiddleBlockX()+48.5,w.getMaxBuildHeight()-5,tile.getMiddleBlockZ()+.5,Set.of(),0,0);w.getChunkSource().move(actor);
    }
    private void pump(){wire.runPendingTasks();wire.runScheduledPendingTasks();Object m;for(int i=0;i<4096&&(m=wire.readOutbound())!=null;i++)try{
        if(m instanceof ClientboundKeepAlivePacket a)actor.connection.handleKeepAlive(new ServerboundKeepAlivePacket(a.getId()));
        if(m instanceof ClientboundPlayerPositionPacket a)actor.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(a.getId()));
    }finally{ReferenceCountUtil.release(m);}}
    private void actualRoot()throws Exception{
        var c=w.getChunkSource().getChunkNow(root.x,root.z);need(c!=null,"actual root FULL");
        var set=w.registryAccess().registryOrThrow(Registries.STRUCTURE_SET).get(family.set);need(set!=null,"actual set");
        StructureStart winner=null;
        for(var entry:set.structures()){
            var member=entry.structure().value();var actual=c.getStartForStructure(member);boolean valid=actual!=null&&actual.isValid();
            log("ACTUAL_MEMBER root="+root.x+","+root.z+" id="+name(member)+" valid="+valid);
            if(valid){need(winner==null&&actual.getStructure()==member&&actual.getChunkPos().equals(root),"one exact native winner");winner=actual;}
        }
        if(expected==FirstHostCohort.Outcome.HOST_UNKNOWN){
            log("HOLD unresolved host; actual winner="+(winner==null?"none":name(winner.getStructure())));return;
        }
        if(expected==FirstHostCohort.Outcome.NATIVE_INVALID){need(winner==null,"detached invalid disagrees with real native start");log("ACTUAL_NEGATIVE root="+root.x+","+root.z+" allMembersInvalid=true");return;}
        need(winner!=null&&expectedMember.equals(name(winner.getStructure())),"same actual native member");
        var id=identity(winner);need(expectedDigest.equals(id.digest())&&expectedTiles.equals(id.tiles()),"same actual native piece identity/footprint");
        actualMember=winner.getStructure();log("ACTUAL_NATIVE root="+root.x+","+root.z+" member="+expectedMember+" pieces="+id.pieces()+" digest="+id.digest());emit(id);
    }
    private void tick(TickEvent.ServerTickEvent event){if(!running||event.phase!=TickEvent.Phase.END)return;try{
        need(noForce()&&++ticks<24000,"bounded no-force physical");pump();var c=w.getChunkSource().getChunkNow(tile.x,tile.z);
        if(c==null){settled=-1;return;}if(settled<0)settled=ticks;if(ticks-settled<20)return;
        if(full.isEmpty())actualRoot();
        if(actualMember!=null&&!tile.equals(root))need(c.getReferencesForStructure(actualMember).contains(root.toLong()),"actual native reference "+tile);
        need(full.add(tile),"unique FULL");log("FULL chunk="+tile.x+","+tile.z);next();
    }catch(Throwable t){hold(t);}}
    private void hold(Throwable t){t.printStackTrace(System.out);log("HOLD "+t);finish();}
    private void finish(){
        running=false;if(actor!=null){var s=w.getServer();s.getConnection().getConnections().remove(connection);s.getPlayerList().remove(actor);wire.finishAndReleaseAll();actor=null;}
        log("STOP_NOW");
    }
}
