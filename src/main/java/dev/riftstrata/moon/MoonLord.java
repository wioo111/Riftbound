package dev.riftstrata.moon;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import net.minecraftforge.entity.PartEntity;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.*;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class MoonLord extends Monster implements GeoEntity, dev.riftstrata.Arrival.Summoned {
    private int entrance;
    @Override public void handleEntityEvent(byte event) {
        if (event == dev.riftstrata.Arrival.FLASH) dev.riftstrata.Riftstrata.ENTER_MOON.show(this);
        else if (event == dev.riftstrata.Arrival.PREPARE) dev.riftstrata.Arrival.conceal(this);
        else super.handleEntityEvent(event);
    }

    @Override public void beginArrival() { entrance=dev.riftstrata.Arrival.prepare(this); }

    private static final EntityDataAccessor<Integer> OPEN = SynchedEntityData.defineId(MoonLord.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> BROKEN = SynchedEntityData.defineId(MoonLord.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> GRACE = SynchedEntityData.defineId(MoonLord.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(MoonLord.class, EntityDataSerializers.INT);
    private static final String[] CLIPS = {"idle", "beam", "left_volley", "right_volley", "tongue", "recovery", "core", "death"};
    private static final int IDLE = 0, BEAM = 1, LEFT = 2, RIGHT = 3, TONGUE = 4, RECOVERY = 5, CORE = 6, DEATH = 7;
    private final MoonPart[] parts = {
        new MoonPart(this, MoonAnatomy.FOREHEAD, 1.07f, 1.02f),
        new MoonPart(this, MoonAnatomy.LEFT, .98f, .95f),
        new MoonPart(this, MoonAnatomy.RIGHT, .98f, .95f),
        new MoonPart(this, MoonAnatomy.CORE, 1.25f, 1.2f)
    };
    private final float[] organHp = {MoonAnatomy.maximum(0), MoonAnatomy.maximum(1), MoonAnatomy.maximum(2)};
    private final long[] lastHit = {-40, -40, -40};
    private final UUID[] trueEyeIds = new UUID[3];
    private final Set<UUID> beamVictims = new HashSet<>();
    private final Set<DamageSource> explosions = Collections.newSetFromMap(new IdentityHashMap<>());
    private final ServerBossEvent bar = new ServerBossEvent(getDisplayName(), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_10);
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private int age, nextAttack, noTargetTicks;
    private long explosionTime = Long.MIN_VALUE;
    private Vec3 locked = Vec3.ZERO;
    private UUID owner, tongueVictim;
    private boolean deathHandled;

    public MoonLord(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        setNoGravity(true);
        setId(ENTITY_COUNTER.getAndAdd(parts.length + 1) + 1);
        xpReward = 100;
        setPersistenceRequired();
    }
    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 170).add(Attributes.MOVEMENT_SPEED, 0)
            .add(Attributes.FOLLOW_RANGE, 44).add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }
    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(OPEN, 0);
        entityData.define(BROKEN, 0);
        entityData.define(GRACE, 0);
        entityData.define(ACTION, IDLE);
    }
    @Override public void setId(int id) {
        super.setId(id);
        if (parts != null) for (int i = 0; i < parts.length; i++) parts[i].setId(id + i + 1);
    }
    @Override public boolean isMultipartEntity() { return true; }
    @Override public PartEntity<?>[] getParts() { return parts; }
    @Override public boolean isPickable() { return false; }
    @Override public boolean isPushable() { return false; }
    @Override public void push(Entity other) {}
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public boolean hurt(DamageSource source, float amount) { return false; }
    public int opened() { return entityData.get(OPEN); }
    public int broken() { return entityData.get(BROKEN); }
    public int action() { return entityData.get(ACTION); }
    public boolean canHit(int organ) { return isAlive() && MoonAnatomy.vulnerable(organ, opened(), broken(), entityData.get(GRACE)); }
    public void setOwner(UUID uuid) { owner = uuid; }
    boolean hitOrgan(int organ, DamageSource source, float damage) {
        if (!(level() instanceof ServerLevel world) || !canHit(organ) || damage <= 0 || !Float.isFinite(damage)
            || source.getEntity() == this || source.getEntity() instanceof MoonTrueEye) return false;
        long now = world.getGameTime();
        if (organ != MoonAnatomy.CORE && now - lastHit[organ] < 6) return false;
        if (source.is(DamageTypeTags.IS_EXPLOSION)) {
            if (now != explosionTime) { explosions.clear(); explosionTime = now; }
            if (!explosions.add(source)) return false;
        }
        if (organ == MoonAnatomy.CORE) return super.hurt(source, damage);
        lastHit[organ] = now;
        float before = organHp[organ];
        organHp[organ] = MoonAnatomy.damage(before, damage);
        if (organHp[organ] < before)
            dev.riftstrata.world.crafts.CraftCollections.recordContribution(this, source);
        world.sendParticles(ParticleTypes.END_ROD, parts[organ].getX(), parts[organ].getY() + .4, parts[organ].getZ(), 7, .22, .2, .22, .04);
        if (organHp[organ] == 0) {
            entityData.set(BROKEN, MoonAnatomy.broken(organHp));
            activateEye(world, organ);
            playSound(SoundEvents.ENDERMAN_SCREAM, 1.1f, .72f);
            if (broken() == MoonAnatomy.ALL) {
                entityData.set(GRACE, MoonAnatomy.CORE_GRACE);
                begin(RECOVERY, 0);
            } else if ((action() == BEAM && organ == 0) || (action() == LEFT && organ == 1) || (action() == RIGHT && organ == 2)) {
                begin(RECOVERY, 0);
            }
        }
        return true;
    }
    private void activateEye(ServerLevel world, int organ) {
        if (trueEyeIds[organ] != null) return;
        MoonTrueEye eye = MoonContent.TRUE_EYE.get().create(world);
        if (eye == null) return;
        eye.configure(getUUID(), organ, blockPosition());
        Vec3 position = parts[organ].position();
        eye.moveTo(position.x, position.y + .25, position.z, getYRot(), 0);
        if (world.addFreshEntity(eye)) trueEyeIds[organ] = eye.getUUID();
    }
    void placeParts() {
        float yaw = (float)Math.toRadians(-getYRot());
        place(0, new Vec3(0, 3.10, .48).yRot(yaw));
        place(1, new Vec3(1.82, 1.18, .70).yRot(yaw));
        place(2, new Vec3(-1.82, 1.18, .70).yRot(yaw));
        place(3, new Vec3(0, 1.0, .64).yRot(yaw));
    }
    private void place(int i, Vec3 offset) {
        MoonPart p = parts[i];
        p.setPos(getX() + offset.x, getY() + offset.y, getZ() + offset.z);
    }
    private Vec3 organCenter(int part) { return parts[part].getBoundingBox().getCenter(); }

    @Override public void tick() {
        setDeltaMovement(Vec3.ZERO);
        super.tick();
        setDeltaMovement(Vec3.ZERO);
        setYBodyRot(getYRot());
        placeParts();
        if (!(level() instanceof ServerLevel world) || !isAlive()) return;
        if (entrance!=0) {
            entrance=dev.riftstrata.Riftstrata.ENTER_MOON.advance(this,entrance);
            return;
        }
        float current = getHealth();
        for (float hp : organHp) current += hp;
        bar.setProgress(current / (getMaxHealth() + MoonAnatomy.maximum(0) + MoonAnatomy.maximum(1) + MoonAnatomy.maximum(2)));
        for (int i = 0; i < 3; i++) if ((broken() & MoonAnatomy.bit(i)) != 0 && trueEyeIds[i] == null) activateEye(world, i);
        Player player = world.getNearestPlayer(getX(), getY(), getZ(), 40, p -> p instanceof Player pl && !pl.isCreative() && !pl.isSpectator() && pl.isAlive());
        if (player == null) {
            if (noTargetTicks++ == 0) begin(RECOVERY, 0);
            return;
        }
        noTargetTicks = 0;
        if (entityData.get(GRACE) > 0) entityData.set(GRACE, entityData.get(GRACE) - 1);
        age++;
        switch (action()) {
            case IDLE -> { if (age >= 42) choose(player); }
            case BEAM -> runBeam(world, player);
            case LEFT, RIGHT -> runVolley(world, player, action() == LEFT ? 1 : 2);
            case TONGUE -> runTongue(world, player);
            case RECOVERY -> {
                if (age >= 55) {
                    if (broken() == MoonAnatomy.ALL) begin(CORE, 0);
                    else choose(player);
                }
            }
            case CORE -> {
                if (age == 24) { locked = player.getEyePosition(); warn(world, organCenter(3), locked, 14); }
                if (age == 36) strike(world, organCenter(3), locked, 13, 6, false);
                if (age >= 82) begin(CORE, 0);
            }
            default -> { }
        }
    }
    private void choose(Player player) {
        // The arena-facing yaw is fixed after summon, keeping the melee platforms and art aligned.
        for (int attempts = 0; attempts < 4; attempts++) {
            int attack = 1 + nextAttack++ % 4;
            if (attack == TONGUE || (broken() & MoonAnatomy.bit(attack - 1)) == 0) {
                begin(attack, attack == TONGUE ? 7 : MoonAnatomy.bit(attack - 1));
                locked = player.getEyePosition();
                return;
            }
        }
    }
    private void begin(int action, int open) {
        entityData.set(ACTION, action);
        entityData.set(OPEN, action == RECOVERY ? 7 : open);
        age = 0;
        tongueVictim = null;
        beamVictims.clear();
    }
    private void runBeam(ServerLevel world, Player target) {
        Vec3 origin = organCenter(0);
        if (age <= 32 && age % 4 == 0) {
            if (age <= 20) locked = target.getEyePosition();
            warn(world, origin, locked, 23);
        }
        if (age == 16) playSound(SoundEvents.BEACON_ACTIVATE, 1, 1.4f);
        if (age >= 34 && age <= 62 && age % 2 == 0) {
            double sweep = Math.toRadians(-25 + (age - 34) * 50.0 / 28.0);
            strike(world, origin, origin.add(locked.subtract(origin).yRot((float)sweep)), 23, 10, true);
        }
        if (age >= 72) begin(RECOVERY, 0);
    }
    private void runVolley(ServerLevel world, Player target, int hand) {
        Vec3 origin = organCenter(hand);
        if (age == 10) locked = target.getEyePosition();
        if (age >= 10 && age <= 26 && age % 4 == 2) warn(world, origin, locked, 18);
        if (age == 30 || age == 37 || age == 44) {
            if (age == 30) playSound(SoundEvents.ARROW_SHOOT, 1.1f, .7f);
            if (origin.distanceToSqr(locked) < 25 * 25 && loaded(world, new AABB(origin, locked).inflate(1))) {
                Vec3 direction = locked.subtract(origin).normalize().yRot((age - 37) * .009f);
                Arrow arrow = new Arrow(world, this);
                Vec3 spawn = origin.add(direction.scale(.55));
                arrow.setPos(spawn.x, spawn.y, spawn.z);
                arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
                arrow.setBaseDamage(2.8);
                arrow.shoot(direction.x, direction.y + .04, direction.z, 1.05f, 0);
                world.addFreshEntity(arrow);
            }
        }
        if (age >= 53) begin(RECOVERY, 0);
    }
    private void runTongue(ServerLevel world, Player target) {
        Vec3 origin = position().add(0, 2.5, 0);
        if (age <= 20 && age % 4 == 0) { locked = target.getEyePosition(); warn(world, origin, locked, 14); }
        if (age == 24) {
            Player victim = strike(world, origin, locked, 14, 3, false);
            if (victim != null) tongueVictim = victim.getUUID();
        }
        if (tongueVictim != null && age >= 26 && age <= 42) {
            Player victim = world.getPlayerByUUID(tongueVictim);
            if (victim == null || !victim.isAlive() || victim.getEyePosition().distanceToSqr(origin) > 13 * 13
                || !unobstructed(world, origin, victim.getEyePosition())) {
                tongueVictim = null;
            } else {
                if (age % 4 == 0) warn(world, origin, victim.getEyePosition(), 14);
                if (age == 42) {
                    for (int i = 0; i < 3; i++) if (organHp[i] > 0 && organHp[i] < MoonAnatomy.maximum(i)) {
                        organHp[i] = Math.min(MoonAnatomy.maximum(i), organHp[i] + 7);
                        world.sendParticles(ParticleTypes.HAPPY_VILLAGER, parts[i].getX(), parts[i].getY() + .5, parts[i].getZ(), 6, .3, .3, .3, 0);
                        break;
                    }
                }
            }
        }
        if (age >= 55) begin(RECOVERY, 0);
    }
    static boolean loaded(ServerLevel world, AABB box) {
        if (box.minY < world.getMinBuildHeight() || box.maxY >= world.getMaxBuildHeight()) return false;
        return world.hasChunksAt(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ));
    }
    private boolean unobstructed(ServerLevel world, Vec3 a, Vec3 b) {
        return loaded(world, new AABB(a, b)) && world.clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
    }
    private Vec3 segment(ServerLevel world, Vec3 origin, Vec3 aimed, int range) {
        Vec3 end = origin.add(aimed.subtract(origin).normalize().scale(range));
        if (!loaded(world, new AABB(origin, end).inflate(.4))) return origin;
        return world.clip(new ClipContext(origin, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getLocation();
    }
    private void warn(ServerLevel world, Vec3 origin, Vec3 aimed, int range) {
        Vec3 end = segment(world, origin, aimed, range);
        line(world, origin, end, false);
    }
    private void line(ServerLevel world, Vec3 from, Vec3 end, boolean active) {
        double distance = from.distanceTo(end);
        int samples = Math.min(27, (int)(distance / (active ? .72 : 1.4)));
        for (int i = 1; i <= samples; i++) {
            Vec3 pos = from.lerp(end, i / (double)samples);
            world.sendParticles(active ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.END_ROD, pos.x, pos.y, pos.z, 1, 0, 0, 0, 0);
        }
    }
    private Player strike(ServerLevel world, Vec3 origin, Vec3 aimed, int range, float damage, boolean sweeping) {
        Vec3 end = segment(world, origin, aimed, range);
        if (end.distanceToSqr(origin) < .04) return null;
        line(world, origin, end, true);
        Player first = null;
        for (Player player : world.getEntitiesOfClass(Player.class, new AABB(origin, end).inflate(1), p -> !p.isCreative() && !p.isSpectator() && p.isAlive())) {
            if (player.getBoundingBox().inflate(.17).clip(origin, end).isPresent() && (!sweeping || beamVictims.add(player.getUUID()))) {
                if (player.hurt(damageSources().mobAttack(this), damage) && first == null) first = player;
            }
        }
        return first;
    }
    boolean authorizesEye(MoonTrueEye eye, int organ) {
        return isAlive() && MoonAnatomy.brokenEyeSlot(organ, broken()) && eye.getUUID().equals(trueEyeIds[organ]);
    }
    boolean eyeOpportunity(int organ) {
        // Never start a warning whose strike could overlap the core pulse at tick 36.
        boolean safeWindow = action() == RECOVERY || (action() == CORE && (age < 16 || age > 42));
        return safeWindow && (tickCount + organ * 47) % 143 == 0;
    }

    @Override public void startSeenByPlayer(ServerPlayer player) { super.startSeenByPlayer(player); bar.addPlayer(player); }
    @Override public void stopSeenByPlayer(ServerPlayer player) { super.stopSeenByPlayer(player); bar.removePlayer(player); }
    @Override public void die(DamageSource source) {
        if (deathHandled) return;
        super.die(source);
        // Forge may cancel LivingDeathEvent, even when the original blow was lethal.
        // Vanilla only enters DYING after that event commits.
        if (getPose() != net.minecraft.world.entity.Pose.DYING) return;
        deathHandled = true;
        begin(DEATH, 0);
        bar.setProgress(0);
        if (level() instanceof ServerLevel world)
            for (UUID id : trueEyeIds)
                if (id != null && world.getEntity(id) instanceof MoonTrueEye eye) eye.discard();
    }
    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (deathHandled) tag.putBoolean("MoonDeathCommitted", true);
        for (int i = 0; i < 3; i++) {
            tag.putFloat("OrganHp" + i, organHp[i]);
            if (trueEyeIds[i] != null) tag.putUUID("TrueEye" + i, trueEyeIds[i]);
        }
        tag.putInt("CoreGrace", entityData.get(GRACE));
        tag.putInt("AttackOrder", nextAttack % 4);
        if (owner != null) tag.putUUID("Summoner", owner);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        for (int i = 0; i < 3; i++) {
            if (tag.contains("OrganHp" + i, 99)) organHp[i] = MoonAnatomy.sanitize(i, tag.getFloat("OrganHp" + i));
            trueEyeIds[i] = tag.hasUUID("TrueEye" + i) ? tag.getUUID("TrueEye" + i) : null;
        }
        owner = tag.hasUUID("Summoner") ? tag.getUUID("Summoner") : null;
        entityData.set(BROKEN, MoonAnatomy.broken(organHp));
        entityData.set(GRACE, broken() == MoonAnatomy.ALL ? Math.max(0, Math.min(MoonAnatomy.CORE_GRACE, tag.getInt("CoreGrace"))) : 0);
        nextAttack = Math.floorMod(tag.getInt("AttackOrder"), 4);
        // Vanilla persists Health and DeathTime, neither proves that Forge accepted death.
        // Legacy saves lack an explicit receipt; never reconstruct an irreversible latch from them.
        deathHandled = isDeadOrDying() && tag.getBoolean("MoonDeathCommitted");
        begin(deathHandled ? DEATH : RECOVERY, 0);
        if (deathHandled) bar.setProgress(0);
        bar.setName(getDisplayName());
    }
    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "attack", 3, state -> {
            String clip = "animation.moon_lord." + CLIPS[action()];
            return state.setAndContinue(action() == DEATH ? RawAnimation.begin().thenPlayAndHold(clip) : RawAnimation.begin().thenLoop(clip));
        }));
        controllers.add(dev.riftstrata.Riftstrata.ENTER_MOON.controller(this));
    }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}
