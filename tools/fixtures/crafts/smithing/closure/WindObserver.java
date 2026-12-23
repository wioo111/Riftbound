package privateqa.wind;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
@Mod("smithwindqa") public class WindObserver {
 @Mod.EventBusSubscriber(modid="smithwindqa",value=Dist.CLIENT) public static class Client {
  static Vec3 before,turn;static double impulse;static int mark, samplesPlain,samplesMark;static int tick; static boolean valid;
  @SubscribeEvent(priority=EventPriority.HIGHEST) public static void before(TickEvent.PlayerTickEvent e){var p=e.player;if(e.phase!=TickEvent.Phase.START||p!=Minecraft.getInstance().player)return;valid=false;if(p.onGround()||p.isInWaterOrBubble()||p.isPassenger()||p.isFallFlying()||p.isSpectator()||p.getAbilities().flying||p.onClimbable())return;if(p.xxa*p.xxa+p.zza*p.zza<.01f)return;before=p.getDeltaMovement();Vec3 flat=before.multiply(1,0,1);if(flat.horizontalDistanceSqr()<.0016)return;Vec3 axis=flat.normalize();Vec3 want=Vec3.directionFromRotation(0,p.getYRot()).scale(p.zza).add(Vec3.directionFromRotation(0,p.getYRot()-90).scale(p.xxa));if(want.lengthSqr()>1)want=want.normalize();turn=want.subtract(axis.scale(want.dot(axis)));if(turn.lengthSqr()<.01)return;var tag=p.getItemBySlot(EquipmentSlot.FEET).getTag();mark=tag==null?0:tag.getInt("RiftstrataSmithing");if(mark!=0&&mark!=79)return;impulse=p.isSprinting()?.026:.020;tick=p.tickCount;valid=true;}
  @SubscribeEvent(priority=EventPriority.LOWEST) public static void after(TickEvent.PlayerTickEvent e){var p=e.player;if(e.phase!=TickEvent.Phase.START||p!=Minecraft.getInstance().player||!valid||tick!=p.tickCount)return;valid=false;if(mark==79&&samplesMark>=30||mark==0&&samplesPlain>=30)return;Vec3 actual=p.getDeltaMovement().subtract(before);Vec3 expected=mark==79?turn.scale(impulse*.15):Vec3.ZERO;double residual=actual.subtract(expected).length();double ratio=actual.length()/(turn.length()*impulse);int sample=mark==79?++samplesMark:++samplesPlain;System.out.printf(java.util.Locale.ROOT,"SMITHWIND_CLIENT mark=%d sample=%d tick=%d sprint=%s input=(%.5f,%.5f) before=%s turn=%s actualDelta=%s baseline=%.5f measuredRatio=%.9f residual=%.12f %s%n",mark,sample,tick,p.isSprinting(),p.xxa,p.zza,before,turn,actual,impulse,ratio,residual,residual<1e-8?"PASS":"FAIL");}
 }
}
