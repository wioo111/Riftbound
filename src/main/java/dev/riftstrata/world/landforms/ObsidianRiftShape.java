package dev.riftstrata.world.landforms;

/** Original #70 ribs and their existing, unmodified central passage. */
final class ObsidianRiftShape {
    enum Material { BLACKSTONE, BASALT, OBSIDIAN }
    @FunctionalInterface interface Cell { boolean test(int x, int y, int z); }
    private ObsidianRiftShape() {}

    static boolean eligibleCenter(boolean upgrading, boolean starts, boolean references) {
        return !upgrading && !starts && !references;
    }

    static boolean fits(int x, int z) { return x >= 5 && x <= 10 && z >= 5 && z <= 10; }

    static Material material(int x, int y, int z) {
        if (x < -3 || x > 3) return null;
        if (y == 0 && Math.abs(z) == 3) return Material.BASALT;
        if (Math.abs(z) != 2) return null;
        if (y == 0) return Material.BLACKSTONE;
        return y > 0 && y <= 1 + Math.floorMod(x+Integer.signum(z),3) ? Material.OBSIDIAN : null;
    }

    static boolean ready(Cell footing, Cell dryAir) {
        // Width 3, at a common foot height. Checks extend one cell before and beyond both ribs.
        for (int x=-4; x<=4; x++) for (int z=-1; z<=1; z++) {
            if (!footing.test(x,-1,z) || !dryAir.test(x,0,z) || !dryAir.test(x,1,z)) return false;
        }
        for (int x=-3; x<=3; x++) for (int z=-3; z<=3; z++) {
            if (material(x,0,z) == null) continue;
            if (!footing.test(x,-1,z)) return false;
            for (int y=0; y<=3; y++) {
                if (material(x,y,z) != null && !dryAir.test(x,y,z)) return false;
            }
        }
        return true;
    }
}
