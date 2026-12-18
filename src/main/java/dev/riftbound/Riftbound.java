package dev.riftbound;

import net.minecraft.world.entity.*;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.resources.ResourceLocation;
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

    public static final RegistryObject<EntityType<RiftRay>> RAY = TYPES.register("rift_ray",
        () -> EntityType.Builder.of(RiftRay::new, MobCategory.MONSTER).sized(2.8f,1.5f)
            .clientTrackingRange(12).updateInterval(1).build("riftbound:rift_ray"));
    public static final RegistryObject<Item> RAY_EGG = ITEMS.register("rift_ray_spawn_egg",
        () -> new ForgeSpawnEggItem(RAY,0x132144,0x5affe6,new Item.Properties()));

    public static final RegistryObject<EntityType<RayPup>> PUP = TYPES.register("ray_pup",
        () -> EntityType.Builder.of(RayPup::new,MobCategory.MONSTER).sized(.84f,.45f)
            .clientTrackingRange(10).updateInterval(1).build("riftbound:ray_pup"));
    public static final RegistryObject<Item> LURE = ITEMS.register("sky_lure",SkyLure::new);
    public static final RegistryObject<Item> FIN = ITEMS.register("rift_fin",()->new Item(new Item.Properties().rarity(Rarity.RARE)));
    public static final RegistryObject<EntityType<CthulhuEye>> EYE=TYPES.register("eye_of_cthulhu",
        ()->EntityType.Builder.of(CthulhuEye::new,MobCategory.MONSTER).sized(2.45f,2.5f)
            .clientTrackingRange(12).updateInterval(1).build("riftbound:eye_of_cthulhu"));
    public static final RegistryObject<EntityType<CthulhuEye>> SERVANT=TYPES.register("servant_of_cthulhu",
        ()->EntityType.Builder.of(CthulhuEye::new,MobCategory.MONSTER).sized(.62f,.62f)
            .clientTrackingRange(8).updateInterval(1).build("riftbound:servant_of_cthulhu"));
    public static final RegistryObject<Item> EYE_EGG=ITEMS.register("eye_of_cthulhu_spawn_egg",
        ()->new ForgeSpawnEggItem(EYE,0xe7d9d1,0x673db5,new Item.Properties()));
    public static final RegistryObject<Item> LENS=ITEMS.register("suspicious_lens",SuspiciousLens::new);
    public static final RegistryObject<Item> IRIS=ITEMS.register("night_iris",NightIris::new);

    private static final DeferredRegister<SoundEvent> SOUNDS=DeferredRegister.create(ForgeRegistries.SOUND_EVENTS,ID);
    private static RegistryObject<SoundEvent> tone(String id) {
        return SOUNDS.register(id,()->SoundEvent.createVariableRangeEvent(new ResourceLocation(ID,id)));
    }
    public static final RegistryObject<SoundEvent> LOCK=tone("ray_lock"), CALL=tone("ray_call"),
        SHED=tone("ray_molt"), RUSH=tone("ray_rush");

    public static final RegistryObject<EntityType<Deerclops>> DEER=TYPES.register("deerclops",
        () -> EntityType.Builder.of(Deerclops::new,MobCategory.MONSTER).sized(2.65f,4.35f)
            .clientTrackingRange(10).updateInterval(1).build("riftbound:deerclops"));
    public static final RegistryObject<Item> DEER_EGG=ITEMS.register("deerclops_spawn_egg",
        () -> new ForgeSpawnEggItem(DEER,0xb3c8cf,0x302d40,new Item.Properties()));
    public static final RegistryObject<Item> FLARE=ITEMS.register("hostile_flare",DeerEncounter.Flare::new);
    public static final RegistryObject<Item> EYEBALL=ITEMS.register("deerclops_eyeball",
        () -> new Item(new Item.Properties().rarity(Rarity.RARE)));
    public static final RegistryObject<Item> UMBRELLA=ITEMS.register("eyebrella",DeerEncounter.Eyebrella::new);

    public Riftbound() {
        GeckoLib.initialize();
        var bus = FMLJavaModLoadingContext.get().getModEventBus();
        dev.riftbound.progression.ProgressionContent.register(bus);
        SOUNDS.register(bus);
        TYPES.register(bus);
        ITEMS.register(bus);
        bus.addListener(this::attributes);
        bus.addListener(this::creative);
    }

    private void attributes(EntityAttributeCreationEvent event) {
        event.put(DEER.get(),Deerclops.attributes().build());
        event.put(SERVANT.get(),CthulhuEye.servantAttributes().build());
        event.put(EYE.get(),CthulhuEye.attributes().build());
        event.put(PUP.get(),RayPup.pupAttributes().build());
        event.put(RAY.get(),RiftRay.attributes().build());
        event.put(TYPE.get(), FroststoneGuardian.attributes().build());
    }

    private void creative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) { event.accept(DEER_EGG.get()); event.accept(EGG.get()); event.accept(RAY_EGG.get()); event.accept(EYE_EGG.get()); }
        if (event.getTabKey() == CreativeModeTabs.COMBAT) event.accept(BLADE.get());
        if (event.getTabKey() == CreativeModeTabs.INGREDIENTS) { event.accept(EYEBALL.get()); event.accept(CORE.get()); event.accept(FIN.get()); }
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) { event.accept(FLARE.get()); event.accept(UMBRELLA.get()); event.accept(SIGIL.get()); event.accept(LURE.get()); event.accept(LENS.get()); event.accept(IRIS.get()); }
    }
}
