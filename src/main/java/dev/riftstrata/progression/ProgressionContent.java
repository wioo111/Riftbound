package dev.riftstrata.progression;

import com.mojang.serialization.Codec;
import dev.riftstrata.Riftstrata;
import dev.riftstrata.HintedItem;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentCategory;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.village.WandererTradesEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ProgressionContent {
    private static final String ID = Riftstrata.ID;
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ID);
    private static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(ForgeRegistries.FEATURES, ID);
    private static final DeferredRegister<Codec<? extends IGlobalLootModifier>> LOOT =
        DeferredRegister.create(ForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, ID);
    private static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(ForgeRegistries.MOB_EFFECTS, ID);
    private static final DeferredRegister<Potion> POTIONS = DeferredRegister.create(ForgeRegistries.POTIONS, ID);
    private static final DeferredRegister<Enchantment> ENCHANTMENTS = DeferredRegister.create(ForgeRegistries.ENCHANTMENTS, ID);

    public static final RegistryObject<Block> LIFE_BLOCK = BLOCKS.register("life_crystal_block",
        () -> new LifeCrystalBlock(BlockBehaviour.Properties.of().noOcclusion().strength(2, 3)
            .requiresCorrectToolForDrops().sound(SoundType.AMETHYST_CLUSTER).lightLevel(state -> 5)));
    public static final RegistryObject<Item> LIFE_BLOCK_ITEM = ITEMS.register("life_crystal_block",
        () -> new BlockItem(LIFE_BLOCK.get(), new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final RegistryObject<Item> LIFE_CRYSTAL = ITEMS.register("life_crystal", () -> new CrystalItem(true));
    public static final RegistryObject<Item> MANA_CRYSTAL = ITEMS.register("mana_crystal", () -> new CrystalItem(false));
    public static final RegistryObject<Item> FALLEN_STAR = ITEMS.register("fallen_star", () -> new HintedItem(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final RegistryObject<Item> AMETHYST_STAFF = staff("amethyst_staff", SpellItem.Spell.AMETHYST);
    public static final RegistryObject<Item> STARLIGHT_STAFF = staff("starlight_staff", SpellItem.Spell.STARLIGHT);
    public static final RegistryObject<Item> RAY_WING = staff("rift_wing", SpellItem.Spell.WING);
    public static final RegistryObject<Item> WATCHER = staff("iris_focus", SpellItem.Spell.IRIS);
    public static final RegistryObject<Item> AMETHYST_BOLT_ITEM = ITEMS.register("amethyst_bolt",
        () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> STARLIGHT_BOLT_ITEM = ITEMS.register("starlight_bolt",
        () -> new Item(new Item.Properties()));

    public static final RegistryObject<EntityType<FallingStar>> STAR_ENTITY = ENTITIES.register("falling_star",
        () -> EntityType.Builder.<FallingStar>of(FallingStar::new, MobCategory.MISC).sized(.65f, .65f)
            .clientTrackingRange(8).updateInterval(2).build(ID + ":falling_star"));
    public static final RegistryObject<EntityType<MagicBolt>> BOLT = ENTITIES.register("magic_bolt",
        () -> EntityType.Builder.<MagicBolt>of(MagicBolt::new, MobCategory.MISC).sized(.28f, .28f)
            .clientTrackingRange(8).updateInterval(2).build(ID + ":magic_bolt"));
    static final RegistryObject<Feature<?>> CRYSTAL_FEATURE = FEATURES.register("life_crystal",
        () -> new LifeCrystalBlock.CaveFeature(NoneFeatureConfiguration.CODEC));
    static final RegistryObject<Codec<? extends IGlobalLootModifier>> CRYSTAL_LOOT =
        LOOT.register("life_crystal", () -> CrystalLoot.CODEC);

    static final RegistryObject<MobEffect> RESTORATION = EFFECTS.register("mana_restoration",
        () -> new MagicBrewing.Effect(MagicBrewing.Kind.RESTORE, 0x426bfa));
    static final RegistryObject<MobEffect> SICKNESS = EFFECTS.register("mana_sickness",
        () -> new MagicBrewing.Effect(MagicBrewing.Kind.SICKNESS, 0x64557b));
    static final RegistryObject<MobEffect> REGENERATION = EFFECTS.register("mana_regeneration",
        () -> new MagicBrewing.Effect(MagicBrewing.Kind.REGEN, 0x68bce2));
    static final RegistryObject<MobEffect> EXPANSION = EFFECTS.register("mana_expansion",
        () -> new MagicBrewing.Effect(MagicBrewing.Kind.EXPANSION, 0x8e83eb));

    private static final EnchantmentCategory CASTING = EnchantmentCategory.create("riftstrata_casting",
        item -> item instanceof SpellItem || item instanceof dev.riftstrata.Rimeblade || item instanceof dev.riftstrata.wyrm.AbyssalFocus
            || dev.riftstrata.world.wildweapons.WildWeapons.isUtilityStaff(item)
            || dev.riftstrata.DestroyerContent.isPrismLance(item));
    private static final EnchantmentCategory MAGIC_DAMAGE = EnchantmentCategory.create("riftstrata_magic_damage",
        item -> item instanceof dev.riftstrata.Rimeblade || item instanceof SpellItem spell && spell.damages()
            || dev.riftstrata.DestroyerContent.isPrismLance(item));
    private static final EnchantmentCategory MAGIC_BOLT = EnchantmentCategory.create("riftstrata_magic_bolt",
        item -> item instanceof SpellItem spell && spell.damages());

    static final RegistryObject<Enchantment> EFFICIENCY = enchant("mana_efficiency", CASTING, 3, Enchantment.Rarity.UNCOMMON, EquipmentSlot.MAINHAND);
    static final RegistryObject<Enchantment> ECHO = enchant("mana_echo", CASTING, 3, Enchantment.Rarity.RARE, EquipmentSlot.MAINHAND);
    static final RegistryObject<Enchantment> POWER = enchant("mana_power", MAGIC_DAMAGE, 5, Enchantment.Rarity.UNCOMMON, EquipmentSlot.MAINHAND);
    static final RegistryObject<Enchantment> LEECH = enchant("mana_leech", MAGIC_BOLT, 3, Enchantment.Rarity.VERY_RARE, EquipmentSlot.MAINHAND);
    static final RegistryObject<Enchantment> CAPACITY = enchant("mana_capacity", EnchantmentCategory.ARMOR, 3, Enchantment.Rarity.RARE,
        EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);

    private ProgressionContent() {}

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
        FEATURES.register(bus);
        LOOT.register(bus);
        EFFECTS.register(bus);
        POTIONS.register(bus);
        ENCHANTMENTS.register(bus);
        MagicBrewing.registerPotions(POTIONS);
        bus.addListener(PlayerProgression::register);
        bus.addListener(ProgressionContent::commonSetup);
        bus.addListener(ProgressionContent::creative);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(ProgressionContent::trades);
    }

    private static void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            ProgressionNetwork.register();
            MagicBrewing.registerRecipes();
        });
    }

    private static RegistryObject<Item> staff(String name, SpellItem.Spell spell) {
        return ITEMS.register(name, () -> new SpellItem(spell));
    }

    private static RegistryObject<Enchantment> enchant(String name, EnchantmentCategory category, int max,
                                                        Enchantment.Rarity rarity, EquipmentSlot... slots) {
        return ENCHANTMENTS.register(name, () -> new Enchantment(rarity, category, slots) {
            @Override public int getMaxLevel() { return max; }
            @Override public int getMinCost(int level) { return 8 + 7 * (level - 1); }
            @Override public int getMaxCost(int level) { return getMinCost(level) + 22; }
            @Override protected boolean checkCompatibility(Enchantment other) {
                return super.checkCompatibility(other)
                    && (this != POWER.get() || other != LEECH.get())
                    && (this != LEECH.get() || other != POWER.get());
            }
        });
    }

    private static void creative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.NATURAL_BLOCKS) event.accept(LIFE_BLOCK_ITEM.get());
        if (event.getTabKey() == CreativeModeTabs.INGREDIENTS) event.accept(FALLEN_STAR.get());
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(LIFE_CRYSTAL.get());
            event.accept(MANA_CRYSTAL.get());
            event.accept(RAY_WING.get());
            event.accept(WATCHER.get());
        }
        if (event.getTabKey() == CreativeModeTabs.COMBAT) {
            event.accept(AMETHYST_STAFF.get());
            event.accept(STARLIGHT_STAFF.get());
        }
    }

    private static void trades(WandererTradesEvent event) {
        event.getRareTrades().add((trader, random) -> new MerchantOffer(new ItemStack(Items.EMERALD, 8),
            new ItemStack(Items.GOLDEN_APPLE), new ItemStack(LIFE_CRYSTAL.get()), 1, 1, 0));
    }

    public static boolean isMagicItem(ItemStack stack) {
        return stack.getItem() instanceof SpellItem || stack.getItem() instanceof dev.riftstrata.wyrm.AbyssalFocus || stack.is(Riftstrata.BLADE.get());
    }

    public static float spellDamage(net.minecraft.world.entity.player.Player player, ItemStack item, float damage) {
        float power = damage + .7f * net.minecraft.world.item.enchantment.EnchantmentHelper.getItemEnchantmentLevel(POWER.get(), item);
        var sickness = player.getEffect(SICKNESS.get());
        return sickness == null ? power : power * (1 - .25f * Math.min(1, sickness.getDuration() / 100f));
    }
}
