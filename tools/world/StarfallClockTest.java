package dev.riftstrata.encounter;

public final class StarfallClockTest {
    private static void eq(StarfallClock.Step expected, long tick, long day, long due, boolean online, boolean daylight) {
        if (StarfallClock.step(tick, day, 13200, due, 2800, online, daylight) != expected)
            throw new AssertionError("Expected " + expected + " at " + tick + "/" + day + ", due " + due);
    }

    public static void main(String[] args) {
        var wait = StarfallClock.Step.WAIT;
        var begin = StarfallClock.Step.BEGIN;
        var keep = StarfallClock.Step.KEEP;
        var finish = StarfallClock.Step.FINISH;
        eq(wait, 1000, 13200, 1200, true, true);
        eq(wait, 1199, 13399, 1200, true, true);
        eq(begin, 1200, 13400, 1200, true, true);
        eq(keep, 1200, 13400, 0, true, true); // begin already committed; reload will not replay it
        eq(keep, 2799, 14999, 0, true, true);
        eq(finish, 2800, 15000, 0, true, true);
        eq(finish, 1210, 13410, 0, false, true); // offline, changed dimension, or sleeping
        eq(finish, 1210, 13410, 0, true, false); // frozen daylight clock
        eq(finish, 1200, 24000, 1200, true, true); // daylight after sleep
        eq(finish, 1200, 14500, 1200, true, true); // forward jump within night
        eq(finish, 1200, 13399, 1200, true, true); // backward jump within night
        eq(finish, 1200, 37400, 1200, true, true); // another night
        if (StarfallClock.mayWarn(12999) || !StarfallClock.mayWarn(13000)
                || !StarfallClock.mayWarn(19300) || StarfallClock.mayWarn(19301))
            throw new AssertionError("Warning window");
        // A daytime tremor uses the same save, deadline and re-entry rules without the starfall night window.
        if (StarfallClock.stepTimed(899, 599, 500, 900, 1400, 800, true, true) != wait
                || StarfallClock.stepTimed(900, 600, 500, 900, 1400, 800, true, true) != begin
                || StarfallClock.stepTimed(900, 600, 500, 0, 1400, 800, true, true) != keep
                || StarfallClock.stepTimed(900, 600, 500, 0, 1400, 800, false, true) != finish
                || StarfallClock.stepTimed(1400, 1100, 500, 0, 1400, 800, true, true) != finish
                || StarfallClock.stepTimed(901, 606, 500, 0, 1400, 800, true, true) != finish)
            throw new AssertionError("Timed daytime event transition");
        System.out.println("PASS: 12 Starfall transitions, 4 window edges and 6 daytime-event transitions");
    }
}
