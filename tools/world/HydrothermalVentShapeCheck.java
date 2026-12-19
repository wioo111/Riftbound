package dev.riftbound.world.landforms;

import java.util.*;

final class HydrothermalVentShapeCheck {
    record P(int x,int y,int z){}
    private static final int[][] DIRECTIONS={{1,0,0},{-1,0,0},{0,1,0},{0,-1,0},{0,0,1},{0,0,-1}};
    public static void main(String[] args) {
        var old=historicalSourceFootprint();
        var oldWrites=new HashSet<P>();
        for(int x=-2;x<=2;x+=2) for(int[] cell : new int[][]{{0,0},{0,1},{1,1}})
            oldWrites.add(new P(x,cell[0],cell[1]));
        if(!old.containsAll(oldWrites)||!reachable(old)) throw new AssertionError("invalid historical fixture");
        var historicalAfter=new HashSet<>(old);
        historicalAfter.removeAll(oldWrites);
        if(reachable(historicalAfter)) throw new AssertionError("old throat failure not caught");

        var writes=new HashSet<P>();
        for(var b:HydrothermalVentShape.bed()) {
            if(b.y()!=-1||!writes.add(new P(b.x(),b.y(),b.z()))) throw new AssertionError("not bed-flush");
            old.add(new P(b.x(),0,b.z())); // Extend only for the hypothetical new palette prerequisites.
        }
        if(writes.size()!=9||!Collections.disjoint(writes,old)) throw new AssertionError("new solids in swimmable throat");
        var newAfter=new HashSet<>(old);newAfter.removeAll(writes);
        if(!reachable(newAfter))throw new AssertionError("new mask blocks the historical exit");
        // A hard natural top & nine sturdy, already-solid target bed sites do not
        // establish a safe alternate route at this old chamber. Placement must hold.
        if(HydrothermalVentShape.ready((x,y,z)->y==-1,(x,y,z)->y==6,
            (x,y,z)->old.contains(new P(x,y,z)),(x,y,z)->false,(x,y,z)->true))
            throw new AssertionError("original narrow chamber not rejected");

        var water=new HashSet<P>();
        var bed=new HashSet<>(writes);
        for(var b:HydrothermalVentShape.bed())water.add(new P(b.x(),0,b.z()));
        for(int x=-2;x<=2;x+=2) for(int y=0;y<=2;y++)water.add(new P(x,y,0));
        for(int x=-3;x<=3;x++) for(int z=1;z<=2;z++) {
            bed.add(new P(x,-1,z));water.add(new P(x,0,z));water.add(new P(x,1,z));
        }
        HydrothermalVentShape.Check feet=(x,y,z)->bed.contains(new P(x,y,z));
        HydrothermalVentShape.Check source=(x,y,z)->water.contains(new P(x,y,z));
        HydrothermalVentShape.Check rock=(x,y,z)->y==3&&z==0&&(x%2)==0;
        HydrothermalVentShape.Check yes=(x,y,z)->true,no=(x,y,z)->false;
        if(!HydrothermalVentShape.ready(feet,rock,source,no,yes)) throw new AssertionError("safe local wet case rejected");
        if(HydrothermalVentShape.ready(feet,no,source,no,yes)
            || HydrothermalVentShape.ready(feet,rock,(x,y,z)->(z==0&&y>=0)||source.test(x,y,z),no,yes))
            throw new AssertionError("open or too-long shaft allowed");
        if(HydrothermalVentShape.ready(feet,rock,source,no,(x,y,z)->x!=-3))
            throw new AssertionError("no biome-correct exit allowed");
        if(HydrothermalVentShape.ready((x,y,z)->(x!=0||z!=1)&&feet.test(x,y,z),rock,source,no,yes))
            throw new AssertionError("bed vacancy or original water replacement allowed");
        if(HydrothermalVentShape.ready(feet,rock,(x,y,z)->(y!=1||z!=2)&&source.test(x,y,z),no,yes))
            throw new AssertionError("blocked head/wet exit allowed");

        // Different original route, a dry pair on the other side; the outlet
        // guard does not ask to flood the existing pocket in order to survive.
        var dry=new HashSet<P>();
        for(int x=-3;x<=3;x++) for(int z=-2;z<=-1;z++) {
            bed.add(new P(x,-1,z)); dry.add(new P(x,0,z));dry.add(new P(x,1,z));
        }
        if(!HydrothermalVentShape.ready(feet,rock,(x,y,z)->(y!=1||z!=2)&&source.test(x,y,z),
            (x,y,z)->dry.contains(new P(x,y,z)),yes))
            throw new AssertionError("continuous original dry pocket rejected");

        int legal=0;
        for(int x=0;x<16;x++)for(int z=0;z<16;z++) if(HydrothermalVentShape.fits(x,z)) {
            legal++;
            for(int u=-3;u<=3;u++)for(int v=-2;v<=2;v++)
                if(x+u<0||x+u>15||z+v<0||z+v>15) throw new AssertionError("seam");
        }
        if(legal!=36) throw new AssertionError("wrong origin gate");
        System.out.println("PASS exact old throat counterexample, unchanged bed-only swim volume, closed bounded magma shafts, separate wet/dry routes, seam and per-condition negatives");
    }

    private static Set<P> historicalSourceFootprint() {
        var source=new HashSet<P>();
        for(int x=-2;x<=2;x+=2) {
            for(int y=0;y<=5;y++)source.add(new P(x,y,0));
            source.add(new P(x,0,1));source.add(new P(x,1,1));
        }
        for(int y=0;y<=1;y++)for(int z=2;z<=3;z++)source.add(new P(0,y,z));
        return source;
    }

    static boolean reachable(Set<P> roots) {
        var queue=new ArrayDeque<P>();
        var seen=new HashSet<P>();
        queue.add(new P(0,1,0));seen.add(new P(0,1,0));
        while(!queue.isEmpty()) {
            var p=queue.remove();
            if(p.equals(new P(0,1,2))) return true;
            for(var d:DIRECTIONS) {
                var q=new P(p.x+d[0],p.y+d[1],p.z+d[2]);
                if(roots.contains(q)&&seen.add(q))queue.add(q);
            }
        }
        return false;
    }
}
