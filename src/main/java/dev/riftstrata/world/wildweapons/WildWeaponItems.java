package dev.riftstrata.world.wildweapons;

import dev.riftstrata.HintedItem;
import dev.riftstrata.progression.PlayerProgression;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;

final class WildWeaponItems {
    private WildWeaponItems() {}

    static final class Nightwatch extends CrossbowItem {
        Nightwatch() { super(new Item.Properties().durability(390)); }
        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            // Vanilla owns ammo loading, durability, enchantments, launch spread and firework handling.
            if (level.isClientSide() || !isCharged(player.getItemInHand(hand))) return super.use(level, player, hand);
            var previous = WildWeaponCombat.NIGHTWATCH_SHOOTER.get();
            WildWeaponCombat.NIGHTWATCH_SHOOTER.set(player);
            try { return super.use(level, player, hand); }
            finally {
                if (previous == null) WildWeaponCombat.NIGHTWATCH_SHOOTER.remove();
                else WildWeaponCombat.NIGHTWATCH_SHOOTER.set(previous);
            }
        }
    }

    static final class Gravedigger extends ShovelItem {
        Gravedigger() { super(Tiers.IRON, 1.5f, -3f, new Item.Properties()); }
    }
    static final class FuneralBell extends AxeItem {
        FuneralBell() { super(Tiers.IRON, 6f, -3.1f, new Item.Properties()); }
    }
    static final class PaleHunter extends BowItem {
        PaleHunter() { super(new Item.Properties().durability(340)); }
        @Override public AbstractArrow customArrow(AbstractArrow arrow) {
            arrow.getPersistentData().putBoolean(WildWeaponCombat.PALE_MARK, true);
            return arrow;
        }
    }
    static final class Nameless extends SwordItem {
        Nameless() { super(Tiers.IRON, 2, -1.8f, new Item.Properties()); }
    }
    static final class AshOath extends SwordItem {
        AshOath() { super(Tiers.IRON, 3, -2.4f, new Item.Properties()); }
    }

    static final class DeepWell extends HintedItem {
        static final int COST = 12, COOLDOWN = 80;
        private static final int RANGE = 7;

        DeepWell() { super(new Item.Properties().durability(210)); }
        @Override public int getEnchantmentValue() { return 14; }
        @Override public boolean isEnchantable(ItemStack stack) { return true; }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (!(player instanceof ServerPlayer caster) || !(level instanceof ServerLevel server))
                return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
            if (player.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.fail(stack);

            var aim = caster.getLookAngle();
            var eye = caster.getEyePosition();
            var targets = server.getEntitiesOfClass(Mob.class, caster.getBoundingBox().inflate(RANGE), mob -> {
                var offset = mob.getBoundingBox().getCenter().subtract(eye);
                return WildWeaponCombat.eligible(mob) && mob.getBbWidth() <= 1.1f && mob.getBbHeight() <= 2.2f
                    && !mob.isAlliedTo(caster) && !mob.isPassenger() && !mob.isVehicle()
                    && offset.lengthSqr() <= RANGE * RANGE && offset.lengthSqr() > 2.25
                    && aim.dot(offset.normalize()) >= .62 && caster.hasLineOfSight(mob);
            }).stream().sorted(java.util.Comparator.comparingDouble(caster::distanceToSqr)).limit(4).toList();
            if (targets.isEmpty()) return InteractionResultHolder.fail(stack);
            if (!PlayerProgression.cast(caster, stack, COST, COOLDOWN)) return InteractionResultHolder.fail(stack);
            for (Mob mob : targets) {
                var toward = caster.position().subtract(mob.position()).multiply(1, 0, 1).normalize();
                double resistance = Math.min(1d, mob.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE));
                mob.push(toward.x * .72 * (1 - resistance), .12 * (1 - resistance), toward.z * .72 * (1 - resistance));
                server.sendParticles(ParticleTypes.PORTAL, mob.getX(), mob.getY() + .6, mob.getZ(), 8, .2, .25, .2, .15);
            }
            server.playSound(null, caster.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, .8f, .65f);
            stack.hurtAndBreak(1, caster, p -> p.broadcastBreakEvent(hand));
            return InteractionResultHolder.consume(stack);
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
            super.appendHoverText(stack, level, tooltip, flag);
            tooltip.add(Component.translatable(getDescriptionId() + ".limit", PlayerProgression.castCost(stack, COST))
                .withStyle(ChatFormatting.AQUA));
        }
    }

    static final class Ammunition extends ArrowItem {
        private final WildArrow.Kind kind;
        Ammunition(WildArrow.Kind kind) { super(new Item.Properties()); this.kind = kind; }
        @Override public AbstractArrow createArrow(Level level, ItemStack stack, LivingEntity owner) {
            return new WildArrow(level, owner, kind);
        }
        @Override public boolean isInfinite(ItemStack stack, ItemStack bow, Player player) { return false; }
    }

    static final class Bottle extends HintedItem {
        private final boolean corrosion;
        Bottle(boolean corrosion) { super(new Item.Properties().stacksTo(16)); this.corrosion = corrosion; }
        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (!level.isClientSide()) {
                var bottle = new WildBottle(level, player, stack);
                bottle.shootFromRotation(player, player.getXRot(), player.getYRot(), -12f, .75f, 1f);
                if (!level.addFreshEntity(bottle)) return InteractionResultHolder.fail(stack);
                player.getCooldowns().addCooldown(this, corrosion ? 36 : 28);
                if (!player.getAbilities().instabuild) stack.shrink(1);
                level.playSound(null, player.blockPosition(), SoundEvents.SPLASH_POTION_THROW, SoundSource.PLAYERS, .65f, .9f);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
        }
    }
}
