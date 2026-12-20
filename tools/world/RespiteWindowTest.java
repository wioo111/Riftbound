package dev.riftstrata.world.echoes;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class RespiteWindowTest {
    public static void main(String[] args) {
        var window = new RespiteWindow();
        var first = new UUID(0, 1);
        var second = new UUID(0, 2);
        ok(!window.covers(0, 0, 0, 100));
        ok(window.offer(first, -30, -20, 17, 100));
        ok(window.covers(-54, -32, 17, 2499)); // exact inclusive horizontal+vertical limits
        ok(!window.covers(-54, -33, 17, 2499));
        ok(!window.covers(-55, -20, 17, 2499));
        ok(!window.covers(-52, -20, 32, 2499)); // circular, not entire square corner
        ok(!window.covers(Integer.MAX_VALUE, -20, Integer.MIN_VALUE, 2499));
        ok(!window.offer(first, 800, 0, 0, 200)); // same death UUID elsewhere
        ok(!window.offer(second, -30, -20, 17, 200)); // overlap does not recharge
        var copy = new RespiteWindow();
        copy.restore(window.snapshot());
        ok(copy.snapshot().equals(window.snapshot()));
        ok(copy.covers(-30, -20, 17, 2499));
        ok(!copy.covers(-30, -20, 17, 2500));
        ok(!copy.covers(-30, -20, 17, 99)); // impossible future expiry rejected
        ok(copy.offer(second, -30, -20, 17, 2500));
        copy.restore(List.of()); // legacy absent state
        ok(copy.snapshot().isEmpty());
        for (int i = 0; i < RespiteWindow.MAX; i++) ok(copy.offer(new UUID(1, i), i * 80, 0, 0, 3000));
        ok(!copy.offer(new UUID(2, 0), 800, 0, 0, 3000));
        ok(copy.offer(new UUID(2, 0), 800, 0, 0, 5400)); // aged zones recycled
        var malformed = new ArrayList<>(copy.snapshot());
        malformed.add(malformed.get(0));
        copy.restore(malformed);
        ok(copy.snapshot().size() == 1);
        System.out.println("PASS: 26 local respite bounds, expiry, duplicate, legacy and cap checks");
    }

    private static void ok(boolean condition) {
        if (!condition) throw new AssertionError("Local respite invariant failed");
    }
}
