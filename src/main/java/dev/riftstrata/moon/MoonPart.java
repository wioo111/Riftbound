package dev.riftstrata.moon;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraftforge.entity.PartEntity;

/** Parts travel in their parent's spawn packet; no independent world entities are registered. */
public final class MoonPart extends PartEntity<MoonLord> {
    private final EntityDimensions dimensions;
    final int organ;
    MoonPart(MoonLord parent, int organ, float width, float height) {
        super(parent);
        this.organ = organ;
        dimensions = EntityDimensions.fixed(width, height);
        refreshDimensions();
    }
    @Override protected void defineSynchedData() {}
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
    @Override public EntityDimensions getDimensions(Pose pose) { return dimensions; }
    @Override public boolean isPickable() { return getParent().canHit(organ); }
    @Override public boolean is(Entity entity) { return entity == this || entity == getParent(); }
    @Override public boolean hurt(DamageSource source, float damage) { return getParent().hitOrgan(organ, source, damage); }
    @Override public Packet<ClientGamePacketListener> getAddEntityPacket() { throw new UnsupportedOperationException("Moon Lord parts use parent packet"); }
}
