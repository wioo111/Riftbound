package privateqa.coffin295;
import java.util.*;
import java.security.MessageDigest;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import software.bernie.geckolib.event.GeoRenderEvent;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
@Mod("coffin295qa")
@Mod.EventBusSubscriber(modid="coffin295qa",value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class CoffinRender295 {
 private static final Set<UUID> seen=new HashSet<>();
 private static int lastTick=-1;private static float lastAngle=Float.NaN,lastHP=Float.NaN;
 private static final String PREFIX="29500000-0000-4000-8000-00000000000";
 @SubscribeEvent @SuppressWarnings({"rawtypes","unchecked"})
 public static void actualPost(GeoRenderEvent.Entity.Post e){
  if(!Boolean.getBoolean("qa.coffin295.render"))return;
  var entity=e.getEntity();UUID id=entity.getUUID();
  if(!(entity instanceof LivingEntity living)||!id.toString().startsWith(PREFIX)
    ||!new ResourceLocation("riftstrata","coffin_revenant").equals(ForgeRegistries.ENTITY_TYPES.getKey(entity.getType())))return;
  int mask=(int)(id.getLeastSignificantBits()&7L);
  try{
   GeoEntityRenderer renderer=e.getRenderer();
   var texture=renderer.getTextureLocation(entity);
   var lid=e.getModel().getBone("lid").orElseThrow();
   var seal=e.getModel().getBone("seal_tip").orElseThrow();
   var chip=e.getModel().getBone("lid_chip").orElseThrow();
   if(seen.add(id)){
    String hash;try(var stream=Minecraft.getInstance().getResourceManager().getResource(texture).orElseThrow().open()){
      hash=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(stream.readAllBytes()));
    }
    System.out.println("COFFIN295_RENDER_POST uuid="+id+" mask="+mask+" texture="+texture+" resourceSHA="+hash+" sealTipHidden="+seal.isHidden()+" lidChipHidden="+chip.isHidden()+" actualPost=true");
   }
   if(mask==0&&entity.tickCount!=lastTick){
    float angle=(float)Math.toDegrees(lid.getRotY());float hp=living.getHealth();
    if(entity.tickCount%10==0||Math.abs(angle-lastAngle)>.8||hp!=lastHP||Float.isNaN(lastAngle)){
     System.out.println("COFFIN295_LID_POST uuid="+id+" tick="+entity.tickCount+" worldTick="+entity.level().getGameTime()+" partial="+e.getPartialTick()+" yaw="+living.yBodyRot+" lidYdeg="+angle+" hp="+hp+" pos="+entity.position()+" actualPost=true");
     lastAngle=angle;lastHP=hp;
    }
    lastTick=entity.tickCount;
   }
  }catch(Exception x){System.out.println("COFFIN295_RENDER_HOLD "+id+" "+x);}
 }
}
