package dev.riftstrata.world.wildweapons;

import dev.riftstrata.Riftstrata;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Riftstrata.ID)
public final class WildWeaponCombat {
    record Volley(Player shooter, long sequence) {}
    static final ThreadLocal<Volley> NIGHTWATCH_SHOOTER = new ThreadLocal<>();
    static final String PALE_MARK = "riftstrata:pale_hunter_shot";
    private static final String NIGHTWATCH_VOLLEY = "riftstrata:nightwatch_volley";
    private static final String VOLLEY_SEQUENCE = "riftstrata:nightwatch_volley_sequence";
    private static final String VOLLEY_CLAIMED = "riftstrata:nightwatch_volley_claimed";
    private static final String NEXT_OPENER = "riftstrata:wild_next_opener";
    private static final String SWING = "riftstrata:wild_bell_swing";
    private static final String BELL_TOUCH = "riftstrata:wild_bell_touch";
    private static final String IMPACT = "riftstrata:wild_arrow_impact";

    private WildWeaponCombat() {}

    static boolean eligible(LivingEntity target) {
        return target instanceof Enemy && target.isAlive() && !target.isInvulnerable()
            && !target.isMultipartEntity()
            && !target.getType().is(WildWeapons.NO_PERKS) && !(target instanceof net.minecraft.world.entity.OwnableEntity);
    }

    @SubscribeEvent public static void projectile(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel) || event.loadedFromDisk()) return;
        var volley = NIGHTWATCH_SHOOTER.get();
        if (event.getEntity() instanceof AbstractArrow arrow && arrow.shotFromCrossbow()
            && volley != null && arrow.getOwner() == volley.shooter()
            && !arrow.getPersistentData().contains(NIGHTWATCH_VOLLEY)) {
            arrow.setBaseDamage(arrow.getBaseDamage()+.65d);
            arrow.getPersistentData().putLong(NIGHTWATCH_VOLLEY, volley.sequence());
        }
    }

    static Volley beginVolley(Player player) {
        var persisted = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        long sequence = persisted.getLong(VOLLEY_SEQUENCE) + 1;
        persisted.putLong(VOLLEY_SEQUENCE, sequence);
        persisted.putLong(VOLLEY_CLAIMED, persisted.getLong(VOLLEY_CLAIMED) << 1);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
        return new Volley(player, sequence);
    }

    private static boolean claimVolley(ServerPlayer player, AbstractArrow arrow) {
        var persisted = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        long sequence = arrow.getPersistentData().getLong(NIGHTWATCH_VOLLEY);
        long age = persisted.getLong(VOLLEY_SEQUENCE) - sequence;
        // Keep 64 recent volleys, including still-airborne unclaimed shots. Older
        // projectiles retain vanilla damage, but cannot regain this one-shot bonus.
        if (sequence <= 0 || age < 0 || age >= Long.SIZE) return false;
        long claims = persisted.getLong(VOLLEY_CLAIMED);
        long bit = 1L << age;
        if ((claims & bit) != 0) return false;
        persisted.putLong(VOLLEY_CLAIMED, claims | bit);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
        return true;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST) public static void locateImpact(ProjectileImpactEvent event) {
        if (!(event.getProjectile() instanceof AbstractArrow arrow) || arrow.level().isClientSide()
            || !arrow.getPersistentData().getBoolean(PALE_MARK)
            || !(event.getRayTraceResult() instanceof net.minecraft.world.phys.EntityHitResult hit)) return;
        var impact = new net.minecraft.nbt.CompoundTag();
        impact.putLong("Tick", arrow.level().getGameTime());
        impact.putUUID("Target", hit.getEntity().getUUID());
        // Forge's Level-based projectile trace returns an EntityHitResult at the entity origin.
        // Recover the physical entry point from this exact flight segment and real target box.
        // A hit accepted only by vanilla's extra collision margin may deal vanilla damage, but
        // never earns a weak-point mark without crossing the target's actual body.
        var box = hit.getEntity().getBoundingBox();
        Vec3 from = arrow.position();
        Vec3 to = from.add(arrow.getDeltaMovement());
        Vec3 entry = box.contains(from) ? from : box.clip(from, to).orElse(null);
        double bodyHeight = box.maxY - box.minY;
        impact.putBoolean("Upper", entry != null && bodyHeight >= .9
            && entry.y >= box.minY + bodyHeight * .67);
        arrow.getPersistentData().put(IMPACT, impact);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST) public static void captureSwing(AttackEntityEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var data = player.getPersistentData();
        data.remove(SWING);
        data.remove(BELL_TOUCH);
        if (!player.getMainHandItem().is(WildWeapons.FUNERAL_BELL.get()) || player.getAttackStrengthScale(.5f) < .99f) return;
        var swing = new net.minecraft.nbt.CompoundTag();
        swing.putLong("Tick", player.level().getGameTime());
        swing.putUUID("Target", event.getTarget().getUUID());
        data.put(SWING, swing);
    }

    @SubscribeEvent(priority = EventPriority.LOW) public static void modifyDamage(LivingHurtEvent event) {
        LivingEntity target = event.getEntity();
        if (!(target.level() instanceof ServerLevel server) || !eligible(target) || !(event.getAmount() > 0f)) return;
        if (event.getSource().getDirectEntity() instanceof WildArrow shot && shot.isDispenserShot()) {
            event.setAmount(ammunitionDamage(shot, target, event.getAmount()));
            return;
        }
        if (!(event.getSource().getEntity() instanceof ServerPlayer player) || target.isAlliedTo(player)) return;

        float damage = event.getAmount();
        if (event.getSource().getDirectEntity() instanceof AbstractArrow arrow) {
            if (arrow.getPersistentData().getLong(NIGHTWATCH_VOLLEY) > 0 && target instanceof Mob mob
                && unaware(mob, player) && mob.getLastHurtByMob() != player
                && player.getPersistentData().getLong(NEXT_OPENER) <= server.getGameTime()
                && claimVolley(player, arrow)) {
                // The whole volley shares a bounded window; switching stacks does not refresh it.
                player.getPersistentData().putLong(NEXT_OPENER, server.getGameTime() + 60);
                damage += Math.min(3f, .35f * damage);
                cue(server, target, ParticleTypes.CRIT);
            }
            if (arrow instanceof WildArrow special) damage = ammunitionDamage(special, target, damage);
        } else if (event.getSource().is(DamageTypes.PLAYER_ATTACK) && event.getSource().getDirectEntity() == player) {
            var stack = player.getMainHandItem();
            if (stack.is(WildWeapons.GRAVEDIGGER.get()) && target.getMobType() == MobType.UNDEAD)
                damage += Math.min(2f, .30f * damage);
            else if (stack.is(WildWeapons.NAMELESS.get()) && behind(player, target))
                damage += Math.min(2f, .28f * damage);
            else if (stack.is(WildWeapons.ASH_OATH.get()) && player.getHealth() <= player.getMaxHealth() * .30f)
                damage += Math.min(2f, .25f * damage);
            else if (stack.is(WildWeapons.FUNERAL_BELL.get()) && matchesSwing(player, target)) {
                // Arm a primary hit only; vanilla sweeping hits cannot trigger another pulse.
                player.getPersistentData().put(BELL_TOUCH, player.getPersistentData().getCompound(SWING).copy());
                player.getPersistentData().remove(SWING);
            }
        }
        event.setAmount(damage);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST) public static void effectiveDamage(LivingDamageEvent event) {
        LivingEntity target = event.getEntity();
        if (!(target.level() instanceof ServerLevel server) || !eligible(target) || !(event.getAmount() > 0f)
            || !(event.getSource().getEntity() instanceof ServerPlayer player) || target.isAlliedTo(player)) return;
        if (event.getSource().getDirectEntity() instanceof AbstractArrow arrow
            && arrow.getPersistentData().getBoolean(PALE_MARK)) {
            var impact = arrow.getPersistentData().getCompound(IMPACT);
            if (!impact.hasUUID("Target") || !impact.getUUID("Target").equals(target.getUUID())
                || impact.getLong("Tick") != server.getGameTime()) return;
            if (guardExposed(target) || impact.getBoolean("Upper"))
                target.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.GLOWING, 65), player);
        } else if (event.getSource().is(DamageTypes.PLAYER_ATTACK) && event.getSource().getDirectEntity() == player) {
            var stack = player.getMainHandItem();
            if (stack.is(WildWeapons.GRAVEDIGGER.get()) && target.getMobType() == MobType.UNDEAD)
                target.knockback(.35, player.getX() - target.getX(), player.getZ() - target.getZ());
            var data = player.getPersistentData();
            var pendingBell = data.getCompound(BELL_TOUCH);
            if (stack.is(WildWeapons.FUNERAL_BELL.get()) && pendingBell.hasUUID("Target")
                && pendingBell.getUUID("Target").equals(target.getUUID())
                && pendingBell.getLong("Tick") == server.getGameTime()) {
                data.remove(BELL_TOUCH);
                if (!player.getCooldowns().isOnCooldown(stack.getItem())) {
                    player.getCooldowns().addCooldown(stack.getItem(), 70);
                    bellPulse(server, player, target);
                }
            }
        }
    }

    private static float ammunitionDamage(WildArrow special, LivingEntity target, float damage) {
        if (special.kind() == WildArrow.Kind.SILVERLIGHT && spectral(target))
            return damage + Math.min(3f, .40f * damage);
        if (special.kind() == WildArrow.Kind.PIERCING && !guardExposed(target))
            return partiallyPierce(damage, target.getArmorValue(),
                (float) target.getAttributeValue(Attributes.ARMOR_TOUGHNESS));
        return damage;
    }

    private static boolean matchesSwing(ServerPlayer player, LivingEntity target) {
        var swing = player.getPersistentData().getCompound(SWING);
        return swing.hasUUID("Target") && swing.getUUID("Target").equals(target.getUUID())
            && swing.getLong("Tick") == player.level().getGameTime();
    }

    private static boolean behind(Player player, LivingEntity target) {
        Vec3 offset = player.position().subtract(target.position()).multiply(1, 0, 1);
        Vec3 face = target.getLookAngle().multiply(1, 0, 1);
        return offset.lengthSqr() > .04 && face.lengthSqr() > .01 && face.normalize().dot(offset.normalize()) <= -.65;
    }

    static float partiallyPierce(float damage, float armor, float toughness) {
        if (!Float.isFinite(damage) || !(damage > 0f) || !(armor > 0f)) return damage;
        float ordinary = CombatRules.getDamageAfterAbsorb(damage, armor, toughness);
        float desired = ordinary + .25f * (damage - ordinary);
        float low = damage, high = Math.min(damage * 1.40f, damage + 4f);
        for (int step = 0; step < 8; step++) {
            float middle = (low + high) * .5f;
            if (CombatRules.getDamageAfterAbsorb(middle, armor, toughness) <= desired) low = middle;
            else high = middle;
        }
        return low;
    }

    private static void bellPulse(ServerLevel server, ServerPlayer player, LivingEntity target) {
        for (Mob mob : server.getEntitiesOfClass(Mob.class, target.getBoundingBox().inflate(2.7), m ->
                eligible(m) && m.distanceToSqr(target) <= 7.29 && !m.isAlliedTo(player) && target.hasLineOfSight(m))
            .stream().limit(6).toList()) {
            Vec3 direction = mob.position().subtract(player.position());
            mob.knockback(.52, -direction.x, -direction.z);
        }
        Vec3 pos = target.position().add(0, .45, 0);
        server.playSound(null, pos.x, pos.y, pos.z, SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, .9f, .78f);
        server.sendParticles(ParticleTypes.CLOUD, pos.x, pos.y, pos.z, 12, .65, .2, .65, .04);
        lure(server, pos, player);
    }

    private static boolean unaware(Mob target, Player player) {
        if (target.getTarget() != null) return false;
        // The trait has authority over its own entity set; stock mobs retain vanilla targeting.
        var type = net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES.getKey(target.getType());
        return WildWeapons.integration == null || type == null || !target.getType().is(WildWeapons.AWARENESS_TRAITS)
            || WildWeapons.integration.unaware().test(target, player);
    }

    private static boolean guardExposed(LivingEntity target) {
        return WildWeapons.integration != null && WildWeapons.integration.exposed().test(target);
    }

    static boolean spectral(LivingEntity target) {
        return target.getType().is(WildWeapons.SPIRITS)
            || (WildWeapons.integration != null && WildWeapons.integration.spectral().test(target));
    }

    static void revealSpirit(LivingEntity target) {
        if (WildWeapons.integration != null) WildWeapons.integration.disperse().accept(target, 75);
    }

    static void lure(ServerLevel level, Vec3 pos, Entity source) {
        if (WildWeapons.integration != null) WildWeapons.integration.lure().emit(level, pos, source);
        // The normal arrow collision already emits PROJECTILE_LAND at its impact.
        else if (!(source instanceof AbstractArrow)) level.gameEvent(GameEvent.PROJECTILE_LAND, pos, GameEvent.Context.of(source));
    }

    private static void cue(ServerLevel level, LivingEntity target, net.minecraft.core.particles.SimpleParticleType particle) {
        level.sendParticles(particle, target.getX(), target.getY() + target.getBbHeight() * .55, target.getZ(),
            7, .15, .17, .15, .07);
    }
}
