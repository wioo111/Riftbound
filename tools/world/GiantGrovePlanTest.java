package dev.riftstrata.world.landforms;

import java.util.HashSet;
import java.util.Set;

final class GiantGrovePlanTest {
    public static void main(String[] args) {
        int comparisons = 0;
        for (int turn=0; turn<4; turn++) {

            Set<GiantGrovePlan.Cell> footprint = new HashSet<>(), all = new HashSet<>();
            if (!GiantGrovePlan.ready(turn, c -> { all.add(c); return true; },
                    c -> { all.add(c); return true; }, c -> true, footprint::add))
                throw new AssertionError("open baseline " + turn);
            if (footprint.size() != GiantGrovePlan.TRUNK.size() || footprint.size() != 55)
                throw new AssertionError("shape footprint size");
            for (int side : new int[]{-1,1}) for (int x=-5; x<=5; x++) for (int y=-1; y<=1; y++) {
                var c = GiantGrovePlan.rotate(new GiantGrovePlan.Cell(x,y,side*4), turn);
                if (footprint.contains(c)) throw new AssertionError("blocked walking bypass");
                all.add(c);
            }
            for (var c : footprint) {
                if (GiantGrovePlan.ready(turn, b -> !b.equals(c), b -> true, b -> true, b -> true))
                    throw new AssertionError("write overlaps existing block " + c);
                comparisons++;
            }
            for (int side : new int[]{-1,1}) {
                var a = GiantGrovePlan.rotate(new GiantGrovePlan.Cell(-4,0,side*4), turn);
                var b = GiantGrovePlan.rotate(new GiantGrovePlan.Cell(4,0,-side*4), turn);
                if (!GiantGrovePlan.ready(turn, c -> !c.equals(a), c -> true, c -> true, c -> true)
                    || GiantGrovePlan.ready(turn, c -> !c.equals(a)&&!c.equals(b), c -> true, c -> true, c -> true))
                    throw new AssertionError("both bypass ends must have usable route");
                comparisons += 2;
            }
            for (int side : new int[]{-1,1}) for (int exit : new int[]{-5,5}) for (int y=-1;y<=1;y++) {
                var blocked = GiantGrovePlan.rotate(new GiantGrovePlan.Cell(exit,y,side*4), turn);
                var other = GiantGrovePlan.rotate(new GiantGrovePlan.Cell(-5,0,-side*4), turn);
                if (!GiantGrovePlan.ready(turn, c -> !c.equals(blocked), c -> !c.equals(blocked), c -> true, c -> true)
                    || GiantGrovePlan.ready(turn, c -> !c.equals(blocked)&&!c.equals(other),
                        c -> !c.equals(blocked), c -> true, c -> true))
                    throw new AssertionError("one safe bypass suffices; no safe bypass must reject " + blocked);
                comparisons += 2;
            }
            for (int x=0;x<16;x++) for (int z=0;z<16;z++) if (GiantGrovePlan.fits(x,z)) {
                for(var c : all)
                    if (((x+c.x())>>4)!=0 || ((z+c.z())>>4)!=0
                        || ((x-96+c.x())>>4)!=-6 || ((z-128+c.z())>>4)!=-8)
                        throw new AssertionError("chunk seam");
                comparisons++;
            }
        }
        System.out.println("PASS four orientations, 55 non-overlapping writes and protected 11-column bypass; "
            + comparisons + " checks");
    }
}
