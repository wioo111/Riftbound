package dev.riftstrata.world.wildlife;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;

/** Bounded effects of one actual moving wraith. No separate spectral system. */
final class WraithPresence {
    private WraithPresence() {}

    /** Sole call from the existing Wraith server AI, never from all-entity ticking. */
    static void tick(LongNightBeast.Wraith ghost) {
        if (!(ghost.level() instanceof ServerLevel world) || !ghost.isAlive()
                || !world.hasChunkAt(ghost.blockPosition())) return;
        double dx=ghost.getX()-ghost.xo, dz=ghost.getZ()-ghost.zo;
        // No ghost trail during idle hovering, loading, teleportation or dimension change.
        double speed=dx*dx+dz*dz;
        if (speed<.0036 || speed>1.0) return;
        if (Math.floorMod(ghost.tickCount+ghost.getId(),12)==0) {
            double x=ghost.getX()-dx*1.5,z=ghost.getZ()-dz*1.5,y=ghost.getY()+.32;
            if (world.hasChunkAt(BlockPos.containing(x,y,z)))
                world.sendParticles(ParticleTypes.CLOUD,x,y,z,2,.08,.04,.08,.002);
        }
        // Real sparse airflow cue from the approaching moving instance, even before
        // exact visual manifestation. No sound for immobile or unloaded spirits.
        if (Math.floorMod(ghost.tickCount+ghost.getId(),120)==0) ghost.cue("drift",.42f);
    }
    /** Call when actual announce reveals it, before existing 22-tick release. */
    static void manifested(LongNightBeast.Wraith ghost) {
        if (ghost.level() instanceof ServerLevel && ghost.isAlive() && !ghost.isInvisible())
            ghost.cue("manifest",.68f);
    }
}
