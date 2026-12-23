package privateqa.crimson;
import java.util.UUID;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.*;
import net.minecraft.network.protocol.*;
import net.minecraft.network.protocol.game.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.common.Mod;

@Mod("crimsonoldlive35qa") public final class CrimsonOldLive35 {
 private static final BlockPos POS=new BlockPos(-210,79,-491),CAP=new BlockPos(-210,73,-492);
 private static final UUID ID=UUID.fromString("35000000-0000-4000-8000-000000000037");
 private ServerPlayer p; private ServerLevel w; private EmbeddedChannel wire; private long start;
 public CrimsonOldLive35(){if(Boolean.getBoolean("riftstrata.qa.crimsonoldlive35")){
   MinecraftForge.EVENT_BUS.addListener(this::command);MinecraftForge.EVENT_BUS.addListener(this::tick);}}
 private static void need(boolean predicate,String text){if(!predicate)throw new IllegalStateException(text);}
 private void command(RegisterCommandsEvent e){e.getDispatcher().register(Commands.literal("crimsonoldlive35")
   .requires(c->c.getEntity()==null&&c.hasPermission(4)).executes(c->{
   try{
     w=c.getSource().getServer().overworld();
     need(p==null&&w.getSeed()==-50119&&w.getForcedChunks().isEmpty()&&w.players().isEmpty()&&
        w.getServer().getWorldPath(LevelResource.ROOT).normalize().getFileName().toString().equals("CrimsonMouth35Synthetic"),"private old save only");
     need(!java.nio.file.Files.exists(w.getServer().getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(ID+".dat")),"new isolated actor only");
     p=new ServerPlayer(w.getServer(),w,new GameProfile(ID,"OldCrimson35"));
     p.moveTo(-209.5,79,-490.5,0,0);
     var conn=new Connection(PacketFlow.SERVERBOUND);
     wire=new EmbeddedChannel(conn);conn.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();
     w.getServer().getPlayerList().placeNewPlayer(conn,p);w.getServer().getConnection().getConnections().add(conn);
     need(p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&p.blockPosition().equals(POS)&&p.getInventory().isEmpty(),"authentic dry exterior start, no equipment");
     start=w.getGameTime();
     System.out.println("QA35_OLD_JOIN "+p.position()+" ordinary proximity only");
   }catch(Throwable f){end("HOLD "+f);}return 1;
 }));}
 private void tick(TickEvent.ServerTickEvent e){
   if(e.phase!=TickEvent.Phase.END||p==null||wire==null)return;
   try{
     wire.runPendingTasks();Object o;ClientboundPlayerPositionPacket pos=null;
     while((o=wire.readOutbound())!=null)try{
       if(o instanceof ClientboundPlayerPositionPacket packet)pos=packet;
       if(o instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));
     }finally{ReferenceCountUtil.release(o);}
     if(pos!=null)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(pos.getId()));
     need(w.getGameTime()-start<400&&p.isAlive()&&p.getHealth()>=18&&w.getForcedChunks().isEmpty(),"bounded safe ordinary residency and no tickets");
     if(w.getGameTime()%20==0)w.getChunkSource().move(p);
     if(!w.isPositionEntityTicking(POS))return;
     var target=w.getChunkSource().getChunk(-14,-31,ChunkStatus.FULL,false);
     if(target==null || !w.hasChunkAt(CAP))return;
     var type=w.registryAccess().registryOrThrow(Registries.STRUCTURE).get(new ResourceLocation("riftstrata","crimson_nest"));
     var old=target.getAllStarts().get(type);
     need(old!=null&&old.isValid()&&old.getPieces().size()==1&&old.getPieces().get(0) instanceof PoolElementStructurePiece,"actual original serialized start, one standard vanilla pool piece");
     var piece=(PoolElementStructurePiece)old.getPieces().get(0);
     var b=piece.getBoundingBox();
     need(piece.getPosition().equals(new BlockPos(-224,-38,-496))&&piece.getRotation()==net.minecraft.world.level.block.Rotation.NONE&&
        b.minX()==-224&&b.minY()==-38&&b.minZ()==-496&&b.maxX()==-194&&b.maxY()==74&&b.maxZ()==-466,"old exact geometry, no appended collar");
     need(w.getBlockState(CAP).is(Blocks.STONE)&&w.getBlockState(POS.below()).is(Blocks.GRASS_BLOCK)&&
          w.getFluidState(POS).isEmpty()&&w.getFluidState(POS.above()).isEmpty()&&w.canSeeSky(POS),"original stone cap and actual open dry supported actor stand");
     end("PASS original is live, one old piece, old stone cap, normal FULL load, zero tickets");
   }catch(Throwable f){end("HOLD "+f);}
 }
 private void end(String text){
   System.out.println("QA35_OLD_"+text);
   if(p!=null){if(p.connection!=null)w.getServer().getConnection().getConnections().remove(p.connection.connection);
     w.getServer().getPlayerList().remove(p);}
   if(wire!=null)wire.finishAndReleaseAll();p=null;wire=null;
 }
}
