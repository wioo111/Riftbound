package dev.riftstrata.world.farrift;

public final class FarRiftLandingClockTest {
    private static void eq(int a,int b) { if(a!=b) throw new AssertionError(a+" != "+b); }
    public static void main(String[] args) {
        int clock=0,lastRetry=0,samples=0,retries=0;
        for(int tick=1;tick<=64_815;tick++) {
            clock=FarRiftLandingClock.next(clock);
            if(FarRiftLandingClock.sample(clock)) {
                eq(tick%5,0);
                samples++;
            }
            if(FarRiftLandingClock.recover(clock)) {
                if(lastRetry==0) eq(tick,200);
                else if(lastRetry==200) eq(tick,240);
                else eq(tick-lastRetry,60);
                lastRetry=tick;
                retries++;
            }
        }
        eq(samples,12_963);
        eq(retries,1_078);
        eq(FarRiftLandingClock.next(32_000),32_001); // existing saturated save heals
        eq(FarRiftLandingClock.next(Integer.MAX_VALUE),31_980);
        eq(FarRiftLandingClock.next(Integer.MIN_VALUE),1);
        System.out.printf("%d samples and %d recovery attempts over 64,815 actual Java steps%n",samples,retries);
    }
}
