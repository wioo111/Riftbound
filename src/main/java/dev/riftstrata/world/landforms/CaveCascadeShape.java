package dev.riftstrata.world.landforms;

import java.util.ArrayList;
import java.util.List;

/** The old #70 clear spring, with a fully closed two-cell water column. */
final class CaveCascadeShape {
    enum Material { TUFF, CALCITE, GLASS, SOURCE, FALLING }
    record Voxel(int x,int y,int z,Material material) {}
    @FunctionalInterface interface Check { boolean test(int x,int y,int z); }
    private static final List<Voxel> DRY=makeContainment();
    private static final List<Voxel> WET=List.of(
        new Voxel(0,1,0,Material.FALLING),new Voxel(0,2,0,Material.SOURCE));
    private CaveCascadeShape() {}
    static List<Voxel> containment() { return DRY; }
    static List<Voxel> liquid() { return WET; }
    static boolean fits(int x,int z) { return x>=5 && x<=10 && z>=5 && z<=10; }

    private static List<Voxel> makeContainment() {
        var cells=new ArrayList<Voxel>(13);
        cells.add(new Voxel(0,0,0,Material.TUFF));
        for(int x=1;x<=3;x++) cells.add(new Voxel(x,0,0,Material.CALCITE));
        for(int y=1;y<=2;y++) for(int d=-1;d<=1;d+=2) {
            cells.add(new Voxel(d,y,0,Material.GLASS));
            cells.add(new Voxel(0,y,d,Material.GLASS));
        }
        cells.add(new Voxel(0,3,0,Material.GLASS));
        return List.copyOf(cells);
    }

    static boolean ready(Check dry,Check supported,Check cave) {
        if (!cave.test(0,0,0)) return false;
        for(var c:DRY) {
            if (!dry.test(c.x,c.y,c.z) || c.y==0 && !supported.test(c.x,-1,c.z)) return false;
        }
        for(var c:WET) if (!dry.test(c.x,c.y,c.z)) return false;
        return side(-1,dry,supported) || side(1,dry,supported);
    }

    private static boolean side(int s,Check dry,Check supported) {
        // The landmark stays cave-hosted at its centre; existing walkable egress may cross a biome border.
        for(int x=-3;x<=4;x++) for(int dz=2;dz<=3;dz++) {
            int z=s*dz;
            if (!supported.test(x,-1,z) || !dry.test(x,0,z) || !dry.test(x,1,z)) return false;
        }
        return true;
    }

    static boolean allWritable(Check write) {
        for(var c:DRY) if(!write.test(c.x,c.y,c.z)) return false;
        for(var c:WET) if(!write.test(c.x,c.y,c.z)) return false;
        return true;
    }

    static boolean sealReady(Check seal) {
        for(var c:DRY) if (!seal.test(c.x,c.y,c.z)) return false;
        return true;
    }
}
