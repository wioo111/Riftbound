package dev.riftbound.world.riftlife;

import static dev.riftbound.world.riftlife.CrystalPerchWindow.State.*;

public final class CrystalPerchProbe {
    public static void main(String[] ignored) {
        CrystalPerchWindow a=new CrystalPerchWindow();
        assert a.takeProbe(10,0) && !a.takeProbe(76,0) && a.takeProbe(77,0);
        a.begin(77);
        assert a.tick(78,true,false,false)==APPROACH;
        assert a.tick(95,true,false,false)==APPROACH;
        assert a.tick(96,true,false,false)==FLIGHT;
        assert !a.takeProbe(220,0) && a.takeProbe(221,0);
        a.begin(221);
        assert a.tick(223,true,true,false)==REST;
        for (int t=224;t<257;t++) assert a.tick(t,true,true,false)==REST;
        assert a.tick(257,true,true,false)==FLIGHT;
        assert !a.takeProbe(364,0) && a.takeProbe(365,0);
        a.begin(365);
        assert a.tick(366,false,false,false)==FLIGHT; // blocked or unloaded approach
        assert a.takeProbe(509,0);
        a.begin(509);
        assert a.tick(510,true,true,false)==REST;
        assert a.tick(511,false,true,false)==FLIGHT; // floor or loaded chance removed
        assert a.takeProbe(653,0);
        a.begin(653);
        assert a.tick(654,true,true,false)==REST;
        assert a.tick(655,true,true,true)==FLIGHT; // damage or strong push
        assert a.takeProbe(797,0);
        a.begin(797);
        assert a.tick(798,true,true,false)==REST;
        assert a.tick(799,true,false,false)==FLIGHT; // displaced off perch
        var fresh=new CrystalPerchWindow();
        assert fresh.tick(800,true,true,false)==FLIGHT && fresh.takeProbe(800,22);
        assert !fresh.takeProbe(888,22) && fresh.takeProbe(889,22);
        System.out.println("CrystalPerchWindow production JVM: probe cadence, bounded approach, 34t rest, planned cooldown, 4 cancellation paths and reload PASS.");
    }
}
