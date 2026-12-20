package dev.riftstrata.world.landforms;

import java.util.*;

final class ObsidianRiftShapeCheck {
    record Cell(int x,int y,int z){}
    public static void main(String[] args) {
        for (int flags=0;flags<8;flags++) {
            boolean upgrading=(flags&1)!=0, starts=(flags&2)!=0, references=(flags&4)!=0;
            boolean legacy=!starts&&!references;
            boolean current=ObsidianRiftShape.eligibleCenter(upgrading,starts,references);
            if (current!=(flags==0) || (current!=legacy)!=(flags==1))
                throw new AssertionError("upgrade/structure gate flags "+flags);
        }

        var expected = new HashMap<Cell,ObsidianRiftShape.Material>();
        for (int x=-3; x<=3; x++) for (int sign : new int[]{-1,1}) {
            expected.put(new Cell(x,0,sign*2),ObsidianRiftShape.Material.BLACKSTONE);
            for (int y=1; y<=1+Math.floorMod(x+sign,3); y++)
                expected.put(new Cell(x,y,sign*2),ObsidianRiftShape.Material.OBSIDIAN);
            expected.put(new Cell(x,0,sign*3),ObsidianRiftShape.Material.BASALT);
        }
        var air = new HashSet<Cell>(); var support = new HashSet<Cell>();
        for(int x=-5;x<=5;x++) for(int y=-1;y<=4;y++) for(int z=-5;z<=5;z++) {
            var c=new Cell(x,y,z);
            if(ObsidianRiftShape.material(x,y,z)!=expected.get(c)) throw new AssertionError("original motif "+c);
        }
        if(expected.size()!=57) throw new AssertionError("size");
        if(!ObsidianRiftShape.ready((x,y,z)->support.add(new Cell(x,y,z)),(x,y,z)->air.add(new Cell(x,y,z))))
            throw new AssertionError("empty geometry");
        if(support.size()!=55 || air.size()!=111 || !air.containsAll(expected.keySet())) throw new AssertionError("guard");
        for(Cell c:air) if(ObsidianRiftShape.ready((x,y,z)->true,(x,y,z)->!c.equals(new Cell(x,y,z))))
            throw new AssertionError("blocked cell should reject "+c);
        for(Cell c:support) if(ObsidianRiftShape.ready((x,y,z)->!c.equals(new Cell(x,y,z)),(x,y,z)->true))
            throw new AssertionError("missing floor should reject "+c);
        int legal=0; var reads=new HashSet<>(air); reads.addAll(support);
        for(int x=0;x<16;x++) for(int z=0;z<16;z++) if(ObsidianRiftShape.fits(x,z)) {
            legal++;
            for(Cell c:reads) if(x+c.x()<0 || x+c.x()>=16 || z+c.z()<0 || z+c.z()>=16)
                throw new AssertionError("seam "+c);
        }
        if(legal!=36) throw new AssertionError("center gate");
        System.out.println("PASS 57 exact broad #70 targets; 55 support and 111 dry cells independently required; 36 same-chunk origins");
    }
}
