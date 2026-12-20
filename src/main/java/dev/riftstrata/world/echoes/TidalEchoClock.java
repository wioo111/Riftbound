package dev.riftstrata.world.echoes;

final class TidalEchoClock {
    static final int WAIT = 100, ACTIVE = 1200;
    // Vanilla recomputes the non-persisted conduit-active flag on a 40-tick cadence.
    static final int RECHECK = 40;
    static final long UNOBSERVED = -1;
    enum Core { UNLOADED, ABSENT, INACTIVE, ACTIVE }
    enum Step { KEEP, START, STOP }
    enum Effect { APPLY, WAIT, DROP }

    static boolean deferOrigin(boolean anyUnloaded, boolean verifiedMismatch) {
        // Unloaded unrelated refs do not make an already verified missing marker uncertain.
        return anyUnloaded && !verifiedMismatch;
    }

    static Effect effect(boolean canonicalLoadedCore, boolean originUnavailable) {
        if (canonicalLoadedCore) return Effect.APPLY;
        return originUnavailable ? Effect.WAIT : Effect.DROP;
    }

    private TidalEchoClock() {}

    static long observeInactive(long now, boolean active, Core core, long previous) {
        if (!active || core != Core.INACTIVE) return UNOBSERVED;
        return previous == UNOBSERVED || now < previous ? now : previous;
    }

    static Step check(long now, long expiry, boolean active, Core core, long inactiveSince) {
        if (expiry <= now || expiry - now > (active ? ACTIVE : WAIT)) return Step.STOP;
        return switch (core) {
            case UNLOADED -> Step.KEEP;
            case ABSENT -> Step.STOP;
            case INACTIVE -> active && inactiveSince != UNOBSERVED && now - inactiveSince >= RECHECK
                    ? Step.STOP : Step.KEEP;
            case ACTIVE -> active ? Step.KEEP : Step.START;
        };
    }
}
