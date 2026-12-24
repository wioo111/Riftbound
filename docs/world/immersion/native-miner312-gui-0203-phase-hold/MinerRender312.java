package privateqa.miner312;
import java.util.UUID;
import dev.riftstrata.world.wildlife.SilentMiner;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.PlayLevelSoundEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import software.bernie.geckolib.event.GeoRenderEvent;

@Mod("miner312qa")
public final class MinerRender312 {
 static final UUID ID=UUID.fromString("1bd43cdb-ccf0-49fd-b1df-b2a8ff67ee71"), ACTOR=UUID.fromString("31200000-2026-4000-8000-000000000001");
 static boolean active(){return Boolean.getBoolean("qa.miner312.render");}
 static String lastState="";
 public MinerRender312(){
  if(active()){
   MinecraftForge.EVENT_BUS.addListener(this::tick);
   MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST,this::sound);
  }
 }
 void tick(TickEvent.LevelTickEvent e){
  if(e.phase!=TickEvent.Phase.END||!(e.level instanceof ServerLevel w)||w.getSeed()!=948123)return;
  var p=w.getPlayerByUUID(ACTOR);var found=w.getEntity(ID);
  if(p==null || !(found instanceof SilentMiner m))return;
  var wall=m.workingWall();
  String state=wall.toString()+" "+p.isCreative()+" "+p.isSpectator();
  if(!state.equals(lastState)||w.getGameTime()%20==0){
   System.out.println("MINER312_GUI_STATE time="+w.getGameTime()+" actor="+p.getUUID()+" pos="+p.position()+" HP="+p.getHealth()+" creative="+p.isCreative()+" owner="+ID+" minerPos="+m.position()+" hp="+m.getHealth()+" work="+wall+" LOS="+m.hasLineOfSight(p)+" distance="+m.distanceTo(p)+" target="+m.getTarget()+" actualTick="+m.tickCount+" force="+w.getForcedChunks().size());
   lastState=state;
  }
 }
 void sound(PlayLevelSoundEvent e){
  if(!(e.getLevel() instanceof ServerLevel w)||e.isCanceled()||e.getSound()==null||!(e instanceof PlayLevelSoundEvent.AtPosition a)||!(w.getEntity(ID) instanceof SilentMiner m))return;
  var key=ForgeRegistries.SOUND_EVENTS.getKey(e.getSound().value());
  if(key==null||!key.toString().equals("riftstrata:wild.silent_miner.action"))return;
  var wall=m.workingWall();
  if(wall.isEmpty()||a.getPosition().distanceToSqr(Vec3.atCenterOf(wall.get()))>1.1)return;
  if(!w.getEntitiesOfClass(SilentMiner.class,m.getBoundingBox().inflate(4),x->x.isAlive()&&x!=m).isEmpty())return;
  System.out.println("MINER312_GUI_PICK time="+w.getGameTime()+" owner="+ID+" wall="+wall.get()+" contact="+a.getPosition()+" nativeActual=true");
 }
 @Mod.EventBusSubscriber(modid="miner312qa",value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.FORGE)
 public static final class Client {
  static int lastTick=-1;
  @SubscribeEvent @SuppressWarnings({"rawtypes","unchecked"})
  public static void actual(GeoRenderEvent.Entity.Post e){
   if(!active() || !(e.getEntity() instanceof SilentMiner m)||!m.getUUID().equals(ID)||m.tickCount==lastTick)return;
   try{
    var arm=e.getModel().getBone("arm_l").orElseThrow();
    var fore=e.getModel().getBone("arm_l_fore").orElseThrow();
    var kit=e.getModel().getBone("kit").orElseThrow();
    System.out.println("MINER312_GUI_RENDER time="+m.level().getGameTime()+" tick="+m.tickCount+" partial="+e.getPartialTick()+" armX="+arm.getRotX()+" armY="+arm.getRotY()+" foreX="+fore.getRotX()+" kitX="+kit.getRotX()+" minerPos="+m.position()+" actualPost=true");
    lastTick=m.tickCount;
   }catch(Exception x){System.out.println("MINER312_GUI_RENDER_HOLD "+x);}
  }
 }
}
