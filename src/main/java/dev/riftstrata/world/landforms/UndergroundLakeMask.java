package dev.riftstrata.world.landforms;

import java.util.ArrayList;
import java.util.List;

/** Single-chunk, one-block-deep pool; the verified terrain itself contains the water. */
final class UndergroundLakeMask {
    enum Kind { AIR, WATER, LAMP, SILL }
    record Cell(int x, int y, int z) {}
    record Write(Cell cell, Kind kind) {}

    interface Terrain {
        boolean dryAir(Cell c);
        boolean rock(Cell c);
        boolean canWrite(Cell c);
    }

    private static final int[][] SIDES = {{1,0},{-1,0},{0,1},{0,-1}};
    static final List<Write> WRITES = createWrites();

    private UndergroundLakeMask() {}
    static boolean pond(int x, int z) { return x >= 6 && x <= 10 && z >= 5 && z <= 7; }

    private static boolean open(int x,int y,int z) {
        if (x >= 3 && x <= 12 && z >= 3 && z <= 10 && y >= 1 && y <= 2) return true;
        if (x >= 4 && x <= 11 && z >= 4 && z <= 9 && y == 3) return true;
        return x >= 7 && x <= 8 && z == 11 && y >= 1 && y <= 2;
    }

    static Cell turn(Cell c, int facing) {
        return switch (facing) {
            case 1 -> new Cell(15-c.z(),c.y(),c.x());
            case 2 -> new Cell(15-c.x(),c.y(),15-c.z());
            case 3 -> new Cell(c.z(),c.y(),15-c.x());
            default -> c;
        };
    }

    private static List<Write> createWrites() {
        var out=new ArrayList<Write>();
        for (int x=3;x<=12;x++) for (int z=3;z<=11;z++) for (int y=1;y<=3;y++) {
            if (!open(x,y,z)) continue;
            boolean lamp=y==3 && z==4 && (x==4 || x==11);
            out.add(new Write(new Cell(x,y,z),lamp ? Kind.LAMP : Kind.AIR));
        }
        for (int x=7;x<=8;x++) out.add(new Write(new Cell(x,0,11),Kind.SILL));
        // Sources go last, after all dry air and placement permissions have been verified.
        for(int x=6;x<=10;x++) for(int z=5;z<=7;z++) out.add(new Write(new Cell(x,0,z),Kind.WATER));
        return List.copyOf(out);
    }

    static boolean mouth(Terrain t) {
        for(int x=7;x<=8;x++) for(int z=12;z<=13;z++)
            if (!t.rock(new Cell(x,0,z)) || !t.dryAir(new Cell(x,1,z)) || !t.dryAir(new Cell(x,2,z)))
                return false;
        return true;
    }

    private static boolean dry(Terrain t,Cell c) {
        return t.dryAir(c) || t.rock(c);
    }

    static boolean fits(Terrain t) {
        // Preserve the entire shoreline, viable footpath, and the untouched original mouth floor.
        for(int x=3;x<=12;x++) for(int z=3;z<=10;z++)
            if(!t.rock(new Cell(x,0,z))) return false;
        if (!mouth(t)) return false;
        for(Write w:WRITES) {
            Cell p=w.cell();
            if (!t.canWrite(p)) return false;
            switch(w.kind()) {
                case WATER -> {
                    if(!t.rock(new Cell(p.x(),-1,p.z()))) return false;
                    for(int[] d:SIDES) {
                        int x=p.x()+d[0], z=p.z()+d[1];
                        if(!pond(x,z) && !t.rock(new Cell(x,0,z))) return false;
                    }
                }
                case SILL, LAMP -> { if(!t.rock(p)) return false; }
                case AIR -> { if(!dry(t,p)) return false; }
            }
            if (w.kind()==Kind.AIR || w.kind()==Kind.LAMP) {
                // Reject non-dry neighbors before carving, including any existing aquifer surface.
                if(!dry(t,new Cell(p.x(),p.y()+1,p.z()))) return false;
                for(int[] d:SIDES)
                    if(!dry(t,new Cell(p.x()+d[0],p.y(),p.z()+d[1]))) return false;
            }
        }
        return true;
    }
}
