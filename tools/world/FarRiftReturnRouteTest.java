package dev.riftstrata.world.farrift;

import static dev.riftstrata.world.farrift.FarRiftPortal.ReturnRoute.*;

final class FarRiftReturnRouteTest {
    private static void check(boolean aperture, boolean pair, boolean crouch, FarRiftPortal.ReturnRoute expected) {
        var actual = FarRiftPortal.ReturnRoute.choose(aperture, pair, crouch);
        if (actual != expected)
            throw new AssertionError("aperture=" + aperture + ", pair=" + pair + ", crouch=" + crouch
                + ": " + actual + " != " + expected);
    }

    public static void main(String[] args) {
        check(true, true, true, SPAWN);   // Regression: even at arrival with valid pair NBT.
        check(true, true, false, PAIR);   // Original ordinary paired return; safety evaluated separately.
        check(true, false, true, SPAWN);
        check(true, false, false, SPAWN); // Original unpaired aperture behavior.
        check(false, true, true, SPAWN);
        check(false, true, false, PASS);
        check(false, false, true, SPAWN);
        check(false, false, false, PASS);
        System.out.println("Far Rift production return dispatcher: all 8 input combinations PASS.");
    }
}
