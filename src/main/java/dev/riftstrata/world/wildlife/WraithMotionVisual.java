package dev.riftstrata.world.wildlife;

import java.util.WeakHashMap;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** Client-only tail inertia driven by the actual renderer's live entity, not a shared animation clock. */
@OnlyIn(Dist.CLIENT)
final class WraithMotionVisual {
    private static final WeakHashMap<LongNightBeast.Wraith, Sample> LIVE = new WeakHashMap<>();
    private record Sample(int tick, float yaw, float lag) {}
    private WraithMotionVisual() {}

    /** Radians for the five existing taper bones. Root geometry and AABB never changed.
     * The same entity rendered multiple times in one tick gets the same lag.
     * Weak keys prevent a retained world or unloaded instance. New/cold instances start neutral.
     */
    static float lag(LongNightBeast.Wraith ghost) {
        int tick=ghost.tickCount;
        Sample previous=LIVE.get(ghost);
        if (ghost.isDeadOrDying()) {
            LIVE.remove(ghost);
            return 0;
        }
        if (previous!=null && previous.tick==tick) return previous.lag;
        float yaw=ghost.yBodyRot;
        float amount=0;
        if (previous!=null && tick>previous.tick && tick-previous.tick<=12) {
            float turned=Mth.wrapDegrees(yaw-previous.yaw);
            amount=Mth.clamp(previous.lag*.72f-turned*.006f,-.095f,.095f);
            if (Math.abs(amount)<.001f) amount=0;
        }
        LIVE.put(ghost,new Sample(tick,yaw,amount));
        return amount;
    }

    /** Stable muted color variation without touching collision or game rules. */
    static boolean neutralMist(LongNightBeast.Wraith ghost) {
        return (ghost.getUUID().getLeastSignificantBits() & 1L)!=0;
    }
}
