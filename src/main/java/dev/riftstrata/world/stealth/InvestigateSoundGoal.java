package dev.riftstrata.world.stealth;

import java.util.EnumSet;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

/** Turns toward an audible position, walks once if reachable, searches briefly and returns. */
public final class InvestigateSoundGoal extends Goal {
    public enum Phase { IDLE, LISTEN, APPROACH, SEARCH, RETURN }
    private final Mob mob;
    private final SoundMemory memory;
    private final Consumer<Phase> phase;
    private final double speed;
    private SoundMemory.Cue lead;
    private BlockPos home;
    private SoundMemory.Category handledCategory;
    private Vec3 handledOrigin;
    private long handledTime = -100;
    private long nextStart;
    private long deadline, routeLimit;
    private int redirects;
    private Phase current = Phase.IDLE;
    private LastSeen lastSeen;
    private record LastSeen(Vec3 position, BlockPos home, long tick) {}

    /** Only the server-side miner calls this, with a position observed while it had sight. */
    public void rememberVisualLoss(Vec3 position, BlockPos home) {
        lastSeen = new LastSeen(position, home.immutable(), mob.level().getGameTime());
    }

    public InvestigateSoundGoal(Mob mob, SoundMemory memory, double speed, Consumer<Phase> phase) {
        this.mob = mob;
        this.memory = memory;
        this.phase = phase;
        this.speed = speed;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override public boolean canUse() {
        long now = mob.level().getGameTime();
        if (mob.getTarget() != null || now < nextStart) return false;
        if (lastSeen != null) {
            if (now - lastSeen.tick() <= 30) return true;
            lastSeen = null;
        }
        SoundMemory.Cue candidate = memory.current(now);
        if (candidate == null || (candidate.time() == handledTime && candidate.category() == handledCategory)) return false;
        if (candidate.category() == SoundMemory.Category.STEP && handledOrigin != null
                && candidate.origin().distanceToSqr(handledOrigin) < 5 && now - handledTime < 70) return false;
        lead = candidate;
        return true;
    }

    @Override public boolean canContinueToUse() { return mob.getTarget() == null && current != Phase.IDLE; }
    @Override public boolean requiresUpdateEveryTick() { return true; }

    @Override public void start() {
        long now = mob.level().getGameTime();
        home = mob.blockPosition();
        redirects = 0;
        routeLimit = now + 165;
        if (lastSeen != null) {
            LastSeen visual = lastSeen;
            lastSeen = null;
            home = visual.home();
            lead = new SoundMemory.Cue(SoundMemory.Category.VISUAL_LOSS, visual.position(), visual.tick(), 0, null);
            remember(lead);
            mob.getNavigation().stop();
            look(lead.origin());
            // A visual lead never emits a hearing/alert cue and never restores a combat target.
            if (mob.position().distanceToSqr(lead.origin()) > 3
                    && moveNear(BlockPos.containing(lead.origin()), speed, 2)) setPhase(Phase.APPROACH, 35);
            else setPhase(Phase.SEARCH, 22);
            return;
        }
        remember(lead);
        mob.getNavigation().stop();
        setPhase(Phase.LISTEN, 10);
        look(lead.origin());
    }

    @Override public void tick() {
        long now = mob.level().getGameTime();
        if (now >= routeLimit) { setPhase(Phase.IDLE, 0); return; }
        SoundMemory.Cue cue = memory.current(now);
        // A real new impact can divert a search in progress, not just when the mob finally returns.
        if (current != Phase.IDLE && current != Phase.RETURN && redirects < 2 && cue != null
                && cue.category() == SoundMemory.Category.IMPACT && cue.time() > handledTime
                && cue.origin().distanceToSqr(handledOrigin) > 2.25) {
            redirects++;
            lead = cue;
            remember(cue);
            mob.getNavigation().stop();
            setPhase(Phase.LISTEN, 8);
        }
        switch (current) {
            case LISTEN -> {
                look(lead.origin());
                if (now >= deadline) {
                    BlockPos destination = BlockPos.containing(lead.origin());
                    if (moveNear(destination, speed, 2)) setPhase(Phase.APPROACH, 55);
                    else setPhase(Phase.SEARCH, 18);
                }
            }
            case APPROACH -> {
                if (now >= deadline || mob.getNavigation().isDone()) {
                    mob.getNavigation().stop();
                    setPhase(Phase.SEARCH, 22);
                }
            }
            case SEARCH -> {
                Vec3 from = mob.getEyePosition();
                Vec3 direction = lead.origin().subtract(from).horizontalDistanceSqr() < 0.25 ?
                        mob.getViewVector(1) : lead.origin().subtract(from).normalize();
                look(from.add(direction.yRot((float) Math.sin((deadline - now) * 0.18)).scale(4)));
                if (now >= deadline) {
                    if (home.distSqr(mob.blockPosition()) > 3 && moveNear(home, speed * .75, 1))
                        setPhase(Phase.RETURN, 55);
                    else setPhase(Phase.IDLE, 0);
                }
            }
            case RETURN -> {
                if (now >= deadline || mob.getNavigation().isDone()) setPhase(Phase.IDLE, 0);
            }
            default -> { }
        }
    }

    private void remember(SoundMemory.Cue cue) {
        handledTime = cue.time();
        handledOrigin = cue.origin();
        handledCategory = cue.category();
    }

    private boolean moveNear(BlockPos destination, double speed, int tolerance) {
        if (!(mob.level() instanceof ServerLevel level) || !level.hasChunkAt(destination)) return false;
        if (level.getBlockState(destination).getCollisionShape(level, destination).isEmpty()) {
            Path direct = mob.getNavigation().createPath(destination, tolerance);
            if (direct != null && direct.canReach() && mob.getNavigation().moveTo(direct, speed)) return true;
        }
        // Projectile impacts identify the struck block, not a walkable cell. Vanilla ground
        // navigation moves a solid destination upward, which may leave a two-block wall unreachable.
        // Ask for one path to a small set of actual approaches at the impact and one block below it.
        if (tolerance < 2) return false;
        var approaches = new java.util.LinkedHashSet<BlockPos>();
        for (int below = 0; below <= 1; below++) {
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos feet = destination.below(below).relative(side);
                var chunk = level.getChunkSource().getChunkNow(feet.getX() >> 4, feet.getZ() >> 4);
                if (chunk == null || level.isOutsideBuildHeight(feet.below()) || level.isOutsideBuildHeight(feet.above())
                        || !level.getWorldBorder().isWithinBounds(feet)
                        || !chunk.getBlockState(feet).isAir() || !chunk.getBlockState(feet.above()).isAir()
                        || !chunk.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), Direction.UP)) continue;
                approaches.add(feet);
            }
        }
        if (approaches.isEmpty()) return false;
        Path path = mob.getNavigation().createPath(approaches, 0);
        return path != null && path.canReach() && mob.getNavigation().moveTo(path, speed);
    }

    private void look(Vec3 pos) { mob.getLookControl().setLookAt(pos.x, pos.y, pos.z, 35, 35); }

    private void setPhase(Phase next, int duration) {
        if (current != next) phase.accept(next);
        current = next;
        deadline = mob.level().getGameTime() + duration;
    }

    @Override public void stop() {
        mob.getNavigation().stop();
        setPhase(Phase.IDLE, 0);
        lead = null;
        nextStart = mob.level().getGameTime() + 15;
    }
}
