package privateqa.landmarkmemory;

import com.mojang.authlib.GameProfile;
import dev.riftstrata.world.wayfinding.Wayfinding;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.*;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;

/** Real natural root observation and cold persisted query, not an artificial observatory or a UI test. */
@Mod("landmarkmemory271qa") public final class LandmarkMemoryNative {
 static final ResourceLocation TARGET=new ResourceLocation("riftstrata","far_rift_palace");
 static final ResourceLocation STRUCTURE=new ResourceLocation("riftstrata","far_rift/sites/collapsed_palace");
 static final ResourceLocation SHIP=new ResourceLocation("riftstrata","far_rift/sites/lost_shipyard");
 static final ResourceKey<Level> FAR=ResourceKey.create(Registries.DIMENSION,new ResourceLocation("riftstrata","far_rift"));
 static final UUID WITNESS=UUID.fromString("f2719000-0000-4000-8000-000000000001"), QUERY=UUID.fromString("f2719000-0000-4000-8000-000000000002");
 static final BlockPos PALACE_POS=new BlockPos(1112,73,1784), SHIP_POS=new BlockPos(1424,78,2513);
 ServerLevel w; ServerPlayer p; EmbeddedChannel wire; boolean a,active; int ticks;
 public LandmarkMemoryNative(){if(Boolean.getBoolean("landmarkmemory271.enabled")){var b=MinecraftForge.EVENT_BUS;b.addListener(this::start);b.addListener(this::tick);}}
 static void out(String s){System.out.println("LANDMARK_MEMORY271 "+s);}
 static void need(boolean ok,String reason){if(!ok)throw new IllegalStateException(reason);}
 boolean zeroForce(){for(var level:w.getServer().getAllLevels())if(!level.getForcedChunks().isEmpty())return false;return true;}
 void start(ServerStartedEvent e){try{
   var s=e.getServer();need(s.getWorldPath(LevelResource.ROOT).normalize().getFileName().toString().equals("FarRift68Synthetic"),"private donor copy only");
   w=s.getLevel(FAR);need(w!=null&&w.getSeed()==12001L&&zeroForce(),"original natural dimension and seed, no force");
   a=System.getProperty("landmarkmemory271.arm").equals("A");
   need(w.getChunkSource().getChunkNow(69,111)==null,"palace must start genuinely unloaded, no prior QA access");
   var id=a?WITNESS:QUERY;
   need(s.getPlayerList().getPlayers().isEmpty(),"single test actor only");
   p=new ServerPlayer(s,s.overworld(),new GameProfile(id,a?"LandmarkWitness271":"LandmarkQuery271"));
   var c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();s.getPlayerList().placeNewPlayer(c,p);s.getConnection().getConnections().add(c);
   need(s.getPlayerList().getPlayers().size()==1,"no second loaded player");
   p.setGameMode(GameType.SURVIVAL);
   var at=a?PALACE_POS:SHIP_POS;
   p.teleportTo(w,at.getX()+.5,at.getY(),at.getZ()+.5,Set.of(),0,0);w.getChunkSource().move(p);
   active=true;out("START arm="+(a?"A":"B")+" nativeSeed="+w.getSeed()+" actor="+id+" pos="+p.position()+" oneControlledInitialPosition=true noLandmarkEdited=true noOtherPlayers=true");
 }catch(Throwable t){t.printStackTrace();finish("start "+t);}}
 void drain(){wire.runPendingTasks();wire.runScheduledPendingTasks();for(int i=0;i<2048;i++){Object q=wire.readOutbound();if(q==null)break;try{
   if(q instanceof ClientboundPlayerPositionPacket pos)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(pos.getId()));
   else if(q instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));
 }finally{ReferenceCountUtil.release(q);}}}
 void tick(TickEvent.LevelTickEvent e){
   if(!active||e.phase!=TickEvent.Phase.END||e.level!=w)return;
   try{ticks++;drain();need(ticks<1200&&p.isAlive()&&p.serverLevel()==w&&zeroForce(),"bounded normal single-player ticket");
     if(ticks%20==0){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));w.getChunkSource().move(p);}
     if(ticks<40||!w.isPositionEntityTicking(p.blockPosition()))return;
     var registry=w.registryAccess().registryOrThrow(Registries.STRUCTURE);
     var origin=p.blockPosition();var truePalace=w.getChunkSource().getChunkNow(69,111);
     if(a){
       if(truePalace==null)return;
       var st=truePalace.getStartForStructure(registry.get(STRUCTURE));
       need(st!=null&&st.isValid()&&st.getChunkPos().equals(truePalace.getPos()),"actual loaded natural palace root");
       var center=st.getBoundingBox().getCenter();
       need(center.getX()==1120&&center.getZ()==1793,"same natural palace center");
       var wrong=Wayfinding.resolve(w,origin,TARGET);
       need(wrong.status()!=Wayfinding.Status.ENTRANCE&&!"generated_structure_area".equals(wrong.evidence()),"generic resolve before telescope does not expose private bearing");
       var found=Wayfinding.requestLandmark(w,origin,TARGET);
       need(found.status()==Wayfinding.Status.AREA&&"generated_structure_area".equals(found.evidence())&&center.equals(found.position()),"actual loaded-root memory returned without prediction or queue");
       var generic=Wayfinding.resolve(w,origin,TARGET);
       need(generic.status()!=Wayfinding.Status.ENTRANCE&&!"generated_structure_area".equals(generic.evidence()),"generic resolve after telescope no private bearing");
       out("A_WITNESSED_TRUE_ROOT root="+truePalace.getPos()+" center="+center+" packed="+center.asLong()+" actualRootLoaded=true result="+found+" generic="+generic+" noforce=true");
       finish("PASS_A");return;
     }
     var ship=w.getChunkSource().getChunkNow(88,156);if(ship==null)return;
     var st=ship.getStartForStructure(registry.get(SHIP));need(st!=null&&st.isValid()&&st.getChunkPos().equals(ship.getPos()),"actual independently existing natural shipyard");
     need(truePalace==null,"palace must remain genuinely unloaded in B");
     var center=BlockPos.of(Long.parseLong(System.getProperty("landmarkmemory271.anchor")));
     need(origin.distSqr(center)>300L*300L&&origin.distSqr(center)<3072L*3072L,"far but within original range");
     var generic=Wayfinding.resolve(w,origin,TARGET);
     need(generic.status()!=Wayfinding.Status.ENTRANCE&&!"generated_structure_area".equals(generic.evidence()),"generic query remains non-landmark");
     var wrong=Wayfinding.requestLandmark(w.getServer().overworld(),origin,TARGET);
     need(wrong.status()==Wayfinding.Status.UNAVAILABLE,"dimension isolation");
     var response=Wayfinding.requestLandmark(w,origin,TARGET);
     need(response.status()==Wayfinding.Status.AREA&&response.dimension().equals(FAR)&&"generated_structure_area".equals(response.evidence())&&center.equals(response.position()),"cold remembered exact horizontal area");
     var genericAfter=Wayfinding.resolve(w,origin,TARGET);
     need(genericAfter.status()!=Wayfinding.Status.ENTRANCE&&!"generated_structure_area".equals(genericAfter.evidence()),"normal resolve still no landmark memory");
     need(w.getChunkSource().getChunkNow(69,111)==null&&zeroForce(),"no root load or force side effects");
     var range=Wayfinding.requestLandmark(w,center.offset(3073,0,0),TARGET);
     need(range.status()==Wayfinding.Status.UNAVAILABLE&&w.getChunkSource().getChunkNow(69,111)==null,"range remains bounded; no far root loading");
     out("B_COLD_UNLOADED_EXACT_AREA palaceRootAbsentBeforeAfter=true shipRoot="+ship.getPos()+" pos="+p.position()+" actualArea="+response+" oldGeneric="+generic+" genericAfter="+genericAfter+" wrongDimension="+wrong+" beyondRange="+range+" noforce=true");
     finish("PASS_B");
   }catch(Throwable t){t.printStackTrace();finish("exception "+t);}
 }
 void finish(String reason){active=false;out("END "+reason+" ticks="+ticks+" hp="+(p==null?-1:p.getHealth()));if(p!=null){w.getServer().getPlayerList().remove(p);if(wire!=null)wire.finishAndReleaseAll();}out("COMPLETE_FOR_STOP");}
}
