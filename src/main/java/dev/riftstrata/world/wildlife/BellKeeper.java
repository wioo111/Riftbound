package dev.riftstrata.world.wildlife;

import java.util.EnumSet;
import dev.riftstrata.world.stealth.LocalSound;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.entity.BellBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

public final class BellKeeper extends WildMonster {
    public BellKeeper(EntityType<? extends Monster> type, Level level) { super(type, level); }
    @Override public net.minecraft.world.entity.MobType getMobType() { return net.minecraft.world.entity.MobType.UNDEAD; }
    static AttributeSupplier.Builder attributes() { return basic(20, .26, 3, 12); }

    @Override protected void registerGoals() {
        super.registerGoals();
        commonGoals(true);
        visibleTargets();
        goalSelector.addGoal(1, new BellRun());
        addMelee();
    }

    private final class BellRun extends Goal {
        private BlockPos bell;
        private Path path;
        private long nextScan, deadline;
        private int raiseTicks;
        BellRun() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }

        @Override public boolean canUse() {
            if (!(level() instanceof ServerLevel server) || !(getTarget() instanceof Player p)
                    || !validPlayer(p) || !hasLineOfSight(p) || server.getGameTime() < nextScan) return false;
            nextScan = server.getGameTime() + 45 + random.nextInt(20);
            BlockPos origin = blockPosition();
            // Local loaded block entities, not block scanning and never loading a chunk.
            var candidates = new java.util.ArrayList<BlockPos>();
            for (int x = (origin.getX() - 12) >> 4; x <= ((origin.getX() + 12) >> 4); x++) {
                for (int z = (origin.getZ() - 12) >> 4; z <= ((origin.getZ() + 12) >> 4); z++) {
                    LevelChunk chunk = server.getChunkSource().getChunkNow(x, z);
                    if (chunk == null) continue;
                    int inspected = 0;
                    for (var entry : chunk.getBlockEntities().entrySet()) {
                        if (++inspected > 192) break;
                        BlockPos at = entry.getKey();
                        var block = entry.getValue();
                        if (block instanceof BellBlockEntity && at.distSqr(origin) <= 144) candidates.add(at.immutable());
                    }
                }
            }
            candidates.sort(java.util.Comparator.comparingDouble(origin::distSqr));
            int pathBudget = 8;
            for (BlockPos at : candidates.stream().limit(2).toList()) {
                // A village bell may be floor-mounted or hang one or two blocks above the approach.
                for (int drop = 0; drop <= 2; drop++) {
                    for (Direction side : Direction.Plane.HORIZONTAL) {
                        BlockPos stand = at.below(drop).relative(side);
                        if (!server.hasChunkAt(stand) || !server.isEmptyBlock(stand)
                                || !server.getBlockState(stand.below()).isFaceSturdy(server, stand.below(), Direction.UP)) continue;
                        if (pathBudget-- == 0) return false;
                        Path attempt = getNavigation().createPath(stand, 0);
                        if (attempt != null && attempt.canReach()) {
                            path = attempt; bell = at; return true;
                        }
                    }
                }
            }
            return false;
        }

        @Override public void start() {
            deadline = level().getGameTime() + 100;
            raiseTicks = 0;
            getNavigation().moveTo(path, 1.25);
            cue("alert", .58F);
        }

        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public boolean canContinueToUse() {
            return bell != null && getTarget() != null && level().getGameTime() < deadline
                    && level().hasChunkAt(bell) && level().getBlockState(bell).getBlock() instanceof BellBlock;
        }

        @Override public void tick() {
            if (!(level() instanceof ServerLevel server) || !canContinueToUse()) return;
            Vec3 center = Vec3.atCenterOf(bell);
            getLookControl().setLookAt(center.x, center.y, center.z, 30, 35);
            if (center.distanceToSqr(getEyePosition()) > 3.0) {
                if (getNavigation().isDone()) deadline = 0;
                return;
            }
            // Click the real bell only when there is a clear physical approach; a substituted wall stops it.
            var hit = server.clip(new ClipContext(getEyePosition(), center, ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE, BellKeeper.this));
            if (hit.getType() != net.minecraft.world.phys.HitResult.Type.MISS && !hit.getBlockPos().equals(bell)) {
                deadline = 0; return;
            }
            getNavigation().stop();
            if (raiseTicks++ == 0) triggerAnim("body", "action");
            if (raiseTicks < 12) return;
            // Some AI ticks run active goals before the next full selector cleanup. Seal the
            // attempt before any bell side effects so that follow-up ticks cannot ring again.
            deadline = 0;
            if (server.getBlockState(bell).getBlock() instanceof BellBlock block
                    && block.attemptToRing(BellKeeper.this, server, bell, null)) {
                LocalSound.emitKeeperBell(server, center, BellKeeper.this);
                nextScan = server.getGameTime() + 260;
            }
        }

        @Override public void stop() { getNavigation().stop(); bell = null; path = null; }
    }
}
