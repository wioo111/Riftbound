package privateqa.abyss33;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;

@Mod("abyss33jointqa") public final class Abyss33JointQA {
 static final int[][] CELLS={ {13,19,13,2},{13,20,10,1},{13,20,12,3},{13,20,13,2},{13,21,10,3},{13,21,11,3},{13,21,12,2},{13,22,11,2},{14,19,10,1},{14,20,10,1},{15,17,13,2},{15,18,10,1},{15,18,12,3},{15,18,13,2},{15,19,10,3},{15,19,11,3},{15,19,12,2},{15,20,11,2},{16,17,10,1},{16,18,10,1},{17,16,10,1},{17,17,10,1},{18,14,13,2},{18,15,10,1},{18,15,12,3},{18,15,13,2},{18,16,10,3},{18,16,11,3},{18,16,12,2},{18,17,11,2},{19,14,10,1},{19,15,10,1},{20,13,10,1},{20,14,10,1},{20,15,10,0},{20,15,11,0},{20,15,12,0},{21,11,10,0},{21,11,11,0},{21,11,12,0},{21,11,13,0},{21,12,10,0},{21,12,13,0},{21,13,10,0},{21,13,13,0},{21,14,10,0},{21,14,13,0},{21,15,10,0},{21,15,11,0},{21,15,12,0},{21,15,13,0} };
 static final BlockPos ORIGIN=new BlockPos(345,15,-550), SIGN=ORIGIN.offset(4,49,13), OBSERVE=ORIGIN.offset(21,13,14);
 static final BlockPos[] GAPS={ORIGIN.offset(20,16,16),ORIGIN.offset(20,16,15),ORIGIN.offset(20,16,14),ORIGIN.offset(21,16,14),ORIGIN.offset(21,15,14),ORIGIN.offset(21,14,14),OBSERVE};
 ServerLevel w; ServerPlayer actor; EmbeddedChannel channel; long initial; boolean done;
 static void need(boolean ok,String reason){if(!ok)throw new IllegalStateException(reason);}
 static void out(String s){System.out.println("ABYSS33_JOINT "+s);}
 public Abyss33JointQA(){if(Boolean.getBoolean("riftstrata.qa.abyss33joint")){MinecraftForge.EVENT_BUS.addListener(this::start);MinecraftForge.EVENT_BUS.addListener(this::tick);}}
 void start(ServerStartedEvent e){try{
  var server=e.getServer(); w=server.overworld();
  need(w.getSeed()==12001&&w.getForcedChunks().isEmpty()&&server.getPlayerList().getPlayers().isEmpty()&&server.getWorldPath(LevelResource.ROOT).normalize().getFileName().toString().equals("Abyss33JointFresh"),"fresh isolated known seed, no ForceLoad");
  var id=UUID.fromString("33000000-0000-4000-8000-000000000022");
  need(!java.nio.file.Files.exists(server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(id+".dat")),"fresh synthetic actor");
  actor=new ServerPlayer(server,w,new GameProfile(id,"Abyss33Joint"));actor.moveTo(349.5,64,-535.5,0,0);
  var wire=new Connection(PacketFlow.SERVERBOUND);channel=new EmbeddedChannel(wire);wire.setProtocol(ConnectionProtocol.PLAY);channel.runPendingTasks();
  server.getPlayerList().placeNewPlayer(wire,actor);server.getConnection().getConnections().add(wire);
  need(actor.gameMode.getGameModeForPlayer()==GameType.SURVIVAL,"true survival");
  initial=w.getGameTime();out("START native ordinary player residency one setup at surface; no terrain edits and no /place /forceload");
 }catch(Throwable x){done=true;out("HOLD "+x);}}
 void tick(TickEvent.ServerTickEvent e){
  if(e.phase!=TickEvent.Phase.END||actor==null||done)return;
  try{
   channel.runPendingTasks();Object x;ClientboundPlayerPositionPacket t=null;
   while((x=channel.readOutbound())!=null)try{if(x instanceof ClientboundPlayerPositionPacket p)t=p;if(x instanceof ClientboundKeepAlivePacket k)actor.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));}finally{ReferenceCountUtil.release(x);}
   if(t!=null)actor.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(t.getId()));
   long elapsed=w.getGameTime()-initial;
   need(actor.isAlive()&&w.getForcedChunks().isEmpty()&&elapsed<=800,"bounded genuine player residency");
   if(elapsed<80||!w.isPositionEntityTicking(SIGN)||!w.isPositionEntityTicking(OBSERVE))return;
   var wrap=w.getChunkSource().getChunkNow(22,-34);
   if(wrap==null)return;
   for(var q:CELLS)if(w.getChunkSource().getChunkNow((ORIGIN.getX()+q[0])>>4,(ORIGIN.getZ()+q[2])>>4)==null)return;
   var id=new ResourceLocation("riftstrata","abyss_trench");
   var type=w.registryAccess().registryOrThrow(Registries.STRUCTURE).get(id);
   var s=wrap.getStartForStructure(type);need(s!=null&&s.isValid()&&s.getPieces().size()==1&&s.getPieces().get(0) instanceof PoolElementStructurePiece,"actual natural Trench START");
   var p=(PoolElementStructurePiece)s.getPieces().get(0);
   need(p.getPosition().equals(ORIGIN)&&p.getRotation()==Rotation.NONE&&p.getElement().toString().contains("riftstrata:abyss/trench_living"),"original recorded natural origin/rotation");
   need(w.getBlockEntity(SIGN) instanceof SignBlockEntity,"actual live buoy sign");
   var sign=(SignBlockEntity)w.getBlockEntity(SIGN);var expected=List.of("reef","blue_down","bell_under","bubbles");
   for(var face:List.of(sign.getFrontText(),sign.getBackText()))for(int i=0;i<4;i++){
    var msg=face.getMessage(i,false);need(msg.getContents() instanceof TranslatableContents c&&c.getKey().equals("riftstrata.abyss.sign."+expected.get(i)),"actual buoy exact key "+i+" "+msg);
   }
   int rocks=0,bones=0;
   for(int[] a:CELLS){var q=ORIGIN.offset(a[0],a[1],a[2]);var v=w.getBlockState(q);
    if(a[3]==0){need(v.is(Blocks.CALCITE),"native skull cell "+q+" "+v);rocks++;}
    else {var want=a[3]==1?Direction.Axis.X:a[3]==2?Direction.Axis.Y:Direction.Axis.Z;need(v.is(Blocks.BONE_BLOCK)&&v.getValue(BlockStateProperties.AXIS)==want,"native exact bone axis "+q+" "+v);bones++;}
   }
   for(BlockPos q:GAPS)need(w.getFluidState(q).is(FluidTags.WATER)&&w.getFluidState(q.above()).is(FluidTags.WATER)&&w.getBlockState(q).getCollisionShape(w,q).isEmpty()&&w.getBlockState(q.above()).getCollisionShape(w,q.above()).isEmpty(),"native two-high submerged clearance "+q);
   done=true;out("PASS natural full start root="+p.getPosition()+" sign="+SIGN+" third=riftstrata.abyss.sign.bell_under bothFaces=true relicBone="+bones+" relicCalcite="+rocks+" twoHighWater="+GAPS.length+" forced=0; no movement or GUI asserted");
  }catch(Throwable x){done=true;out("HOLD "+x);}
 }
}
