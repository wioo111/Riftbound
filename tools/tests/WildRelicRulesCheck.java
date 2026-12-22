package dev.riftstrata.world.relics;

final class WildRelicRulesCheck {
    private static int checks;
    public static void main(String[] args) {
        eq(5, netAir(20, true, 7, 1), "resting underwater genuinely recovers air");
        eq(-10, netAir(20, false, 20, 1), "moving still spends air");
        eq(-10, netAir(20, true, 6, 1), "hungry rest cannot maintain air");
        eq(5, netAir(20, true, 20, 0), "resting also restores at zero vanilla consumption");
        for (int start = 0; start < 4; start++)
            eq(1, netAir(start, 4, true, 7, 1), "all tick offsets regain air while resting");
        long now = 440, ready = now + RelicRules.WATCH_COOLDOWN;
        eq(true, RelicRules.watchTriggers(6, 20, now, 0), "threshold includes 30%");
        eq(false, RelicRules.watchTriggers(6.1f, 20, now, 0), "above threshold");
        eq(false, RelicRules.watchTriggers(0, 20, now, 0), "dead");
        eq(false, RelicRules.watchTriggers(1, 20, now+10, ready), "quick re-equip never refreshes proc");
        eq(RelicRules.WatchPhase.HASTE, phase(now,ready), "haste enters immediately");
        eq(RelicRules.WatchPhase.HASTE, phase(now+79,ready), "last haste tick");
        eq(RelicRules.WatchPhase.WEAKNESS, phase(now+80,ready), "first weakness tick");
        eq(RelicRules.WatchPhase.WEAKNESS, phase(now+199,ready), "last weakness tick");
        eq(RelicRules.WatchPhase.COOLDOWN, phase(now+200,ready), "cooldown after weakness");
        eq(RelicRules.WatchPhase.COOLDOWN, phase(now+1199,ready), "cannot proc before deadline");
        eq(RelicRules.WatchPhase.READY, phase(now+1200,ready), "ready exactly at deadline");
        eq(true, RelicRules.watchTriggers(3, 20, now+1200, ready), "proc resets on deadline");
        // No stored transient state is consulted: unloading or re-equipping after 90 ticks re-enters weakness.
        eq(RelicRules.WatchPhase.WEAKNESS, phase(now+90,ready), "same deadline after offline detour");
        System.out.println("Wild relics mechanics: " + checks + " checks passed");
    }

    private static Object phase(long now, long ready) {
        return RelicRules.watchPhase(RelicRules.watchRemaining(now, ready));
    }
    private static int netAir(int length, boolean rest, int food, int cost) {
        return netAir(0,length,rest,food,cost);
    }
    private static int netAir(int start, int length, boolean rest, int food, int cost) {
        int delta=0;
        for (int tick=start; tick<start+length; tick++)
            delta += switch (RelicRules.drownedBreath(tick,rest,food)) {
                case DEFAULT -> -cost;
                case HOLD -> 0;
                case RESTORE -> 1;
            };
        return delta;
    }
    private static void eq(Object expected,Object actual,String name) {
        checks++;
        if (!expected.equals(actual)) throw new AssertionError(name+": "+actual);
    }
}
