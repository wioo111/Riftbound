package dev.riftstrata.wyrm;

import dev.riftstrata.HintedItem;

import dev.riftstrata.Riftstrata;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class WyrmContent {
    private static final DeferredRegister<EntityType<?>> ENTITIES =
        DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, Riftstrata.ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, Riftstrata.ID);

    public static final RegistryObject<EntityType<EidolonWyrm>> ADULT = ENTITIES.register("eidolon_wyrm",
        () -> EntityType.Builder.of(EidolonWyrm::new, MobCategory.MONSTER).sized(2.15f,1.8f)
            .clientTrackingRange(12).updateInterval(1).build("riftstrata:eidolon_wyrm"));
    public static final RegistryObject<EntityType<EidolonWyrm>> YOUNG = ENTITIES.register("eidolon_young",
        () -> EntityType.Builder.of(EidolonWyrm::new, MobCategory.MONSTER).sized(1.15f,.95f)
            .clientTrackingRange(9).updateInterval(1).build("riftstrata:eidolon_young"));
    public static final RegistryObject<Item> EGG = ITEMS.register("eidolon_wyrm_spawn_egg",
        () -> new ForgeSpawnEggItem(ADULT,0x1d2940,0x53d9ff,new Item.Properties()));
    public static final RegistryObject<Item> CALL = ITEMS.register("abyssal_conch", AbyssalConch::new);
    public static final RegistryObject<Item> SCALE = ITEMS.register("eidolon_scale",
        () -> new HintedItem(new Item.Properties().rarity(Rarity.RARE)));
    public static final RegistryObject<Item> FOCUS = ITEMS.register("abyssal_focus", AbyssalFocus::new);

    private WyrmContent() {}

    public static void register(IEventBus bus) {
        ENTITIES.register(bus);
        ITEMS.register(bus);
        bus.addListener(WyrmContent::attributes);
        bus.addListener(WyrmContent::creative);
    }
    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(ADULT.get(), EidolonWyrm.attributes(false).build());
        event.put(YOUNG.get(), EidolonWyrm.attributes(true).build());
    }
    private static void creative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) event.accept(EGG.get());
        if (event.getTabKey() == CreativeModeTabs.INGREDIENTS) event.accept(SCALE.get());
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(CALL.get());
            event.accept(FOCUS.get());
        }
    }
}
