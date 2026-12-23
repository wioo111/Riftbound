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
 final BlockPos[] SITES={new BlockPos(346,40,-538),new BlockPos(320,40,-560)}; ServerLevel w; ServerPlayer p; EmbeddedChannel wire; int tick,stage,age; boolean active;
 public Wild275Observer(){if(Boolean.getBoolean("riftwild275qa")){var b=MinecraftForge.EVENT_BUS;b.addListener(this::start);b.addListener(this::tick);}}
 static void out(String s){System.out.println("WILD275_NATIVE "+s);}
 void start(ServerStartedEvent e){var server=e.getServer();if(!server.getWorldPath(LevelResource.ROOT).toString().contains("Synthetic"))throw new IllegalStateException("private QA only");w=server.overworld();p=new ServerPlayer(server,w,new GameProfile(UUID.fromString("6b458fee-ded2-4a59-80be-c3617df4e275"),"AbyssConchObserver"));Connection c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();server.getPlayerList().placeNewPlayer(c,p);p.setGameMode(GameType.SURVIVAL);p.getInventory().clearContent();p.removeAllEffects();Item conch=net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation("riftstrata","abyssal_conch"));p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(conch,2));visit(SITES[0]);active=true;}
 void visit(BlockPos q){p.teleportTo(w,q.getX()+.5,q.getY(),q.getZ()+.5,Set.of(),0,0);p.setDeltaMovement(Vec3.ZERO);w.getChunkSource().move(p);}
 void drain(){wire.runPendingTasks();wire.runScheduledPendingTasks();for(int i=0;i<2048;i++){Object x=wire.readOutbound();if(x==null)break;if(x instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));else if(x instanceof ClientboundPlayerPositionPacket pp)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(pp.getId()));else if(x instanceof ClientboundSystemChatPacket m&&m.overlay())out("ABYSS_CONCH_REAL_HINT "+m.content().getContents());ReferenceCountUtil.release(x);}}
 List<net.minecraft.world.entity.Mob> adults(){return w.getEntitiesOfClass(net.minecraft.world.entity.Mob.class,p.getBoundingBox().inflate(72),m->net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES.getKey(m.getType()).toString().equals("riftstrata:eidolon_wyrm"));}
 void end(String why){out("ABYSS_CONCH_END "+why);active=false;w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();out("COMPLETE_FOR_STOP");}
 void tick(TickEvent.LevelTickEvent e){if(!active||e.phase!=TickEvent.Phase.END||e.level!=w)return;try{tick++;age++;drain();p.setDeltaMovement(Vec3.ZERO);p.doTick();if(tick%20==0){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));w.getChunkSource().move(p);}if(!p.isAlive()||tick>600){end("fixture timeout or death");return;}if(age<65||!w.isPositionEntityTicking(p.blockPosition()))return;
 int before=p.getMainHandItem().getCount(), nearBefore=adults().size();var column=new ArrayList<String>();for(int i=1;i<=15;i++)if(!w.getFluidState(p.blockPosition().above(i)).is(net.minecraft.tags.FluidTags.WATER))column.add(i+":"+w.getBlockState(p.blockPosition().above(i)));out("ABYSS_CONCH_SITE stage="+stage+" pos="+p.blockPosition()+" actualUnderwater="+p.isUnderWater()+" biome="+w.getBiome(p.blockPosition()).unwrapKey()+" gaps="+column+" nearbyAdult="+nearBefore);
 var r=p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);drain();var afterList=adults();
 out("ABYSS_CONCH_REAL_USE stage="+stage+" actualResult="+r+" count="+before+"->"+p.getMainHandItem().getCount()+" adult="+nearBefore+"->"+afterList.size()+" entities="+afterList.stream().map(x->x.getUUID()+"@"+x.blockPosition()).toList());
 if(stage==0){if(r!=InteractionResult.FAIL||p.getMainHandItem().getCount()!=before||nearBefore!=afterList.size()){end("roof test failed");return;}stage=1;age=0;visit(SITES[1]);return;}
 if(stage==1){if(afterList.size()!=nearBefore+1||p.getMainHandItem().getCount()!=before-1){end("open sea summon failed");return;}stage=2;age=0;return;}
 if(stage==2){end(r==InteractionResult.FAIL&&before==p.getMainHandItem().getCount()&&nearBefore==afterList.size()?"actual roof/open/duplicate passed":"duplicate test failed");}
 }catch(Throwable x){x.printStackTrace();end("FAIL "+x);}}
}
