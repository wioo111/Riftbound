package dev.riftbound.world.echoes;

/** Signal policy after the live block, rail axis and waterlogging checks. */
final class RailEchoRules {
    private RailEchoRules() {}

    static boolean canPass(int x, boolean westDeparture, boolean regular, boolean poweredRail, boolean energized) {
        if (x < 2 || x > 22) return false;
        int departure = westDeparture ? 2 : 22, terminal = westDeparture ? 22 : 2;
        if (x == departure || x == 6 || x == 17) return poweredRail && energized;
        // An off powered rail brakes a vanilla cart; only the far terminal may do that.
        return regular || (poweredRail && (energized || x == terminal));
    }
}
