package dev.riftstrata.world.landforms;

import java.util.HashSet;
import java.util.Set;

final class FloatingRockPlanTest {
    public static void main(String[] args) {
        Set<FloatingRockPlan.Cell> guarded = new HashSet<>(), written = new HashSet<>();
        Set<FloatingRockPlan.Cell> hosts = new HashSet<>();
        if (!FloatingRockPlan.ready(c -> guarded.add(c), c -> hosts.add(c), c -> written.add(c))
                || guarded.size() != 98 || hosts.size() != 2 || written.size() != 14
                || !guarded.containsAll(written)) throw new AssertionError("preflight footprint");
        for(var blocked:guarded)
            if (FloatingRockPlan.ready(c -> !c.equals(blocked), c -> true, c -> true))
                throw new AssertionError("obstructed clearance " + blocked);
        for(var blocked:hosts)
            if (FloatingRockPlan.ready(c -> true, c -> !c.equals(blocked), c -> true))
                throw new AssertionError("invalid host " + blocked);
        for(var blocked:written)
            if (FloatingRockPlan.ready(c -> true, c -> true, c -> !c.equals(blocked)))
                throw new AssertionError("write rejected " + blocked);
        int origins = 0;
        for(int x=0;x<16;x++) for(int z=0;z<16;z++) if (FloatingRockPlan.fits(x,z)) {
            origins++;
            for(var c:guarded)
                if ((x+c.x())>>4 != 0 || (z+c.z())>>4 != 0
                        || ((x-32+c.x())>>4) != -2 || ((z-48+c.z())>>4) != -3)
                    throw new AssertionError("crossed chunk");
        }
        if (origins!=36) throw new AssertionError("center bound");
        for (int r=0; r<4; r++) {
            final int turns=r;
            if (!FloatingRockPlan.ready(c->true,c->true,c->true))
                throw new AssertionError("open reference "+r);
            for (var face : FloatingRockPlan.OUTER_AIR) {
                var slope=turn(face,r);
                if (FloatingRockPlan.ready(c->!slope.equals(turn(c,turns)),c->true,c->true))
                    throw new AssertionError("ridge contact "+slope);
            }
        }
        System.out.println("PASS 14 writes/98 dry sky cells/2 host samples; 36 legal centers incl. negative chunks and 32 face blockers");
    }

    private static FloatingRockPlan.Cell turn(FloatingRockPlan.Cell c, int r) {
        return switch (r) {
            case 1 -> new FloatingRockPlan.Cell(-c.z(),c.y(),c.x());
            case 2 -> new FloatingRockPlan.Cell(-c.x(),c.y(),-c.z());
            case 3 -> new FloatingRockPlan.Cell(c.z(),c.y(),-c.x());
            default -> c;
        };
    }
}
