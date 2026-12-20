package dev.riftstrata.world.landforms;

import java.util.ArrayList;
import java.util.List;

/** A bounded pair of high silhouettes, separated from the terrain and each other. */
final class FloatingRockPlan {
    enum Material { STONE, TUFF, MOSS }
    record Cell(int x, int y, int z) {}
    record Voxel(Cell cell, Material material) {}
    interface Check { boolean at(Cell cell); }
    static final int TOP = 10;
    static final int[] CENTERS = {-3, 2};
    static final List<Voxel> VOXELS = shape();
    static final List<Cell> OUTER_AIR = outerFaces();
    private FloatingRockPlan() {}

    private static List<Voxel> shape() {
        var cells = new ArrayList<Voxel>(14);
        for (int cx : CENTERS) {
            cells.add(new Voxel(new Cell(cx, 7, 0), Material.TUFF));
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                if (Math.abs(dx) + Math.abs(dz) <= 1) cells.add(new Voxel(new Cell(cx + dx, 8, dz), Material.STONE));
            }
            cells.add(new Voxel(new Cell(cx, 9, 0), Material.MOSS));
        }
        return List.copyOf(cells);
    }

    private static List<Cell> outerFaces() {
        var cells = new ArrayList<Cell>(8);
        for (int cx : CENTERS) {
            // Each diagonal shoulder is already inside the original 3x3 checks.
            // These four further faces of the cardinal arms were not checked.
            cells.add(new Cell(cx-2, 8, 0));
            cells.add(new Cell(cx+2, 8, 0));
            cells.add(new Cell(cx, 8, -2));
            cells.add(new Cell(cx, 8, 2));
        }
        return List.copyOf(cells);
    }

    static boolean fits(int x, int z) { return x >= 5 && x <= 10 && z >= 5 && z <= 10; }

    static boolean ready(Check dry, Check host, Check canWrite) {
        for (int cx : CENTERS) {
            if (!host.at(new Cell(cx, 0, 0))) return false;
            // The apparent shards must not touch nearby slopes or accidentally become hill spires.
            for (int x = cx - 1; x <= cx + 1; x++) for (int z = -1; z <= 1; z++) {
                for (int y = 6; y <= TOP; y++) if (!dry.at(new Cell(x, y, z))) return false;
            }
        }
        for (var cell : OUTER_AIR)
            if (!dry.at(cell)) return false;
        for (var voxel : VOXELS)
            if (!canWrite.at(voxel.cell)) return false;
        return true;
    }
}
