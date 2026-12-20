package dev.riftstrata.world.riftlife;

/** Time bounds for one Star Deer; no saved or global timer. */
final class MossGrazeWindow {
    private long nextProbe, beginning, end;

    boolean takeProbe(long tick, int phase) {
        if (tick < nextProbe || end != 0) return false;
        nextProbe=tick+56+Math.floorMod(phase,25);
        return true;
    }

    void begin(long tick) {
        beginning=tick;
        end=tick+30;
        nextProbe=tick+148;
    }

    boolean active(long tick) { return end!=0 && tick>=beginning && tick<end; }
    boolean dueCheck(long tick) { return active(tick) && (tick-beginning)%6==0; }

    void stop() { end=0; }
}
