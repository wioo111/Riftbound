package dev.riftstrata.world.relics;

/** Boundary rules shared by production event handlers and the isolated Java 17 verification. */
final class RelicRules {
    static final int WATCH_COOLDOWN = 1200;
    static final int MIN_RECOVERY_FOOD = 7;

    enum Breath { DEFAULT, HOLD, RESTORE }
    enum WatchPhase { READY, HASTE, WEAKNESS, COOLDOWN }

    private RelicRules() {}

    static Breath drownedBreath(int tick, boolean resting, int food) {
        if (tick % 4 == 0) return Breath.RESTORE;
        return resting && food >= MIN_RECOVERY_FOOD ? Breath.HOLD : Breath.DEFAULT;
    }

    static boolean watchTriggers(float health, float max, long now, long ready) {
        return health > 0 && health <= max * .30f && now >= ready;
    }

    static int watchRemaining(long now, long ready) {
        return (int) Math.max(0, Math.min(WATCH_COOLDOWN, ready - now));
    }

    static WatchPhase watchPhase(int remaining) {
        if (remaining <= 0) return WatchPhase.READY;
        int age = WATCH_COOLDOWN - remaining;
        if (age < 80) return WatchPhase.HASTE;
        if (age < 200) return WatchPhase.WEAKNESS;
        return WatchPhase.COOLDOWN;
    }
}
