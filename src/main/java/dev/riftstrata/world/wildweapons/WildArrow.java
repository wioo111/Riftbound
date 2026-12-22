package dev.riftstrata.world.wildweapons;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

public final class WildArrow extends AbstractArrow {
    enum Kind { RINGING, SILVERLIGHT, PIERCING }
    private static final EntityDataAccessor<Byte> KIND = SynchedEntityData.defineId(WildArrow.class, EntityDataSerializers.BYTE);
    private boolean rang;
    private boolean dispenserShot;

    WildArrow(EntityType<? extends WildArrow> type, Level level) { super(type, level); }
    WildArrow(Level level, LivingEntity owner, Kind kind) {
        super(WildWeapons.ARROW.get(), owner, level);
        entityData.set(KIND, (byte) kind.ordinal());
    }
    static WildArrow dispensed(ServerLevel level, Vec3 at, Kind kind) {
        var shot = new WildArrow(WildWeapons.ARROW.get(), level);
        shot.setPos(at.x, at.y, at.z);
        shot.entityData.set(KIND, (byte) kind.ordinal());
        shot.pickup = Pickup.ALLOWED;
        shot.dispenserShot = true;
        return shot;
    }
    boolean isDispenserShot() { return dispenserShot && getOwner() == null; }
    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(KIND, (byte) 0);
    }
    public boolean isSilverlight() { return kind() == Kind.SILVERLIGHT; }
    Kind kind() {
        int value = entityData.get(KIND);
        return value == 1 ? Kind.SILVERLIGHT : value == 2 ? Kind.PIERCING : Kind.RINGING;
    }
    @Override protected ItemStack getPickupItem() {
        return new ItemStack(switch (kind()) {
            case SILVERLIGHT -> WildWeapons.SILVERLIGHT.get();
            case PIERCING -> WildWeapons.ARMOR_PIERCING.get();
            case RINGING -> WildWeapons.RINGING.get();
        });
    }
    @Override protected void onHitBlock(BlockHitResult hit) {
        super.onHitBlock(hit);
        ring(hit.getLocation());
    }
    @Override protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        ring(hit.getLocation());
    }
    private void ring(Vec3 pos) {
        if (!(level() instanceof ServerLevel server) || rang || kind() != Kind.RINGING) return;
        rang = true;
        server.playSound(null, pos.x, pos.y, pos.z, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.HOSTILE, .9f, 1.4f);
        server.sendParticles(ParticleTypes.NOTE, pos.x, pos.y, pos.z, 4, .18, .16, .18, .05);
        WildWeaponCombat.lure(server, pos, this);
    }
    @Override public Packet<ClientGamePacketListener> getAddEntityPacket() { return NetworkHooks.getEntitySpawningPacket(this); }
    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putByte("Kind", entityData.get(KIND));
        tag.putBoolean("Rang", rang);
        tag.putBoolean("DispenserShot", dispenserShot);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(KIND, tag.getByte("Kind"));
        rang = tag.getBoolean("Rang");
        dispenserShot = tag.getBoolean("DispenserShot");
    }
}
