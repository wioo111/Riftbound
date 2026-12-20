package dev.riftstrata;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraftforge.event.entity.living.ShieldBlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Read-only post-check: the heavy clang only plays for an actual observed swipe shield block. */
@Mod.EventBusSubscriber(modid=Riftstrata.ID)
public final class DeerSwipeFeedback {
    private DeerSwipeFeedback() {}

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void blocked(ShieldBlockEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var source=event.getDamageSource();
        if (!source.is(DamageTypes.MOB_ATTACK) || !(source.getDirectEntity() instanceof Deerclops deer)) return;
        if (audible(event.isCanceled(),event.getBlockedDamage(),deer.isSwipeImpactFrame()))
            player.playNotifySound(SoundEvents.ANVIL_LAND,SoundSource.PLAYERS,.31F,1.5F);
    }

    static boolean audible(boolean canceled,float blocked,boolean swipeFrame) {
        return !canceled && Float.isFinite(blocked) && blocked>0 && swipeFrame;
    }
}
