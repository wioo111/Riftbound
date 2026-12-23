package qa.record;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.client.event.sound.PlayStreamingSourceEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
@Mod("qa_record_probe")
@Mod.EventBusSubscriber(modid="qa_record_probe", value=Dist.CLIENT)
public class RecordProbe {
 static SoundInstance tracked; static ClientLevel world; static ChunkPos origin; static String old="";
 static void log(String s) {System.out.println("RIFT_RECORD_PROBE "+s);}
 static boolean match(SoundInstance s){return s!=null && s.getLocation().toString().equals("riftstrata:record_stars_fall");}
 @SubscribeEvent(priority=EventPriority.LOWEST) public static void play(PlaySoundEvent e) {
  SoundInstance s=e.getSound(); if(!match(s))return;
  Minecraft c=Minecraft.getInstance(); tracked=s; world=c.level;
  origin=new ChunkPos(BlockPos.containing(s.getX(),s.getY(),s.getZ())); old="";
  log("PLAY instance="+System.identityHashCode(s)+" pos="+s.getX()+","+s.getY()+","+s.getZ()+" source="+s.getSource()+" relative="+s.isRelative()+" main="+c.isSameThread()+" chunk="+origin+" sameOriginal="+(s==e.getOriginalSound()));
 }
 @SubscribeEvent public static void stream(PlayStreamingSourceEvent e){if(match(e.getSound()))log("STREAM instance="+System.identityHashCode(e.getSound())+" thread="+Thread.currentThread().getName());}
 @SubscribeEvent public static void unload(ChunkEvent.Unload e) {
  if(origin!=null && origin.equals(e.getChunk().getPos())) log("UNLOAD level="+e.getLevel().getClass().getSimpleName()+" sameLevel="+(e.getLevel()==world)+" thread="+Thread.currentThread().getName());
 }
 @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e) {
  if(e.phase!=TickEvent.Phase.END || tracked==null || world==null)return;
  Minecraft c=Minecraft.getInstance(); boolean same=c.level==world;
  var chunk=same?world.getChunkSource().getChunk(origin.x,origin.z,ChunkStatus.FULL,false):null;
  String s="same="+same+" chunk="+(chunk==null?"absent":System.identityHashCode(chunk))+" active="+c.getSoundManager().isActive(tracked);
  if(!s.equals(old)){log("TICK "+s);old=s;}
 }
}
