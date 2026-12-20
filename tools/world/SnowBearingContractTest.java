package dev.riftstrata.encounter;

public final class SnowBearingContractTest {
    public static void main(String[] args) {
        span(.85, 2.35, 0, 0); span(-.85, -2.35, -1, -1);
        span(15.9, 16.2, 0, 1); span(16.2, 15.9, 0, 1);
        span(-15.9, -16.2, -2, -1); span(-16.2, -15.9, -2, -1);
        span(16,16,0,1); span(-16,-16,-2,-1); span(0,0,-1,0);
        span(16.001,18.35,1,1); span(-16.001,-18.35,-2,-2);
        for(int i=-100;i<=100;i++){
            double a=i*16-1.175,b=i*16+1.175;
            span(a,b,i-1,i);
            span(b,a,i-1,i);
        }
        System.out.println("413 exact chunk-span checks passed.");
    }

    private static void span(double a,double b,int lo,int hi) {
        if(ColdFrontHint.firstChunk(a,b)!=lo || ColdFrontHint.lastChunk(a,b)!=hi)
            throw new AssertionError(a+" -> "+b);
    }
}
