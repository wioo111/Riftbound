package dev.riftstrata.world.wildweapons;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import dev.riftstrata.world.crafts.rites.CovenantItems;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

public final class WildBottle extends ThrowableItemProjectile {
    WildBottle(EntityType<? extends WildBottle> type, Level level) { super(type, level); }
    WildBottle(Level level, LivingEntity owner, ItemStack stack) {
        super(WildWeapons.BOTTLE.get(), owner, level);
        setItem(stack);
    }
    static WildBottle dispensed(ServerLevel level, Vec3 at, ItemStack stack) {
        var shot = new WildBottle(WildWeapons.BOTTLE.get(), level);
        shot.setPos(at.x, at.y, at.z);
        shot.setItem(stack);
        return shot;
    }
    public static boolean throwFrom(Level level,Player player,ItemStack stack,float pitch){
        if(level.isClientSide()||stack.isEmpty()||player.getCooldowns().isOnCooldown(stack.getItem()))return false;
        var bottle=new WildBottle(level,player,stack);
        bottle.shootFromRotation(player,player.getXRot(),player.getYRot(),-12f,.75f,1f);
        if(!level.addFreshEntity(bottle))return false;
        boolean corrosion=stack.is(WildWeapons.CORROSION.get());
        player.getCooldowns().addCooldown(stack.getItem(),corrosion?36:28);
        if(!player.getAbilities().instabuild)stack.shrink(1);
        level.playSound(null,player.blockPosition(),SoundEvents.SPLASH_POTION_THROW,SoundSource.PLAYERS,.65f,pitch);
        return true;
    }
    @Override protected Item getDefaultItem() { return WildWeapons.HOLY_SALT.get(); }
    @Override protected float getGravity() { return .05f; }
    @Override public Packet<ClientGamePacketListener> getAddEntityPacket() { return NetworkHooks.getEntitySpawningPacket(this); }
    @Override protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (!(level() instanceof ServerLevel server) || isRemoved()) return;
        var pos = hit.getLocation();
        boolean corrosion = getItem().is(WildWeapons.CORROSION.get());
        boolean frost=CovenantItems.FROST_BOTTLE.isPresent()&&getItem().is(CovenantItems.FROST_BOTTLE.get());
        var origin = hit instanceof net.minecraft.world.phys.BlockHitResult block
            ? pos.add(Vec3.atLowerCornerOf(block.getDirection().getNormal()).scale(.10)) : pos;
        var area = new net.minecraft.world.phys.AABB(origin, origin).inflate(2.5);
        for (Mob target : server.getEntitiesOfClass(Mob.class, area, WildWeaponCombat::eligible)) {
            var center = target.getBoundingBox().getCenter();
            if (center.distanceToSqr(origin) > 6.25 || target == getOwner()
                || (getOwner() != null && target.isAlliedTo(getOwner()))
                || server.clip(new ClipContext(origin, center, ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE, this)).getType() != HitResult.Type.MISS) continue;
            if(frost)target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,60,0),getOwner());
            else if (corrosion) {
                if (target.getArmorValue() > 0)
                    target.addEffect(new MobEffectInstance(WildWeapons.ARMOR_CORROSION.get(), 100), getOwner());
            } else if (WildWeaponCombat.spectral(target)) {
                WildWeaponCombat.revealSpirit(target);
                target.setTarget(null);
                var away = target.position().subtract(origin).multiply(1, 0, 1).normalize();
                if (away.lengthSqr() < 1e-6) away = getDeltaMovement().multiply(1, 0, 1).normalize();
                target.push(away.x * .6, .22, away.z * .6);
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 45, 1), getOwner());
            }
        }
        server.sendParticles(frost?ParticleTypes.SNOWFLAKE:corrosion?ParticleTypes.SNEEZE:ParticleTypes.END_ROD, pos.x, pos.y, pos.z,
            18, .5, .32, .5, .07);
        server.playSound(null, pos.x, pos.y, pos.z, SoundEvents.SPLASH_POTION_BREAK, SoundSource.PLAYERS, .8f, corrosion ? .8f : 1.3f);
        discard();
    }
    @Override public void tick() {
        if (!level().isClientSide() && tickCount > 100) { discard(); return; }
        super.tick();
    }
}
