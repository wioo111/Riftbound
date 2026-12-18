package dev.riftbound;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;

public final class Rimeblade extends SwordItem {
    Rimeblade() { super(Tiers.DIAMOND,4,-2.5f,new Item.Properties().rarity(Rarity.EPIC)); }

    @Override public void appendHoverText(ItemStack stack, net.minecraft.world.level.Level level,
            java.util.List<net.minecraft.network.chat.Component> tooltip, TooltipFlag flag) {
        tooltip.add(net.minecraft.network.chat.Component.translatable("riftbound.blade.hint")
            .withStyle(net.minecraft.ChatFormatting.AQUA));
    }

    @Override public InteractionResultHolder<ItemStack> use(Level world, Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.fail(stack);
        if (world instanceof ServerLevel server) {
            var aim = player.getLookAngle();
            for (var e : world.getEntitiesOfClass(LivingEntity.class,player.getBoundingBox().inflate(7))) {
                if (!(e instanceof Enemy) || player.distanceToSqr(e)>49 || !player.hasLineOfSight(e)
                        || e.position().subtract(player.position()).normalize().dot(aim)<.65) continue;
                if (e.hurt(player.damageSources().playerAttack(player),7))
                    e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,60,2));
            }
            for (int i=1; i<=7; i++) {
                var pos = player.getEyePosition().add(aim.scale(i));
                server.sendParticles(ParticleTypes.SNOWFLAKE,pos.x,pos.y,pos.z,3,i*.18,.25,i*.18,.04);
            }
            player.getCooldowns().addCooldown(this,100);
            stack.hurtAndBreak(2,player,p -> p.broadcastBreakEvent(hand));
            world.playSound(null,player.blockPosition(),SoundEvents.GLASS_BREAK,player.getSoundSource(),1,.65f);
        }
        return InteractionResultHolder.sidedSuccess(stack,world.isClientSide);
    }
}
