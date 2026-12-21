package dev.riftstrata.world.farrift;

import static dev.riftstrata.world.farrift.FarRiftPortal.ReturnRoute.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;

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
        if (PAIR.withOriginalGateAvailable(false) != SPAWN || PAIR.withOriginalGateAvailable(true) != PAIR
                || SPAWN.withOriginalGateAvailable(false) != SPAWN || PASS.withOriginalGateAvailable(false) != PASS)
            throw new AssertionError("unavailable original coordinate must fall back without changing explicit spawn or PASS");
        var travel = new CompoundTag();
        var departure = new BlockPos(6, 74, -10);
        travel.putBoolean("pair", true);
        travel.putLong("gate", new BlockPos(-1092, 69, -1155).asLong());
        travel.putLong("stand", new BlockPos(-1092, 70, -1155).asLong());
        if (keylessAtSavedDeparture(travel, departure, departure))
            throw new AssertionError("legacy pair without a saved departure");
        travel.putInt("rift_departure", 74);
        if (keylessAtSavedDeparture(travel, departure, departure))
            throw new AssertionError("untyped legacy departure");
        travel.putLong("rift_departure", departure.asLong());
        if (!keylessAtSavedDeparture(travel.copy(), departure.offset(4, 0, 0), departure.offset(0, 0, 5))
                || keylessAtSavedDeparture(travel, departure.offset(5, 0, 0), departure)
                || keylessAtSavedDeparture(travel, departure, departure.offset(0, 0, 6)))
            throw new AssertionError("both click and player proximity use independent inclusive bounds");
        var spent = travel.copy();
        spent.putBoolean("pair", false);
        var missing = travel.copy();
        missing.remove("gate");
        if (keylessAtSavedDeparture(spent, departure, departure) || keylessAtSavedDeparture(missing, departure, departure))
            throw new AssertionError("unpaired or partial save is not a trusted arrival");
        if (!spawnPhase("spawn") || !spawnPhase("keyless_spawn") || spawnPhase("return")
                || !keepsPair("keyless_spawn") || !keepsPair("enter") || keepsPair("return") || keepsPair("spawn"))
            throw new AssertionError("ordinary returns and keyless escape retain separate pairing rules");
        System.out.println("Far Rift production return dispatcher: existing route/fallback and keyless save/proximity checks PASS.");
    }
}
