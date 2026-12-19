package dev.riftbound.world.riftlife;

/** One butterfly's local perch attempt. Inactive must always fall through to its normal flight. */
final class CrystalPerchWindow {
    enum State { FLIGHT, APPROACH, REST }
    private State state=State.FLIGHT;
    private long nextProbe, until;

    boolean takeProbe(long tick,int phase) {
        if (state!=State.FLIGHT || tick<nextProbe) return false;
        nextProbe=tick+67+Math.floorMod(phase,23);
        return true;
    }

    void begin(long tick) {
        state=State.APPROACH;
        until=tick+19;
        nextProbe=tick+144;
    }

    State tick(long tick,boolean safe,boolean atSurface,boolean bumped) {
        if (state==State.FLIGHT) return state;
        if (!safe || bumped || tick>=until || state==State.REST && !atSurface) return cancel();
        if (state==State.APPROACH && atSurface) {
            state=State.REST;
            until=tick+34;
        }
        return state;
    }

    State cancel() { state=State.FLIGHT; return state; }
}
