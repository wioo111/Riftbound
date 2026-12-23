package dev.riftstrata.world.wildlife;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.event.PlayLevelSoundEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Only passive animal ambient calls: no entity silence flags, no persisted or global state. */
@Mod.EventBusSubscriber(modid="riftstrata")
public final class RedGhostQuiet {
    private RedGhostQuiet(){}
    private static boolean ordinaryCall(SoundEvent s) {
        return s==SoundEvents.SHEEP_AMBIENT || s==SoundEvents.COW_AMBIENT
                || s==SoundEvents.CHICKEN_AMBIENT || s==SoundEvents.PIG_AMBIENT;
    }
    @SubscribeEvent
    public static void quiet(PlayLevelSoundEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || event.getSound()==null
                || !ordinaryCall(event.getSound().value())) return;
        Vec3 p;
        if (event instanceof PlayLevelSoundEvent.AtEntity at) p=at.getEntity().position();
        else if (event instanceof PlayLevelSoundEvent.AtPosition at) p=at.getPosition();
        else return;
        // Sound-driven query, not a tick hook; animals and threat sounds are untouched.
        for (RedCladGhost ghost:level.getEntitiesOfClass(RedCladGhost.class,new AABB(p,p).inflate(7),
                RedCladGhost::quietNearby)) {
            if (ghost.distanceToSqr(p)<49) {event.setCanceled(true);return;}
        }
    }
}
