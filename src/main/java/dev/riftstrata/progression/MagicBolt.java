package dev.riftstrata.progression;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

public final class MagicBolt extends ThrowableItemProjectile {
    private float damage;
    private int leech, age;

    MagicBolt(EntityType<? extends MagicBolt> type, Level level) { super(type, level); }

    MagicBolt(Level level, ServerPlayer owner, boolean star, float damage, int leech) {
        super(ProgressionContent.BOLT.get(), owner, level);
        this.damage = damage;
        this.leech = leech;
        if (star) setItem(new ItemStack(ProgressionContent.STARLIGHT_BOLT_ITEM.get()));
    }

    private boolean star() { return getItem().is(ProgressionContent.STARLIGHT_BOLT_ITEM.get()); }
    @Override protected Item getDefaultItem() { return ProgressionContent.AMETHYST_BOLT_ITEM.get(); }
    @Override protected float getGravity() { return star() ? .005f : .018f; }
    @Override public Packet<ClientGamePacketListener> getAddEntityPacket() { return NetworkHooks.getEntitySpawningPacket(this); }

    @Override
    public void tick() {
        if (level() instanceof ServerLevel server) {
            boolean expired = ++age > (star() ? 27 : 22);
            if (getOwner() == null || !server.hasChunkAt(BlockPos.containing(position().add(getDeltaMovement())))) {
                discard();
                return;
            }
            if (expired) {
                if (server.hasChunkAt(blockPosition())) SpellPresentation.quietEnd(server, position(), star());
                discard();
                return;
            }
        }
        Vec3 before = position();
        super.tick();
        if (level().isClientSide() && !isRemoved() && tickCount > 1 && tickCount % 2 == 0)
            SpellPresentation.trail(this, before, star());
    }

    @Override
    protected void onHit(HitResult hit) {
        if (!(level() instanceof ServerLevel server) || isRemoved()) return;
        if (getOwner() instanceof ServerPlayer caster && caster.isAlive() && caster.level() == server) {
            var source = damageSources().thrown(this, caster);
            if (hit instanceof EntityHitResult organHit && organHit.getEntity() instanceof dev.riftstrata.moon.MoonPart organ) {
                // A single direct hit; splash and mana leech do not bypass the multipart gate.
                organ.hurt(source, damage);
            } else if (hit instanceof EntityHitResult entityHit && entityHit.getEntity() instanceof LivingEntity target && target != caster) {
                float health = target.getHealth();
                float absorption = target.getAbsorptionAmount();
                boolean accepted = target.hurt(source, damage);
                if (accepted && target.getHealth() < health && target instanceof Enemy
                    && target.getType() != dev.riftstrata.Riftstrata.PUP.get() && target.getType() != dev.riftstrata.Riftstrata.SERVANT.get()
                    && !(target instanceof net.minecraft.world.entity.OwnableEntity)
                    && !target.getTags().contains("riftstrata_no_mana_leech"))
                    PlayerProgression.leech(caster, leech);
                if (star()) {
                    // A collision flash below is neutral; only a real loss gives the star its bright hit cue.
                    if (accepted && (target.getHealth() < health || target.getAbsorptionAmount() < absorption))
                        starDamageCue(server, hit.getLocation());
                    server.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(1.65),
                            next -> next instanceof Enemy && next != target && next != caster && next.isAlive()
                                && next.distanceToSqr(target) <= 2.7225 && target.hasLineOfSight(next))
                        .stream().limit(3).forEach(next -> {
                            float nextHealth = next.getHealth();
                            float nextAbsorption = next.getAbsorptionAmount();
                            if (next.hurt(source, damage * .45f) && (next.getHealth() < nextHealth
                                || next.getAbsorptionAmount() < nextAbsorption))
                                starDamageCue(server, next.position().add(0, next.getBbHeight() * .5, 0));
                        });
                }
            }
        }
        var pos = hit.getLocation();
        var impactSound = SoundEvents.AMETHYST_BLOCK_HIT;
        if (hit instanceof BlockHitResult wall) {
            BoltSurfaceContact.emit(server, pos, wall.getDirection(), star());
            var struck = wall.getBlockPos();
            var surface = server.getBlockState(struck);
            if (!surface.isAir()) impactSound = surface.getSoundType(server,struck,this).getHitSound();
        } else {
            server.sendParticles(star() ? ParticleTypes.END_ROD : ParticleTypes.WITCH, pos.x, pos.y, pos.z,
                star() ? 22 : 10, .22, .22, .22, .05);
        }
        server.playSound(null, pos.x, pos.y, pos.z, impactSound, getSoundSource(), .7f, star() ? 1.55f : .95f);
        discard();
    }

    private static void starDamageCue(ServerLevel server, Vec3 pos) {
        server.sendParticles(ParticleTypes.CRIT, pos.x, pos.y, pos.z, 5, .15, .15, .15, .05);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putFloat("Damage", damage);
        tag.putInt("Leech", leech);
        tag.putInt("Age", age);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        damage = tag.getFloat("Damage");
        leech = tag.getInt("Leech");
        age = tag.getInt("Age");
    }
}
