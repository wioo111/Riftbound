package dev.riftstrata.world.landforms;

import java.util.LinkedHashMap;
import java.util.List;

/** Ancient trunk and roots; construction never occupies the retained walking bypass. */
final class GiantGrovePlan {
    enum Material { LOG, ROOT, MOSS }
    record Cell(int x, int y, int z) {}
    record Voxel(Cell cell, Material material) {}
    interface Check { boolean at(Cell cell); }
    static final int TOP = 8;
    private static final int BYPASS_END = 5;
    static final List<Voxel> TRUNK = shape();
    private GiantGrovePlan() {}

    private static List<Voxel> shape() {
        var plan = new LinkedHashMap<Cell, Material>();
        for (int y = 0; y < 7; y++) for (int x = 0; x <= 1; x++) for (int z = 0; z <= 1; z++)
            plan.put(new Cell(x, y, z), Material.LOG);
        for (int d = -3; d <= 3; d++) for (int y = 0; y < 4 - Math.abs(d); y++) {
            plan.putIfAbsent(new Cell(d, y, 0), Material.ROOT);
            plan.putIfAbsent(new Cell(0, y, d), Material.ROOT);
        }
        plan.put(new Cell(0, 7, 0), Material.MOSS);
        // A shorter offset remnant makes the site read as a grove from the trail.
        for (int y = 0; y < 5; y++) plan.put(new Cell(3, y, 3), Material.LOG);
        plan.put(new Cell(2, 0, 3), Material.ROOT);
        plan.put(new Cell(2, 4, 3), Material.LOG);
        plan.put(new Cell(3, 5, 3), Material.MOSS);
        return plan.entrySet().stream().map(e -> new Voxel(e.getKey(), e.getValue())).toList();
    }

    static boolean fits(int x, int z) { return x >= 5 && x <= 10 && z >= 5 && z <= 10; }

    static Cell rotate(Cell p, int turn) {
        return switch (turn) {
            case 1 -> new Cell(-p.z, p.y, p.x);
            case 2 -> new Cell(-p.x, p.y, -p.z);
            case 3 -> new Cell(p.z, p.y, -p.x);
            default -> p;
        };
    }

    static boolean ready(int turn, Check dry, Check floor, Check host, Check write) {
        for (var v : TRUNK) {
            var c = rotate(v.cell, turn);
            if (!dry.at(c) || !write.at(c) || (c.y == 0 && !floor.at(new Cell(c.x, -1, c.z))))
                return false;
        }
        return lane(-1, turn, dry, floor, host) || lane(1, turn, dry, floor, host);
    }

    private static final List<Cell> CENTER_OFFSETS=List.of(
        new Cell(0,0,0), new Cell(0,0,-1), new Cell(1,0,0), new Cell(0,0,1), new Cell(-1,0,0));

    static <T> T firstCenter(int localX,int localZ,java.util.function.Function<Cell,T> probe) {
        if(!fits(localX,localZ)) return null;
        for(var offset:CENTER_OFFSETS) {
            if(!fits(localX+offset.x(),localZ+offset.z())) continue;
            var selected=probe.apply(offset);
            if(selected!=null) return selected;
        }
        return null;
    }

    static int firstReady(int preferred, java.util.function.IntPredicate admit) {
        for(int offset=0; offset<4; offset++) {
            int turn=(preferred+offset)&3;
            if(admit.test(turn)) return turn;
        }
        return -1;
    }

    private static boolean lane(int side, int turn, Check dry, Check floor, Check host) {
        // Verify one more natural column beyond each end of the original lane.
        // This prevents accepting a path that is capped immediately outside the checks.
        for (int x = -BYPASS_END; x <= BYPASS_END; x++) {
            if (!floor.at(rotate(new Cell(x, -1, 4*side), turn))) return false;
            for (int y = 0; y <= 1; y++) if (!dry.at(rotate(new Cell(x, y, 4*side), turn))) return false;
        }
        return host.at(rotate(new Cell(-4, 0, 4*side), turn))
            && host.at(rotate(new Cell(4, 0, 4*side), turn));
    }
}
