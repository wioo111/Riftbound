package dev.riftstrata.world.echoes;

import java.util.ArrayList;
import java.util.List;

/** 1.20.1 conduit frame search positions relative to its waterlogged core. */
final class ConduitFrameLayout {
    record Offset(int x, int y, int z) {}
    static final List<Offset> OFFSETS;
    static {
        var offsets = new ArrayList<Offset>();
        for (int x = -2; x <= 2; x++) for (int y = -2; y <= 2; y++) for (int z = -2; z <= 2; z++) {
            if (x == 0 && (Math.abs(y) == 2 || Math.abs(z) == 2)
                    || y == 0 && (Math.abs(x) == 2 || Math.abs(z) == 2)
                    || z == 0 && (Math.abs(x) == 2 || Math.abs(y) == 2))
                offsets.add(new Offset(x, y, z));
        }
        OFFSETS = List.copyOf(offsets);
    }

    static boolean canonicalHorizontalGap(int dx, int dy, int dz) {
        return dy == 0 && ((Math.abs((long)dx) == 2 && dz == 0) || (dx == 0 && Math.abs((long)dz) == 2));
    }

    private ConduitFrameLayout() {}
}
