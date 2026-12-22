package dev.riftstrata.world.landforms;

/** Adds two room profiles entirely inside the previously validated crystal write mask. */
final class CrystalRoomShape {
    private CrystalRoomShape() {}
    static boolean gallery(int chunkX, int chunkZ, int floorY) {
        return ((chunkX * 17 ^ chunkZ ^ floorY) & 1) == 0;
    }
    static int originalCrown(int x, int z) {
        return x == 2 || x == 13 || z == 2 || z == 10 ? 3 : 5;
    }
    static int crown(boolean gallery, int x, int z) {
        int variant;
        if (gallery) variant = x >= 5 && x <= 10 ? 5 : Math.abs(z - 6) <= 2 ? 4 : 3;
        else {
            int radius = Math.abs(2 * x - 15) + Math.abs(2 * z - 12);
            variant = radius < 10 ? 5 : radius < 16 ? 4 : 3;
        }
        return Math.min(variant, originalCrown(x, z));
    }
    static int crystalBaseHeight(boolean gallery, int x, int z) {
        return !gallery && ((z == 6) == (x == 3)) ? 2 : 1;
    }
    static int lightWall(boolean gallery, int z) {
        return gallery || z == 4 ? 2 : 13;
    }
}
