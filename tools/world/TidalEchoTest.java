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
        final var apply = TidalEchoClock.Effect.APPLY;
        final var wait = TidalEchoClock.Effect.WAIT;
        final var drop = TidalEchoClock.Effect.DROP;
        for (boolean started : new boolean[]{false, true}) {
            long expiry = started ? 1240 : 100;
            long now = started ? 140 : 40;
            eq(started ? keep : start, now, expiry, started, active);
            effect(apply, true, false); // verified original, active vanilla conduit
            effect(wait, false, true); // same unloaded start; suppress and do not refresh
            effect(drop, false, false); // missing marker / wrong pair even if vanilla stays active
            eq(stop, expiry, expiry, started, unloaded); // ends even when origin never returns
        }
        if (!TidalEchoClock.deferOrigin(true, false) || TidalEchoClock.deferOrigin(true, true)
                || TidalEchoClock.deferOrigin(false, true) || TidalEchoClock.deferOrigin(false, false))
            throw new AssertionError("Deferral is allowed only for unresolved origin and no known loss");
        System.out.println("PASS: 42 frame offsets, 3 excluded positions, 14 clock cases, 10 origin cases");
    }
    private static void effect(TidalEchoClock.Effect expected, boolean original, boolean unavailable) {
        if (TidalEchoClock.effect(original, unavailable) != expected) throw new AssertionError(expected);
    }
    private static void eq(TidalEchoClock.Step expected, long now, long expiry, boolean active, TidalEchoClock.Core core) {
        if (TidalEchoClock.check(now, expiry, active, core) != expected) throw new AssertionError(expected);
    }
}
