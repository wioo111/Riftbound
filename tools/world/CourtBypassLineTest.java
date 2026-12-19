package dev.riftbound.world.echoes;

import java.util.HashSet;

public final class CourtBypassLineTest {
    public static void main(String[] args) {
        var path = CourtBypassLine.PATH;
        if (path.size() != 25 || new HashSet<>(path).size() != 25
                || !path.get(0).equals(new CourtBypassLine.Square(8,1,0))
                || !path.get(24).equals(new CourtBypassLine.Square(8,1,18))) throw new AssertionError("through route");
        for (int i = 1; i < path.size(); i++) {
            var a = path.get(i-1);
            var b = path.get(i);
            if (Math.abs(a.x()-b.x()) + Math.abs(a.z()-b.z()) != 1 || b.y() != 1)
                throw new AssertionError("non-adjacent route");
            if (b.z() >= 6 && b.z() <= 12 && b.x() != 11) throw new AssertionError("crosses duel centerline");
        }
        if (!CourtBypassLine.LAMP.equals(new CourtBypassLine.Square(6,1,8))
                || !CourtBypassLine.FOREFRONT.equals(new CourtBypassLine.Square(8,1,9)))
            throw new AssertionError("W09 concrete anchors changed");
        System.out.println("PASS: 25 edge-connected squares, no duel centerline, exact W09 anchors");
    }
}
