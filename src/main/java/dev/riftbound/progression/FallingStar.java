package dev.riftbound.progression;

import net.minecraft.core.BlockPos;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkHooks;
import dev.riftbound.Riftbound;
import dev.riftbound.encounter.EncounterScheduler;

@Mod.EventBusSubscriber(modid = Riftbound.ID)
public final class FallingStar extends Entity implements ItemSupplier {
    private static final EntityDataAccessor<Boolean> LANDED = SynchedEntityData.defineId(FallingStar.class, EntityDataSerializers.BOOLEAN);
    private BlockPos landing = BlockPos.ZERO;
    private long night;
    private int flight;

    FallingStar(EntityType<? extends FallingStar> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    @Override protected void defineSynchedData() { entityData.define(LANDED, false); }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel server)) return;
        long dayTime = server.getDayTime();
        if (!nightTime(dayTime) || Math.floorDiv(dayTime, 24000) != night || !server.hasChunkAt(landing)) {
            discard();
            return;
        }
        if (entityData.get(LANDED)) {
            if (tickCount % 12 == 0) server.sendParticles(ParticleTypes.END_ROD, getX(), getY() + .18, getZ(), 1, .11, .12, .11, .005);
            return;
        }
        Vec3 target = Vec3.atBottomCenterOf(landing).add(0, .12, 0);
        Vec3 step = target.subtract(position()).scale(1.0 / Math.max(1, --flight));
        Vec3 next = position().add(step);
        BlockPos nextBlock = BlockPos.containing(next);
        if (!server.hasChunkAt(nextBlock) || !server.getBlockState(nextBlock).getCollisionShape(server, nextBlock).isEmpty()) {
            discard();
            return;
        }
        setPos(next.x, next.y, next.z);
        server.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY(), getZ(), 3, .15, .12, .15, .02);
        if (flight <= 1) {
            if (!legalLanding(server, landing)) { discard(); return; }
            entityData.set(LANDED, true);
            server.sendParticles(ParticleTypes.END_ROD, getX(), getY(), getZ(), 15, .35, .35, .35, .08);
            server.playSound(null, landing, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.AMBIENT, 1.4f, 1.5f);
        }
    }

    @Override
    public void playerTouch(Player player) {
        if (!level().isClientSide() && player.isAlive() && !player.isSpectator() && entityData.get(LANDED)
            && player.getInventory().add(getItem())) {
            level().playSound(null, blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, .35f, 1.6f);
            discard();
        }
    }

    @Override public ItemStack getItem() { return new ItemStack(ProgressionContent.FALLEN_STAR.get()); }
    @Override public Packet<ClientGamePacketListener> getAddEntityPacket() { return NetworkHooks.getEntitySpawningPacket(this); }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putLong("Landing", landing.asLong());
        tag.putLong("Night", night);
        tag.putInt("Flight", flight);
        tag.putBoolean("Landed", entityData.get(LANDED));
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        landing = BlockPos.of(tag.getLong("Landing"));
        night = tag.getLong("Night");
        flight = tag.getInt("Flight");
        entityData.set(LANDED, tag.getBoolean("Landed"));
    }

    private static boolean nightTime(long time) {
        long tick = Math.floorMod(time, 24000);
        return tick >= 13000 && tick <= 22950;
    }

    private static boolean legalLanding(ServerLevel level, BlockPos pos) {
        return level.getWorldBorder().isWithinBounds(pos) && level.canSeeSky(pos)
            && level.getBlockState(pos).isAir() && level.getFluidState(pos.below()).isEmpty()
            && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), net.minecraft.core.Direction.UP);
    }

    @SubscribeEvent
    public static void attempt(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)
            || !Level.OVERWORLD.equals(level.dimension())
            || !nightTime(level.getDayTime()) || level.isThundering()) return;
        var player = EncounterScheduler.naturalCandidate(level, level.getGameTime(), 200);
        if (player == null) return;
        var random = level.getRandom();
        if (player.isCreative() || player.isSpectator() || !player.isAlive() || player.isSleeping()
            || !level.canSeeSky(player.blockPosition()) || random.nextFloat() >= dev.riftbound.encounter.WorldEvents.starChance(level, player, level.getMoonPhase() == 0 ? .55f : .37f))
            return;
        if (level.getEntitiesOfClass(FallingStar.class, player.getBoundingBox().inflate(48, 80, 48)).size() >= 4)
            return;
        double angle = random.nextDouble() * Math.PI * 2;
        int distance = 9 + random.nextInt(14);
        var flat = player.blockPosition().offset((int)(Math.cos(angle) * distance), 0, (int)(Math.sin(angle) * distance));
        if (!level.hasChunkAt(flat)) return;
        var landing = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, flat);
        if (!legalLanding(level, landing) || Math.abs(landing.getY() - player.getY()) > 16) return;
        var start = landing.offset((int)(Math.cos(angle) * 11), 26, (int)(Math.sin(angle) * 11));
        if (!level.hasChunkAt(start) || start.getY() >= level.getMaxBuildHeight()) return;
        var star = new FallingStar(ProgressionContent.STAR_ENTITY.get(), level);
        star.landing = landing;
        star.night = Math.floorDiv(level.getDayTime(), 24000);
        star.flight = 34;
        star.setPos(start.getX() + .5, start.getY(), start.getZ() + .5);
        if (level.addFreshEntity(star)) level.playSound(null, landing, SoundEvents.AMETHYST_CLUSTER_HIT,
            SoundSource.AMBIENT, 2.8f, .74f);
    }
}
