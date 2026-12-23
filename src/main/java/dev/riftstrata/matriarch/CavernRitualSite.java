package dev.riftstrata.matriarch;

/** Geometry for a W03 crystal cavern ritual. Reads only known marker coordinates. */
final class CavernRitualSite {
    enum Marker { LIGHT, CALCITE, AMETHYST, CLUSTER_UP, TUFF, OTHER }
    record Pos(int x, int y, int z) {
        Pos add(Pos other) { return new Pos(x+other.x,y+other.y,z+other.z); }
        Pos minus(Pos other) { return new Pos(x-other.x,y-other.y,z-other.z); }
        Pos above(int d) { return new Pos(x,y+d,z); }
    }
    record Space(double x0,double y0,double z0,double x1,double y1,double z1) {}

    interface Markers { Marker at(Pos p); }

    interface Clearance {
        boolean loaded(Pos p);
        boolean validVolume(Space space);
        boolean supported(Pos p);
    }

    private static final int[] SIDES={3,12}, ROWS={3,6,9};
    private CavernRitualSite() {}

    static Pos match(Pos clicked,Markers world) {
        for (int face=0;face<4;face++) for (int x:SIDES) for (int z:ROWS) {
            Pos low=clicked.minus(rotate(face,x,2,z));
            if (legacySignature(low,face,world) || room(low,face,true,world)
                    || modernHeight(false,x,z)==1 && room(low,face,false,world))
                return low.add(rotate(face,8,1,6));
            if (modernHeight(false,x,z)==2) {
                Pos high=clicked.minus(rotate(face,x,3,z));
                if (room(high,face,false,world)) return high.add(rotate(face,8,1,6));
            }
        }
        return null;
    }

    static boolean matchesCenter(Pos center,Markers world) {
        for (int face=0;face<4;face++) {
            Pos base=center.minus(rotate(face,8,1,6));
            if (legacySignature(base,face,world) || room(base,face,true,world) || room(base,face,false,world))
                return true;
        }
        return false;
    }

    // These are the two published dry-room layouts, independent of how a version selects one.
    // The earlier roof-lamp layout is still handled separately for genuinely existing chunks.
    private static int modernHeight(boolean gallery,int x,int z) {
        return !gallery && ((z==6)==(x==3)) ? 2 : 1;
    }

    private static boolean room(Pos base,int face,boolean gallery,Markers world) {
        for (int z:new int[]{4,9}) {
            int x=gallery || z==4 ? 2 : 13;
            Pos floor=base.add(rotate(face,x,0,z));
            if (world.at(floor.above(2))!=Marker.LIGHT || world.at(floor)!=Marker.CALCITE
                    || world.at(floor.above(1))!=Marker.CALCITE || world.at(floor.above(3))!=Marker.TUFF)
                return false;
        }
        for (int x:SIDES) for (int z:ROWS) {
            Pos floor=base.add(rotate(face,x,0,z));
            int h=modernHeight(gallery,x,z);
            if (world.at(floor)!=Marker.CALCITE || world.at(floor.above(1))!=Marker.AMETHYST
                    || h==2 && world.at(floor.above(2))!=Marker.AMETHYST
                    || world.at(floor.above(h+1))!=Marker.CLUSTER_UP) return false;
        }
        return true;
    }

    private static boolean legacySignature(Pos base,int face,Markers world) {
        if (world.at(base.add(rotate(face,8,4,4)))!=Marker.LIGHT
                || world.at(base.add(rotate(face,8,4,9)))!=Marker.LIGHT) return false;
        int pairs=0;
        for (int row:ROWS) if (stack(base.add(rotate(face,3,0,row)),world)
                && stack(base.add(rotate(face,12,0,row)),world) && ++pairs>=2) return true;
        return false;
    }

    private static boolean stack(Pos p,Markers world) {
        return world.at(p.above(2))==Marker.CLUSTER_UP && world.at(p.above(1))==Marker.AMETHYST && world.at(p)==Marker.CALCITE;
    }

    static Pos rotate(int face,int x,int y,int z) {
        return switch(face) {
            case 1 -> new Pos(15-z,y,x);
            case 2 -> new Pos(15-x,y,15-z);
            case 3 -> new Pos(z,y,15-x);
            default -> new Pos(x,y,z);
        };
    }

    static boolean fits(Pos center,int minY,int maxY,Clearance world) {
        if (center.y<=minY || center.y+3>=maxY) return false;
        double x=center.x+.5,y=center.y,z=center.z+.5;
        Space s=new Space(x-1.38,y,z-1.38,x+1.38,y+2.86,z+1.38);
        for (double sx:new double[]{s.x0,s.x1}) for (double sz:new double[]{s.z0,s.z1})
            if (!world.loaded(new Pos((int)Math.floor(sx),center.y,(int)Math.floor(sz)))) return false;
        return world.validVolume(s) && world.supported(center.above(-1));
    }
}
