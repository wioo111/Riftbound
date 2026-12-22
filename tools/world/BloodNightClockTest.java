package dev.riftstrata.encounter;

import static dev.riftstrata.encounter.BloodNightClock.Stage.*;

public final class BloodNightClockTest {
    private static int tested;
    private static void check(boolean condition) { ++tested; if (!condition) throw new AssertionError("blood night test "+tested); }
    public static void main(String[] args) {
        check(BloodNightClock.phase(11499,true,true)==NONE);
        check(BloodNightClock.phase(11500,true,true)==OMEN);
        check(BloodNightClock.phase(12999,true,true)==OMEN);
        check(BloodNightClock.phase(13000,true,true)==RISING);
        check(BloodNightClock.phase(17499,true,true)==RISING);
        check(BloodNightClock.phase(17500,true,true)==DEEP);
        check(BloodNightClock.phase(21999,true,true)==DEEP);
        check(BloodNightClock.phase(22000,true,true)==EBB);
        check(BloodNightClock.phase(23499,true,true)==EBB);
        check(BloodNightClock.phase(23500,true,true)==NONE);
        check(BloodNightClock.phase(24000,true,true)==NONE);
        for(long day : new long[]{0,1,2,15,100,-1}) {
            for(int tick : new int[]{0,11500,13000,17500,22000,23500}) {
                check(BloodNightClock.day(24000*day+tick)==day);
                check(BloodNightClock.phase(24000*day+tick,false,true)==NONE);
                check(BloodNightClock.phase(24000*day+tick,true,false)==NONE);
                check(BloodNightClock.phase(tick,true,true)==BloodNightClock.phase(24000*day+tick,true,true));
            }
        }
        check(BloodNightClock.cap(OMEN)==0 && BloodNightClock.cap(NONE)==0 && BloodNightClock.cap(EBB)==0);
        check(BloodNightClock.cap(RISING)==4 && BloodNightClock.cap(DEEP)==6);
        for(long seed : new long[]{735,2029,12001}) {
            int count=0;
            for(int day=0;day<600;day++) {
                boolean result=BloodNightClock.scheduled(seed,day);
                for(int i=0;i<4;i++) check(result==BloodNightClock.scheduled(seed,day));
                if (result) count++;
            }
            check(count>70 && count<130);
            System.out.println("seed="+seed+" scheduled="+count+"/600 nights");
        }
        System.out.println("BloodNightClock assertions="+tested);
    }
}
