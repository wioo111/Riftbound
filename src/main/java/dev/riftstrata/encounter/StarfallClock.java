package dev.riftstrata.encounter;

/** Pure timing rules; game ticks stop offline, day time may jump independently. */
final class StarfallClock {
    static final int WARNING = 200;
    static final int ACTIVE = 1600;
    static final int COOLDOWN = 48000;
    static final int FIRST_NIGHT_TICK = 13000;
    static final int LAST_START_TICK = 19300;
    static final int LAST_KEEP_TICK = 22950;

    enum Step { WAIT, BEGIN, KEEP, FINISH }

    private StarfallClock() {}

    static long night(long dayTime) { return Math.floorDiv(dayTime, 24000L); }

    static boolean mayWarn(long dayTime) {
        long phase = Math.floorMod(dayTime, 24000L);
        return phase >= FIRST_NIGHT_TICK && phase <= LAST_START_TICK;
    }

    static Step step(long now, long dayTime, long dayAtWarning, long due, long expires,
                     boolean ownerPresent, boolean daylight) {
        long phase = Math.floorMod(dayTime, 24000L);
        long warningGameTime = expires - ACTIVE - WARNING;
        if (night(dayTime) != night(dayAtWarning) || phase < FIRST_NIGHT_TICK || phase > LAST_KEEP_TICK)
            return Step.FINISH;
        return stepTimed(now, dayTime, dayAtWarning, due, expires, warningGameTime, ownerPresent, daylight);
    }

    static Step stepTimed(long now, long dayTime, long startDayTime, long due, long expires, long warningGameTime,
                          boolean ownerPresent, boolean daylight) {
        if (!ownerPresent || !daylight || now >= expires || dayTime - startDayTime != now - warningGameTime)
            return Step.FINISH;
        if (due == 0) return Step.KEEP;
        return now < due ? Step.WAIT : Step.BEGIN;
    }
}
