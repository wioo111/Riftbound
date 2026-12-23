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
 final BlockPos CHEST=new BlockPos(369,28,-534), CORE=new BlockPos(370,28,-544), GAP=new BlockPos(370,28,-542);
 final BlockPos SAFE=new BlockPos(369,28,-543); ServerLevel w; ServerPlayer p; EmbeddedChannel wire; int tick,stage,age; boolean active;
 public Wild275Observer(){if(Boolean.getBoolean("riftwild275qa")){var b=MinecraftForge.EVENT_BUS;b.addListener(this::start);b.addListener(this::tick);}}
 static void out(String s){System.out.println("WILD275_NATIVE "+s);}
 void start(ServerStartedEvent e){var server=e.getServer();if(!server.getWorldPath(LevelResource.ROOT).toString().contains("Synthetic"))throw new IllegalStateException("private QA only");w=server.overworld();p=new ServerPlayer(server,w,new GameProfile(UUID.fromString("6b458fee-ded2-4a59-80be-c3617df4e275"),"AbyssConduitObserver"));Connection c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();server.getPlayerList().placeNewPlayer(c,p);p.setGameMode(GameType.SURVIVAL);p.getInventory().clearContent();p.removeAllEffects();visit(CHEST.offset(-1,0,0));active=true;}
 void visit(BlockPos q){p.teleportTo(w,q.getX()+.5,q.getY(),q.getZ()+.5,Set.of(),0,0);p.setDeltaMovement(Vec3.ZERO);w.getChunkSource().move(p);}
 void drain(){wire.runPendingTasks();wire.runScheduledPendingTasks();for(int i=0;i<2048;i++){Object x=wire.readOutbound();if(x==null)break;if(x instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));else if(x instanceof ClientboundPlayerPositionPacket pp)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(pp.getId()));ReferenceCountUtil.release(x);}}
 boolean activeCore(){return w.getBlockEntity(CORE) instanceof net.minecraft.world.level.block.entity.ConduitBlockEntity c&&c.isActive();}
 void end(String why){out("ABYSS_CONDUIT_END "+why);active=false;w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();out("COMPLETE_FOR_STOP");}
 int count(){return p.getInventory().countItem(Items.PRISMARINE);}
 void tick(TickEvent.LevelTickEvent e){if(!active||e.phase!=TickEvent.Phase.END||e.level!=w)return;try{tick++;age++;drain();p.setDeltaMovement(Vec3.ZERO);p.doTick();if(tick%20==0){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));w.getChunkSource().move(p);}if(!p.isAlive()){end("player died");return;}if(tick>1100){end("timeout stage="+stage);return;}if(age<80||!w.isPositionEntityTicking(p.blockPosition()))return;
 if(stage==0){out("ABYSS_CONDUIT_NATIVE state="+w.getBlockState(CORE)+" gap="+w.getBlockState(GAP)+" chest="+w.getBlockState(CHEST)+" active="+activeCore()+" normal="+w.getDifficulty()+" initialPrismarine="+count());
 var use=p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(CHEST),net.minecraft.core.Direction.WEST,CHEST,false));
 int acquired=0;for(var slot:p.containerMenu.slots)if(slot.hasItem()&&slot.getItem().is(Items.PRISMARINE)){p.containerMenu.clicked(slot.index,0,net.minecraft.world.inventory.ClickType.QUICK_MOVE,p);acquired++;}
 out("ABYSS_CONDUIT_ACTUAL_CHEST use="+use+" menu="+p.containerMenu.getClass().getSimpleName()+" actualTransferredSlots="+acquired+" prismarine="+count()); p.closeContainer(); if(count()!=1||activeCore()||!w.getBlockState(GAP).is(Blocks.WATER)){end("wrong fixture or transfer");return;}
 visit(SAFE);stage=1;age=0;return;}
 if(stage==1){for(int i=0;i<36;i++)if(p.getInventory().getItem(i).is(Items.PRISMARINE)){if(i>=9){ItemStack swap=p.getInventory().getItem(0);p.getInventory().setItem(0,p.getInventory().getItem(i));p.getInventory().setItem(i,swap);p.getInventory().selected=0;}else p.getInventory().selected=i;break;}if(!p.getMainHandItem().is(Items.PRISMARINE)){end("prismarine not hotbar");return;}
 BlockPos support=GAP.west();if(!w.getBlockState(support).is(Blocks.PRISMARINE)){end("natural support missing "+w.getBlockState(support));return;}
 int before=count();var r=p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(support).add(.5,0,0),net.minecraft.core.Direction.EAST,support,false));
 out("ABYSS_CONDUIT_ACTUAL_PLACE use="+r+" actualGap="+w.getBlockState(GAP)+" before="+before+" after="+count());
 if(!w.getBlockState(GAP).is(Blocks.PRISMARINE)||count()!=0){end("failed real place");return;}stage=2;age=0;return;}
 if(stage==2){boolean effect=p.hasEffect(net.minecraft.world.effect.MobEffects.CONDUIT_POWER);out("ABYSS_CONDUIT_ACTIVE realBlockEntity="+activeCore()+" actualPlayerEffect="+effect+" hp="+p.getHealth()+" underwater="+p.isUnderWater());if(!activeCore()||!effect){end("effect absent");return;}
 // Controlled break through ordinary survival block destroy method, not setBlock.
 boolean broken=p.gameMode.destroyBlock(GAP);out("ABYSS_CONDUIT_ACTUAL_BREAK actualSurvivalDestroy="+broken+" gapAfter="+w.getBlockState(GAP));stage=3;age=0;return;}
 if(stage==3&&age>=360){boolean effect=p.hasEffect(net.minecraft.world.effect.MobEffects.CONDUIT_POWER);out("ABYSS_CONDUIT_DEACTIVATE active="+activeCore()+" effect="+effect+" actualElapsedTicks="+age+" hp="+p.getHealth());end(!activeCore()&&!effect?"success":"failed deactivation");}
 }catch(Throwable x){x.printStackTrace();end("FAIL "+x);}}
}
