package dev.riftstrata.encounter;

/** Day-clock policy: one deterministic decision per world day; no per-player reroll. */
final class BloodNightClock {
    enum Stage { NONE, OMEN, RISING, DEEP, EBB }
    private BloodNightClock() {}
    static long day(long dayTime) { return Math.floorDiv(dayTime, 24000L); }
    static boolean scheduled(long seed, long day) {
        long x=seed ^ (day*0x9E3779B97F4A7C15L) ^ 0x24BB2E7186C91D37L;
        x=(x^(x>>>30))*0xBF58476D1CE4E5B9L;
        x=(x^(x>>>27))*0x94D049BB133111EBL;
        x^=x>>>31;
        return Math.floorMod(x, 6L)==0;
    }
    static Stage phase(long dayTime, boolean scheduled, boolean allowed) {
        if (!scheduled || !allowed) return Stage.NONE;
        long tick=Math.floorMod(dayTime,24000L);
        if (tick<11500 || tick>=23500) return Stage.NONE;
        if (tick<13000) return Stage.OMEN;
        if (tick<17500) return Stage.RISING;
        if (tick<22000) return Stage.DEEP;
        return Stage.EBB;
    }
    static int cap(Stage phase) { return phase==Stage.DEEP ? 6 : phase==Stage.RISING ? 4 : 0; }
}
