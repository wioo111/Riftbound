package dev.riftstrata.world.riftlife;

import net.minecraft.world.entity.LivingEntity;
import software.bernie.geckolib.core.animation.RawAnimation;

/** Common lifecycle selection for the eight authored, rig-specific Far Rift death clips. */
final class RiftLifeAnimation {
    private static final RawAnimation HURT = RawAnimation.begin().thenPlayAndHold("hurt");
    private static final RawAnimation DEATH = RawAnimation.begin().thenPlayAndHold("death");

    private RiftLifeAnimation() {}

    static RawAnimation lifecycle(LivingEntity entity) {
        // Both keys exist independently in each model. Death always preempts hurt/attack.
        if (entity.isDeadOrDying()) return DEATH;
        return entity.hurtTime > 0 ? HURT : null;
    }
}
