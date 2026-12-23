package dev.riftstrata.world.wildweapons;

import dev.riftstrata.Riftstrata;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** #258 content owns its registrations; the main mod calls register once. */
public final class WildWeapons {
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, Riftstrata.ID);
    private static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, Riftstrata.ID);
    private static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(ForgeRegistries.MOB_EFFECTS, Riftstrata.ID);

    public static final TagKey<EntityType<?>> SPIRITS = TagKey.create(Registries.ENTITY_TYPE, new ResourceLocation(Riftstrata.ID, "wild_spirits"));
    public static final TagKey<EntityType<?>> AWARENESS_TRAITS = TagKey.create(Registries.ENTITY_TYPE, new ResourceLocation(Riftstrata.ID, "wild_weapon_awareness"));
    public static final TagKey<EntityType<?>> NO_PERKS = TagKey.create(Registries.ENTITY_TYPE, new ResourceLocation(Riftstrata.ID, "wild_weapon_no_perks"));

    public static final RegistryObject<Item> NIGHTWATCH = item("nightwatch_crossbow", WildWeaponItems.Nightwatch::new);
    public static final RegistryObject<Item> GRAVEDIGGER = item("gravedigger_shovel", WildWeaponItems.Gravedigger::new);
    public static final RegistryObject<Item> FUNERAL_BELL = item("funeral_bell_axe", WildWeaponItems.FuneralBell::new);
    public static final RegistryObject<Item> PALE_HUNTER = item("pale_hunter_bow", WildWeaponItems.PaleHunter::new);
    public static final RegistryObject<Item> NAMELESS = item("nameless_dagger", WildWeaponItems.Nameless::new);
    public static final RegistryObject<Item> DEEP_WELL = item("deep_well_staff", WildWeaponItems.DeepWell::new);
    public static final RegistryObject<Item> ASH_OATH = item("ash_oath_sword", WildWeaponItems.AshOath::new);
    public static final RegistryObject<Item> SILVERLIGHT = item("silverlight_arrow", () -> new WildWeaponItems.Ammunition(WildArrow.Kind.SILVERLIGHT));
    public static final RegistryObject<Item> ARMOR_PIERCING = item("armor_piercing_arrow", () -> new WildWeaponItems.Ammunition(WildArrow.Kind.PIERCING));
    public static final RegistryObject<Item> RINGING = item("ringing_arrow", () -> new WildWeaponItems.Ammunition(WildArrow.Kind.RINGING));
    public static final RegistryObject<Item> HOLY_SALT = item("holy_salt_bottle", () -> new WildWeaponItems.Bottle(false));
    public static final RegistryObject<Item> CORROSION = item("corrosion_bottle", () -> new WildWeaponItems.Bottle(true));

    public static final RegistryObject<EntityType<WildArrow>> ARROW = TYPES.register("wild_arrow", () ->
        EntityType.Builder.<WildArrow>of(WildArrow::new, MobCategory.MISC).sized(.5f, .5f)
            .clientTrackingRange(4).updateInterval(3).build(Riftstrata.ID + ":wild_arrow"));
    public static final RegistryObject<EntityType<WildBottle>> BOTTLE = TYPES.register("wild_bottle", () ->
        EntityType.Builder.<WildBottle>of(WildBottle::new, MobCategory.MISC).sized(.25f, .25f)
            .clientTrackingRange(4).updateInterval(4).build(Riftstrata.ID + ":wild_bottle"));

    public static final RegistryObject<MobEffect> ARMOR_CORROSION = EFFECTS.register("armor_corrosion", () ->
        new ArmorCorrosion().addAttributeModifier(Attributes.ARMOR, "cf3c5a82-fbc8-4176-b4ab-d3f642c46b2c",
            -.20d, AttributeModifier.Operation.MULTIPLY_TOTAL));

    @FunctionalInterface public interface LureEmitter {
        void emit(net.minecraft.server.level.ServerLevel level, net.minecraft.world.phys.Vec3 pos, net.minecraft.world.entity.Entity source);
    }

    public record Integration(LureEmitter lure,
                              java.util.function.BiPredicate<net.minecraft.world.entity.LivingEntity, net.minecraft.world.entity.player.Player> unaware,
                              java.util.function.Predicate<net.minecraft.world.entity.LivingEntity> exposed,
                              java.util.function.Predicate<net.minecraft.world.entity.LivingEntity> spectral,
                              java.util.function.ObjIntConsumer<net.minecraft.world.entity.LivingEntity> disperse) {}

    static Integration integration;
    public static void connect(Integration behavior) {
        if (integration != null) throw new IllegalStateException("Wild weapons integration connected twice");
        integration = java.util.Objects.requireNonNull(behavior);
    }

    /** Utility magic uses the existing efficiency and echo enchantment category. */
    public static boolean isUtilityStaff(Item item) { return item instanceof WildWeaponItems.DeepWell; }

    private WildWeapons() {}
    private static RegistryObject<Item> item(String id, Supplier<? extends Item> factory) { return ITEMS.register(id, factory); }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        TYPES.register(modBus);
        EFFECTS.register(modBus);
        modBus.addListener(WildWeapons::creative);
    }

    private static void creative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() != CreativeModeTabs.COMBAT) return;
        for (var item : List.of(NIGHTWATCH, GRAVEDIGGER, FUNERAL_BELL, PALE_HUNTER, NAMELESS, DEEP_WELL, ASH_OATH,
                SILVERLIGHT, ARMOR_PIERCING, RINGING, HOLY_SALT, CORROSION)) event.accept(item.get());
    }

    private static final class ArmorCorrosion extends MobEffect {
        ArmorCorrosion() { super(MobEffectCategory.HARMFUL, 0x807d4f); }
    }
}
