package dev.riftstrata.world.landforms;
import java.util.*;

final class FluorescentGladeCheck {
    record Pt(int x,int y,int z) {}
    private static void require(boolean ok) { if(!ok) throw new AssertionError(); }
    public static void main(String[] args) {
        for(int mask=0;mask<8;mask++)
            require(FluorescentGladePlan.fresh((mask&1)!=0,(mask&2)!=0,(mask&4)!=0)==(mask==0));
        int origins=0;
        for(int x=0;x<16;x++)for(int z=0;z<16;z++){
            boolean accepted=FluorescentGladePlan.fits(x,z);
            require(FluorescentGladePlan.inCenter(x-16,z-32,-1,-2)==accepted);
            require(!FluorescentGladePlan.inCenter(x-16,z-32,0,-2));
            if(!accepted)continue;
            origins++;
            for(int o=-4;o<=4;o++){
                // Vanilla BiomeManager zoom candidate quart endpoints after subtracting two.
                require(((x+o-2)>>2)>=0&&(((x+o-2)>>2)+1)<=3);
                require(((z+o-2)>>2)>=0&&(((z+o-2)>>2)+1)<=3);
            }
        }
        require(origins==16);
        var writes=new HashMap<Pt,FluorescentGladePlan.Part>();
        require(FluorescentGladePlan.visits((x,y,z,k)->writes.put(new Pt(x,y,z),k)==null));
        require(writes.size()==30);
        var counts=new EnumMap<FluorescentGladePlan.Part,Integer>(FluorescentGladePlan.Part.class);
        for(var v:writes.values())counts.merge(v,1,Integer::sum);
        require(counts.get(FluorescentGladePlan.Part.LOG)==9 && counts.get(FluorescentGladePlan.Part.LIGHT)==3
                && counts.get(FluorescentGladePlan.Part.LEAVES)==18);
        Set<Pt> feet=new HashSet<>(),dry=new HashSet<>();
        require(FluorescentGladePlan.ready((x,y,z)->feet.add(new Pt(x,y,z)),(x,y,z)->dry.add(new Pt(x,y,z))));
        require(feet.size()==21 && dry.size()==66 && dry.containsAll(writes.keySet()));
        for(int x=-4; x<=4; x++)for(int z=0;z<=1;z++)for(int y=0;y<=1;y++)
            require(dry.contains(new Pt(x,y,z))&&!writes.containsKey(new Pt(x,y,z)));
        for(var p:feet)
            require(FluorescentGladePlan.ready((x,y,z)->!p.equals(new Pt(x,y,z)),(x,y,z)->true)==(p.z>=0&&p.z<=1));
        for(var p:dry)
            require(FluorescentGladePlan.ready((x,y,z)->true,(x,y,z)->!p.equals(new Pt(x,y,z)))==!writes.containsKey(p));
        require(FluorescentGladePlan.ready((x,y,z)->z!=1,(x,y,z)->true));
        require(FluorescentGladePlan.ready((x,y,z)->true,(x,y,z)->z!=0 || y!=1));
        require(FluorescentGladePlan.ready((x,y,z)->true,(x,y,z)->!(z==1&&x<0||z==0&&x>0)));
        require(!FluorescentGladePlan.ready((x,y,z)->true,(x,y,z)->!(z==1&&x<0||z==0&&x>=0)));
        require(!FluorescentGladePlan.ready((x,y,z)->!(x==0&&z>=0&&z<=1),(x,y,z)->true));
        require(!FluorescentGladePlan.ready((x,y,z)->true,(x,y,z)->!(x==0&&z>=0&&z<=1&&y==1)));
        for(var p:writes.keySet())
            require(!FluorescentGladePlan.visits((x,y,z,k)->!p.equals(new Pt(x,y,z))));
        for(var e:writes.entrySet()) if(e.getValue()==FluorescentGladePlan.Part.LIGHT){
            var p=e.getKey();
            require(writes.get(new Pt(p.x,p.y,p.z<0?p.z-1:p.z+1))==FluorescentGladePlan.Part.LOG);
            require(p.z<0||p.z>1);
        }
        System.out.println("PASS 16 exact centers, native biome halo separately bounded, 30 edits, 21 supports, 66 dry cells, 8 retrogen/structure gates, continuous reversible one-wide dry route in the original two-wide strip; all 30 write guards unchanged");
    }
}
