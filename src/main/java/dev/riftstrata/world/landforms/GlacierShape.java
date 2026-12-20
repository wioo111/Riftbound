package dev.riftstrata.world.landforms;
final class GlacierShape {
    private GlacierShape() {}
    static boolean fits(int x, int z) { return x >= 5 && x <= 10 && z >= 5 && z <= 10; }
    static int ribHeight(int dx, int dz) {
        if (dx < -3 || dx > 3) return 0;
        int height = 2 + Math.floorMod(dx * 2, 4);
        if (dz == 2) return height;
        return dz == -2 && (dx & 1) == 0 ? height : 0;
    }
    static boolean route(int dx, int dz) {
        return dx >= -5 && dx <= 5 && dz >= -1 && dz <= 1;
    }
}
