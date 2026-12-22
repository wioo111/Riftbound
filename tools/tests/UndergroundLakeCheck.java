package dev.riftstrata.world.landforms;

import static dev.riftstrata.world.landforms.UndergroundLakeMask.*;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

final class UndergroundLakeCheck {
    private static int checked;
    record Fixture(Set<Cell> nonRock,Set<Cell> extraAir,Set<Cell> denied) implements Terrain {
        private boolean mouthAir(Cell c) {
            return c.x()>=7 && c.x()<=8 && c.z()>=12 && c.z()<=13 && c.y()>0 && c.y()<=2;
        }
        public boolean rock(Cell c) { return !nonRock.contains(c) && !extraAir.contains(c) && !mouthAir(c); }
        public boolean dryAir(Cell c) { return !nonRock.contains(c) && (extraAir.contains(c) || mouthAir(c)); }
        public boolean canWrite(Cell c) { return !denied.contains(c); }
    }

    private static void require(boolean fact,String label) {
        checked++;
        if(!fact) throw new AssertionError(label);
    }

    public static void main(String[] args) {
        var original=new Fixture(Set.of(),Set.of(),Set.of());
        require(fits(original),"dry old gallery with sound rock accepts");
        var writes=new java.util.HashMap<Cell,Kind>();
        for(var w:WRITES) {
            require(writes.put(w.cell(),w.kind())==null,"no double writes");
            require(!fits(new Fixture(Set.of(),Set.of(),Set.of(w.cell()))),"reject write denied at "+w.cell());
        }
        require(writes.values().stream().filter(k->k==Kind.WATER).count()==15,"single layer cap");
        for(var w:WRITES) if(w.kind()==Kind.WATER) {
            var c=w.cell();
            require(c.y()==0 && !writes.containsKey(new Cell(c.x(),-1,c.z())),"original floor preserved");
            require(!fits(new Fixture(Set.of(),Set.of(new Cell(c.x(),-1,c.z())),Set.of())),"reject missing rock floor");
            for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}) {
                Cell side=new Cell(c.x()+d[0],0,c.z()+d[1]);
                if(!pond(side.x(),side.z())) {
                    require(!writes.containsKey(side),"original side preserved");
                    require(!fits(new Fixture(Set.of(),Set.of(side),Set.of())),"reject side leak");
                    require(!fits(new Fixture(Set.of(side),Set.of(),Set.of())),"reject aquifer or block entity at side");
                }
            }
        }
        require(!fits(new Fixture(Set.of(new Cell(6,4,5)),Set.of(),Set.of())),"deny fluid above excavation");
        require(!fits(new Fixture(Set.of(new Cell(8,2,12)),Set.of(),Set.of())),"deny unwalkable/wet throat");
        require(!fits(new Fixture(Set.of(new Cell(7,0,12)),Set.of(),Set.of())),"deny missing natural threshold floor");
        // A 22-cell closed route around the pond. No digging or water crossing required.
        Set<Cell> ring=new HashSet<>();
        for(int x=5;x<=11;x++) { ring.add(new Cell(x,0,4)); ring.add(new Cell(x,0,8)); }
        for(int z=4;z<=8;z++) { ring.add(new Cell(5,0,z)); ring.add(new Cell(11,0,z)); }
        for(int z=8;z<=11;z++) for(int x=7;x<=8;x++) ring.add(new Cell(x,0,z));
        for (Cell c:ring) {
            require(!pond(c.x(),c.z()) && (writes.get(c)==null || writes.get(c)==Kind.SILL),"dry bypass");
            require(writes.get(new Cell(c.x(),1,c.z()))==Kind.AIR
                && writes.get(new Cell(c.x(),2,c.z()))==Kind.AIR,"two high bypass");
        }
        for(int facing=0;facing<4;facing++) {
            Set<Cell> seen=new HashSet<>();
            for(var w:WRITES) {
                Cell c=turn(w.cell(),facing);
                require(c.x()>0 && c.x()<15 && c.z()>0 && c.z()<15 && seen.add(c),"rotated write in its chunk only");
            }
        }
        System.out.println("Underground lake: "+checked+" checks; "+WRITES.size()+" maximum writes; 15 water sources.");
    }
}
