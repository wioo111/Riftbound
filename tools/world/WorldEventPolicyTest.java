package dev.riftstrata.encounter;

import java.util.ArrayList;
import java.util.List;
import static dev.riftstrata.encounter.WorldEventPolicy.Route.*;

public final class WorldEventPolicyTest {
    private static final int PERIOD = 200;

    private static WorldEventPolicy.Route route(boolean diving, boolean sky, boolean cave, boolean cold,
                                                boolean blood, boolean star, int bloodDraw, List<Integer> draws) {
        return WorldEventPolicy.route(diving, sky, cave, () -> cold, () -> blood, () -> star,
            bound -> { draws.add(bound); return bloodDraw; });
    }

    public static void main(String[] args) {
        var draws = new ArrayList<Integer>();
        check(WorldEventPolicy.acquisition(bound -> { draws.add(bound); return 0; }));
        check(!WorldEventPolicy.acquisition(bound -> { draws.add(bound); return 17; }));
        check(draws.equals(List.of(18,18)));
        draws.clear();
        check(route(true,true,true,true,true,true,0,draws)==TIDE);
        check(route(false,false,true,true,true,true,0,draws)==TREMOR);
        check(route(false,false,false,true,true,true,0,draws)==NONE);
        check(route(false,true,true,true,true,true,0,draws)==COLD_FRONT);
        check(draws.isEmpty());
        check(route(false,true,false,false,true,true,0,draws)==BLOOD);
        check(route(false,true,false,false,true,true,3,draws)==STARFALL);
        check(route(false,true,false,false,false,true,3,draws)==STARFALL);
        check(route(false,true,false,false,false,false,0,draws)==NONE);
        check(draws.equals(List.of(4,4)));
        check(!WorldEventPolicy.bloodWindow(13499) && WorldEventPolicy.bloodWindow(13500)
            && WorldEventPolicy.bloodWindow(19500) && !WorldEventPolicy.bloodWindow(19501));
        check(StarfallClock.mayWarn(13000) && StarfallClock.mayWarn(19300) && !StarfallClock.mayWarn(19301));
        testClock(WorldEventPolicy.TIDE_WARNING, WorldEventPolicy.TIDE_ACTIVE);
        testClock(WorldEventPolicy.TREMOR_WARNING, WorldEventPolicy.TREMOR_ACTIVE);
        testClock(WorldEventPolicy.COLD_WARNING, WorldEventPolicy.COLD_ACTIVE);
        testClock(WorldEventPolicy.BLOOD_WARNING, WorldEventPolicy.BLOOD_ACTIVE);
        for (boolean beginBeforeFallingStar : new boolean[]{true,false})
            for (int count : new int[]{1,2,8,9,16}) replayRoster(count,beginBeforeFallingStar);
    }

    private static void testClock(int warning, int active) {
        long acquired=1000, startDay=14000, due=acquired+warning, expires=due+active;
        check(StarfallClock.stepTimed(due-1,startDay+warning-1,startDay,due,expires,acquired,true,true)==StarfallClock.Step.WAIT);
        check(StarfallClock.stepTimed(due,startDay+warning,startDay,due,expires,acquired,true,true)==StarfallClock.Step.BEGIN);
        check(StarfallClock.stepTimed(due,startDay+warning,startDay,0,expires,acquired,true,true)==StarfallClock.Step.KEEP);
        check(StarfallClock.stepTimed(expires,startDay+warning+active,startDay,0,expires,acquired,true,true)==StarfallClock.Step.FINISH);
        check(StarfallClock.stepTimed(due,startDay+warning,startDay,0,expires,acquired,false,true)==StarfallClock.Step.FINISH);
    }

    private static void replayRoster(int count, boolean beginBeforeFallingStar) {
        // Same slot calculation as native EncounterScheduler, constant eligible survival roster.
        long beginWarning = 2000, baseDay = 13600;
        int owner = slot(beginWarning,count);
        long due = beginWarning + StarfallClock.WARNING, expires = due + StarfallClock.ACTIVE;
        int baselineOwner=0, fixedOwner=0, redirected=0, total=0;
        for (long now=due; now<=expires; now+=PERIOD) {
            // If the falling-star subscriber runs first, the BEGIN sample still has nonzero saved Due.
            long pending = now==due && !beginBeforeFallingStar ? due : 0;
            var state = StarfallClock.step(now,baseDay+now-beginWarning,baseDay,pending,expires,true,true);
            if (state==StarfallClock.Step.FINISH) continue;
            total++; // The original falling-star system can attempt at this slot, boosted or not.
            if (pending != 0 || state != StarfallClock.Step.KEEP) continue;
            int regular=slot(now,count);
            if (regular==owner) baselineOwner++;
            boolean protectedSample=WorldEventPolicy.protectStarSample(now,expires,StarfallClock.ACTIVE,PERIOD,count,owner);
            if (protectedSample) redirected++;
            if (protectedSample || regular==owner) fixedOwner++;
        }
        check(total==8 && redirected<=1 && fixedOwner>=1);
        if (count<=8) check(redirected==0 && fixedOwner==baselineOwner);
        else check(baselineOwner==0 && fixedOwner==1 && redirected==1);
        check(!WorldEventPolicy.protectStarSample(due+PERIOD,expires,StarfallClock.ACTIVE,PERIOD,count,-1));
        check(!WorldEventPolicy.protectStarSample(due,expires,StarfallClock.ACTIVE,PERIOD,count,owner));
        System.out.printf("begin_before_star=%b eligible=%d baseline_owner=%d fixed_owner=%d redirected=%d total_existing_checks=%d%n",
            beginBeforeFallingStar,count,baselineOwner,fixedOwner,redirected,total);
    }

    private static int slot(long tick,int count) { return (int)Math.floorMod(tick/PERIOD,(long)count); }
    private static void check(boolean ok) { if (!ok) throw new AssertionError("Event policy/clock replay"); }
}
