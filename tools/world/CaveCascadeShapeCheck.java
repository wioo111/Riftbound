package dev.riftstrata.world.landforms;

import java.util.*;

final class CaveCascadeShapeCheck {
    record P(int x,int y,int z) {}
    private static final int[][] SIDES={{1,0,0},{-1,0,0},{0,1,0},{0,-1,0},{0,0,1},{0,0,-1}};
    public static void main(String[] args) {
        var dry=new HashSet<P>();
        var liquid=new HashSet<P>();
        for(var c:CaveCascadeShape.containment()) if(!dry.add(new P(c.x(),c.y(),c.z()))) throw new AssertionError("duplicate dry voxel");
        for(var c:CaveCascadeShape.liquid()) if(!liquid.add(new P(c.x(),c.y(),c.z()))) throw new AssertionError("duplicate liquid voxel");
        if(dry.size()!=13 || liquid.size()!=2 || !Collections.disjoint(dry,liquid))
            throw new AssertionError("invalid containment split");
        int outside=0;
        for(var c:liquid) for(var d:SIDES) {
            var p=new P(c.x+d[0],c.y+d[1],c.z+d[2]);
            if(!liquid.contains(p)) {
                outside++;
                if(!dry.contains(p)) throw new AssertionError("open wet face " + p);
            }
        }
        if(outside!=10 || CaveCascadeShape.liquid().get(0).material()!=CaveCascadeShape.Material.FALLING
                || CaveCascadeShape.liquid().get(1).material()!=CaveCascadeShape.Material.SOURCE)
            throw new AssertionError("wet order");
        if(!CaveCascadeShape.ready((x,y,z)->true,(x,y,z)->true,(x,y,z)->true))
            throw new AssertionError("baseline geometry");
        var writes=new HashSet<>(dry);writes.addAll(liquid);
        if(!CaveCascadeShape.allWritable((x,y,z)->true)) throw new AssertionError("writable fixture");
        for(var p:writes)
            if(CaveCascadeShape.allWritable((x,y,z)->!p.equals(new P(x,y,z))))
                throw new AssertionError("known blocked target would enter write loop: "+p);

        for(var p:writes)
            if(CaveCascadeShape.ready((x,y,z)->!p.equals(new P(x,y,z)),(x,y,z)->true,(x,y,z)->true))
                throw new AssertionError("occupied/wet target allowed");
        for(var p:dry)
            if(CaveCascadeShape.sealReady((x,y,z)->!p.equals(new P(x,y,z))))
                throw new AssertionError("missing dry seal allowed");
        for(int x=-2;x<=3;x++) for(int z=2;z<=3;z++) for(int h=0;h<=1;h++) {
            if (writes.contains(new P(x,h,z)) || writes.contains(new P(x,h,-z))) throw new AssertionError("sealed path");
        }
        if(!CaveCascadeShape.ready((x,y,z)->z>-2,(x,y,z)->true,(x,y,z)->true)
            || CaveCascadeShape.ready((x,y,z)->Math.abs(z)<2,(x,y,z)->true,(x,y,z)->true)
            || CaveCascadeShape.ready((x,y,z)->true,(x,y,z)->x!=0||z!=0,(x,y,z)->true)
            || CaveCascadeShape.ready((x,y,z)->true,(x,y,z)->true,(x,y,z)->false))
            throw new AssertionError("route/support/biome guard");
        int origins=0;
        for(int x=0;x<16;x++) for(int z=0;z<16;z++) if(CaveCascadeShape.fits(x,z)) {
            origins++;
            for(int u=-2;u<=3;u++) for(int v=-3;v<=3;v++)
                if(x+u<0||x+u>15||z+v<0||z+v>15) throw new AssertionError("chunk seam");
        }
        if(origins!=36) throw new AssertionError("origin gate");
        System.out.println("PASS 13 containment + 2 water, all 10 exterior wet faces sealed, 15 occupied and 13 seal negatives, both path/floor/biome directions and 36 in-chunk centers");
    }
}

