package dev.riftbound.world.echoes;

import java.util.HashSet;

public final class TidalEchoTest {
    public static void main(String[] args) {
        var layout = ConduitFrameLayout.OFFSETS;
        if (layout.size() != 42 || new HashSet<>(layout).size() != 42) throw new AssertionError("vanilla frame count");
        for (var o : layout)
            if (!layout.contains(new ConduitFrameLayout.Offset(-o.x(), -o.y(), -o.z())))
                throw new AssertionError("frame must be inversion symmetric for lookup");
        for (var none : new ConduitFrameLayout.Offset[]{new ConduitFrameLayout.Offset(0,0,0),
                new ConduitFrameLayout.Offset(1,1,1), new ConduitFrameLayout.Offset(2,2,2)})
            if (layout.contains(none)) throw new AssertionError("not a frame piece");
        var unloaded = TidalEchoClock.Core.UNLOADED;
        var absent = TidalEchoClock.Core.ABSENT;
        var inactive = TidalEchoClock.Core.INACTIVE;
        var active = TidalEchoClock.Core.ACTIVE;
        var keep = TidalEchoClock.Step.KEEP;
        var start = TidalEchoClock.Step.START;
        var stop = TidalEchoClock.Step.STOP;
        eq(keep, 15, 100, false, inactive);
        eq(start, 40, 100, false, active);
        eq(keep, 40, 1240, true, active);
        eq(keep, 100, 1240, true, unloaded);
        eq(stop, 100, 1240, true, inactive);
        eq(stop, 100, 1240, true, absent);
        eq(stop, 100, 100, false, unloaded);
        eq(stop, 1240, 1240, true, active);
        eq(stop, 20, 130, false, active);
        eq(stop, 20, 1221, true, active);
        System.out.println("PASS: 42 legal symmetric frame offsets, 3 excluded positions, 10 clock cases");
    }
    private static void eq(TidalEchoClock.Step expected, long now, long expiry, boolean active, TidalEchoClock.Core core) {
        if (TidalEchoClock.check(now, expiry, active, core) != expected) throw new AssertionError(expected);
    }
}
