package dev.riftstrata;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import java.util.function.Supplier;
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
public record Arrival(String name, RegistryObject<SoundEvent> sound, SimpleParticleType mote, int ticks,
                      Shape shape, Response response, Supplier<MobEffect> reward, int seconds) {
    // Private to these ten entity types. Vanilla tracking delivers it only to current observers.
    public static final byte FLASH = 100, PREPARE = 101;

    public static int prepare(Mob mob) {
        mob.level().broadcastEntityEvent(mob, PREPARE);
        return 1;
    }

    public static void conceal(Mob mob) {
        net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT,
            () -> () -> dev.riftstrata.client.Manifestation.conceal(mob));
    }
    public enum Shape { ICE, TEAR, IRIS, ANTLERS, BOUNCE, FANGS, SYNAPSE, COIL, TIDE, ECLIPSE }
    public enum Response {
        BRACE, UP, FACE, RUN, AWAY, DIVE;

        boolean matches(ServerPlayer p, Mob mob) {
            return switch (this) {
                case BRACE -> p.isShiftKeyDown();
                case UP -> p.getXRot() < -30;
                case RUN -> p.isSprinting();
                case DIVE -> p.isUnderWater();
                case FACE, AWAY -> {
                    var direction = mob.getBoundingBox().getCenter().subtract(p.getEyePosition()).normalize();
                    double aim = p.getLookAngle().dot(direction);
                    yield this == FACE ? aim > .92 && p.hasLineOfSight(mob) : aim < -.5;
                }
            };
        }
    }

    public void show(Mob mob) {
        net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT,
            () -> () -> dev.riftstrata.client.Manifestation.start(mob, shape, ticks));
    }

    private void respond(ServerLevel world, Mob mob, boolean resolve) {
        for (ServerPlayer p : world.players()) {
            if (!p.isAlive() || p.isSpectator() || p.distanceToSqr(mob) > 32*32) continue;
            if (!resolve) {
                p.displayClientMessage(Component.translatable("arrival.riftstrata."+response.name().toLowerCase(java.util.Locale.ROOT),
                    reward.get().getDisplayName(), seconds), true);
            } else if (response.matches(p,mob)) {
                boolean applied = p.addEffect(new MobEffectInstance(reward.get(),seconds*20));
                com.mojang.logging.LogUtils.getLogger().debug("Arrival response {} applied={}",name,applied);
                if (applied) {
                    p.displayClientMessage(Component.translatable("arrival.riftstrata.success",reward.get().getDisplayName(),seconds)
                        .withStyle(net.minecraft.ChatFormatting.AQUA),true);
                    p.playNotifySound(net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,.8f,1.4f);
                }
            } else p.displayClientMessage(Component.empty(),true);
        }
    }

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
            world.broadcastEntityEvent(mob, FLASH);
            respond(world,mob,false);
            world.playSound(null,mob.getX(),mob.getY(),mob.getZ(),sound.get(),SoundSource.HOSTILE,2,1);
        }
        if (t==ticks-3) respond(world,mob,true);
        // One local burst on release. The travelling geometry is entirely client-side.
        if (t==ticks*2/3) {
            world.sendParticles(mote,mob.getX(),mob.getY()+.3,mob.getZ(),12,
                mob.getBbWidth()*.32,.26,mob.getBbWidth()*.32,.06);
        }
        return frame+1;
    }
}
