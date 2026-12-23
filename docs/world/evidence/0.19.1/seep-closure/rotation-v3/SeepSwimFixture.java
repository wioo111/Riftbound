package dev.riftstrata.world.landforms;

import java.util.UUID;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Never ship: synthetic registered survival traveller, no world setters. */
@Mod.EventBusSubscriber(modid="riftstrata",bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class SeepSwimFixture {
 static final Vec3[] GOALS={new Vec3(-978.5,39.75,-2168.5),new Vec3(-978.5,39.75,-2169.5),new Vec3(-986.5,39.75,-2169.5)};
 static ServerPlayer player;static EmbeddedChannel wire;static int leg,age,steps;static boolean terminal;
 @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e){
  if(e.phase!=TickEvent.Phase.END||terminal||!Boolean.getBoolean("qa.seep.swim"))return;
  var l=e.getServer().overworld();
  if(l.getSeed()!=-50119){terminal=true;System.out.println("QA_SEEP_SWIM_HOLD wrong seed");return;}
  if(player==null){
   if(l.getChunkSource().getChunkNow(-62,-136)==null)return;
   var profile=new GameProfile(UUID.fromString("40afa716-507d-49ef-843c-267f7f97d274"),"SeepSwimQA");
   player=new ServerPlayer(l.getServer(),l,profile);
   var connection=new Connection(PacketFlow.SERVERBOUND){
    @Override public void send(Packet<?> p){}
    @Override public void send(Packet<?> p,PacketSendListener s){}
   };
   wire=new EmbeddedChannel(connection);
   player.connection=new ServerGamePacketListenerImpl(l.getServer(),connection,player);
   player.setGameMode(GameType.SURVIVAL);
   player.moveTo(-986.5,39.75,-2168.5,-90,0);
   l.addNewPlayer(player);
   player.setSprinting(true);
   System.out.println("QA_SEEP_SWIM_INITIAL synthetic survival auxiliary position "+player.position());
   return;
  }
  try{
   age++;
   player.doTick();
   if(age<5)return;
   if(age>140||!player.isAlive()||!player.isInWater()||!player.isUnderWater()||player.getAirSupply()<100)
    throw new IllegalStateException("water/age/life "+age+" air="+player.getAirSupply()+" "+player.position());
   Vec3 a=player.position(),q=GOALS[leg],d=q.subtract(a);
   if(d.length()<.10){
    System.out.println("QA_SEEP_SWIM_ENDPOINT leg="+leg+" pos="+a+" air="+player.getAirSupply()+" health="+player.getHealth());
    if(++leg==GOALS.length){
     terminal=true;
     System.out.println("QA_SEEP_SWIM_PASS steps="+steps+" health="+player.getHealth()+" air="+player.getAirSupply());
     player.discard();wire.finishAndReleaseAll();
    }
    return;
   }
   player.setSprinting(true);
   player.setSwimming(true);
   Vec3 v=d.normalize().scale(Math.min(.18,d.length()));
   player.move(MoverType.SELF,v);
   if(player.position().distanceTo(a)<v.length()*.80||player.horizontalCollision)
    throw new IllegalStateException("collision at "+a+" moved="+player.position().distanceTo(a));
   steps++;
  }catch(RuntimeException ex){
   terminal=true;System.out.println("QA_SEEP_SWIM_HOLD "+ex);player.discard();wire.finishAndReleaseAll();
  }
 }
}
