package dev.riftstrata.world.riftlife;

import dev.riftstrata.world.stealth.SoundMemory;
import dev.riftstrata.world.wildlife.BellKeeper;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The keeper's one real warning event may reach only existing, audible, ticking court residents.
 * Receiver implementations own their local animation/timeout and must not emit another bell. */
public final class CourtBellResponse {
    public interface Receiver {
        void receiveKeeperBell(UUID emitter, Vec3 origin, long eventTime, int delayTicks);
    }
    private static final int RADIUS = 14, EACH_TYPE = 4, DELAY_STEP = 6;
    private CourtBellResponse() {}

    public static void dispatch(ServerLevel level, Vec3 origin, Entity source) {
        if (!(source instanceof BellKeeper) || !source.isAlive()
                || source.level() != level || !level.isPositionEntityTicking(source.blockPosition())) return;
        var box = new AABB(origin, origin).inflate(RADIUS);
        var guards = new ArrayList<CourtGuard>(EACH_TYPE);
        var sentinels = new ArrayList<LostSentinel>(EACH_TYPE);
        level.getEntities(EntityTypeTest.forClass(CourtGuard.class), box, x -> true, guards, EACH_TYPE);
        level.getEntities(EntityTypeTest.forClass(LostSentinel.class), box, x -> true, sentinels, EACH_TYPE);
        var ordered = new ArrayList<Mob>(EACH_TYPE * 2);
        ordered.addAll(guards);
        ordered.addAll(sentinels);
        ordered.sort(Comparator.comparingDouble((Mob m) -> m.distanceToSqr(origin)).thenComparing(Entity::getUUID));
        int index = 0;
        for (Mob mob : ordered) {
            if (!(mob instanceof Receiver receiver) || !mob.isAlive() || mob.isNoAi()
                    || !level.isPositionEntityTicking(mob.blockPosition())
                    || mob.distanceToSqr(origin) > RADIUS * RADIUS
                    || !loadedBetween(level, origin, mob.getEyePosition())
                    || SoundMemory.occludedByWool(level, origin, mob.getEyePosition())) continue;
            receiver.receiveKeeperBell(source.getUUID(), origin, level.getGameTime(), index * DELAY_STEP);
            index++;
        }
    }

    // Only a 14-block event: its axis-aligned chunk rectangle is at most 2 by 2.
    // A missing chunk means the cue cannot be proved audible; never load it to hear a warning.
    private static boolean loadedBetween(ServerLevel level, Vec3 a, Vec3 b) {
        var start = BlockPos.containing(a);
        var end = BlockPos.containing(b);
        int minX = Math.min(start.getX(), end.getX()) >> 4, maxX = Math.max(start.getX(), end.getX()) >> 4;
        int minZ = Math.min(start.getZ(), end.getZ()) >> 4, maxZ = Math.max(start.getZ(), end.getZ()) >> 4;
        if (maxX - minX > 1 || maxZ - minZ > 1) return false;
        for (int x=minX; x<=maxX; x++) for (int z=minZ; z<=maxZ; z++)
            if (level.getChunkSource().getChunkNow(x, z) == null) return false;
        return true;
    }
}
