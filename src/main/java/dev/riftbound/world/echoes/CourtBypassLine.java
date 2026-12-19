package dev.riftbound.world.echoes;

import java.util.ArrayList;
import java.util.List;

/** Existing optional side line in the immutable W06 collapsed-palace piece. */
final class CourtBypassLine {
    record Square(int x, int y, int z) {}
    static final Square LAMP = new Square(6, 1, 8), FOREFRONT = new Square(8, 1, 9);
    static final List<Square> PATH;
    static {
        var path = new ArrayList<Square>();
        for (int z = 0; z <= 2; z++) path.add(new Square(8, 1, z));
        for (int x = 9; x <= 11; x++) path.add(new Square(x, 1, 2));
        for (int z = 3; z <= 16; z++) path.add(new Square(11, 1, z));
        for (int x = 10; x >= 8; x--) path.add(new Square(x, 1, 16));
        for (int z = 17; z <= 18; z++) path.add(new Square(8, 1, z));
        PATH = List.copyOf(path);
    }

    private CourtBypassLine() {}
}
