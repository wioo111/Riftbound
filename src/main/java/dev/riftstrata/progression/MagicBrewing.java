package dev.riftstrata.progression;

import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraftforge.common.brewing.BrewingRecipeRegistry;
import net.minecraftforge.common.brewing.IBrewingRecipe;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

final class MagicBrewing {
    enum Kind { RESTORE, SICKNESS, REGEN, EXPANSION }

    private static RegistryObject<Potion> restore, strongRestore, regeneration, longRegen, strongRegen,
        expansion, longExpansion, strongExpansion;

    private MagicBrewing() {}

    static final class Effect extends MobEffect {
        private final Kind kind;

        Effect(Kind kind, int color) {
            super(kind == Kind.SICKNESS ? MobEffectCategory.HARMFUL : MobEffectCategory.BENEFICIAL, color);
            this.kind = kind;
        }

        @Override public boolean isInstantenous() { return kind == Kind.RESTORE; }
        @Override public boolean isDurationEffectTick(int duration, int amplifier) { return isInstantenous(); }

        @Override
        public void applyEffectTick(LivingEntity target, int amplifier) {
            applyInstantenousEffect(null, null, target, amplifier, 1);
        }

        @Override
        public void applyInstantenousEffect(Entity source, Entity indirect, LivingEntity target, int amplifier, double factor) {
            if (kind == Kind.RESTORE && target instanceof ServerPlayer player && factor > 0) {
                PlayerProgression.restoreMana(player, (float)(40 * (1 + amplifier) * factor));
                player.addEffect(new MobEffectInstance(ProgressionContent.SICKNESS.get(), 100), source);
            }
        }
    }

    static void registerPotions(DeferredRegister<Potion> register) {
        restore = register.register("mana", () -> new Potion(new MobEffectInstance(ProgressionContent.RESTORATION.get(), 1, 0)));
        strongRestore = register.register("strong_mana", () -> new Potion("mana", new MobEffectInstance(ProgressionContent.RESTORATION.get(), 1, 1)));
        regeneration = register.register("mana_regeneration", () -> new Potion(new MobEffectInstance(ProgressionContent.REGENERATION.get(), 900)));
        longRegen = register.register("long_mana_regeneration", () -> new Potion("mana_regeneration", new MobEffectInstance(ProgressionContent.REGENERATION.get(), 1800)));
        strongRegen = register.register("strong_mana_regeneration", () -> new Potion("mana_regeneration", new MobEffectInstance(ProgressionContent.REGENERATION.get(), 440, 1)));
        expansion = register.register("mana_expansion", () -> new Potion(new MobEffectInstance(ProgressionContent.EXPANSION.get(), 2400)));
        longExpansion = register.register("long_mana_expansion", () -> new Potion("mana_expansion", new MobEffectInstance(ProgressionContent.EXPANSION.get(), 4800)));
        strongExpansion = register.register("strong_mana_expansion", () -> new Potion("mana_expansion", new MobEffectInstance(ProgressionContent.EXPANSION.get(), 1200, 1)));
    }

    static void registerRecipes() {
        brew(Potions.AWKWARD, ProgressionContent.FALLEN_STAR.get(), restore.get());
        brew(Potions.AWKWARD, net.minecraft.world.item.Items.AMETHYST_SHARD, regeneration.get());
        brew(Potions.AWKWARD, ProgressionContent.MANA_CRYSTAL.get(), expansion.get());
        brew(restore.get(), Items.GLOWSTONE_DUST, strongRestore.get());
        brew(regeneration.get(), Items.REDSTONE, longRegen.get());
        brew(regeneration.get(), Items.GLOWSTONE_DUST, strongRegen.get());
        brew(expansion.get(), Items.REDSTONE, longExpansion.get());
        brew(expansion.get(), Items.GLOWSTONE_DUST, strongExpansion.get());
        for (var potion : List.of(restore, strongRestore, regeneration, longRegen, strongRegen, expansion, longExpansion, strongExpansion))
            BrewingRecipeRegistry.addRecipe(new Recipe(potion.get(), Items.GUNPOWDER, potion.get(), true));
    }

    private static void brew(Potion from, Item reagent, Potion to) {
        BrewingRecipeRegistry.addRecipe(new Recipe(from, reagent, to, false));
    }

    private record Recipe(Potion from, Item reagent, Potion to, boolean splash) implements IBrewingRecipe {
        @Override
        public boolean isInput(ItemStack input) {
            return (input.is(Items.POTION) || (!splash && input.is(Items.SPLASH_POTION))) && PotionUtils.getPotion(input) == from;
        }

        @Override public boolean isIngredient(ItemStack ingredient) { return ingredient.is(reagent); }

        @Override
        public ItemStack getOutput(ItemStack input, ItemStack ingredient) {
            if (!isInput(input) || !isIngredient(ingredient)) return ItemStack.EMPTY;
            Item bottle = splash ? Items.SPLASH_POTION : input.getItem();
            return PotionUtils.setPotion(new ItemStack(bottle), to);
        }
    }
}
