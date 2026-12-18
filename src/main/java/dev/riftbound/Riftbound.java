package dev.riftbound;

import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.*;
import software.bernie.geckolib.GeckoLib;

@Mod(Riftbound.ID)
public final class Riftbound {
    public static final String ID = "riftbound";
    public static final String GUARDIAN = "froststone_guardian";
    private static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    public static final RegistryObject<EntityType<FroststoneGuardian>> TYPE = TYPES.register(GUARDIAN,
        () -> EntityType.Builder.of(FroststoneGuardian::new, MobCategory.MONSTER)
            .sized(1.85f, 3.45f).clientTrackingRange(10).updateInterval(2).build(ID + ":" + GUARDIAN));
    public static final RegistryObject<Item> EGG = ITEMS.register(GUARDIAN + "_spawn_egg",
        () -> new ForgeSpawnEggItem(TYPE, 0x243549, 0x66efff, new Item.Properties()));

    public static final RegistryObject<Item> SIGIL = ITEMS.register("frost_sigil", FrostSigil::new);
    public static final RegistryObject<Item> CORE = ITEMS.register("glacier_heart", () -> new Item(new Item.Properties().rarity(Rarity.RARE)));
    public static final RegistryObject<Item> BLADE = ITEMS.register("rimeblade", Rimeblade::new);

    public Riftbound() {
        GeckoLib.initialize();
        var bus = FMLJavaModLoadingContext.get().getModEventBus();
        TYPES.register(bus);
        ITEMS.register(bus);
        bus.addListener(this::attributes);
        bus.addListener(this::creative);
    }

    private void attributes(EntityAttributeCreationEvent event) {
        event.put(TYPE.get(), FroststoneGuardian.attributes().build());
    }

    private void creative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) event.accept(EGG.get());
        if (event.getTabKey() == CreativeModeTabs.COMBAT) event.accept(BLADE.get());
        if (event.getTabKey() == CreativeModeTabs.INGREDIENTS) event.accept(CORE.get());
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) event.accept(SIGIL.get());
    }
}
