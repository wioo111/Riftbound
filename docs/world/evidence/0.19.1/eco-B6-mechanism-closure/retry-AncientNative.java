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

 public final class AncientNative{
 final UUID COPPER=UUID.fromString("19996b9e-cd61-49d4-9791-b7c804d69858"), RUIN=UUID.fromString("2736bb69-c6ae-4d3b-b3a8-1224d1603b9e"); final BlockPos C=new BlockPos(6,90,3051),R=new BlockPos(21,90,3052);
 ServerLevel w;ServerPlayer p;EmbeddedChannel wire;Mob m;int tick,stage,age;boolean active,warning,chase,returned,forage,flee;float hp0;Vec3 home;double maxD;net.minecraft.world.entity.item.ItemEntity dropped;
 public AncientNative(){if(Boolean.getBoolean("riftwild275qa")){var b=MinecraftForge.EVENT_BUS;b.addListener(this::tick);}}
 void out(String s){System.out.println("WILD275_NATIVE "+s);}
 void start(ServerStartedEvent e){var s=e.getServer();if(!s.getWorldPath(LevelResource.ROOT).toString().contains("Synthetic"))throw new IllegalStateException("private QA only");w=s.overworld();p=new ServerPlayer(s,w,new GameProfile(UUID.fromString("6b458fee-ded2-4a59-80be-c3617df4e275"),"AncientResidentObserver"));Connection c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();s.getPlayerList().placeNewPlayer(c,p);p.setGameMode(GameType.SURVIVAL);p.getInventory().clearContent();p.removeAllEffects();p.setShiftKeyDown(true);visit(C);active=true;}
 void visit(BlockPos q){p.teleportTo(w,q.getX()+.5,q.getY(),q.getZ()+.5,Set.of(),0,0);p.setDeltaMovement(Vec3.ZERO);w.getChunkSource().move(p);}
 void drain(){wire.runPendingTasks();wire.runScheduledPendingTasks();for(int i=0;i<2048;i++){Object x=wire.readOutbound();if(x==null)break;if(x instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));else if(x instanceof ClientboundPlayerPositionPacket pp)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(pp.getId()));ReferenceCountUtil.release(x);}}
 int pose(Mob a){try{var f=a.getClass().getDeclaredField("POSE");f.setAccessible(true);return ((Number)a.getEntityData().get((net.minecraft.network.syncher.EntityDataAccessor)f.get(null))).intValue();}catch(Exception e){return -1;}}
 Object field(Mob a,String n){try{var f=a.getClass().getDeclaredField(n);f.setAccessible(true);return f.get(a);}catch(Exception e){return null;}}
 void end(String why){out("ANCIENT_NATIVE_END "+why);active=false;p.setShiftKeyDown(false);w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();SuiteCoordinator.done("AncientNative");}
 void stage(int s){stage=s;age=0;}
 void tick(TickEvent.LevelTickEvent e){if(!active||e.phase!=TickEvent.Phase.END||e.level!=w)return;try{tick++;age++;drain();p.setDeltaMovement(Vec3.ZERO);p.doTick();if(tick%20==0){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));w.getChunkSource().move(p);}if(!p.isAlive()||tick>1800){end("timeout/death stage="+stage);return;}if(!w.isPositionEntityTicking(p.blockPosition()))return;
 if(stage==0&&age>=80){var ent=w.getEntity(COPPER);if(!(ent instanceof Mob mob)){end("natural Copper UUID not loaded");return;}m=mob;home=m.position();hp0=p.getHealth();out("ANCIENT_NATIVE_COPPER loadedUuid="+m.getUUID()+" fromSavedWorld=true initialPose="+pose(m)+" crouched="+p.isCrouching()+" pos="+m.blockPosition());p.setShiftKeyDown(false);stage(1);return;}
 if(stage==1){if(age<=45){double dz=age%20<10?.12:-.12;p.move(net.minecraft.world.entity.MoverType.SELF,new Vec3(0,0,dz));}int v=pose(m);warning|=v==1;chase|=v==2||v==3;if(v!=0&&age%10==0)out("ANCIENT_NATIVE_COPPER_POSE phase="+v+" age="+age+" hp="+p.getHealth()+" dist="+m.distanceTo(p));maxD=Math.max(maxD,m.position().distanceTo(home));if(chase&&age>=100||age>=190){out("ANCIENT_NATIVE_COPPER_CHASE actualWarning="+warning+" actualChase="+chase+" hp="+hp0+"->"+p.getHealth()+" maxDistance="+maxD+" home="+field(m,"home"));p.setShiftKeyDown(true);visit(R.offset(0,0,-2));stage(2);return;}}
 if(stage==2&&age>=95){returned=pose(m)==0&&m.isAlive();out("ANCIENT_NATIVE_COPPER_RETURN asleepAgain="+returned+" displacementFromHome="+m.position().distanceTo(home)+" actualUuid="+m.getUUID());var ent=w.getEntity(RUIN);if(!(ent instanceof Mob mob)){end("natural Ruin UUID not loaded");return;}m=mob;home=m.position();out("ANCIENT_NATIVE_RUIN loadedUuid="+m.getUUID()+" fromSavedWorld=true moss="+w.getBlockState(new BlockPos(19,89,3052)));p.setGameMode(GameType.CREATIVE);p.setShiftKeyDown(true);visit(R);stage(3);return;}
 if(stage==3){forage|=pose(m)==1;if(age>=160){out("ANCIENT_NATIVE_RUIN_FORAGE actualForage="+forage+" canPickUpLoot="+m.canPickUpLoot()+" mossUnchanged="+w.getBlockState(new BlockPos(19,89,3052)).is(Blocks.MOSS_BLOCK));p.setGameMode(GameType.SURVIVAL);p.setShiftKeyDown(false);visit(m.blockPosition().offset(1,0,0));p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.DIAMOND,3));dropped=p.drop(p.getMainHandItem().split(3),false);stage(4);return;}}
 if(stage==4){flee|=pose(m)==2;maxD=Math.max(maxD,m.position().distanceTo(home));if(age>=100){out("ANCIENT_NATIVE_RUIN_FLEE actualFlee="+flee+" displacement="+m.position().distanceTo(home)+" playerDropRetained="+(dropped!=null&&dropped.isAlive()&&dropped.getItem().is(Items.DIAMOND)&&dropped.getItem().getCount()==3)+" alive="+m.isAlive());end("natural residents checked with actual movement and item drop");}}
 }catch(Throwable x){x.printStackTrace();end("FAIL "+x);}}
}
