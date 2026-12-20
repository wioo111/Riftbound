package dev.riftstrata.world.farrift;

/** Local air-column lift, tuned for six vanilla gravity steps between pulses. */
final class FarRiftUpdraft {
    static final int PROBE_DEPTH = 6;
    private static final double MINIMUM_LIFT = .34;

    private FarRiftUpdraft() {}

    static boolean pulse(int tick) { return tick % 6 == 0; }
    static double raise(double verticalVelocity) { return Math.max(MINIMUM_LIFT, verticalVelocity); }
}
