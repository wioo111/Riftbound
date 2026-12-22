package dev.riftstrata.progression;

import dev.riftstrata.Riftstrata;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.common.capabilities.*;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Riftstrata.ID)
public final class PlayerProgression implements ICapabilitySerializable<CompoundTag> {
    public static final int LIFE_LIMIT = 10;
    public static final int MANA_LIMIT = 9;
    private static final int UNIT = 20;
    private static final Capability<PlayerProgression> CAP = CapabilityManager.get(new CapabilityToken<>() {});
    private static final UUID LIFE_MODIFIER = UUID.fromString("46628ecc-ba90-46dd-99bf-628137f115ce");

    private LazyOptional<PlayerProgression> capability = LazyOptional.of(() -> this);
    private int lifeCrystals;
    private int manaCrystals;
    private float mana = UNIT;
    private int delay;
    private int lastLeech;
    boolean wingReady;
    private ProgressionNetwork.View sent;
    private double lastX, lastZ;

    public static int getLifeCrystalCount(Player player) { return data(player).lifeCrystals; }
    public static int getManaCrystalCount(Player player) { return data(player).manaCrystals; }
    public static float getMana(Player player) { return Math.min(data(player).mana, getMaxMana(player)); }
    public static float getManaRatio(Player player) { return getMana(player) / getMaxMana(player); }

    public static int getMaxMana(Player player) {
        int maximum = baseMana(getManaCrystalCount(player));
        for (ItemStack armor : player.getArmorSlots())
            maximum += 10 * EnchantmentHelper.getItemEnchantmentLevel(ProgressionContent.CAPACITY.get(), armor);
        var expansion = player.getEffect(ProgressionContent.EXPANSION.get());
        return maximum + (expansion == null ? 0 : 40 * (expansion.getAmplifier() + 1));
    }

    private static int baseMana(int crystals) { return UNIT * (1 + crystals); }

    public static boolean canConsumeMana(Player player, int amount) {
        return amount > 0 && !player.isSpectator() && (player.isCreative() || getMana(player) >= amount);
    }

    public static boolean tryConsumeMana(ServerPlayer player, int amount) {
        if (amount <= 0 || player.isSpectator()) return false;
        boolean creative = player.isCreative();
        float available = creative ? 0 : getMana(player);
        if (!creative && available < amount) {
            int shortage = Mth.ceil(amount - available);
            player.displayClientMessage(Component.translatable("riftstrata.progression.insufficient", shortage), true);
            return false;
        }
        var data = data(player);
        if (!creative) data.mana = available - amount;
        data.delay = Math.max(data.delay, 40);
        data.sync(player);
        return true;
    }

    public static void restoreMana(ServerPlayer player, float amount) {
        if (!Float.isFinite(amount) || amount <= 0) return;
        var data = data(player);
        data.mana = Math.min(getMaxMana(player), data.mana + amount);
        data.sync(player);
    }

    static boolean spendForCast(ServerPlayer player, ItemStack item, int baseCost) {
        int delayBeforeCast = data(player).delay;
        if (!tryConsumeMana(player, castCost(item, baseCost))) return false;
        int echo = EnchantmentHelper.getItemEnchantmentLevel(ProgressionContent.ECHO.get(), item);
        data(player).delay = Math.max(delayBeforeCast, Math.max(16, 40 - 6 * echo));
        return true;
    }

    public static int castCost(ItemStack item, int baseCost) {
        int efficiency = EnchantmentHelper.getItemEnchantmentLevel(ProgressionContent.EFFICIENCY.get(), item);
        return Math.max(1, (baseCost * Math.max(50, 100 - 10 * efficiency) + 99) / 100);
    }

    public static boolean cast(ServerPlayer player, ItemStack item, int baseCost, int cooldown) {
        if (player.getCooldowns().isOnCooldown(item.getItem()) || !spendForCast(player, item, baseCost)) return false;
        player.getCooldowns().addCooldown(item.getItem(), cooldown);
        return true;
    }

    static boolean wingReady(ServerPlayer player) { return data(player).wingReady; }
    static void useWing(ServerPlayer player) { data(player).wingReady = false; }

    static void leech(ServerPlayer player, int level) {
        var data = data(player);
        if (level > 0 && player.tickCount >= data.lastLeech) {
            data.lastLeech = player.tickCount + 40;
            restoreMana(player, level);
        }
    }

    static boolean grow(ServerPlayer player, boolean life) {
        var data = data(player);
        if (life) {
            if (data.lifeCrystals >= LIFE_LIMIT) return false;
            data.lifeCrystals++;
            data.applyLife(player);
            player.heal(2);
        } else {
            if (data.manaCrystals >= MANA_LIMIT) return false;
            data.manaCrystals++;
            data.mana = Math.min(getMaxMana(player), data.mana + UNIT);
        }
        data.sync(player);
        String id = life ? "life_crystal" : "mana_crystal";
        var advancement = player.server.getAdvancements().getAdvancement(new ResourceLocation(Riftstrata.ID, id + "_used"));
        if (advancement != null) player.getAdvancements().award(advancement, "used");
        return true;
    }

    private void applyLife(ServerPlayer player) {
        var attribute = player.getAttribute(Attributes.MAX_HEALTH);
        double amount = 2 * lifeCrystals;
        var existing = attribute.getModifier(LIFE_MODIFIER);
        if (existing != null && existing.getAmount() == amount) return;
        attribute.removeModifier(LIFE_MODIFIER);
        // Persist this derived modifier in vanilla Attributes so health loads at its correct cap.
        if (amount > 0) attribute.addPermanentModifier(
            new AttributeModifier(LIFE_MODIFIER, "Riftstrata life crystals", amount, AttributeModifier.Operation.ADDITION));
    }

    private static PlayerProgression data(Player player) {
        return player.getCapability(CAP).orElseThrow(() -> new IllegalStateException("Missing Riftstrata player progression"));
    }

    static void register(RegisterCapabilitiesEvent event) { event.register(PlayerProgression.class); }

    @SubscribeEvent
    public static void attach(AttachCapabilitiesEvent<Entity> event) {
        if (!(event.getObject() instanceof Player)) return;
        var data = new PlayerProgression();
        event.addCapability(new ResourceLocation(Riftstrata.ID, "player_progression"), data);
        event.addListener(() -> data.capability.invalidate());
    }

    @SubscribeEvent
    public static void clonePlayer(PlayerEvent.Clone event) {
        var old = event.getOriginal();
        old.reviveCaps();
        var from = data(old);
        var to = data(event.getEntity());
        to.lifeCrystals = from.lifeCrystals;
        to.manaCrystals = from.manaCrystals;
        to.mana = event.isWasDeath() ? baseMana(to.manaCrystals) : from.mana;
        to.delay = event.isWasDeath() ? 0 : from.delay;
        old.invalidateCaps();
        if (event.getEntity() instanceof ServerPlayer player) {
            to.applyLife(player);
            if (event.isWasDeath()) {
                to.mana = getMaxMana(player);
                player.setHealth(player.getMaxHealth());
            }
        }
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) { refresh(event.getEntity()); }
    @SubscribeEvent
    public static void respawn(PlayerEvent.PlayerRespawnEvent event) { refresh(event.getEntity()); }
    @SubscribeEvent
    public static void changeDimension(PlayerEvent.PlayerChangedDimensionEvent event) { refresh(event.getEntity()); }

    private static void refresh(Player entity) {
        if (!(entity instanceof ServerPlayer player)) return;
        var data = data(player);
        data.applyLife(player);
        data.mana = Math.min(data.mana, getMaxMana(player));
        data.lastX = player.getX();
        data.lastZ = player.getZ();
        data.sent = null;
        data.sync(player);
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)
            || !player.isAlive() || player.isSpectator()) return;
        // The End credits can leave the removed player on its connection for this tick.
        var data = player.getCapability(CAP).orElse(null);
        if (data == null) return;
        boolean stationary = Mth.square(player.getX() - data.lastX) + Mth.square(player.getZ() - data.lastZ) < .0001;
        data.lastX = player.getX();
        data.lastZ = player.getZ();
        if (player.onGround()) data.wingReady = true;
        int max = getMaxMana(player);
        data.mana = Math.min(data.mana, max);
        if (data.delay > 0) data.delay--;
        if (player.isSleeping() && player.getSleepTimer() >= 100) {
            data.mana = max;
        } else if (data.delay == 0 && !(player.isUsingItem() && ProgressionContent.isMagicItem(player.getUseItem())) && data.mana < max) {
            float rate = nominalRate(player.isSprinting(), stationary, player.isCrouching())
                * dev.riftstrata.world.relics.WildRelics.manaRegenerationMultiplier(player);
            float multiplier = hungerMultiplier(player.getFoodData().getFoodLevel());
            int goldPieces = 0;
            for (ItemStack armor : player.getArmorSlots())
                if (armor.getItem() instanceof ArmorItem piece && piece.getMaterial() == ArmorMaterials.GOLD) goldPieces++;
            var regeneration = player.getEffect(ProgressionContent.REGENERATION.get());
            if (regeneration != null) rate += (regeneration.getAmplifier() + 1) * 4;
            data.mana = Math.min(max, data.mana + rate * multiplier * (1 + goldPieces * .05f) / 20);
        }
        if (player.tickCount % 5 == 0 || (data.mana == max && data.sent != null && data.sent.mana() < max))
            data.sync(player);
    }

    static float nominalRate(boolean sprinting, boolean stationary, boolean crouching) {
        if (sprinting) return 2;
        if (!stationary) return 5;
        return crouching ? 12 : 9;
    }

    static float hungerMultiplier(int food) {
        if (food >= 18) return 1.2f;
        if (food >= 12) return 1;
        if (food >= 6) return .7f;
        return food > 0 ? .35f : 0;
    }

    private void sync(ServerPlayer player) {
        var view = new ProgressionNetwork.View(player.getId(), lifeCrystals, manaCrystals,
            (int) Math.ceil(getMana(player)), getMaxMana(player));
        if (!view.equals(sent)) {
            sent = view;
            ProgressionNetwork.send(player, view);
        }
    }

    @Override
    public <T> LazyOptional<T> getCapability(Capability<T> requested, net.minecraft.core.Direction side) {
        if (requested != CAP) return LazyOptional.empty();
        // Forge revives the dispatcher during Clone. Cached handles from the removed player stay invalid.
        if (!capability.isPresent()) capability = LazyOptional.of(() -> this);
        return CAP.orEmpty(requested, capability);
    }

    @Override
    public CompoundTag serializeNBT() {
        var tag = new CompoundTag();
        tag.putInt("lifeCrystals", lifeCrystals);
        tag.putInt("manaCrystals", manaCrystals);
        tag.putFloat("currentMana", mana);
        return tag;
    }

    @Override
    public void deserializeNBT(CompoundTag tag) {
        lifeCrystals = Mth.clamp(tag.getInt("lifeCrystals"), 0, LIFE_LIMIT);
        manaCrystals = Mth.clamp(tag.getInt("manaCrystals"), 0, MANA_LIMIT);
        float value = tag.contains("currentMana", net.minecraft.nbt.Tag.TAG_ANY_NUMERIC)
            ? tag.getFloat("currentMana") : baseMana(manaCrystals);
        mana = Float.isFinite(value) ? Math.max(0, value) : baseMana(manaCrystals);
    }
}
