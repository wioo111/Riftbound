package privateqa.seep152;
import java.util.*;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.network.*;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SeaPickleBlock;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
@Mod("privateseep152") @Mod.EventBusSubscriber(modid="privateseep152")
public final class SeepSwimFixture {
 static final UUID ID=UUID.fromString("40afa716-507d-49ef-843c-267f7f97d275");
 static final Vec3 START=new Vec3(-986.5,39.75,-2168.5);
 static final Vec3[] GOALS={new Vec3(-978.5,39.75,-2168.5),new Vec3(-978.5,39.75,-2169.5),new Vec3(-986.5,39.75,-2169.5),START};
 static final BlockPos[] PICKLES={new BlockPos(-984,40,-2172),new BlockPos(-983,40,-2171),new BlockPos(-983,40,-2168),new BlockPos(-982,40,-2167)};
 static final int[] NUM={1,2,2,3};static ServerLevel w;static ServerPlayer p;static Connection c;static EmbeddedChannel wire;static int age,leg,steps,actualTicks,minAir=300;static boolean terminal,admitted;
 static void out(String x){System.out.println("SEEP152_NATIVE "+x);}
 static boolean pickles(){for(int i=0;i<4;i++){var s=w.getBlockState(PICKLES[i]);if(!s.is(Blocks.SEA_PICKLE)||!s.getValue(SeaPickleBlock.WATERLOGGED)||s.getValue(SeaPickleBlock.PICKLES)!=NUM[i])return false;}return true;}
 @SubscribeEvent public static void start(ServerStartedEvent e){if(!Boolean.getBoolean("qa.seep.current"))return;
  var server=e.getServer();w=server.overworld();if(w.getSeed()!=-50119||!server.getWorldPath(LevelResource.ROOT).toString().contains("FreshSeepQA")||!w.getForcedChunks().isEmpty())throw new IllegalStateException("wrong private donor");
  p=new ServerPlayer(server,w,new GameProfile(ID,"Seep152Current"));c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();server.getPlayerList().placeNewPlayer(c,p);server.getConnection().getConnections().add(c);p.setGameMode(GameType.SURVIVAL);p.teleportTo(w,START.x,START.y,START.z,Set.of(),-90,0);w.getChunkSource().move(p);p.setSprinting(true);out("INITIAL controlled survival once "+p.position()+" UUID="+ID);}
 @SubscribeEvent public static void player(TickEvent.PlayerTickEvent e){if(p!=null&&!terminal&&e.player==p&&e.phase==TickEvent.Phase.END)actualTicks++;}
 static void drain(){wire.runPendingTasks();Object q;while((q=wire.readOutbound())!=null){if(q instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));if(q instanceof ClientboundPlayerPositionPacket x)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(x.getId()));ReferenceCountUtil.release(q);}}
 static void finish(String r){terminal=true;out("RESULT "+r+" legs="+leg+" steps="+steps+" nativePlayerTicks="+actualTicks+" minAir="+minAir+" health="+p.getHealth()+" pos="+p.position()+" effects="+p.getActiveEffects().size());w.getServer().getConnection().getConnections().remove(c);w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();out("COMPLETE_FOR_STOP");}
 @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e){if(e.phase!=TickEvent.Phase.END||p==null||terminal)return;try{drain();++age;if(age>220){finish("HOLD timeout");return;}if(!w.getForcedChunks().isEmpty()||!p.isAlive()||p.getHealth()!=20||!p.getActiveEffects().isEmpty()){finish("HOLD health/effects/force");return;}
  if(!admitted){if(w.getChunkSource().getChunkNow(-62,-136)==null||!w.isPositionEntityTicking(p.blockPosition())||actualTicks<5)return;if(!pickles()){finish("HOLD original pickles");return;}admitted=true;out("ACTUAL_PICKLES four waterlogged exact 1,2,2,3");}
  if(!p.isInWater()||!p.isUnderWater()||p.getAirSupply()<100){finish("HOLD water/air");return;}minAir=Math.min(minAir,p.getAirSupply());p.setSprinting(true);p.setSwimming(true);
  Vec3 before=p.position(),d=GOALS[leg].subtract(before);if(d.length()<.10){out("ENDPOINT leg="+leg+" pos="+before+" hp="+p.getHealth()+" air="+p.getAirSupply());if(++leg==GOALS.length){finish(pickles()&&p.position().distanceTo(START)<.10&&actualTicks>=steps&&p.isSwimming()?"PASS":"HOLD final invariant");}return;}
  Vec3 v=d.normalize().scale(Math.min(.18,d.length()));p.move(MoverType.SELF,v);if(p.position().distanceTo(before)<v.length()*.8||p.horizontalCollision){finish("HOLD collision "+before);return;}steps++;
 }catch(Throwable x){x.printStackTrace();finish("HOLD "+x);}}
}
