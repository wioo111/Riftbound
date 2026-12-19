package dev.riftbound.world.farrift;

import dev.riftbound.Riftbound;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Travel uses the ordinary player view-distance loader. We never request a
 * chunk, add a ticket, construct a destination platform or change inventory.
 * While the player is in the ceiling-free arrival envelope, only naturally
 * loaded candidate columns may be used for a landing.
 */
@Mod.EventBusSubscriber(modid = Riftbound.ID)
public final class FarRiftPortal {
    public static final ResourceKey<Level> DIMENSION = ResourceKey.create(Registries.DIMENSION,
        new ResourceLocation(Riftbound.ID, "far_rift"));
    private static final String ROOT = "riftbound_far_rift";
    private static final BlockPos ISLAND_CENTER = BlockPos.ZERO;
    private static final int LANDING_LIMIT = 200;

    private FarRiftPortal() {}

    @SubscribeEvent
    public static void onUse(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !event.getItemStack().is(Items.AMETHYST_SHARD)
                || !(event.getEntity() instanceof ServerPlayer player)) return;
        var level = player.serverLevel();
        if (player.isSpectator() || player.isPassenger() || player.isSleeping() || !player.isAlive()) return;
        BlockPos pos = event.getPos();
        var state = existing(level, pos);
        if (state == null) return;
        var travel = state(player);
        if (travel.getBoolean("pending")) {
            acknowledge(event);
            return;
        }
        if (level.dimension().equals(Level.OVERWORLD) && state.is(Blocks.LODESTONE)) {
            var axis = frameAxis(level, pos);
            if (axis.isEmpty()) return; // ordinary lodestones still behave as normal
            acknowledge(event);
            if (!repaired(level, pos, axis.get())) {
                tell(player, "repair");
                return;
            }
            ServerLevel dest = level.getServer().getLevel(DIMENSION);
            if (dest == null) {
                tell(player, "unavailable");
                return;
            }
            // Persist only an actual right-click on a completed ring.
            travel.putLong("gate", pos.asLong());
            travel.putLong("stand", player.blockPosition().asLong());
            travel.putBoolean("pair", true);
            begin(player, travel, dest, ISLAND_CENTER, "enter");
        } else if (level.dimension().equals(DIMENSION) && isRiftGround(state)) {
            acknowledge(event);
            ServerLevel dest = level.getServer().overworld();
            var target = travel.getBoolean("pair") ? BlockPos.of(travel.getLong("gate")) : dest.getSharedSpawnPos();
            begin(player, travel, dest, target, travel.getBoolean("pair") ? "return" : "spawn");
        }
    }

    private static void acknowledge(PlayerInteractEvent.RightClickBlock event) {
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }

    private static CompoundTag state(ServerPlayer player) {
        var data = player.getPersistentData();
        if (!data.contains(ROOT, 10)) data.put(ROOT, new CompoundTag());
        return data.getCompound(ROOT);
    }

    private static boolean isRiftGround(BlockState s) {
        return s.is(Blocks.END_STONE) || s.is(Blocks.SMOOTH_BASALT)
            || s.is(Blocks.COBBLED_DEEPSLATE) || s.is(Blocks.MOSS_BLOCK);
    }

    private static void tell(ServerPlayer p, String key) {
        p.displayClientMessage(Component.translatable("riftbound.far_rift." + key), true);
    }

    private static void begin(ServerPlayer player, CompoundTag data, ServerLevel dest, BlockPos target, String phase) {
        if (!dest.getWorldBorder().isWithinBounds(target)) {
            tell(player, "unavailable");
            return;
        }
        // Out of build height; block geometry cannot intersect the envelope.
        // Ordinary player registration drives local chunk loads, never a forced ticket.
        int high = dest.getMaxBuildHeight() + 20;
        data.putBoolean("pending", true);
        data.putString("phase", phase);
        data.putLong("target", target.asLong());
        data.putInt("wait_ticks", 0);
        tell(player, "crossing");
        player.stopRiding();
        player.teleportTo(dest, target.getX() + .5, high, target.getZ() + .5, player.getYRot(), player.getXRot());
        if (!player.serverLevel().dimension().equals(dest.dimension())) data.remove("pending");
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0;
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer p)) return;
        if (!p.getPersistentData().contains(ROOT, 10)) return;
        var data = state(p);
        if (!data.getBoolean("pending")) return;
        var level = p.serverLevel();
        String phase = data.getString("phase");
        if (!p.isAlive() || (!phase.equals("enter") && !level.dimension().equals(Level.OVERWORLD))
                || (phase.equals("enter") && !level.dimension().equals(DIMENSION))) {
            data.remove("pending"); // e.g. a respawn or teleport from another mod
            return;
        }
        BlockPos target = BlockPos.of(data.getLong("target"));
        p.fallDistance = 0;
        p.setDeltaMovement(Vec3.ZERO);
        int age = Math.min(32_000, data.getInt("wait_ticks") + 1);
        data.putInt("wait_ticks", age);

        double x = target.getX() + .5, z = target.getZ() + .5;
        int envelope = level.getMaxBuildHeight() + 20;
        if (p.getY() < envelope - 3 || p.getY() > envelope + 2
                || Math.abs(p.getX()-x) > 1 || Math.abs(p.getZ()-z) > 1)
            p.connection.teleport(x, envelope, z, p.getYRot(), p.getXRot());

        if (age % 5 != 0) return;
        Optional<BlockPos> landing = Optional.empty();
        if (phase.equals("return")) {
            var axis = frameAxis(level, target);
            if (axis.isPresent() && repaired(level, target, axis.get())) {
                BlockPos stand = BlockPos.of(data.getLong("stand"));
                if (stand.distSqr(target) <= 100 && isSafe(level, stand)) landing = Optional.of(stand);
                if (landing.isEmpty()) landing = findLanding(level, target, 4);
            }
        } else {
            landing = findLanding(level, target, phase.equals("spawn") ? 10 : 5);
        }
        if (landing.isPresent()) {
            var at = landing.get();
            data.remove("pending");
            if (!phase.equals("enter")) data.putBoolean("pair", false);
            p.connection.teleport(at.getX()+.5, at.getY(), at.getZ()+.5, p.getYRot(), p.getXRot());
            p.fallDistance = 0;
            p.getCooldowns().addCooldown(Items.AMETHYST_SHARD, 20);
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, at.getX()+.5, at.getY()+1, at.getZ()+.5,
                14, .33, .48, .33, .07);
            level.playSound(null, at, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, .7f, 1.1f);
            tell(p, phase.equals("enter") ? "entered" : "returned");
        } else if (age >= LANDING_LIMIT && !phase.equals("spawn")) {
            var over = level.getServer().overworld();
            // A failed return never tries to load the broken, saved ring again.
            tell(p, "fallback");
            begin(p, data, over, over.getSharedSpawnPos(), "spawn");
        } else if (phase.equals("spawn") && age % 60 == 0) {
            // Loaded-only retries. Do not place a floor over player builds.
            tell(p, "waiting");
        }
    }

    static Optional<Direction.Axis> frameAxis(ServerLevel level, BlockPos center) {
        if (!matches(level, center, Blocks.LODESTONE) || !matches(level, center.above(3), Blocks.AMETHYST_BLOCK))
            return Optional.empty();
        for (Direction.Axis axis : new Direction.Axis[]{Direction.Axis.X, Direction.Axis.Z}) {
            if (matches(level, side(center, axis, -2, 1), Blocks.CUT_COPPER)
                && matches(level, side(center, axis, 2, 1), Blocks.CUT_COPPER)) return Optional.of(axis);
        }
        return Optional.empty();
    }

    private static BlockPos side(BlockPos center, Direction.Axis axis, int side, int height) {
        return center.offset(axis == Direction.Axis.X ? side : 0, height, axis == Direction.Axis.Z ? side : 0);
    }

    static boolean repaired(ServerLevel level, BlockPos center, Direction.Axis axis) {
        return matches(level, side(center, axis, -2, 2), Blocks.CRYING_OBSIDIAN)
            && matches(level, side(center, axis, 2, 2), Blocks.CRYING_OBSIDIAN);
    }

    private static boolean matches(ServerLevel level, BlockPos p, net.minecraft.world.level.block.Block block) {
        BlockState s = existing(level, p);
        return s != null && s.is(block);
    }

    /** Never fall through to Level.getBlockState on an unloaded column. */
    private static BlockState existing(ServerLevel level, BlockPos p) {
        if (level.isOutsideBuildHeight(p) || !level.getWorldBorder().isWithinBounds(p)) return null;
        var chunk = level.getChunkSource().getChunkNow(p.getX() >> 4, p.getZ() >> 4);
        return chunk == null ? null : chunk.getBlockState(p);
    }

    static boolean isSafe(ServerLevel level, BlockPos at) {
        var feet = existing(level, at);
        var head = existing(level, at.above());
        var floorPos = at.below();
        var floor = existing(level, floorPos);
        return feet != null && feet.isAir() && head != null && head.isAir() && floor != null
            && floor.getFluidState().isEmpty() && floor.isFaceSturdy(level, floorPos, Direction.UP)
            && !floor.is(Blocks.MAGMA_BLOCK) && !floor.is(Blocks.CACTUS)
            && !floor.is(Blocks.CAMPFIRE) && !floor.is(Blocks.SOUL_CAMPFIRE);
    }

    static Optional<BlockPos> findLanding(ServerLevel level, BlockPos center, int radius) {
        for (int r = 0; r <= radius; r++) for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
            if (Math.max(Math.abs(dx),Math.abs(dz)) != r) continue;
            int x = center.getX()+dx, z = center.getZ()+dz;
            var chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
            if (chunk == null) continue;
            int y = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x & 15, z & 15) + 1;
            var at = new BlockPos(x, y, z);
            if (isSafe(level, at)) return Optional.of(at);
        }
        return Optional.empty();
    }
}
