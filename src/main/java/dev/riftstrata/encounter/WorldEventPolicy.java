package dev.riftstrata.encounter;

import java.util.function.BooleanSupplier;
import java.util.function.IntUnaryOperator;

/** Exact event routing and the one bounded Starfall sample protection rule. */
final class WorldEventPolicy {
    enum Route { TIDE, TREMOR, COLD_FRONT, BLOOD, STARFALL, NONE }
    static final int TREMOR_WARNING = 100, TREMOR_ACTIVE = 500;
    static final int COLD_WARNING = 100, COLD_ACTIVE = 700;
    static final int TIDE_WARNING = 60, TIDE_ACTIVE = 400;
    static final int BLOOD_WARNING = 200, BLOOD_ACTIVE = 1400;
    private WorldEventPolicy() {}

    static boolean bloodWindow(long dayTime) {
        long dayTick = Math.floorMod(dayTime,24000L);
        return dayTick >= 13500 && dayTick <= 19500;
    }

    static boolean acquisition(IntUnaryOperator oneDraw) { return oneDraw.applyAsInt(18) == 0; }

    static Route route(boolean diving, boolean sky, boolean lowCave,
                       BooleanSupplier precipitatingCold, BooleanSupplier bloodWindow, BooleanSupplier starfallWindow,
                       IntUnaryOperator random) {
        if (diving) return Route.TIDE;
        if (!sky) return lowCave ? Route.TREMOR : Route.NONE;
        if (precipitatingCold.getAsBoolean()) return Route.COLD_FRONT;
        if (bloodWindow.getAsBoolean() && random.applyAsInt(4) == 0) return Route.BLOOD;
        return starfallWindow.getAsBoolean() ? Route.STARFALL : Route.NONE;
    }

    static boolean protectStarSample(long tick, long expires, int active, int period, int count, int ownerIndex) {
        // One fixed sample, later than BEGIN to avoid competing tick subscriber order.
        if (tick != expires - active + period || tick % period != 0 || ownerIndex < 0 || ownerIndex >= count)
            return false;
        int current = (int)Math.floorMod(tick/period,(long)count);
        int slots = Math.floorMod(ownerIndex-current,count);
        // The ordinary sample already belongs to the owner when slots is zero.
        return slots > 0 && tick + (long)slots * period >= expires;
    }
}
