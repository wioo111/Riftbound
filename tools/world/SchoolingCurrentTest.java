package dev.riftstrata.world.abyss;

import java.util.HashSet;
import java.util.Set;

/** Runs against exact production voxel traversal without a game server. */
public final class SchoolingCurrentTest {
    record Cell(int x, int y, int z) {}
    static int checks;

    static void check(boolean ok, String stage) {
        if (!ok) throw new AssertionError(stage);
        checks++;
    }

    public static void main(String[] args) {
        var visited = new HashSet<Cell>();
        check(WaterSweep.allWater(.02, .03, .08, .99, .9, .8, (x,y,z) -> visited.add(new Cell(x,y,z)))
                && visited.equals(Set.of(new Cell(0,0,0))), "open water");
        visited.clear();
        check(WaterSweep.allWater(-1.0, .2, .2, 0.0, .8, .8, (x,y,z) -> visited.add(new Cell(x,y,z)))
                && visited.equals(Set.of(new Cell(-1,0,0))), "face touch at negative boundary");
        check(!WaterSweep.allWater(0.8, .2, .2, 2.1, .8, .8, (x,y,z) -> x != 1),
                "wet start and endpoint do not excuse a dry or solid cell in between");
        check(!WaterSweep.allWater(-.1, .2, .2, 1.5, .8, .8, (x,y,z) -> x >= 0),
                "already in a dry cell even if ahead is water");
        check(!WaterSweep.allWater(15.9, .2, .2, 16.2, .8, .8, (x,y,z) -> x < 16),
                "no loaded adjacent chunk, stop before boundary");
        check(!WaterSweep.allWater(1.2, .2, 1.2, 2.2, .8, 2.2, (x,y,z) -> x != 2 || z != 1),
                "conservative diagonal cuff cannot clip dry blocks");
        check(!WaterSweep.allWater(.2, -.2, .2, .8, 1.1, .8, (x,y,z) -> y >= 0),
                "partial fish body is not all wet");
        visited.clear();
        check(!WaterSweep.allWater(.2, .2, .2, 10.8, .8, .8, (x,y,z) -> visited.add(new Cell(x,y,z)))
                && visited.isEmpty(), "out-of-budget swept box performs no probes");
        check(!WaterSweep.allWater(Double.NaN, 0, 0, 1, 1, 1, (x,y,z) -> true), "NaN rejected");
        check(!WaterSweep.allWater(0, 0, 0, Double.POSITIVE_INFINITY, 1, 1, (x,y,z) -> true), "infinite rejected");
        check(!WaterSweep.allWater(0, 0, 0, 0, 1, 1, (x,y,z) -> true), "empty rejected");
        System.out.println("PASS: " + checks + " schooling-water volume assertions.");
    }
}
