package dev.riftbound.world.echoes;

final class TidalEchoClock {
    static final int WAIT = 100, ACTIVE = 1200;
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

    static Step check(long now, long expiry, boolean active, Core core) {
        if (expiry <= now || expiry - now > (active ? ACTIVE : WAIT)) return Step.STOP;
        return switch (core) {
            case UNLOADED -> Step.KEEP;
            case ABSENT -> Step.STOP;
            case INACTIVE -> active ? Step.STOP : Step.KEEP;
            case ACTIVE -> active ? Step.KEEP : Step.START;
        };
    }
}
