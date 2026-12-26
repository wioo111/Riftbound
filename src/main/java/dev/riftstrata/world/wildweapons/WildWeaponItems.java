package dev.riftstrata.world.wildweapons;

import dev.riftstrata.HintedItem;
import dev.riftstrata.progression.PlayerProgression;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

final class WildWeaponItems {
    private WildWeaponItems() {}

    static final class Nightwatch extends CrossbowItem {
        Nightwatch() { super(new Item.Properties().durability(500)); }
        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            // Vanilla owns ammo loading, durability, enchantments, launch spread and firework handling.
            if (level.isClientSide() || !isCharged(player.getItemInHand(hand))) return super.use(level, player, hand);
            var previous = WildWeaponCombat.NIGHTWATCH_SHOOTER.get();
            WildWeaponCombat.NIGHTWATCH_SHOOTER.set(WildWeaponCombat.beginVolley(player));
            try { return super.use(level, player, hand); }
            finally {
                if (previous == null) WildWeaponCombat.NIGHTWATCH_SHOOTER.remove();
                else WildWeaponCombat.NIGHTWATCH_SHOOTER.set(previous);
            }
        }
    }

    static final class Gravedigger extends ShovelItem {
        Gravedigger() { super(Tiers.IRON, 2.5f, -3f, new Item.Properties()); }
    }
    static final class FuneralBell extends AxeItem {
        FuneralBell() { super(Tiers.IRON, 7f, -3.1f, new Item.Properties()); }
    }
    static final class PaleHunter extends BowItem {
        PaleHunter() { super(new Item.Properties().durability(420)); }
        @Override public AbstractArrow customArrow(AbstractArrow arrow) {
            // The expensive named bow has a permanent ordinary shot advantage,
            // including against bosses; perk eligibility and vanilla arrow
            // speed, Power enchantment, ammo and critical logic stay intact.
            if(!arrow.getPersistentData().getBoolean(WildWeaponCombat.PALE_MARK))
                arrow.setBaseDamage(arrow.getBaseDamage()+.75d);
            arrow.getPersistentData().putBoolean(WildWeaponCombat.PALE_MARK, true);
            return arrow;
        }
    }
    static final class Nameless extends SwordItem {
        Nameless() { super(Tiers.IRON, 3, -1.8f, new Item.Properties()); }
    }
    static final class AshOath extends SwordItem {
        AshOath() { super(Tiers.IRON, 5, -2.4f, new Item.Properties()); }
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
            if (targets.isEmpty()) {
                caster.displayClientMessage(Component.translatable("riftstrata.wild_weapons.deep_well_no_target"), true);
                return InteractionResultHolder.fail(stack);
            }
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
        Bottle(boolean corrosion) {
            super(corrosion ? new Item.Properties().stacksTo(16)
                : new Item.Properties().stacksTo(16).craftRemainder(Items.GLASS_BOTTLE));
            this.corrosion = corrosion;
        }
        /** A brewing stand uses Forge's native recipe remainder path once per ingredient,
         * not once per brewed bottle. Manually throwing it does not use the recipe remainder. */
        @Override public boolean hasCraftingRemainingItem(ItemStack stack){return !corrosion;}
        @Override public ItemStack getCraftingRemainingItem(ItemStack stack){
            return corrosion?ItemStack.EMPTY:new ItemStack(Items.GLASS_BOTTLE);
        }
        // Consume the client block interaction so it cannot fall through into a second, generic throw.
        @Override public InteractionResult useOn(UseOnContext context) {
            if (!corrosion && context.getHand()==InteractionHand.MAIN_HAND
                    && context.getLevel().getBlockState(context.getClickedPos()).is(Blocks.SOUL_CAMPFIRE))
                return InteractionResult.sidedSuccess(context.getLevel().isClientSide());
            return super.useOn(context);
        }
        @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
            var stack=player.getItemInHand(hand);
            if(!level.isClientSide()&&!WildBottle.throwFrom(level,player,stack,.9f))return InteractionResultHolder.fail(stack);
            return InteractionResultHolder.sidedSuccess(stack,level.isClientSide());
        }
    }
}
