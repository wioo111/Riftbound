package dev.riftstrata.kingslime;

/** Deterministic part of the jump schedule, kept independent of rendering and hit detection. */
public final class KingSlimeRules {
    private static final double AIR_FRICTION=.91;
    private KingSlimeRules() {}

    public static int kind(int leap) { return Math.floorMod(leap,4); }
    public static boolean heavy(int leap) { return kind(leap)==3; }
    public static int preparation(int leap,boolean lowHealth) {
        return heavy(leap)?24:lowHealth?8:kind(leap)==1?14:11;
    }
    public static int recovery(boolean heavy,boolean lowHealth) { return heavy?30:lowHealth?12:18; }
    public static float width(double healthRatio) { return (float)(1.8+2.4*Math.max(0,Math.min(1,healthRatio))); }
    public static boolean releases(int wave,double healthRatio) { return wave>=1 && wave<=6 && healthRatio<=1-.14*wave; }
    public static double yImpulse(int leap,boolean inWater) {
        if (inWater) return .49;
        return switch(kind(leap)) { case 0 -> .49; case 1 -> .70; case 2 -> .94; default -> 1.03; };
    }
    public static int flatFlightTicks(double impulse) {
        double y=0;
        for(int ticks=1;ticks<=52;ticks++) {
            y+=impulse;
            if (y<=0) return ticks;
            impulse=(impulse-.08)*.98;
        }
        return 52;
    }

    public static double expectedRangeFactor(int leap,boolean inWater,double initialGroundFriction) {
        if (inWater) return (1-Math.pow(.80,9))/(1-.80);
        int airTicks=flatFlightTicks(yImpulse(leap,false));
        // The first grounded movement consumes a regular displacement, then applies ground drag.
        return 1+initialGroundFriction*AIR_FRICTION*(1-Math.pow(AIR_FRICTION,airTicks-1))/(1-AIR_FRICTION);
    }

    public static double expectedRange(int leap,boolean inWater,double initialGroundFriction,double wanted) {
        return Math.min(Math.max(0,wanted),
            expectedRangeFactor(leap,inWater,initialGroundFriction)*(heavy(leap)?.85:.73));
    }
}
