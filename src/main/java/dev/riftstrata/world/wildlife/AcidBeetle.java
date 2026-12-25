package dev.riftstrata.world.wildlife;

import java.util.EnumSet;
import java.util.function.BiConsumer;
import dev.riftstrata.world.stealth.InvestigateSoundGoal;
import dev.riftstrata.world.stealth.SoundMemory;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.DynamicGameEventListener;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.core.animation.RawAnimation;

public final class AcidBeetle extends WildMonster {
    private static final int RUPTURE_TICKS = 14;
    private static final String RUPTURE_TAG = "WildAcidRupture";
    private int rupture;
    private Vec3 lastImmersionPosition;
    private int slitherTicks;
    public AcidBeetle(EntityType<? extends Monster> type, Level level) { super(type, level); }
    static AttributeSupplier.Builder attributes() { return basic(20, .245, 6, 11); }
    @Override protected void registerGoals() { commonGoals(true); visibleTargets(); goalSelector.addGoal(2, new Spit()); }
    @Override public void aiStep() {
        super.aiStep();
        if (!(level() instanceof ServerLevel server)) return;
        Vec3 current = position();
        double travel = lastImmersionPosition == null ? 0 : current.subtract(lastImmersionPosition).horizontalDistanceSqr();
        lastImmersionPosition = current;
        if (!isAlive() || !onGround() || isInWaterOrBubble() || travel < .0004 || travel > .3) {
            slitherTicks = 0;
            return;
        }
        if (++slitherTicks < 22) return;
        slitherTicks = 0;
        // Actual local contact only, never leaves persistent pollution or a collectible.
        if (!level().hasChunkAt(blockPosition().below()) || !level().getBlockState(blockPosition().below())
                .isFaceSturdy(level(), blockPosition().below(), net.minecraft.core.Direction.UP)) return;
        cue("slither", .48F);
        if (inCorruption() && (tickCount + getId()) % 3 == 0) {
            server.sendParticles(net.minecraft.core.particles.ParticleTypes.ASH, getX(), getY()+.12, getZ(),
                    3, .21, .08, .21, .015);
            // Non-item scale/dust flecks represent sloughed skin; no persistent world data.
            server.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.FALLING_DUST,
                    level().getBlockState(blockPosition().below())), getX(), getY()+.08,
                    getZ(), 1, .12, .04, .12, .0);
        }
    }
    private boolean inCorruption() {
        return level().getBiome(blockPosition()).unwrapKey().map(key -> key.location().equals(
                new net.minecraft.resources.ResourceLocation("riftstrata", "corruption"))).orElse(false);
    }
    private void ventWarning() {
        if (!(level() instanceof ServerLevel server)) return;
        cue("vent", .52F);
        server.sendParticles(net.minecraft.core.particles.ParticleTypes.SNEEZE, getX(),getY()+.47,getZ(),
                5,.21,.12,.21,.016);
    }
    @Override public void die(DamageSource source) {
        boolean firstDeath = !dead;
        super.die(source);
        if (!firstDeath || !dead) return;
        if (!level().isClientSide && deathTime == 0 && rupture == 0) { rupture = RUPTURE_TICKS; cue("alert", .75F); ventWarning(); }
    }
    @Override protected void tickDeath() {
        if (!level().isClientSide && rupture > 0 && --rupture == 0) acid(position(), 2.05, 4);
        super.tickDeath();
    }
    // Only an explicitly accepted, still-pending death burst may survive a chunk
    // unload or world restart. Vanilla persists Health and DeathTime, but those
    // alone do not prove Forge accepted die(); legacy or canceled deaths must not arm it.
    static int pendingRupture(boolean dying, int age, int remaining) {
        return dying && age >= 0 && age < RUPTURE_TICKS
                && remaining == RUPTURE_TICKS - age ? remaining : 0;
    }
    @Override public void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        int pending = pendingRupture(isDeadOrDying(), deathTime, rupture);
        if (pending > 0) tag.putInt(RUPTURE_TAG, pending);
    }
    @Override public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        rupture = tag.contains(RUPTURE_TAG, net.minecraft.nbt.Tag.TAG_INT)
                ? pendingRupture(isDeadOrDying(), deathTime, tag.getInt(RUPTURE_TAG)) : 0;
    }
    private void acid(Vec3 impact, double radius, int damage) {
        if (!(level() instanceof ServerLevel server)) return;
        server.sendParticles(net.minecraft.core.particles.ParticleTypes.SNEEZE, impact.x, impact.y + .3, impact.z,
                12, radius * .3, .2, radius * .3, .025);
        cue("action", .65F);
        var area = new net.minecraft.world.phys.AABB(impact, impact).inflate(radius, 1.1, radius);
        for (Player p : level().getEntitiesOfClass(Player.class, area, this::validPlayer))
            if (p.position().distanceToSqr(impact) <= radius * radius && hasLineOfSight(p)
                    && splashVisible(server,impact.add(0,.3,0),p))
                p.hurt(damageSources().mobAttack(this), damage);
    }
    // Preserve the attacker LOS and radius, but the actual impact particles must
    // also have a real collider-free route to the player's body. No remote reads.
    private boolean splashVisible(ServerLevel server,Vec3 from,Player player) {
        Vec3 to=player.getBoundingBox().getCenter();
        var lo=net.minecraft.core.BlockPos.containing(Math.min(from.x,to.x),Math.min(from.y,to.y),Math.min(from.z,to.z));
        var hi=net.minecraft.core.BlockPos.containing(Math.max(from.x,to.x),Math.max(from.y,to.y),Math.max(from.z,to.z));
        if(server.isOutsideBuildHeight(lo)||server.isOutsideBuildHeight(hi)
                ||!server.getWorldBorder().isWithinBounds(lo)||!server.getWorldBorder().isWithinBounds(hi)
                ||!server.hasChunksAt(lo.offset(-1,0,-1),hi.offset(1,0,1)))return false;
        return server.clip(new net.minecraft.world.level.ClipContext(from,to,
                net.minecraft.world.level.ClipContext.Block.COLLIDER,
                net.minecraft.world.level.ClipContext.Fluid.NONE,this)).getType()==net.minecraft.world.phys.HitResult.Type.MISS;
    }
    private final class Spit extends Goal {
        private long ready, spitAt, detourAt;
        private Vec3 predicted;
        Spit() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() { return getTarget() != null && getTarget().isAlive(); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() {
            LivingEntity t = getTarget(); if (t == null) return;
            getLookControl().setLookAt(t, 28, 28);
            long now = level().getGameTime();
            if (predicted != null) {
                if (now >= spitAt) {
                    Vec3 from = getEyePosition();
                    // The old prediction is local (7m range + 1.5m lead). A displaced
                    // attacker cannot cast an old beam through unknown or distant chunks.
                    var lower = net.minecraft.core.BlockPos.containing(Math.min(from.x,predicted.x),
                            Math.min(from.y,predicted.y),Math.min(from.z,predicted.z));
                    var upper = net.minecraft.core.BlockPos.containing(Math.max(from.x,predicted.x),
                            Math.max(from.y,predicted.y),Math.max(from.z,predicted.z));
                    if(from.distanceToSqr(predicted)>100 || level().isOutsideBuildHeight(lower)
                            ||level().isOutsideBuildHeight(upper)||!level().hasChunksAt(lower,upper)){
                        predicted=null;ready=now+52;return;
                    }
                    var hit = level().clip(new net.minecraft.world.level.ClipContext(from, predicted,
                            net.minecraft.world.level.ClipContext.Block.COLLIDER,
                            net.minecraft.world.level.ClipContext.Fluid.NONE, AcidBeetle.this));
                    Vec3 end = hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? predicted : hit.getLocation();
                    if (level() instanceof ServerLevel server) {
                        for (int i = 1; i <= 10; i++) {
                            Vec3 point = from.lerp(end, i / 10.0);
                            server.sendParticles(net.minecraft.core.particles.ParticleTypes.ITEM_SLIME,
                                    point.x, point.y, point.z, 1, 0, 0, 0, 0);
                        }
                    }
                    if (hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS) acid(end, 1.7, (int)getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE));
                    predicted = null; ready = now + 52;
                }
                return;
            }
            if (distanceToSqr(t) > 7 * 7 || !hasLineOfSight(t)) {
                if ((tickCount + getId()) % 9 == 0) {
                    double speed = inCorruption() ? .88 : 1;
                    if (!getNavigation().moveTo(t, speed) && getNavigation().isDone() && now >= detourAt) {
                        detourAt = now + 40;
                        tryDetour(t, speed);
                    }
                }
            } else if (now >= ready) {
                getNavigation().stop();
                Vec3 lead = t.getDeltaMovement().multiply(1, 0, 1).scale(7);
                if (lead.lengthSqr() > 2.25) lead = lead.normalize().scale(1.5);
                predicted = t.position().add(lead).add(0, .55, 0);
                spitAt = now + 16; cue("alert", .7F); ventWarning(); triggerAnim("body", "attack");
            }
        }
        private void tryDetour(LivingEntity target, double speed) {
            // A failed direct path gets at most two short, normally navigated side steps.
            // Do not shrink the hitbox, enter unloaded space or force a stuck body forward.
            var origin = blockPosition();
            Vec3 to = target.position().subtract(position());
            int dx = Math.abs(to.x) > Math.abs(to.z) ? 0 : 1;
            int dz = dx == 0 ? 1 : 0;
            for (int sign : new int[]{1,-1}) {
                var next = origin.offset(dx*sign*2, 0, dz*sign*2);
                if (!level().hasChunkAt(next) || !level().hasChunkAt(next.below())
                        || !level().getBlockState(next.below()).isFaceSturdy(level(), next.below(),
                            net.minecraft.core.Direction.UP)) continue;
                var clearance = getBoundingBox().move(Vec3.atBottomCenterOf(next).subtract(position()));
                if (!level().hasChunksAt(net.minecraft.core.BlockPos.containing(clearance.minX,clearance.minY,clearance.minZ),
                        net.minecraft.core.BlockPos.containing(clearance.maxX,clearance.maxY,clearance.maxZ))
                        || !level().noCollision(AcidBeetle.this, clearance)
                        || level().containsAnyLiquid(clearance)) continue;
                var path = getNavigation().createPath(next, 0);
                if (path != null && path.canReach() && path.getNodeCount() <= 8) {
                    boolean loaded=true;
                    for(int i=0;i<path.getNodeCount();i++)if(!level().hasChunkAt(path.getNode(i).asBlockPos())){loaded=false;break;}
                    if(!loaded)continue;
                    getNavigation().moveTo(path, speed);
                    return;
                }
            }
        }
        @Override public void stop() { predicted = null; getNavigation().stop(); }
    }
}
