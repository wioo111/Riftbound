package dev.riftstrata;

import java.util.function.BooleanSupplier;

/** Preserve the prism's short-circuit: an unloaded path cannot touch the paid cast. */
final class PrismCastGate {
    enum Outcome { WAIT_FOR_TERRAIN, REJECTED, FIRED }
    private PrismCastGate() {}

    static Outcome attempt(boolean loaded, BooleanSupplier paidCast) {
        if (!loaded) return Outcome.WAIT_FOR_TERRAIN;
        return paidCast.getAsBoolean() ? Outcome.FIRED : Outcome.REJECTED;
    }
}
