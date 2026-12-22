package dev.riftstrata.world.relics;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import dev.riftstrata.Riftstrata;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Registrations and offhand-only, vanilla attribute modifiers. */
public final class WildRelics {
    enum Relic {
        BLIND_EYE("blind_eye"),
        ASH_POCKET_WATCH("ash_pocket_watch"),
        HUNTER_FINGER("hunter_finger"),
        SILENT_COPPER_BELL("silent_copper_bell"),
        DROWNED_HEART("drowned_heart"),
        RIFT_FEATHERBONE("rift_featherbone"),
        BLOOD_ROSARY("blood_rosary"),
        OLD_KING_SEAL("old_king_seal"),
        MINERS_LAMP("miners_lamp"),
        STAR_FRAGMENT("star_fragment"),
        IRON_COFFIN_NAIL("iron_coffin_nail"),
        HOLLOW_MASK("hollow_mask");

        final String id;
        Relic(String id) { this.id = id; }
    }

    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, Riftstrata.ID);
    private static final Map<Relic, RegistryObject<Item>> REGISTERED = new EnumMap<>(Relic.class);
    static final TagKey<EntityType<?>> BOSSES = entityTag("relic_bosses");
    static final TagKey<EntityType<?>> SPIRITS = entityTag("relic_spirits");
    static final TagKey<EntityType<?>> LIGHT_SENSITIVE = entityTag("relic_light_sensitive");

    static {
        for (Relic relic : Relic.values())
            REGISTERED.put(relic, ITEMS.register(relic.id, () -> new RelicItem(relic)));
    }

    private WildRelics() {}

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener(WildRelics::creative);
        MinecraftForge.EVENT_BUS.register(RelicEvents.class);
    }

    private static void creative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.COMBAT)
            REGISTERED.values().forEach(item -> event.accept(item.get()));
    }

    private static TagKey<EntityType<?>> entityTag(String id) {
        return TagKey.create(Registries.ENTITY_TYPE, new ResourceLocation(Riftstrata.ID, id));
    }

    static Relic equipped(LivingEntity wearer) {
        return wearer instanceof Player player && !player.isSpectator() && player.isAlive()
            && player.getOffhandItem().getItem() instanceof RelicItem item ? item.relic : null;
    }

    public static float movementNoiseMultiplier(LivingEntity wearer) {
        return equipped(wearer) == Relic.SILENT_COPPER_BELL ? .5f : 1;
    }

    public static boolean hasMinerLamp(LivingEntity wearer) {
        return equipped(wearer) == Relic.MINERS_LAMP;
    }

    public static boolean hasHollowMask(LivingEntity wearer) {
        return equipped(wearer) == Relic.HOLLOW_MASK;
    }

    public static float manaRegenerationMultiplier(Player wearer) {
        return equipped(wearer) == Relic.STAR_FRAGMENT ? 1.35f : 1;
    }

    static UUID modifierId(String trait) {
        return UUID.nameUUIDFromBytes(("riftstrata.relic." + trait).getBytes(StandardCharsets.UTF_8));
    }

    static final class RelicItem extends Item {
        private final Relic relic;
        RelicItem(Relic relic) {
            super(new Properties().rarity(Rarity.RARE).stacksTo(1));
            this.relic = relic;
        }

        @Override public Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot) {
            if (slot != EquipmentSlot.OFFHAND) return super.getDefaultAttributeModifiers(slot);
            var attrs = ImmutableMultimap.<Attribute, AttributeModifier>builder();
            switch (relic) {
                case SILENT_COPPER_BELL -> add(attrs, Attributes.MOVEMENT_SPEED, -.15, false);
                case RIFT_FEATHERBONE -> add(attrs, ForgeMod.ENTITY_GRAVITY.get(), -.35, false);
                case STAR_FRAGMENT -> add(attrs, Attributes.MAX_HEALTH, -.20, false);
                case IRON_COFFIN_NAIL -> {
                    add(attrs, Attributes.ARMOR, 3, true);
                    add(attrs, Attributes.KNOCKBACK_RESISTANCE, .20, true);
                    add(attrs, Attributes.ATTACK_SPEED, -.18, false);
                }
                default -> { return super.getDefaultAttributeModifiers(slot); }
            }
            return attrs.build();
        }

        private void add(ImmutableMultimap.Builder<Attribute, AttributeModifier> attrs, Attribute attr, double amount, boolean flat) {
            attrs.put(attr, new AttributeModifier(modifierId(relic.id + "." + attr.getDescriptionId()),
                "Riftstrata " + relic.id, amount, flat ? AttributeModifier.Operation.ADDITION : AttributeModifier.Operation.MULTIPLY_TOTAL));
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
            String key = getDescriptionId();
            tooltip.add(Component.translatable(key + ".benefit").withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.translatable(key + ".cost").withStyle(ChatFormatting.DARK_RED));
        }
    }
}
