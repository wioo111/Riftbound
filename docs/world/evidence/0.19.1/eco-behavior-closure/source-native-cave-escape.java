package privateqa.wild275;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

@Mod("riftwild275qa") public final class Wild275Observer {
static final int[][][] PATHS={new int[][]{{-210,49,257},{-209,49,257},{-208,49,257},{-208,49,256},{-208,49,255},{-208,49,254},{-208,49,253},{-208,49,252},{-208,49,251},{-208,49,250},{-208,49,249},{-208,49,248},{-208,49,247},{-208,50,246},{-208,51,246},{-208,52,246},{-208,53,246},{-208,54,246},{-208,55,246},{-209,56,246},{-210,56,246},{-210,56,247},{-210,56,248},{-209,56,248},{-209,56,249},{-209,56,250},{-209,56,251},{-209,56,252},{-208,57,252},{-208,58,252},{-208,59,252},{-208,60,252},{-208,61,252},{-208,62,252},{-208,63,252},{-208,64,252},{-208,65,252},{-208,66,252},{-208,67,252},{-208,68,252},{-208,69,252},{-208,70,252},{-208,71,252},{-208,72,252}},
new int[][]{{-527,-30,33},{-528,-30,33},{-529,-30,33},{-530,-30,33},{-531,-30,33},{-532,-30,33},{-533,-30,33},{-533,-30,32},{-533,-30,31},{-533,-30,30}}};

 ServerLevel w;ServerPlayer p;EmbeddedChannel wire;int route=-1,index=0,age=0,tick=0;boolean active;double worst=0;
 public Wild275Observer(){if(Boolean.getBoolean("riftwild275qa")){var bus=MinecraftForge.EVENT_BUS;bus.addListener(this::start);bus.addListener(this::tick);}}
 static void out(String s){System.out.println("WILD275_NATIVE "+s);}
 void start(ServerStartedEvent e){var server=e.getServer();if(!server.getWorldPath(LevelResource.ROOT).toString().contains("Synthetic"))throw new IllegalStateException("private QA only");w=server.overworld();p=new ServerPlayer(server,w,new GameProfile(UUID.fromString("6b458fee-ded2-4a59-80be-c3617df4e275"),"NaturalEscapeObserver"));Connection c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();server.getPlayerList().placeNewPlayer(c,p);p.setGameMode(GameType.SURVIVAL);active=true;next();}
 BlockPos point(int[] a){return new BlockPos(a[0],a[1],a[2]);}
 void drain(){wire.runPendingTasks();wire.runScheduledPendingTasks();for(int i=0;i<2048;i++){Object x=wire.readOutbound();if(x==null)break;if(x instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));else if(x instanceof ClientboundPlayerPositionPacket pp)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(pp.getId()));ReferenceCountUtil.release(x);}}
 void next(){route++;index=0;age=0;worst=0;if(route>=PATHS.length){active=false;w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();out("COMPLETE_FOR_STOP");return;}
  BlockPos first=point(PATHS[route][0]);p.getInventory().clearContent();p.setHealth(20);p.removeAllEffects();p.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.IRON_HELMET));p.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.IRON_CHESTPLATE));p.setItemSlot(EquipmentSlot.LEGS,new ItemStack(Items.IRON_LEGGINGS));p.setItemSlot(EquipmentSlot.FEET,new ItemStack(Items.IRON_BOOTS));p.teleportTo(w,first.getX()+.5,first.getY(),first.getZ()+.5,Set.of(),0,0);p.setDeltaMovement(Vec3.ZERO);w.getChunkSource().move(p);out("NATIVE_ESCAPE_START route="+route+" start="+first+" steps="+(PATHS[route].length-1)+" oneInitialPositioning=true noEffects/noBlockEdits=true");
 }
 boolean move(Vec3 delta){int n=Math.max(1,(int)Math.ceil(delta.length()/.2));Vec3 v=delta.scale(1.0/n);Vec3 goal=p.position().add(delta);for(int i=0;i<n;i++)p.move(net.minecraft.world.entity.MoverType.SELF,v);return p.position().distanceToSqr(goal)<.04;}
 void tick(TickEvent.LevelTickEvent e){if(!active||e.phase!=TickEvent.Phase.END||e.level!=w)return;try{tick++;drain();age++;p.setDeltaMovement(Vec3.ZERO);p.doTick();if(tick%20==0){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));w.getChunkSource().move(p);}
 if(!p.isAlive()){out("NATIVE_ESCAPE_HOLD route="+route+" playerDied=true");next();return;}
 if(age<80||!w.isPositionEntityTicking(p.blockPosition()))return;
 if(index==PATHS[route].length-1){out("NATIVE_ESCAPE_RESULT route="+route+" actualMovementSteps="+index+" hp="+p.getHealth()+" maxPositionError="+worst+" endpoint="+p.blockPosition()+" success=true");next();return;}
 BlockPos from=point(PATHS[route][index]),to=point(PATHS[route][index+1]);double dx=to.getX()-from.getX(),dy=to.getY()-from.getY(),dz=to.getZ()-from.getZ();
 boolean ladder=dx==0&&dz==0&&dy!=0;
 if(ladder&&(!w.getBlockState(from).is(Blocks.LADDER)||!w.getBlockState(to).is(Blocks.LADDER))){out("NATIVE_ESCAPE_HOLD route="+route+" step="+index+" missingRealLadder="+from+" "+to);next();return;}
 boolean ok=true;
 if(dy>0&&!ladder){ok=move(new Vec3(0,1.01,0));if(ok)ok=move(new Vec3(dx,0,dz));if(ok)ok=move(new Vec3(0,-.01,0));}
 else if(dy<0&&!ladder){ok=move(new Vec3(dx,0,dz));if(ok)ok=move(new Vec3(0,dy,0));}
 else ok=move(new Vec3(dx,dy,dz));
 Vec3 goal=Vec3.atBottomCenterOf(to);double err=p.position().distanceTo(goal);worst=Math.max(worst,err);
 if(!ok||err>.24){out("NATIVE_ESCAPE_HOLD route="+route+" step="+index+" from="+from+" to="+to+" actual="+p.position()+" error="+err+" actualCollision=true");next();return;}
 index++;out("NATIVE_ESCAPE_STEP route="+route+" n="+index+" at="+p.blockPosition()+" ladder="+ladder+" hp="+p.getHealth());
 }catch(Throwable x){x.printStackTrace();out("FAIL "+x);active=false;out("COMPLETE_FOR_STOP");}}
}
