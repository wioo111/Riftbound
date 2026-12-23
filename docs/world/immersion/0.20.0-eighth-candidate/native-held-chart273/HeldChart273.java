package privateqa.lostchart;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.*;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.level.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;

@Mod("lostchart271qa") public final class HeldChart273 {
 static final UUID BUYER=UUID.fromString("f2710002-1c5d-4ea9-916e-811882631127");
 static final BlockPos ENTRY=new BlockPos(735,139,255), OUT=new BlockPos(733,139,251);
 final List<BlockPos> route=new ArrayList<>();
 ServerLevel w; ServerPlayer p; EmbeddedChannel wire; boolean active,outside; int tick,index,stuck,mapPackets,climbTicks; 
 ItemStack original;
 public HeldChart273(){if(Boolean.getBoolean("heldchart273.activate")){MinecraftForge.EVENT_BUS.addListener(this::start);MinecraftForge.EVENT_BUS.addListener(this::tick);}}
 static void log(String s){System.out.println("HELD_CHART273 "+s);}
 static void require(boolean cond,String why){if(!cond)throw new IllegalStateException(why);}
 void start(ServerStartedEvent event){
   var s=event.getServer();try{
     require(s.getWorldPath(LevelResource.ROOT).normalize().getFileName().toString().equals("LostChart271Synthetic"),"private clone only");
     w=s.overworld();require(w.getSeed()==2029&&w.getForcedChunks().isEmpty(),"original seed and no force");
     p=new ServerPlayer(s,w,new GameProfile(BUYER,"LostChartProbe271"));var c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();
     s.getPlayerList().placeNewPlayer(c,p);s.getConnection().getConnections().add(c);
     require(p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&p.position().distanceTo(new Vec3(767.5,144,253.5))<.05,"same cold actor, no initial positioning");
     original=p.getInventory().getItem(3).copy();require(validMap(original),"original chart");
     require(p.getInventory().items.stream().filter(i->!i.isEmpty()).count()==1,"no replacement inventory");
     p.getInventory().selected=3;
     route.add(new BlockPos(767,144,253));route.add(new BlockPos(768,144,253));
     for(int y=143;y>=139;y--)route.add(new BlockPos(768,y,253));
     route.add(new BlockPos(768,139,252));route.add(new BlockPos(767,139,252));route.add(new BlockPos(767,139,251));
     for(int x=766;x>=733;x--)route.add(new BlockPos(x,139,251));
     for(int z=252;z<=255;z++)route.add(new BlockPos(733,139,z));
     route.add(new BlockPos(734,139,255));route.add(ENTRY);
     active=true;log("COLD_ORIGINAL_MAP uuid="+p.getUUID()+" pos="+p.position()+" map=1 actualAnchor="+ENTRY+" count=1 hp="+p.getHealth()+" noPositioning=true");
   }catch(Throwable t){t.printStackTrace();finish("start "+t);}
 }
 boolean validMap(ItemStack map){
   if(!map.is(Items.FILLED_MAP)||map.getCount()!=1||!map.hasTag()||map.getTag().getInt("map")!=1)return false;
   var key=map.getTag().getCompound("RiftstrataWayfinding");
   return key.getString("target").equals("riftstrata:lost_village")&&key.getString("dimension").equals("minecraft:overworld")&&BlockPos.of(key.getLong("anchor")).equals(ENTRY)
     &&map.getTag().getList("Decorations",10).size()==1
     &&map.getTag().getList("Decorations",10).getCompound(0).getDouble("x")==735
     &&map.getTag().getList("Decorations",10).getCompound(0).getDouble("z")==255;
 }
 void drain(){wire.runPendingTasks();wire.runScheduledPendingTasks();for(int i=0;i<2048;i++){Object q=wire.readOutbound();if(q==null)break;try{
   if(q instanceof ClientboundPlayerPositionPacket p1)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(p1.getId()));
   if(q instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));
   if(q instanceof ClientboundMapItemDataPacket)mapPackets++;
 }finally{ReferenceCountUtil.release(q);}}}
 void tick(TickEvent.LevelTickEvent e){
   if(!active||e.phase!=TickEvent.Phase.END||e.level!=w)return;
   try{tick++;drain();require(tick<1300&&p.isAlive()&&w.getForcedChunks().isEmpty(),"time alive noforce");require(validMap(p.getInventory().getItem(3))&&p.getInventory().selected==3,"same original held map");
     if(tick%20==0){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));w.getChunkSource().move(p);}
     if(tick<40||!w.isPositionEntityTicking(p.blockPosition()))return;
     if(index==route.size()){var c=w.getChunkSource().getChunkNow(48,16);require(c!=null,"natural root loaded by player");var key=new ResourceLocation("riftstrata","long_night/lost_village");
       var structure=w.registryAccess().registryOrThrow(Registries.STRUCTURE).get(key);var st=c.getStartForStructure(structure);
       require(st!=null&&st.isValid()&&st.getBoundingBox().isInside(ENTRY)&&outside&&p.position().distanceTo(Vec3.atBottomCenterOf(ENTRY))<.15&&p.onGround()&&climbTicks>0&&mapPackets>0,"true mapped entrance, approach outside, native ladder, map packet");
       finish("PASS");return;
     }
     BlockPos at=route.get(index);Vec3 goal=Vec3.atBottomCenterOf(at), delta=goal.subtract(p.position());
     if(delta.length()<.09){if(at.equals(OUT)){outside=true;log("OUTSIDE_VILLAGE originalChartHeld=true pos="+p.position());}
       log("STEP index="+index+" actual="+p.position()+" grounded="+p.onGround()+" climbable="+p.onClimbable()+" hp="+p.getHealth()+" mapPackets="+mapPackets);index++;stuck=0;return;}
     Vec3 flat=delta.multiply(1,0,1);
     if(p.onClimbable())climbTicks++;
     // Exact saved authentic ladder on first descent: no vertical move except in or immediately over that actual ladder.
     boolean ladder=at.getX()==768&&at.getZ()==253&&at.getY()>=139&&at.getY()<=144;
     boolean lower=ladder&&delta.y<-.05&&(p.onClimbable()||w.getBlockState(p.blockPosition().below()).is(net.minecraft.world.level.block.Blocks.LADDER));
     Vec3 motion=flat.length()>.015?flat.normalize().scale(Math.min(.13,flat.length())):Vec3.ZERO;
     if(lower&&flat.length()<.15)motion=motion.add(0,Math.max(-.12,delta.y),0);
     if(delta.y>.15&&!ladder){finish("unexpected height "+delta);return;}
     Vec3 before=p.position();
     p.move(MoverType.SELF,motion);
     if(p.position().distanceTo(before)<.004&&++stuck>35){finish("blocked "+at+" current="+p.position()+" targetBlock="+w.getBlockState(at));return;}
     if(p.position().distanceTo(before)>.004)stuck=0;
   }catch(Throwable t){t.printStackTrace();finish("exception "+t);}
 }
 void finish(String why){
   log("END reason="+why+" index="+index+" routeSize="+route.size()+" hp="+(p==null?-1:p.getHealth())+" pos="+(p==null?"none":p.position())+" climbTicks="+climbTicks+" mapPackets="+mapPackets+" outside="+outside);
   active=false;if(p!=null){w.getServer().getPlayerList().remove(p);if(wire!=null)wire.finishAndReleaseAll();}
   log("COMPLETE_FOR_STOP");
 }
}
