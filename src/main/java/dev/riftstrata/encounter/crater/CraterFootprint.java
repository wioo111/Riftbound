package dev.riftstrata.encounter.crater;

/** At most a 13-cell disc, one block deep, with a guarded untouched margin. */
final class CraterFootprint {
    static final int GUARD = 3;
    private CraterFootprint() {}

    static boolean fitsChunk(int localX, int localZ) {
        return localX >= GUARD && localZ >= GUARD && localX < 16-GUARD && localZ < 16-GUARD;
    }

    static boolean scar(int x, int z) { return x >= -2 && x <= 2 && z >= -2 && z <= 2 && x*x + z*z <= 4; }
    static boolean hollow(int x, int z) { return x >= -1 && x <= 1 && z >= -1 && z <= 1 && Math.abs(x)+Math.abs(z) <= 1; }
}
