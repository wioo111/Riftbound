package dev.riftstrata.world.relics;

import dev.riftstrata.world.relics.WildRelics.Relic;
import java.lang.StackWalker.Option;
import java.util.WeakHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingBreatheEvent;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHealEvent;
import net.minecraftforge.event.entity.living.LivingEquipmentChangeEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.LivingKnockBackEvent;
import net.minecraftforge.event.entity.living.MobEffectEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public final class RelicEvents {
    private static final WeakHashMap<ServerPlayer, Active> ACTIVE = new WeakHashMap<>();
    private static final String WATCH_READY = "riftstrataRelicWatchReady";
    private static final String ROSARY_READY = "riftstrataRelicRosaryReady";
    // Preserve ownership only for an effect actually supplied by this relic.
    private static final String VISION_OWNER = "riftstrataRelicVision";
    private static final StackWalker STACK = StackWalker.getInstance(Option.RETAIN_CLASS_REFERENCE);
    private static final AttributeModifier HASTE = new AttributeModifier(WildRelics.modifierId("watch.speed"),
        "Riftstrata watch speed", .32, AttributeModifier.Operation.MULTIPLY_TOTAL);
    private static final AttributeModifier FRAILTY = new AttributeModifier(WildRelics.modifierId("watch.weakness"),
        "Riftstrata watch weakness", -.25, AttributeModifier.Operation.MULTIPLY_TOTAL);

    private static final class Active {
        Relic relic;
        MobEffectInstance vision;
        boolean applyingVision;
    }

    private RelicEvents() {}

    // The primary world's monotonic clock keeps cooldowns independent of time-of-day and dimension.
    private static long clock(ServerPlayer player) { return player.server.overworld().getGameTime(); }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
        var relic = WildRelics.equipped(player);
        var state = ACTIVE.get(player);
        if (state != null && state.relic != relic) clear(player);
        if (relic == null) return;
        state = ACTIVE.computeIfAbsent(player, p -> new Active());
        state.relic = relic;
        long now = clock(player);
        switch (relic) {
            case MINERS_LAMP -> {
                // Observe darkness at the player's eyes and cap the search to the immediate cave.
                if (player.tickCount % 20 == 0 && !player.serverLevel().canSeeSky(player.blockPosition())) {
                    if (state.vision == null || state.vision.getDuration() < 220)
                        vision(player, state, MobEffects.NIGHT_VISION, 260);
                    var pos = player.blockPosition();
                    player.serverLevel().sendParticles(player, ParticleTypes.WAX_ON, false,
                        pos.getX() + .5, pos.getY() + .14, pos.getZ() + .5, 2, .14, .015, .14, 0);
                    // Brighter spark one block toward world north: a local bearing cue, not a block/waypoint.
                    player.serverLevel().sendParticles(player, ParticleTypes.END_ROD, false,
                        player.getX(), player.getY() + .65, player.getZ() - 1.0, 1, 0, 0, 0, 0);
                    for (var mob : player.serverLevel().getEntitiesOfClass(Mob.class,
                        player.getBoundingBox().inflate(9, 4, 9), mob -> mob.isAlive()
                            && mob.getTarget() == null && mob.getType().is(WildRelics.LIGHT_SENSITIVE))) {
                        if (mob.distanceToSqr(player) <= 81 && mob.hasLineOfSight(player)
                            && mob.canAttack(player)) {
                            mob.setTarget(player);
                            break;
                        }
                    }
                }
            }
            case BLIND_EYE -> {
                if (player.isCrouching() && player.tickCount % 40 == 0) {
                    vision(player, state, MobEffects.BLINDNESS, 26);
                    int shown = 0;
                    for (var mob : player.serverLevel().getEntitiesOfClass(Mob.class,
                        player.getBoundingBox().inflate(10, 5, 10), mob -> mob instanceof Enemy
                            && mob.isAlive() && mob.getDeltaMovement().horizontalDistanceSqr() >= .003
                            && mob.distanceToSqr(player) <= 100 && player.hasLineOfSight(mob))) {
                        player.serverLevel().sendParticles(player, ParticleTypes.SOUL, false,
                            mob.getX(), mob.getY(.72), mob.getZ(), 6, .22, .15, .22, .01);
                        if (++shown == 6) break;
                    }
                }
            }
            case DROWNED_HEART -> {
                if (player.tickCount % 20 == 0 && !player.isInWater()) player.causeFoodExhaustion(.15f);
            }
            case ASH_POCKET_WATCH -> {
                var save = player.getPersistentData().getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG);
                long ready = save.getLong(WATCH_READY);
                if (!player.isCreative() && RelicRules.watchTriggers(player.getHealth(), player.getMaxHealth(), now, ready)) {
                    ready = now + RelicRules.WATCH_COOLDOWN;
                    save.putLong(WATCH_READY, ready);
                    player.getPersistentData().put(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG, save);
                }
                int remaining = RelicRules.watchRemaining(now, ready);
                var item = player.getOffhandItem().getItem();
                if (remaining > 0 && !player.getCooldowns().isOnCooldown(item))
                    player.getCooldowns().addCooldown(item, remaining);
                var phase = RelicRules.watchPhase(remaining);
                pass(player, Attributes.MOVEMENT_SPEED, HASTE, phase == RelicRules.WatchPhase.HASTE);
                pass(player, Attributes.ATTACK_DAMAGE, FRAILTY, phase == RelicRules.WatchPhase.WEAKNESS);
            }
            case STAR_FRAGMENT -> {
                // Clamp once when equipment is applied; raising the cap on removal never heals.
                if (player.getHealth() > player.getMaxHealth()) player.setHealth(Math.max(1, player.getMaxHealth()));
            }
            default -> {}
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void breathe(LivingBreatheEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
            || WildRelics.equipped(player) != Relic.DROWNED_HEART || event.canBreathe()
            || !player.isEyeInFluid(FluidTags.WATER)) return;
        var breath = RelicRules.drownedBreath(player.tickCount,
            player.isCrouching() && !player.isSwimming(), player.getFoodData().getFoodLevel());
        if (breath == RelicRules.Breath.DEFAULT) return;
        event.setCanBreathe(true);
        event.setCanRefillAir(breath == RelicRules.Breath.RESTORE);
        event.setRefillAirAmount(breath == RelicRules.Breath.RESTORE ? 1 : 0);
        if (player.tickCount % 20 == 0 && player.isCrouching() && !player.isSwimming()
            && player.getFoodData().getFoodLevel() >= RelicRules.MIN_RECOVERY_FOOD)
            player.causeFoodExhaustion(.32f);
    }

    @SubscribeEvent
    public static void hurt(LivingHurtEvent event) {
        if (event.getEntity().level().isClientSide) return;
        var victim = event.getEntity();
        var source = event.getSource();
        float factor = 1;
        if (source.getEntity() instanceof ServerPlayer attacker) {
            var relic = WildRelics.equipped(attacker);
            if (relic == Relic.HUNTER_FINGER) {
                if (melee(source, attacker)) factor *= .85f;
                else if (source.is(DamageTypeTags.IS_PROJECTILE) && source.getDirectEntity() instanceof Projectile projectile) {
                    var box = victim.getBoundingBox();
                    Vec3 start = projectile.position();
                    var hit = box.clip(start, start.add(projectile.getDeltaMovement()));
                    double hitY = box.contains(start) ? start.y : hit.map(v -> v.y).orElse(-Double.MAX_VALUE);
                    if (hitY >= box.minY + box.getYsize() * 2 / 3) factor *= 1.25f;
                }
            } else if (relic == Relic.OLD_KING_SEAL) {
                if (victim.getType().is(WildRelics.BOSSES)) factor *= 1.20f;
                else if (victim instanceof Enemy) factor *= .85f;
            }
        }
        if (victim instanceof ServerPlayer wearer && WildRelics.hasHollowMask(wearer)
            && source.getEntity() instanceof Enemy enemy && enemy instanceof Mob mob
            && !mob.getType().is(WildRelics.SPIRITS)) factor *= 1.15f;
        if (factor != 1) event.setAmount(event.getAmount() * factor);
    }

    @SubscribeEvent
    public static void knockback(LivingKnockBackEvent event) {
        if (event.getEntity() instanceof ServerPlayer player
            && WildRelics.equipped(player) == Relic.RIFT_FEATHERBONE) event.setStrength(event.getStrength() * 1.25f);
    }

    @SubscribeEvent
    public static void target(LivingChangeTargetEvent event) {
        if (!(event.getNewTarget() instanceof ServerPlayer player) || !WildRelics.hasHollowMask(player)
            || !(event.getEntity() instanceof Mob mob) || !mob.getType().is(WildRelics.SPIRITS)
            || mob.getTarget() == player || mob.getLastHurtByMob() == player) return;
        double range = mob.getAttributeValue(Attributes.FOLLOW_RANGE) * .55;
        if (mob.distanceToSqr(player) > range * range) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void death(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer wearer) clear(wearer);
        if (!(event.getEntity() instanceof Enemy) || !(event.getSource().getEntity() instanceof ServerPlayer killer)
            || WildRelics.equipped(killer) != Relic.BLOOD_ROSARY || !melee(event.getSource(), killer)
            || killer.getHealth() >= killer.getMaxHealth()) return;
        var save = killer.getPersistentData().getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG);
        long now = clock(killer);
        if (now < save.getLong(ROSARY_READY)) return;
        save.putLong(ROSARY_READY, now + 100);
        killer.getPersistentData().put(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG, save);
        killer.heal(2);
    }

    @SubscribeEvent
    public static void heal(LivingHealEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || WildRelics.equipped(player) != Relic.BLOOD_ROSARY)
            return;
        // Forge's heal event has no cause. FoodData is the vanilla hunger/regeneration caller;
        // class identity avoids mapped method names and leaves regeneration potions, beacons and instant heals alone.
        if (STACK.walk(frames -> frames.limit(10).anyMatch(frame -> frame.getDeclaringClass() == FoodData.class)))
            event.setAmount(event.getAmount() * .5f);
    }

    private static boolean melee(DamageSource source, ServerPlayer attacker) {
        return source.getDirectEntity() == attacker && source.is(DamageTypes.PLAYER_ATTACK);
    }

    private static void pass(ServerPlayer player, net.minecraft.world.entity.ai.attributes.Attribute attr,
                             AttributeModifier modifier, boolean on) {
        var instance = player.getAttribute(attr);
        if (instance == null) return;
        if (on && !instance.hasModifier(modifier)) instance.addTransientModifier(modifier);
        if (!on && instance.hasModifier(modifier)) instance.removeModifier(modifier);
    }

    private static void vision(ServerPlayer player, Active state, MobEffect type, int ticks) {
        var current = player.getEffect(type);
        if (current != null && current != state.vision) return;
        // Refresh in place; prevent flicker from removing and re-adding on every pulse.
        var effect = new MobEffectInstance(type, ticks, 0, true, false, false);
        state.applyingVision = true;
        try {
            if (player.addEffect(effect)) {
                var applied = player.getEffect(type);
                if (applied == effect || (current != null && applied == current)) {
                    state.vision = applied;
                    player.getPersistentData().putByte(VISION_OWNER, (byte) (type == MobEffects.NIGHT_VISION ? 1 : 2));
                }
            }
        } finally { state.applyingVision = false; }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void favorExternalEffect(MobEffectEvent.Applicable event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var state = ACTIVE.get(player);
        if (state != null && !state.applyingVision && state.vision != null
            && event.getEffectInstance().getEffect() == state.vision.getEffect()) {
            clearVision(player, state); // A real potion/other source has priority even if its duration is shorter.
        }
    }

    private static void clearVision(ServerPlayer player, Active state) {
        var vision = state.vision;
        state.vision = null;
        player.getPersistentData().remove(VISION_OWNER);
        if (vision != null && player.getEffect(vision.getEffect()) == vision) player.removeEffect(vision.getEffect());
    }

    private static void clear(ServerPlayer player) {
        var state = ACTIVE.remove(player);
        if (state == null) return;
        clearVision(player, state);
        pass(player, Attributes.MOVEMENT_SPEED, HASTE, false);
        pass(player, Attributes.ATTACK_DAMAGE, FRAILTY, false);
    }

    @SubscribeEvent public static void equipment(LivingEquipmentChangeEvent event) {
        if (event.getSlot() == EquipmentSlot.OFFHAND && event.getEntity() instanceof ServerPlayer player
            && event.getFrom().getItem() != event.getTo().getItem()) clear(player);
    }

    // A live save can retain a temporary relic effect while ACTIVE only exists in RAM.
    // Consume the saved ownership on login; real and unmarked effects retain their normal duration.
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var data = player.getPersistentData();
        byte owner = data.getByte(VISION_OWNER);
        data.remove(VISION_OWNER);
        MobEffect type = owner == 1 ? MobEffects.NIGHT_VISION : owner == 2 ? MobEffects.BLINDNESS : null;
        if (type == null) return;
        var vision = player.getEffect(type);
        int max = owner == 1 ? 260 : 26;
        if (vision != null && vision.isAmbient() && !vision.isVisible() && !vision.showIcon()
            && vision.getAmplifier() == 0 && vision.getDuration() > 0 && vision.getDuration() <= max)
            player.removeEffect(type);
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) clear(player);
    }

    @SubscribeEvent public static void changeLevel(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) clear(player);
    }
}
