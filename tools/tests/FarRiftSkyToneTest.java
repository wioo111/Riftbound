package dev.riftstrata.client;

public final class FarRiftSkyToneTest {
    private static void check(boolean value) { if(!value) throw new AssertionError(); }
    private static void same(double a,double b) {check(Math.abs(a-b)<1e-10);}

    public static void main(String[] args) {
        same(FarRiftSkyTone.brightness(-.3),.82);
        same(FarRiftSkyTone.brightness(1.7),1);
        same(FarRiftSkyTone.brightness(Double.NaN),.82);
        same(FarRiftSkyTone.brightness(.5),.91);
        double purple=FarRiftSkyTone.channel(.75,FarRiftSkyTone.BLUE,.82);
        check(purple>FarRiftSkyTone.channel(.75,FarRiftSkyTone.RED,.82));
        same(FarRiftSkyTone.channel(1,1.3,1),1);
        same(FarRiftSkyTone.channel(-.2,1,1),0);
        double prev=0;
        for(int i=0;i<=1000;i++) {
            double at=FarRiftSkyTone.channel(.42,FarRiftSkyTone.GREEN,FarRiftSkyTone.brightness(i/1000.));
            check(at>=prev&&at>0&&at<=1);
            prev=at;
        }
        System.out.println("Far Rift sky: four boundary, three channel, and 1001 monotonicity checks.");
    }
}
