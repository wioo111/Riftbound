package dev.riftstrata.world.wildlife;

import java.util.EnumSet;
import dev.riftstrata.world.stealth.LocalSound;
import net.minecraft.core.BlockPos;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.particles.ParticleTypes;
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
    private long nextWarning, lastStep, nextMelee;
    private BellRun run;
    private BellMelee melee;
    @Override protected void playStepSound(BlockPos pos, BlockState state) {
        super.playStepSound(pos, state);
        if (!level().isClientSide && level().getGameTime() >= lastStep) {
            lastStep = level().getGameTime() + 24;
            cue("step", .22F);
        }
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        boolean applied = super.hurt(source, amount);
        if (applied && !level().isClientSide) {
            if (run != null) run.interrupt();
            if (melee != null) melee.interrupt();
        }
        return applied;
    }

    public BellKeeper(EntityType<? extends Monster> type, Level level) { super(type, level); }
    @Override public net.minecraft.world.entity.MobType getMobType() { return net.minecraft.world.entity.MobType.UNDEAD; }
    static AttributeSupplier.Builder attributes() { return basic(20, .26, 3, 12); }

    @Override public void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putLong("KeeperWarningUntil", nextWarning);
    }
    @Override public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        nextWarning = Math.min(level().getGameTime() + 260, Math.max(0L, tag.getLong("KeeperWarningUntil")));
    }

    @Override protected void registerGoals() {
        super.registerGoals();
        commonGoals(true);
        visibleTargets();
        goalSelector.addGoal(1, run = new BellRun());
        goalSelector.addGoal(2, melee = new BellMelee());
    }

    /** Preserve vanilla reach/damage/knockback/shield handling; only timing is authored. */
    private final class BellMelee extends Goal {
        private Player committed;
        private int windup, nextPath;
        BellMelee() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        private boolean valid(Player p) {
            return p != null && validPlayer(p) && distanceToSqr(p) <= 144 && hasLineOfSight(p);
        }
        private boolean inReach(Player p) {
            float width = getBbWidth() * 2F;
            return distanceToSqr(p) <= width * width + p.getBbWidth();
        }
        @Override public boolean canUse() { return getTarget() instanceof Player p && valid(p); }
        @Override public boolean canContinueToUse() { return canUse(); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() {
            if (!(getTarget() instanceof Player p) || !valid(p)) { interrupt(); return; }
            getLookControl().setLookAt(p);
            long now=level().getGameTime();
            if (windup > 0) {
                getNavigation().stop();
                if (--windup != 0) return;
                // Vanilla damage pipeline handles ordinary shield, invulnerability and knockback.
                // No extra attack on whiff or target exchange.
                if (p == committed && valid(p) && inReach(p)) {
                    if (!doHurtTarget(p)) triggerAnim("body", "attack");
                } else triggerAnim("body", "attack");
                cue("action", .45F);
                committed = null;
                nextMelee = now + 20;
                return;
            }
            if (now < nextMelee) { getNavigation().stop(); return; }
            if (inReach(p)) {
                getNavigation().stop();
                committed = p;
                windup = 8;
                triggerAnim("body", "listen");
            } else if (--nextPath <= 0) {
                nextPath = 10;
                getNavigation().moveTo(p,1);
            }
        }
        private void interrupt() {
            if (windup == 0) return;
            windup = 0;
            committed = null;
            nextMelee = level().getGameTime() + 20;
            stopTriggeredAnimation("body", "listen");
        }
        @Override public void stop() { interrupt(); nextPath = 0; getNavigation().stop(); }
    }

    private final class BellRun extends Goal {
        private BlockPos bell;
        private Path path;
        private long nextScan, deadline;
        private int raiseTicks;
        private Player committed;
        private boolean atBack;
        private boolean active, rang;
        BellRun() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }

        @Override public boolean canUse() {
            if (!(level() instanceof ServerLevel server) || !(getTarget() instanceof Player p)
                    || !validPlayer(p) || !hasLineOfSight(p) || server.getGameTime() < nextScan || server.getGameTime() < nextWarning || server.getGameTime() < nextMelee) return false;
            nextScan = server.getGameTime() + 45 + random.nextInt(20);
            committed = p;
            atBack = false;
            bell = null; path = null;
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
                        if (pathBudget-- == 0) return backBell();
                        Path attempt = getNavigation().createPath(stand, 0);
                        if (attempt != null && attempt.canReach()) {
                            path = attempt; bell = at; return true;
                        }
                    }
                }
            }
            return backBell();
        }

        private boolean backBell() { atBack = true; bell = null; path = null; return true; }

        @Override public void start() {
            deadline = level().getGameTime() + 100;
            raiseTicks = 0;
            active = true;
            rang = false;
            if (path != null) getNavigation().moveTo(path, 1.25);
            else getNavigation().stop();
            cue("alert", .58F);
        }

        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public boolean canContinueToUse() {
            return active && committed != null && getTarget() == committed && validPlayer(committed)
                    && distanceToSqr(committed) <= 144 && hasLineOfSight(committed)
                    && level().getGameTime() < deadline
                    && (atBack || (bell != null && level().hasChunkAt(bell) && level().getBlockState(bell).getBlock() instanceof BellBlock));
        }

        @Override public void tick() {
            if (!(level() instanceof ServerLevel server) || !canContinueToUse()) return;
            Vec3 center = atBack ? position().add(0, 1.3, 0) : Vec3.atCenterOf(bell);
            if (!atBack) {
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
            } else getLookControl().setLookAt(committed);
            getNavigation().stop();
            if (raiseTicks == 0) triggerAnim("body", "action");
            if (raiseTicks++ < 12) return;
            // Some AI ticks run active goals before the next full selector cleanup. Seal the
            // attempt before any bell side effects so that follow-up ticks cannot ring again.
            deadline = 0;
            active = false;
            rang = true;
            nextWarning = server.getGameTime() + 260;
            if (!atBack && server.getBlockState(bell).getBlock() instanceof BellBlock block) {
                // Preserve actual vanilla bell-site interaction, but do not use its event to rally allies.
                block.attemptToRing(BellKeeper.this, server, bell, null);
            }
            cue("ring", .92F);
            server.sendParticles(ParticleTypes.WAX_OFF, getX(), getY()+1.4, getZ(), 5, .22, .18, .22, .015);
            LocalSound.emitKeeperBell(server, position(), BellKeeper.this);
        }

        private void interrupt() {
            if (!active) return;
            deadline = 0;
            active = false;
            nextScan = level().getGameTime() + 45;
            if (raiseTicks > 0) stopTriggeredAnimation("body", "action");
            getNavigation().stop();
        }

        @Override public void stop() {
            getNavigation().stop();
            if (!rang && raiseTicks > 0) stopTriggeredAnimation("body", "action");
            active = false; bell = null; path = null; committed = null; raiseTicks = 0;
        }
    }
}
