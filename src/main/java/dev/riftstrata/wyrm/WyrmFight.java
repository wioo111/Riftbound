package dev.riftstrata.wyrm;

/** Tick timings shared by the server and the deterministic movement/combat fixture. */
public final class WyrmFight {
    public enum Act {
        STALK(0,0,0), RISE(25,17,18), DIVE(24,16,30), CROSS(31,23,32), MIST(29,20,30),
        CALL(25,17,38), SHED(48,28,32), VORTEX(44,24,44), RECOVER(0,0,0), RETREAT(0,0,0);
        public final int duration, lock, recovery;
        Act(int duration, int lock, int recovery) { this.duration=duration;this.lock=lock;this.recovery=recovery; }
    }
    private static final Act[] FIRST = {Act.DIVE, Act.RISE, Act.MIST, Act.CALL};
    private static final Act[] SECOND = {Act.CROSS, Act.VORTEX, Act.MIST, Act.CALL, Act.DIVE};
    private static final Act[] LAST = {Act.VORTEX, Act.CROSS, Act.RISE, Act.MIST};
    private WyrmFight() {}

    public static int phase(float hp, float maxHealth) {
        return hp <= maxHealth*.25f?3:hp <= maxHealth*.62f?2:1;
    }
    public static Act pick(int phase, int cycle, boolean young) {
        if (young) return Act.DIVE;
        Act[] use=phase>=3?LAST:phase>=2?SECOND:FIRST;
        return use[Math.floorMod(cycle,use.length)];
    }
    public static int recover(Act act, boolean hard, boolean shallow) {
        return Math.max(22, act.recovery-(hard?4:0)-(shallow?3:0));
    }
    public static boolean strike(Act act, int tick) {
        return switch(act) {
            case DIVE -> tick>=16 && tick<=24;
            case CROSS -> tick>=23 && tick<=31;
            case RISE, MIST, CALL, VORTEX -> tick==act.lock;
            default -> false;
        };
    }
}
