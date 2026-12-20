package dev.riftstrata.encounter.crater;

public final class CraterFootprintTest {
    public static void main(String[] args) {
        int sites = 0, scar = 0, hollow = 0;
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
            if (!CraterFootprint.fitsChunk(x, z)) continue;
            sites++;
            for (int dx = -CraterFootprint.GUARD; dx <= CraterFootprint.GUARD; dx++)
                for (int dz = -CraterFootprint.GUARD; dz <= CraterFootprint.GUARD; dz++)
                    if (x + dx < 0 || x + dx >= 16 || z + dz < 0 || z + dz >= 16)
                        throw new AssertionError("Guard must stay within the generating chunk");
        }
        for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) {
            if (CraterFootprint.scar(x, z)) scar++;
            if (CraterFootprint.hollow(x, z)) {
                hollow++;
                if (!CraterFootprint.scar(x, z)) throw new AssertionError("Hollow must be inside the scar");
            }
            if (CraterFootprint.scar(x, z) != CraterFootprint.scar(-x, -z))
                throw new AssertionError("Crater symmetry");
        }
        if (sites != 100 || scar != 13 || hollow != 5) throw new AssertionError("Expected fixed, small area");
        System.out.println("PASS: all 256 candidate centres, 4,900 within-chunk guard checks, 13 scar/5 hollow cells");
    }
}
