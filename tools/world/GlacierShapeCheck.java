package dev.riftstrata.world.landforms;

final class GlacierShapeCheck {
    public static void main(String[] args) {
        int origins = 0;
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
            boolean fits = GlacierShape.fits(x, z);
            if (fits != (x >= 5 && x <= 10 && z >= 5 && z <= 10)) throw new AssertionError("origin gate");
            if (!fits) continue;
            origins++;
            if (!GlacierShape.route(-5, -1) || !GlacierShape.route(5, 1)) throw new AssertionError("unprotected outer end");
            int packed = 0, blue = 0, path = 0;
            for (int dx = -5; dx <= 5; dx++) for (int dz = -4; dz <= 4; dz++) {
                int h = GlacierShape.ribHeight(dx, dz);
                boolean lane = GlacierShape.route(dx, dz);
                if (h != 0 || lane) {
                    if (x + dx < 0 || x + dx > 15 || z + dz < 0 || z + dz > 15)
                        throw new AssertionError("seam");
                }
                if (lane) {
                    path++;
                    if (h != 0) throw new AssertionError("blocked route");
                }
                if (dz == 2) packed += h;
                else if (dz == -2) blue += h;
                else if (h != 0) throw new AssertionError("unexpected rib");
            }
            if (packed != 22 || blue != 6 || path != 33) throw new AssertionError("footprint");
        }
        if (origins != 36) throw new AssertionError("origin count");
        System.out.println("PASS: 36 legal origins, 220 rejected; each 22 packed/6 blue; 33 untouched route columns");
    }
}
