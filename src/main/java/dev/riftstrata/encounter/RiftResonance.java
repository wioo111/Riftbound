package dev.riftstrata.encounter;

import dev.riftstrata.world.farrift.FarRiftPortal;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/** A brief real gate event in the existing encounter slot format, not a separate portal or scheduler. */
public final class RiftResonance {
    private static final String KEY = "riftstrata_rift_resonance";
    private static final int RADIUS_SQUARED = 32*32;
    private RiftResonance() {}

    /** Called by the portal transaction only after finding the successful safe landing. */
    public static void opened(ServerLevel level, BlockPos gate) {
        if (level == null || !Level.OVERWORLD.equals(level.dimension())) return;
        var event = EncounterSavedData.get(level,KEY);
        event.site = gate.immutable();
        event.expires = level.getGameTime() + 1200;
        event.setDirty();
    }
    public static void closed(ServerLevel level, BlockPos gate) {
        var event = EncounterSavedData.peek(level,KEY);
        if (event != null && gate.equals(event.site)) clear(event);
    }
    private static void clear(EncounterSavedData event) {
        event.site = null;
        event.expires = 0;
        event.setDirty();
    }
    private static boolean active(ServerLevel level, EncounterSavedData event) {
        if (event == null || event.site == null) return false;
        if (level.getGameTime() >= event.expires) { clear(event); return false; }
        var status = FarRiftPortal.resonanceFrame(level,event.site);
        if (status == FarRiftPortal.ResonanceFrame.DAMAGED) { clear(event); return false; }
        return status == FarRiftPortal.ResonanceFrame.REPAIRED;
    }
    /** Exact gate identity for a real paired arrival; nearby gates cannot stand in for it. */
    public static boolean activeGate(ServerLevel level, BlockPos gate) {
        if (!Level.OVERWORLD.equals(level.dimension())) return false;
        var event=EncounterSavedData.peek(level,KEY);
        return event!=null && gate.equals(event.site) && active(level,event);
    }
    public static int signalAt(ServerLevel level, BlockPos pos) {
        if (!Level.OVERWORLD.equals(level.dimension())) return 0;
        var event = EncounterSavedData.peek(level,KEY);
        return event != null && event.site != null && event.site.distSqr(pos) <= RADIUS_SQUARED && active(level,event) ? 15 : 0;
    }

    /** Existing 20-tick Overworld event pass, at most four nearby particles and no per-player scan. */
    static void tick(ServerLevel level) {
        var event = EncounterSavedData.peek(level,KEY);
        if (!active(level,event)) return;
        var at = event.site;
        // ServerLevel's normal particle packet range is 32 blocks here. Collision/geometry remain vanilla.
        level.sendParticles(ParticleTypes.GLOW,at.getX()+.5,at.getY()+1.15,at.getZ()+.5,4,.38,.39,.38,.015);
    }
}
