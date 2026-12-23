package dev.riftstrata;

import dev.riftstrata.progression.PlayerProgression;
import dev.riftstrata.progression.ProgressionContent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;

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
import net.minecraft.world.level.ClipContext;

public final class Rimeblade extends SwordItem {
    Rimeblade() { super(Tiers.DIAMOND,4,-2.5f,new Item.Properties().rarity(Rarity.EPIC)); }

    @Override public void appendHoverText(ItemStack stack, net.minecraft.world.level.Level level,
            java.util.List<net.minecraft.network.chat.Component> tooltip, TooltipFlag flag) {
        tooltip.add(net.minecraft.network.chat.Component.translatable("riftstrata.blade.hint")
            .withStyle(net.minecraft.ChatFormatting.AQUA));
        tooltip.add(Component.translatable("riftstrata.progression.frost_hint", PlayerProgression.castCost(stack, 35)));
    }

    @Override public InteractionResultHolder<ItemStack> use(Level world, Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.fail(stack);
        if (world instanceof ServerLevel server && player instanceof ServerPlayer caster) {
            boolean empowered = player.isCrouching();
            if (empowered && !PlayerProgression.cast(caster, stack, 35, 120))
                return InteractionResultHolder.fail(stack);
            int reach = empowered ? 10 : 7;
            float damage = empowered ? ProgressionContent.spellDamage(player, stack, 10) : 7;
            var aim = player.getLookAngle();
            for (var e : world.getEntitiesOfClass(LivingEntity.class,player.getBoundingBox().inflate(reach))) {
                if (!(e instanceof Enemy) || player.distanceToSqr(e)>reach * reach || !player.hasLineOfSight(e)
                        || e.position().subtract(player.position()).normalize().dot(aim)<(empowered ? .42 : .65)) continue;
                if (e.hurt(player.damageSources().playerAttack(player),damage))
                    e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,empowered ? 95 : 60,2));
            }
            // Particles are a forward trace, not a second area-of-effect calculation.
            // Stop its centers at the first physical obstruction; the existing damage cone and
            // individual target visibility remain authoritative and are otherwise unchanged.
            var traceStart = player.getEyePosition();
            var traceEnd = traceStart.add(aim.scale(reach));
            var traceHit = server.clip(new ClipContext(traceStart,traceEnd,
                ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,player));
            double traceDistance = traceHit.getType() == net.minecraft.world.phys.HitResult.Type.MISS
                ? reach : traceStart.distanceTo(traceHit.getLocation());
            for (int i=1; i<=reach && i<traceDistance+1.0E-7; i++) {
                var pos = traceStart.add(aim.scale(i));
                server.sendParticles(ParticleTypes.SNOWFLAKE,pos.x,pos.y,pos.z,empowered ? 9 : 3,i*(empowered ? .29 : .18),.25,i*.18,.04);
            }
            if (!empowered) player.getCooldowns().addCooldown(this,100);
            stack.hurtAndBreak(empowered ? 3 : 2,player,p -> p.broadcastBreakEvent(hand));
            world.playSound(null,player.blockPosition(),SoundEvents.GLASS_BREAK,player.getSoundSource(),1,.65f);
        }
        return InteractionResultHolder.sidedSuccess(stack,world.isClientSide);
    }
}
