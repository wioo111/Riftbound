package dev.riftstrata.progression;

import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

final class SpellItem extends Item {
    enum Spell {
        AMETHYST(5, 12, 160), STARLIGHT(12, 20, 230), WING(20, 90, 180), IRIS(25, 160, 160);
        final int cost, cooldown, durability;

        Spell(int cost, int cooldown, int durability) {
            this.cost = cost;
            this.cooldown = cooldown;
            this.durability = durability;
        }
    }

    private static final int NIGHT_VISION_TICKS = 1200, NIGHT_VISION_COOLDOWN = 1800;
    private final Spell spell;

    SpellItem(Spell spell) {
        super(new Properties().durability(spell.durability).rarity(spell == Spell.AMETHYST ? Rarity.UNCOMMON : Rarity.RARE));
        this.spell = spell;
    }

    boolean damages() { return spell == Spell.AMETHYST || spell == Spell.STARLIGHT; }

    @Override public int getEnchantmentValue() { return 17; }
    @Override public boolean isEnchantable(ItemStack stack) { return true; }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(getDescriptionId() + ".hint").withStyle(ChatFormatting.GRAY));
        float seconds = spell.cooldown / 20F;
        tooltip.add(Component.translatable("riftstrata.progression.spell_cost",
            PlayerProgression.castCost(stack, spell.cost), seconds == (int) seconds
                ? Integer.toString((int) seconds) : Float.toString(seconds)).withStyle(ChatFormatting.AQUA));
        if (spell == Spell.IRIS) {
            tooltip.add(Component.translatable("riftstrata.progression.iris_night").withStyle(ChatFormatting.GRAY));
        }
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level world, Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.fail(stack);
        if (player instanceof ServerPlayer caster) {
            if (spell == Spell.WING) {
                String refusal = wingRefusal(caster.onGround(), caster.isInWaterOrBubble(), caster.isPassenger(),
                    caster.getAbilities().flying, () -> PlayerProgression.wingReady(caster));
                if (refusal != null) {
                    caster.displayClientMessage(Component.translatable(refusal), true);
                    return InteractionResultHolder.fail(stack);
                }
            }
            boolean nightVision = spell == Spell.IRIS && caster.isCrouching();
            var level = caster.serverLevel();
            if (nightVision) {
                // The old Night Iris is free; upgrading preserves its utility even at 20 maximum MP.
                var existing = caster.getEffect(MobEffects.NIGHT_VISION);
                if (caster.isSpectator() || existing != null && (existing.isInfiniteDuration() || existing.getDuration() >= NIGHT_VISION_TICKS)) {
                    if (!caster.isSpectator())
                        caster.displayClientMessage(Component.translatable("riftstrata.progression.iris_already_lit"), true);
                    return InteractionResultHolder.fail(stack);
                }
                if (!caster.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, NIGHT_VISION_TICKS, 0)))
                    return InteractionResultHolder.fail(stack);
                // Both modes lock the same ItemCooldowns entry, including switching copies or hands.
                caster.getCooldowns().addCooldown(this, NIGHT_VISION_COOLDOWN);
            } else {
                if (!PlayerProgression.cast(caster, stack, spell.cost, spell.cooldown)) {
                    if (damages() && !caster.isSpectator() && !caster.getCooldowns().isOnCooldown(this)
                            && !PlayerProgression.canConsumeMana(caster, PlayerProgression.castCost(stack, spell.cost)))
                        SpellPresentation.manaDenied(caster);
                    return InteractionResultHolder.fail(stack);
                }
                switch (spell) {
                    case AMETHYST, STARLIGHT -> {
                        launch(level, caster, stack);
                        SpellPresentation.release(level, caster, hand, spell == Spell.STARLIGHT);
                    }
                    case WING -> {
                        var look = caster.getLookAngle();
                        var horizontal = new Vec3(look.x, 0, look.z).normalize();
                        caster.setDeltaMovement(horizontal.scale(1.15).add(0, .22, 0));
                        caster.hurtMarked = true;
                        PlayerProgression.useWing(caster);
                        level.sendParticles(ParticleTypes.CLOUD, caster.getX(), caster.getY() + .35, caster.getZ(), 20, .3, .3, .3, .08);
                    }
                    case IRIS -> {
                        for (var target : level.getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().inflate(22),
                                living -> living instanceof Enemy && living.isAlive() && living.distanceToSqr(caster) <= 484))
                            target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 80, 0, false, false));
                        level.sendParticles(ParticleTypes.PORTAL, caster.getX(), caster.getY() + 1, caster.getZ(), 32, .4, .5, .4, .22);
                    }
                }
            }
            level.playSound(null, caster.blockPosition(), spell == Spell.WING ? SoundEvents.PHANTOM_FLAP
                : SoundEvents.AMETHYST_BLOCK_CHIME, caster.getSoundSource(), 1, spell == Spell.STARLIGHT ? .85f : 1.45f);
            stack.hurtAndBreak(1, player, entity -> entity.broadcastBreakEvent(hand));
        }
        return InteractionResultHolder.sidedSuccess(stack, world.isClientSide());
    }

    private static String wingRefusal(boolean grounded, boolean inWater, boolean mounted,
                                      boolean flying, BooleanSupplier ready) {
        // Resolve movement-mode restrictions before suggesting a jump; report one cause at a time.
        if (mounted) return "riftstrata.progression.wing_mounted";
        if (inWater) return "riftstrata.progression.wing_water";
        if (flying) return "riftstrata.progression.wing_flying";
        if (grounded) return "riftstrata.progression.wing_ground";
        if (!ready.getAsBoolean()) return "riftstrata.progression.wing_spent";
        return null;
    }

    private void launch(ServerLevel level, ServerPlayer caster, ItemStack stack) {
        boolean star = spell == Spell.STARLIGHT;
        var bolt = new MagicBolt(level, caster, star, ProgressionContent.spellDamage(caster, stack, star ? 11 : 6),
            EnchantmentHelper.getItemEnchantmentLevel(ProgressionContent.LEECH.get(), stack));
        bolt.shootFromRotation(caster, caster.getXRot(), caster.getYRot(), 0, star ? 1.6f : 1.15f, 0);
        level.addFreshEntity(bolt);
    }
}
