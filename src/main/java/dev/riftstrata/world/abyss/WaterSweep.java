package dev.riftstrata.world.abyss;

/** Conservative half-open voxel coverage, bounded before querying any game state. */
final class WaterSweep {
    private static final int MAX_AXIS_CELLS = 4;
    private WaterSweep() {}

    @FunctionalInterface
    interface WaterCell {
        boolean test(int x, int y, int z);
    }

    static boolean allWater(double loX, double loY, double loZ, double hiX, double hiY, double hiZ, WaterCell water) {
        if (!Double.isFinite(loX) || !Double.isFinite(loY) || !Double.isFinite(loZ)
                || !Double.isFinite(hiX) || !Double.isFinite(hiY) || !Double.isFinite(hiZ)
                || loX >= hiX || loY >= hiY || loZ >= hiZ
                || loX <= Integer.MIN_VALUE || loY <= Integer.MIN_VALUE || loZ <= Integer.MIN_VALUE
                || hiX >= Integer.MAX_VALUE || hiY >= Integer.MAX_VALUE || hiZ >= Integer.MAX_VALUE) return false;
        int x0 = (int) Math.floor(loX), y0 = (int) Math.floor(loY), z0 = (int) Math.floor(loZ);
        // A box touching a cell face without entering that cell must not reject adjacent dry blocks.
        int x1 = (int) Math.ceil(hiX) - 1, y1 = (int) Math.ceil(hiY) - 1, z1 = (int) Math.ceil(hiZ) - 1;
        if ((long) x1 - x0 >= MAX_AXIS_CELLS || (long) y1 - y0 >= MAX_AXIS_CELLS
                || (long) z1 - z0 >= MAX_AXIS_CELLS) return false;
        for (int x = x0; x <= x1; x++) {
            for (int y = y0; y <= y1; y++) {
                for (int z = z0; z <= z1; z++) {
                    if (!water.test(x, y, z)) return false;
                }
            }
        }
        return true;
    }
}
