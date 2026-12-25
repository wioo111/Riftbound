package dev.riftstrata;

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

@Mod(Riftstrata.ID)
public final class Riftstrata {
    public static final String ID = "riftstrata";
    public static final String GUARDIAN = "froststone_guardian";
    private static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    public static final RegistryObject<EntityType<FroststoneGuardian>> TYPE = TYPES.register(GUARDIAN,
        () -> EntityType.Builder.of(FroststoneGuardian::new, MobCategory.MONSTER)
            .sized(1.85f, 3.45f).clientTrackingRange(10).updateInterval(2).build(ID + ":" + GUARDIAN));
    public static final RegistryObject<Item> EGG = ITEMS.register(GUARDIAN + "_spawn_egg",
        () -> new ForgeSpawnEggItem(TYPE, 0x243549, 0x66efff, new Item.Properties()));

    public static final RegistryObject<Item> SIGIL = ITEMS.register("frost_sigil", FrostSigil::new);
    public static final RegistryObject<Item> CORE = ITEMS.register("glacier_heart", () -> new HintedItem(new Item.Properties().rarity(Rarity.RARE)));
    public static final RegistryObject<Item> BLADE = ITEMS.register("rimeblade", Rimeblade::new);

    public static final RegistryObject<EntityType<RiftRay>> RAY = TYPES.register("rift_ray",
        () -> EntityType.Builder.of(RiftRay::new, MobCategory.MONSTER).sized(2.8f,1.5f)
            .clientTrackingRange(12).updateInterval(1).build("riftstrata:rift_ray"));
    public static final RegistryObject<Item> RAY_EGG = ITEMS.register("rift_ray_spawn_egg",
        () -> new ForgeSpawnEggItem(RAY,0x132144,0x5affe6,new Item.Properties()));

    public static final RegistryObject<EntityType<RayPup>> PUP = TYPES.register("ray_pup",
        () -> EntityType.Builder.of(RayPup::new,MobCategory.MONSTER).sized(.84f,.45f)
            .clientTrackingRange(10).updateInterval(1).build("riftstrata:ray_pup"));
    public static final RegistryObject<Item> LURE = ITEMS.register("sky_lure",SkyLure::new);
    public static final RegistryObject<Item> FIN = ITEMS.register("rift_fin",()->new HintedItem(new Item.Properties().rarity(Rarity.RARE)));
    public static final RegistryObject<EntityType<CthulhuEye>> EYE=TYPES.register("eye_of_cthulhu",
        ()->EntityType.Builder.of(CthulhuEye::new,MobCategory.MONSTER).sized(2.45f,2.5f)
            .clientTrackingRange(12).updateInterval(1).build("riftstrata:eye_of_cthulhu"));
    public static final RegistryObject<EntityType<CthulhuEye>> SERVANT=TYPES.register("servant_of_cthulhu",
        ()->EntityType.Builder.of(CthulhuEye::new,MobCategory.MONSTER).sized(.62f,.62f)
            .clientTrackingRange(8).updateInterval(1).build("riftstrata:servant_of_cthulhu"));
    public static final RegistryObject<Item> EYE_EGG=ITEMS.register("eye_of_cthulhu_spawn_egg",
        ()->new ForgeSpawnEggItem(EYE,0xe7d9d1,0x673db5,new Item.Properties()));
    public static final RegistryObject<Item> LENS=ITEMS.register("suspicious_lens",SuspiciousLens::new);
    public static final RegistryObject<Item> IRIS=ITEMS.register("night_iris",NightIris::new);

    public static final RegistryObject<EntityType<Eater>> EATER=TYPES.register("eater_of_worlds",
        ()->EntityType.Builder.of(Eater::new,MobCategory.MONSTER).sized(.2f,.2f)
            .clientTrackingRange(10).build("riftstrata:eater_of_worlds"));
    public static final RegistryObject<EntityType<Eater>> SEGMENT=TYPES.register("eater_segment",
        ()->EntityType.Builder.of(Eater::new,MobCategory.MONSTER).sized(1.12f,1.12f)
            .noSave().clientTrackingRange(10).updateInterval(1).build("riftstrata:eater_segment"));
    public static final RegistryObject<EntityType<Eater>> SPIT=TYPES.register("vile_spit",
        ()->EntityType.Builder.of(Eater::new,MobCategory.MISC).sized(.46f,.46f)
            .noSave().clientTrackingRange(8).updateInterval(1).build("riftstrata:vile_spit"));
    public static final RegistryObject<Item> FOOD=ITEMS.register("worm_food",WormFood::new);
    public static final RegistryObject<Item> SCALE=ITEMS.register("shadow_scale",()->new HintedItem(new Item.Properties()));
    public static final RegistryObject<Item> WORM_EGG=ITEMS.register("eater_of_worlds_spawn_egg",
        ()->new ForgeSpawnEggItem(EATER,0x553778,0xc2fa55,new Item.Properties()));

    private static final DeferredRegister<SoundEvent> SOUNDS=DeferredRegister.create(ForgeRegistries.SOUND_EVENTS,ID);
    private static RegistryObject<SoundEvent> tone(String id) {
        return SOUNDS.register(id,()->SoundEvent.createVariableRangeEvent(new ResourceLocation(ID,id)));
    }
    static { for(String cue : java.util.List.of("wind","bell","chain","creak","drip","step","latch","stone"))tone("badlands."+cue); }
    public static final Arrival ENTER_FROST = new Arrival("frost",tone("arrival_frost"),
        net.minecraft.core.particles.ParticleTypes.SNOWFLAKE,36,
        Arrival.Shape.ICE, Arrival.Response.BRACE, () -> net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 5);
    public static final Arrival ENTER_RAY = new Arrival("ray",tone("arrival_ray"),
        net.minecraft.core.particles.ParticleTypes.END_ROD,32,
        Arrival.Shape.TEAR, Arrival.Response.UP, () -> net.minecraft.world.effect.MobEffects.SLOW_FALLING, 9);
    public static final Arrival ENTER_EYE = new Arrival("eye",tone("arrival_eye"),
        net.minecraft.core.particles.ParticleTypes.CRIT,30,
        Arrival.Shape.IRIS, Arrival.Response.FACE, () -> net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED, 7);
    public static final Arrival ENTER_DEER = new Arrival("deer",tone("arrival_deer"),
        net.minecraft.core.particles.ParticleTypes.CLOUD,42,
        Arrival.Shape.ANTLERS, Arrival.Response.BRACE, () -> net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED, 8);
    public static final Arrival ENTER_SLIME = new Arrival("slime",tone("arrival_slime"),
        net.minecraft.core.particles.ParticleTypes.ITEM_SLIME,30,
        Arrival.Shape.BOUNCE, Arrival.Response.RUN, () -> net.minecraft.world.effect.MobEffects.JUMP, 8);
    public static final Arrival ENTER_EATER = new Arrival("eater",tone("arrival_eater"),
        net.minecraft.core.particles.ParticleTypes.PORTAL,38,
        Arrival.Shape.FANGS, Arrival.Response.RUN, () -> net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED, 8);
    public static final Arrival ENTER_BRAIN = new Arrival("brain",tone("arrival_brain"),
        net.minecraft.core.particles.ParticleTypes.CRIMSON_SPORE,36,
        Arrival.Shape.SYNAPSE, Arrival.Response.AWAY, () -> net.minecraft.world.effect.MobEffects.ABSORPTION, 10);
    public static final Arrival ENTER_MACHINE = new Arrival("machine",tone("arrival_machine"),
        net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK,40,
        Arrival.Shape.COIL, Arrival.Response.BRACE, () -> net.minecraft.world.effect.MobEffects.DIG_SPEED, 12);
    public static final Arrival ENTER_ABYSS = new Arrival("abyss",tone("arrival_abyss"),
        net.minecraft.core.particles.ParticleTypes.BUBBLE,40,
        Arrival.Shape.TIDE, Arrival.Response.DIVE, () -> net.minecraft.world.effect.MobEffects.DOLPHINS_GRACE, 10);
    public static final Arrival ENTER_MOON = new Arrival("moon",tone("arrival_moon"),
        net.minecraft.core.particles.ParticleTypes.REVERSE_PORTAL,52,
        Arrival.Shape.ECLIPSE, Arrival.Response.UP, () -> net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 7);

    public static final RegistryObject<SoundEvent> LOCK=tone("ray_lock"), CALL=tone("ray_call"),
        SHED=tone("ray_molt"), RUSH=tone("ray_rush");

    public static final RegistryObject<EntityType<Deerclops>> DEER=TYPES.register("deerclops",
        () -> EntityType.Builder.of(Deerclops::new,MobCategory.MONSTER).sized(2.65f,4.35f)
            .clientTrackingRange(10).updateInterval(1).build("riftstrata:deerclops"));
    public static final RegistryObject<Item> DEER_EGG=ITEMS.register("deerclops_spawn_egg",
        () -> new ForgeSpawnEggItem(DEER,0xb3c8cf,0x302d40,new Item.Properties()));
    public static final RegistryObject<Item> FLARE=ITEMS.register("hostile_flare",DeerEncounter.Flare::new);
    public static final RegistryObject<Item> EYEBALL=ITEMS.register("deerclops_eyeball",
        () -> new HintedItem(new Item.Properties().rarity(Rarity.RARE)));
    public static final RegistryObject<Item> UMBRELLA=ITEMS.register("eyebrella",DeerEncounter.Eyebrella::new);

    public Riftstrata() {
        GeckoLib.initialize();
        var bus = FMLJavaModLoadingContext.get().getModEventBus();
        dev.riftstrata.world.stealth.LocalSound.register(bus);
        dev.riftstrata.world.wildlife.WildCreatures.register(bus);
        dev.riftstrata.world.wildlife.LongNightCreatures.register(bus);
        dev.riftstrata.world.longnight.VillageTrailLoot.register(bus);
        dev.riftstrata.world.longnight.VillageFrameAnchor.register(bus);
        dev.riftstrata.world.longnight.RoosterReturn.register(bus);
        dev.riftstrata.world.longnight.RoosterReturn.setBloodSpawnCheck(dev.riftstrata.encounter.BloodNight::isEventSpawn);
        dev.riftstrata.world.longnight.NightImplements.register(bus);
        dev.riftstrata.world.crafts.CraftFoods.register(bus);
        dev.riftstrata.world.crafts.CraftCollections.register(bus);
        dev.riftstrata.world.crafts.ArchaeologyLoot.register(bus);
        dev.riftstrata.world.crafts.CraftsMaterials.register(bus);
        dev.riftstrata.world.crafts.CraftStonework.register(bus);
        dev.riftstrata.world.storm.StormItems.register(bus);
        dev.riftstrata.world.crafts5.RedstoneCrafts.register(bus);
        dev.riftstrata.crafts.smithing.CraftSmithing.register(bus);
        dev.riftstrata.world.crafts.rites.CovenantItems.register(bus);
        dev.riftstrata.world.longnight.NightImplements.setVillageRally(dev.riftstrata.world.longnight.VillageNightDefense::rallyNearby);
        dev.riftstrata.world.longnight.NightImplements.setOmenCheck(level -> dev.riftstrata.encounter.BloodNight.phase(level)==dev.riftstrata.encounter.BloodNight.Phase.OMEN);
        dev.riftstrata.world.longnight.NightImplements.setGraveGate(dev.riftstrata.world.longnight.LongNightVillages::openMarkedGraveGate);
        dev.riftstrata.world.longnight.NightImplements.setSpectralDispersal((mob,origin) -> {
            if (dev.riftstrata.world.wildlife.LongNightCreatures.disperseSpectral(mob,origin)) return;
            dev.riftstrata.world.wildlife.WildCreatureTraits.disperseSpectral(mob,80);
            mob.setTarget(null);
            var away=mob.position().subtract(origin).multiply(1,0,1).normalize().scale(4);
            var at=net.minecraft.core.BlockPos.containing(mob.position().add(away));
            if (mob.level() instanceof net.minecraft.server.level.ServerLevel level
                    && level.getChunkSource().getChunkNow(at.getX()>>4,at.getZ()>>4)!=null)
                mob.getNavigation().moveTo(at.getX()+.5,at.getY(),at.getZ()+.5,1.1);
        });
        dev.riftstrata.world.relics.WildRelics.register(bus);
        dev.riftstrata.world.wildweapons.WildWeapons.register(bus);
        dev.riftstrata.world.wildweapons.WildWeapons.connect(
            new dev.riftstrata.world.wildweapons.WildWeapons.Integration(
                dev.riftstrata.world.stealth.LocalSound::emitLure,
                dev.riftstrata.world.wildlife.WildCreatureTraits::isUnawareOf,
                dev.riftstrata.world.wildlife.WildCreatureTraits::isGuardExposed,
                dev.riftstrata.world.wildlife.WildCreatureTraits::isSpectral,
                dev.riftstrata.world.wildlife.WildCreatureTraits::disperseSpectral));
        dev.riftstrata.world.facilities.ShallowSupplyStructure.register(bus);
        dev.riftstrata.world.facilities.AbandonedFarmStructure.register(bus);
        dev.riftstrata.world.facilities.WaterLiftStationStructure.register(bus);
        dev.riftstrata.world.dungeon.SunkenPalaceStructure.register(bus);
        dev.riftstrata.world.dungeon.CaveMineStructure.register(bus);
        dev.riftstrata.world.dungeon.ShallowPrisonStructure.register(bus);
        dev.riftstrata.world.CrimsonNestStructure.register(bus);
        dev.riftstrata.world.dungeon.SurfaceCorruptAltarStructure.register(bus);
        dev.riftstrata.world.dungeon.ShallowLibraryStructure.register(bus);
        dev.riftstrata.world.facilities.CoastalLighthouseStructure.register(bus);
        dev.riftstrata.world.dungeon.MicroIceTempleStructure.register(bus);
        dev.riftstrata.world.dungeon.FullIceTempleStructure.register(bus);
        dev.riftstrata.world.farrift.CollapsedPalaceStructure.register(bus);
        dev.riftstrata.world.farrift.StarlitObservatoryStructure.register(bus);
        dev.riftstrata.world.farrift.FarRiftRelay.register(bus);
        dev.riftstrata.world.farrift.SuspendedVillageStructure.register(bus);
        dev.riftstrata.world.farrift.WhaleSkeletonStructure.register(bus);
        dev.riftstrata.world.farrift.LostShipyardStructure.register(bus);
        dev.riftstrata.matriarch.MatriarchContent.register(bus);
        dev.riftstrata.boss.courtlord.CourtLordContent.register(bus);
        dev.riftstrata.wall.WallContent.register(bus);
        dev.riftstrata.boss.skywhale.SkyWhaleContent.register(bus);
        dev.riftstrata.world.riftlife.RiftLife.register(bus);
        dev.riftstrata.progression.ProgressionContent.register(bus);
        dev.riftstrata.kingslime.KingSlimeContent.register(bus);
        dev.riftstrata.brain.BrainContent.register(bus);
        DestroyerContent.register(bus);
        dev.riftstrata.wyrm.WyrmContent.register(bus);
        dev.riftstrata.moon.MoonContent.register(bus);
        dev.riftstrata.world.badlands.BadlandsProductionTown.register(bus);
        dev.riftstrata.world.lostvillage.LostVillageProductionStructure.register(bus);
        dev.riftstrata.world.lostvillage.LostVillageProductionPiece.register(bus);
        dev.riftstrata.world.reshape.NativeCorruptionRifts.register(bus);
        dev.riftstrata.world.badlands.BadlandsProductionPiece.register(bus);
        dev.riftstrata.world.abyss.MarineAdaptivePiece.register(bus);
        dev.riftstrata.world.abyss.LargeWreckStructure.register(bus);
        dev.riftstrata.world.abyss.MarineFreshSettlement.register(bus);
        dev.riftstrata.world.reshape.AdaptiveStockSurfaceStructure.register(bus);
        dev.riftstrata.world.reshape.AdaptiveSurfacePiece.register(bus);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(dev.riftstrata.world.reshape.AdaptiveSurfaceWitness.class);
        dev.riftstrata.world.ancient.AncientWaystationStructure.register(bus);
        dev.riftstrata.world.ancient.AncientWatchtowerStructure.register(bus);
        dev.riftstrata.world.ancient.AncientMobContent.register(bus);
        dev.riftstrata.world.CorruptionSeal.register(bus);
        dev.riftstrata.world.CrimsonLairCue.register();
        dev.riftstrata.world.underground.UndergroundEcology.register(bus);
        dev.riftstrata.world.abyss.AbyssTrench.register(bus);
        dev.riftstrata.world.abyss.AbyssEcology.register(bus);
        dev.riftstrata.world.landforms.LandformFeatures.register(bus);
        SOUNDS.register(bus);
        TYPES.register(bus);
        ITEMS.register(bus);
        bus.addListener(this::attributes);
        bus.addListener(this::creative);
    }

    private void attributes(EntityAttributeCreationEvent event) {
        for (var type : java.util.List.of(EATER, SEGMENT, SPIT)) event.put(type.get(), Eater.attributes().build());
        event.put(DEER.get(),Deerclops.attributes().build());
        event.put(SERVANT.get(),CthulhuEye.servantAttributes().build());
        event.put(EYE.get(),CthulhuEye.attributes().build());
        event.put(PUP.get(),RayPup.pupAttributes().build());
        event.put(RAY.get(),RiftRay.attributes().build());
        event.put(TYPE.get(), FroststoneGuardian.attributes().build());
    }

    private void creative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) { event.accept(DEER_EGG.get()); event.accept(EGG.get()); event.accept(RAY_EGG.get()); event.accept(EYE_EGG.get()); event.accept(WORM_EGG.get()); }
        if (event.getTabKey() == CreativeModeTabs.COMBAT) event.accept(BLADE.get());
        if (event.getTabKey() == CreativeModeTabs.FOOD_AND_DRINKS) dev.riftstrata.world.crafts.CraftFoods.accept(event::accept);
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) dev.riftstrata.world.storm.StormItems.accept(event::accept);
        if (event.getTabKey() == CreativeModeTabs.INGREDIENTS) { event.accept(EYEBALL.get()); event.accept(CORE.get()); event.accept(FIN.get()); event.accept(SCALE.get()); }
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) { event.accept(FLARE.get()); event.accept(UMBRELLA.get()); event.accept(SIGIL.get()); event.accept(LURE.get()); event.accept(LENS.get()); event.accept(IRIS.get()); event.accept(FOOD.get()); }
    }
}
