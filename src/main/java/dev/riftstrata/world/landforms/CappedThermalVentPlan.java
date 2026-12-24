package dev.riftstrata.world.landforms;

import java.util.ArrayList;
import java.util.List;

/** Optional original bed-flush thermal vent; never occupies an existing route or makes water. */
final class CappedThermalVentPlan {
    enum Material { MAGMA, BLACKSTONE, TUFF }
    record Cell(int x,int y,int z) {}
    record Bed(Cell cell,Material material) {}
    @FunctionalInterface interface Test {boolean has(Cell p);}
    static final int MIN_CAP=2, MAX_CAP=6, PASSAGE_END=5;
    static final int MAX_DESCENT=8, MAX_CANDIDATES=2;
    private static final List<Bed> BED=makeBed();
    private CappedThermalVentPlan() {}
    private static List<Bed> makeBed() {
        var writes=new ArrayList<Bed>(9);
        for(int x=-2;x<=2;x+=2) {
            writes.add(new Bed(new Cell(x,-1,0),Material.MAGMA));
            writes.add(new Bed(new Cell(x,-1,1),Material.BLACKSTONE));
            writes.add(new Bed(new Cell(x,-1,2),Material.TUFF));
        }
        return List.copyOf(writes);
    }
    static List<Bed> bed(){return BED;}
    static Cell rot(Cell c,int turn){
        return switch(turn&3){
            case 1 -> new Cell(-c.z,c.y,c.x);
            case 2 -> new Cell(-c.x,c.y,-c.z);
            case 3 -> new Cell(c.z,c.y,-c.x);
            default -> c;
        };
    }
    static boolean contained(int x,int z,int cx,int cz,int turn){
        // All possible wet/dry approach cells, and every bed write, fit the home chunk.
        int lx=x&15,lz=z&15;
        if(lx<5||lx>10||lz<5||lz>10)return false; // exact original 36 centers
        int mx=(turn&1)==0?PASSAGE_END:2,mz=(turn&1)==0?2:PASSAGE_END;
        return ((x-mx)>>4)==cx&&((x+mx)>>4)==cx&&((z-mz)>>4)==cz&&((z+mz)>>4)==cz;
    }
    /** OCEAN_FLOOR_WG sees the top of a native solid cap, not the water pocket beneath it. */
    static boolean tryBelow(int sampledY,java.util.function.IntPredicate quick,java.util.function.IntPredicate place){
        int checked=0;
        for(int offset=0;offset<=MAX_DESCENT;offset++){
            int y=sampledY-offset;
            if(y<18)break;
            if(y>46||!quick.test(y))continue;
            if(checked++==MAX_CANDIDATES)return false;
            if(place.test(y))return true;
        }
        return false;
    }
    private static boolean has(Test test,int turn,int x,int y,int z){return test.has(rot(new Cell(x,y,z),turn));}
    static boolean ready(int turn,Test floor,Test roof,Test water,Test air,Test host,Test writeAllowed){
        if(!has(host,turn,0,0,0))return false;
        for(var entry:BED){
            var c=entry.cell;
            if(!has(floor,turn,c.x,c.y,c.z)||!has(writeAllowed,turn,c.x,c.y,c.z)
                    ||!has(water,turn,c.x,0,c.z)||!has(host,turn,c.x,0,c.z))return false;
        }
        for(int x=-2;x<=2;x+=2){
            int y=0;
            while(y<=MAX_CAP&&has(water,turn,x,y,0)){
                if(!has(host,turn,x,y,0))return false;
                y++;
            }
            if(y<MIN_CAP||y>MAX_CAP||!has(roof,turn,x,y,0))return false;
        }
        return side(turn,-1,floor,water,host)||side(turn,1,floor,water,host)
                ||side(turn,-1,floor,air,host)||side(turn,1,floor,air,host);
    }
    private static boolean side(int turn,int sign,Test floor,Test clear,Test host){
        for(int x:new int[]{-5,-3,3,5})if(!has(host,turn,x,0,2*sign))return false;
        for(int x=-PASSAGE_END;x<=PASSAGE_END;x++)for(int d=1;d<=2;d++){
            int z=sign*d;
            if(!has(floor,turn,x,-1,z)||!has(clear,turn,x,0,z)||!has(clear,turn,x,1,z))return false;
        }
        return true;
    }
}
