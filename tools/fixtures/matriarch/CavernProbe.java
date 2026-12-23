package dev.riftstrata.matriarch;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import static dev.riftstrata.matriarch.CavernRitualSite.*;

public final class CavernProbe {
    private static final Pos ORIGIN=new Pos(-25,-24,9);

    // Independent coordinate table transcribed from W03 CaveLandform; do not call rotate() to build the fixture.
    private static Pos fixture(int rotation,int x,int y,int z) {
        int[] xs={x,15-z,15-x,z}, zs={z,x,15-z,15-x};
        return new Pos(ORIGIN.x()+xs[rotation],ORIGIN.y()+y,ORIGIN.z()+zs[rotation]);
    }

    private static Map<Pos,Marker> cavern(int rotation) {
        Map<Pos,Marker> map=new HashMap<>();
        for(int z:new int[]{3,6,9}) for(int x:new int[]{3,12}) {
            map.put(fixture(rotation,x,0,z),Marker.CALCITE);
            map.put(fixture(rotation,x,1,z),Marker.AMETHYST);
            map.put(fixture(rotation,x,2,z),Marker.CLUSTER_UP);
        }
        for(int z:new int[]{4,9}) map.put(fixture(rotation,8,4,z),Marker.LIGHT);
        return map;
    }

    private static Map<Pos,Marker> dryModern(int rotation,boolean gallery) {
        Map<Pos,Marker> map=new HashMap<>();
        int[] zRows={3,6,9};
        int[] left=gallery?new int[]{1,1,1}:new int[]{1,2,1};
        int[] right=gallery?new int[]{1,1,1}:new int[]{2,1,2};
        for(int i=0;i<3;i++) for(int x:new int[]{3,12}) {
            int height=(x==3?left:right)[i], z=zRows[i];
            map.put(fixture(rotation,x,0,z),Marker.CALCITE);
            for(int y=1;y<=height;y++)map.put(fixture(rotation,x,y,z),Marker.AMETHYST);
            map.put(fixture(rotation,x,height+1,z),Marker.CLUSTER_UP);
        }
        for(int z:new int[]{4,9}) {
            int x=z==4||gallery?2:13;
            map.put(fixture(rotation,x,0,z),Marker.CALCITE);
            map.put(fixture(rotation,x,1,z),Marker.CALCITE);
            map.put(fixture(rotation,x,2,z),Marker.LIGHT);
            map.put(fixture(rotation,x,3,z),Marker.TUFF);
        }
        return map;
    }

    private static Markers probe(Map<Pos,Marker> data) { return p -> data.getOrDefault(p,Marker.OTHER); }

    private static final class MockSpace implements Clearance {
        final Set<Pos> queried=new HashSet<>();
        boolean volume=true, floor=true, requiredVolume=true;
        Pos unloaded;
        int volumes, supports;
        Space last;

        @Override public boolean loaded(Pos p) { queried.add(p); return !p.equals(unloaded); }
        @Override public boolean validVolume(Space s) { ++volumes; last=s; return volume; }
        @Override public boolean supported(Pos p) {
            if (requiredVolume) assert volumes==1 && last.y0()-1==p.y();
            ++supports;
            return floor;
        }
    }

    public static void main(String[] args) {
        for(int rot=0;rot<4;rot++) {
            Map<Pos,Marker> copied=cavern(rot);
            Pos center=fixture(rot,8,1,6);
            for(int x:new int[]{3,12}) for(int z:new int[]{3,6,9})
                assert center.equals(match(fixture(rot,x,2,z),probe(copied)));
            assert matchesCenter(center,probe(copied));
            copied.remove(fixture(rot,3,2,3));
            assert matchesCenter(center,probe(copied)); // first row lost, remaining pairs intact.
            copied.remove(fixture(rot,3,2,6));
            assert !matchesCenter(center,probe(copied));
            assert match(fixture(rot,12,2,9),probe(copied))==null;
            Map<Pos,Marker> lampMissing=cavern(rot);
            lampMissing.remove(fixture(rot,8,4,4));
            assert !matchesCenter(center,probe(lampMissing));
            assert match(fixture(rot,12,2,9),probe(lampMissing))==null;
        }
        for(int rot=0;rot<4;rot++) for(boolean gallery:new boolean[]{false,true}){
            var room=dryModern(rot,gallery);
            var center=fixture(rot,8,1,6);
            assert matchesCenter(center,probe(room));
            for(var e:room.entrySet()) if(e.getValue()==Marker.CLUSTER_UP)
                assert center.equals(match(e.getKey(),probe(room)));
            room.remove(fixture(rot,gallery?2:13,3,9));
            assert !matchesCenter(center,probe(room));
            assert match(fixture(rot,12,gallery?2:3,3),probe(room))==null;
            room=dryModern(rot,gallery);
            room.remove(fixture(rot,12,gallery?2:3,3));
            assert !matchesCenter(center,probe(room));
        }
        Pos click=fixture(0,3,2,3), center=fixture(0,8,1,6);
        int[] lookups={0};
        assert match(click,p -> { ++lookups[0]; return p.equals(click)?Marker.CLUSTER_UP:Marker.OTHER; })==null;
        assert lookups[0]>0 && lookups[0]<=96; // bounded for both published dry variants plus legacy
        assert matchesCenter(center,probe(cavern(0)));
        var lake=new MockSpace();
        lake.floor=false;
        assert !fits(center,-64,320,lake) && lake.supports==1; // same marker shape; center lacks floor.
        var blocked=new MockSpace();
        blocked.volume=false;
        assert !fits(center,-64,320,blocked) && blocked.supports==0; // collider/water/world-border surrogate.
        var edge=new MockSpace();
        Pos negative=new Pos(-16,2,-16);
        assert fits(negative,-64,320,edge);
        assert edge.queried.equals(Set.of(new Pos(-17,2,-17),new Pos(-17,2,-15),
                new Pos(-15,2,-17),new Pos(-15,2,-15)));
        assert edge.last.x1()-edge.last.x0()>2.75 && edge.last.y1()-edge.last.y0()>2.85;
        var absent=new MockSpace();
        absent.unloaded=new Pos(-15,2,-15);
        assert !fits(negative,-64,320,absent) && absent.volumes==0 && absent.supports==0;
        var outside=new MockSpace();
        assert !fits(new Pos(0,-64,0),-64,320,outside);
        assert !fits(new Pos(0,317,0),-64,320,outside) && outside.queried.isEmpty();
        System.out.println("CavernRitualSite JVM PASS: 72 rotated clicks, high tips, two wall-rib variants and legacy roof lamps, missing supports, geode, dry/lake, blocked volume, unloaded diagonal and height bounds (source fixture only)");
    }
}
