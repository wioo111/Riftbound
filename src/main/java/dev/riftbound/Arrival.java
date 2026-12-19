package dev.riftbound;

import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraftforge.registries.RegistryObject;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;

/** Armed only after a successful encounter. Loading an existing mob never replays its entrance. */
public record Arrival(String name, RegistryObject<SoundEvent> sound, SimpleParticleType mote, int ticks) {
    public interface Summoned {
        void beginArrival();
    }

    public <T extends Mob & GeoEntity> AnimationController<T> controller(T mob) {
        return new AnimationController<T>(mob,"arrival",0,s -> PlayState.STOP)
            .triggerableAnim("enter",RawAnimation.begin().thenPlay("arrival."+name));
    }

    // Wait for vanilla entity tracking (including the segmented head) before sending the trigger.
    public <T extends Mob & GeoEntity> int advance(T mob,int frame) {
        return advance(mob,frame,"arrival");
    }

    public <T extends Mob & GeoEntity> int advance(T mob,int frame,String controller) {
        if (mob==null || !mob.isAlive() || !(mob.level() instanceof ServerLevel world)) return 0;
        int t=frame-4;
        if (t>=ticks) {
            // A culled model must not start a queued entrance halfway through combat.
            mob.stopTriggeredAnimation(controller,"enter");
            return 0;
        }
        if (t==0) {
            com.mojang.logging.LogUtils.getLogger().debug("Entrance {} sound {} at tick {}",name,sound.getId(),world.getGameTime());
            mob.triggerAnim(controller,"enter");
            world.playSound(null,mob.getX(),mob.getY(),mob.getZ(),sound.get(),SoundSource.HOSTILE,2,1);
        }
        if (t>=0 && t%4==0) {
            double fraction=(double)t/ticks;
            double radius=mob.getBbWidth()*.6+1.8*(1-fraction);
            for(int i=0;i<8;i++) {
                double angle=i*Math.PI/4+fraction*Math.PI;
                world.sendParticles(mote,mob.getX()+radius*Math.cos(angle),
                    mob.getY()+.12+mob.getBbHeight()*fraction,mob.getZ()+radius*Math.sin(angle),
                    1,.04,.04,.04,.02);
            }
        }
        return frame+1;
    }
}
