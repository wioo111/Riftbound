package dev.riftstrata.world.farrift;

/** Persisted logical clock; after the bound, retain both the 5- and 60-tick phases. */
final class FarRiftLandingClock {
    static final int LANDING_LIMIT = 200;
    private static final int RETRY = 60;
    private static final int CYCLE_START = 31_980; // divisible by the retry and sample periods
    private static final int CYCLE_END = CYCLE_START + RETRY - 1;

    private FarRiftLandingClock() {}

    static int next(int previous) {
        return previous >= CYCLE_END ? CYCLE_START : Math.max(0, previous) + 1;
    }

    static boolean sample(int age) { return age % 5 == 0; }

    static boolean recover(int age) {
        return age == LANDING_LIMIT || (age > LANDING_LIMIT && age % RETRY == 0);
    }
}
