package dev.riftstrata.world.landforms;

import java.util.List;

/** Pale mineral lips lead around two distinct inactive chimneys in open water. */
final class MineralSeepPlan {
    enum Kind { BASALT, CALCITE, TUFF, PICKLE_1, PICKLE_2, PICKLE_3 }
    record Cell(int x,int y,int z) {}
    record Write(Cell at,Kind block) {}
    interface Test {boolean has(Cell c);}
    private static Write at(int x,int y,int z,Kind kind){return new Write(new Cell(x,y,z),kind);}
    static final List<Write> SHAPE=List.of(
        at(-3,0,1,Kind.TUFF), at(-2,0,0,Kind.BASALT), at(-2,1,0,Kind.BASALT), at(-2,2,0,Kind.CALCITE),
        at(-2,0,1,Kind.CALCITE), at(-2,1,1,Kind.PICKLE_3),
        at(-1,0,0,Kind.CALCITE), at(-1,1,0,Kind.PICKLE_2),
        at(2,0,-1,Kind.BASALT), at(2,1,-1,Kind.CALCITE),
        at(2,0,0,Kind.TUFF), at(2,1,0,Kind.PICKLE_2),
        at(3,0,-1,Kind.CALCITE), at(3,1,-1,Kind.PICKLE_1));
    static Cell rot(Cell c,int turns){
        return switch(turns&3){
            case 1 -> new Cell(-c.z,c.y,c.x);
            case 2 -> new Cell(-c.x,c.y,-c.z);
            case 3 -> new Cell(c.z,c.y,-c.x);
            default -> c;
        };
    }
    private static final int APPROACH_END=4;
    static boolean contained(int x,int z,int cx,int cz){
        return ((x-3)>>4)==cx&&((x+3)>>4)==cx&&((z-3)>>4)==cz&&((z+3)>>4)==cz;
    }
    static boolean approachesContained(int x,int z,int cx,int cz,int turn){
        if(!contained(x,z,cx,cz))return false;
        // Rotation swaps the long approach axis, not the old 14-write envelope.
        return (turn&1)==0
            ? ((z-APPROACH_END)>>4)==cz&&((z+APPROACH_END)>>4)==cz
            : ((x-APPROACH_END)>>4)==cx&&((x+APPROACH_END)>>4)==cx;
    }
    static boolean ready(int turn,Test water,Test floor,Test host,Test writeAllowed){
        for(int x=0;x<=1;x++)for(int z=-APPROACH_END;z<=APPROACH_END;z++) {
            if(!floor.has(rot(new Cell(x,-1,z),turn)))return false;
            for(int y=0;y<=3;y++){
                var c=rot(new Cell(x,y,z),turn);
                if(!water.has(c)||!host.has(c))return false;
            }
        }
        for(var row:SHAPE){
            var c=rot(row.at,turn);
            if(!water.has(c)||!host.has(c)||!writeAllowed.has(c))return false;
            if(c.y==0&&!floor.has(new Cell(c.x,-1,c.z)))return false;
            // Remain in fully wet source water above the projected solids, not a water surface or cave pocket.
            var above=new Cell(c.x,3,c.z);
            if(!water.has(above)||!host.has(above))return false;
        }
        return true;
    }
}
