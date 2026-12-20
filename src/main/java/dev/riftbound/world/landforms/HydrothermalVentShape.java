package dev.riftbound.world.landforms;

import java.util.ArrayList;
import java.util.List;

final class HydrothermalVentShape {
    enum Material { MAGMA, BLACKSTONE, TUFF }
    record Bed(int x,int y,int z,Material material) {}
    @FunctionalInterface interface Check { boolean test(int x,int y,int z); }
    static final int MIN_CAP=2, MAX_CAP=6;
    static final int PASSAGE_END=5;
    private static final List<Bed> BED=makeBed();
    private HydrothermalVentShape() {}
    private static List<Bed> makeBed() {
        var r=new ArrayList<Bed>(9);
        for(int x=-2;x<=2;x+=2) {
            r.add(new Bed(x,-1,0,Material.MAGMA));
            r.add(new Bed(x,-1,1,Material.BLACKSTONE));
            r.add(new Bed(x,-1,2,Material.TUFF));
        }
        return List.copyOf(r);
    }
    static List<Bed> bed() { return BED; }
    static boolean fits(int x,int z) { return x>=5 && x<=10 && z>=5 && z<=10; }

    static boolean ready(Check floor,Check hardRoof,Check source,Check air,Check host) {
        if (!host.test(0,0,0)) return false;
        for(var b:BED) if (!floor.test(b.x,b.y,b.z) || !source.test(b.x,0,b.z)) return false;
        // A contiguous natural water stack must end in dry, sturdy native rock.
        // No generated roof and no intentional bubble/scheduling code.
        for(int x=-2;x<=2;x+=2) {
            int y=0;
            while (y<=MAX_CAP && source.test(x,y,0)) y++;
            if (y<MIN_CAP || y>MAX_CAP || !hardRoof.test(x,y,0)) return false;
        }
        return side(-1,floor,source,host)||side(1,floor,source,host)
            ||side(-1,floor,air,host)||side(1,floor,air,host);
    }

    private static boolean side(int sign,Check floor,Check clear,Check host) {
        if (!host.test(-3,0,2*sign) || !host.test(3,0,2*sign)
                || !host.test(-PASSAGE_END,0,2*sign) || !host.test(PASSAGE_END,0,2*sign)) return false;
        // Verify both 2x2 approach/return pads as well as the central lane.
        // Their outer edges stay in the origin chunk even at the 5/10 center extrema.
        for(int x=-PASSAGE_END;x<=PASSAGE_END;x++) for(int d=1;d<=2;d++) {
            int z=sign*d;
            if (!floor.test(x,-1,z) || !clear.test(x,0,z) || !clear.test(x,1,z)) return false;
        }
        return true;
    }
}
