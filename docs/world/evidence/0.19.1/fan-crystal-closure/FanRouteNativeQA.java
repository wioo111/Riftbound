package dev.riftstrata.world.wayfinding;
import java.util.UUID;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Configure only after strict saved FULL fan geometry and an unchanged single-corridor flat route pass. */
@Mod.EventBusSubscriber(modid="riftstrata")
public final class FanRouteNativeQA {
 static final boolean ON=Boolean.getBoolean("qa.fan.route");
 static final ResourceLocation CRYSTAL=new ResourceLocation("riftstrata","crystal_cavern");
 static ServerPlayer actor;static EmbeddedChannel wire;static BlockPos anchor;static Vec3[] path;
 static int age,idx=1,steps;static boolean returning,terminal;
 static BlockPos pos(String raw){var p=raw.split(",");if(p.length!=3)throw new IllegalArgumentException(raw);return new BlockPos(Integer.parseInt(p[0]),Integer.parseInt(p[1]),Integer.parseInt(p[2]));}
 static void must(boolean b,String reason){if(!b)throw new IllegalStateException(reason);}
 @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e){
  if(!ON||terminal||e.phase!=TickEvent.Phase.END)return;
  var l=e.getServer().overworld();
  try {
   must(l.getSeed()==Long.getLong("qa.fan.seed",0L),"wrong seed");
   if(actor==null){
    anchor=pos(System.getProperty("qa.fan.anchor"));
    var p=System.getProperty("qa.fan.points").split(";");
    must(p.length>=5&&p.length<=32,"bounded route");
    path=new Vec3[p.length];
    for(int n=0;n<p.length;n++){
     var b=pos(p[n]);
     if(l.getChunkSource().getChunkNow(b.getX()>>4,b.getZ()>>4)==null)return;
     path[n]=Vec3.atBottomCenterOf(b);
     must(n==0||(path[n].y==path[n-1].y&&Math.abs(path[n].distanceTo(path[n-1])-1)<.01),"not a flat certified path");
    }
    must(Wayfinding.resolve(l,anchor,CRYSTAL).status()!=Wayfinding.Status.ENTRANCE,"precharted case");
    actor=new ServerPlayer(l.getServer(),l,new GameProfile(UUID.fromString("46a1fd94-6470-4e1a-9378-8c17256f411f"),"FanRouteQA"));
    var c=new Connection(PacketFlow.SERVERBOUND){
     @Override public void send(Packet<?> p){}
     @Override public void send(Packet<?> p,PacketSendListener cb){}
    };
    wire=new EmbeddedChannel(c);
    actor.connection=new ServerGamePacketListenerImpl(l.getServer(),c,actor);
    actor.setGameMode(GameType.SURVIVAL);
    actor.moveTo(path[0].x,path[0].y,path[0].z,-90,0);
    l.addNewPlayer(actor);
    return;
   }
   actor.doTick();
   if(++age==5){
    var merchant=EntityType.VILLAGER.create(l);
    must(merchant!=null,"cartographer");
    merchant.setVillagerData(merchant.getVillagerData().setProfession(VillagerProfession.CARTOGRAPHER).setLevel(3));
    merchant.moveTo(path[0].x,path[0].y,path[0].z-.1,0,0);
    actor.setShiftKeyDown(true);
    var result=actor.interactOn(merchant,InteractionHand.MAIN_HAND);
    actor.setShiftKeyDown(false);
    merchant.discard();
    must(result.consumesAction(),"real explicit clue failed");
   }
   if(age<=10)return;
   must(age<460&&actor.isAlive(),"timeout/health");
   var now=actor.position();
   var delta=path[idx].subtract(now);
   if(delta.length()<.06){
    if(!returning&&idx==path.length-1){
     var chart=VillageWayfinding.newExplorationMap(l,actor.blockPosition(),CRYSTAL);
     must(chart.isPresent()&&chart.orElseThrow().getTagElement(VillageWayfinding.MAP_TAG).getLong("anchor")==anchor.asLong(),"wrong/missing fan chart");
     returning=true;idx--;return;
    }
    if(returning&&idx==0){finish();System.out.println("QA_FAN_ROUTE_PASS steps="+steps+" trueMap=true return=true anchor="+anchor);return;}
    idx+=returning?-1:1;return;
   }
   var motion=delta.scale(Math.min(.18,delta.length())/delta.length());
   actor.move(MoverType.SELF,motion);
   steps++;
   must(actor.position().distanceTo(now)>=motion.length()*.80&&!actor.horizontalCollision,"native collision at "+now);
  }catch(RuntimeException ex){finish();System.out.println("QA_FAN_ROUTE_HOLD "+ex);}
 }
 static void finish(){terminal=true;if(actor!=null)actor.discard();if(wire!=null)wire.finishAndReleaseAll();}
}
