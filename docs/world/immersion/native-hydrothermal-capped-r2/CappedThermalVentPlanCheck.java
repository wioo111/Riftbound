package dev.riftstrata.world.landforms;
import java.util.*;
import static dev.riftstrata.world.landforms.CappedThermalVentPlan.*;
final class CappedThermalVentPlanCheck {
 static int checks;
 static void need(boolean v){++checks;if(!v)throw new AssertionError("check "+checks);}
 static Cell c(int x,int y,int z){return new Cell(x,y,z);}
 static boolean ready(int turn,int cap,Cell hole,int kind){
  Set<Cell> floors=new HashSet<>(),water=new HashSet<>(),roof=new HashSet<>();
  for(int x=-5;x<=5;x++)for(int z=1;z<=2;z++){
   floors.add(rot(c(x,-1,z),turn));for(int y=0;y<2;y++)water.add(rot(c(x,y,z),turn));
  }
  for(int x=-2;x<=2;x+=2){
   floors.add(rot(c(x,-1,0),turn));
   for(int y=0;y<cap;y++)water.add(rot(c(x,y,0),turn));
   roof.add(rot(c(x,cap,0),turn));
  }
  if(hole!=null){if(kind==0)floors.remove(hole);if(kind==1)water.remove(hole);if(kind==2)roof.remove(hole);}
  return CappedThermalVentPlan.ready(turn,floors::contains,roof::contains,water::contains,p->false,
    p->kind!=3||!p.equals(hole),p->kind!=4||!p.equals(hole));
 }
 public static void main(String[] args){
  for(int turn=0;turn<4;turn++){
   int count=0;for(int x=0;x<16;x++)for(int z=0;z<16;z++)if(contained(x,z,0,0,turn))count++;
   need(count==36);
   for(int cap=2;cap<=6;cap++)need(ready(turn,cap,null,0));
   need(!ready(turn,1,null,0));need(!ready(turn,7,null,0));
   for(int x=-5;x<=5;x++)for(int z=1;z<=2;z++)for(int y=-1;y<=1;y++)
    need(!ready(turn,3,rot(c(x,y,z),turn),y<0?0:1));
   for(int x=-2;x<=2;x+=2){need(!ready(turn,3,rot(c(x,3,0),turn),2));need(!ready(turn,3,rot(c(x,1,0),turn),1));
    need(!ready(turn,3,rot(c(x,0,0),turn),3));need(!ready(turn,3,rot(c(x,-1,0),turn),4));}
  }
  need(bed().size()==9);need(bed().stream().filter(r->r.material()==Material.MAGMA).count()==3);
  need(bed().stream().allMatch(r->r.cell().y()==-1&&(r.material()!=Material.MAGMA||r.cell().z()==0)));
  List<Integer> checked=new ArrayList<>();
  need(tryBelow(34,y->y==30,y->{checked.add(y);return true;}));need(checked.equals(List.of(30)));
  checked.clear();need(!tryBelow(34,y->true,y->{checked.add(y);return false;}));need(checked.equals(List.of(34,33)));
  checked.clear();need(!tryBelow(34,y->y==25,y->{checked.add(y);return true;}));need(checked.isEmpty());
  need(!tryBelow(18,y->y==17,y->true));
  System.out.println("CAPPED_VENT_PLANNER PASS checks="+checks);
 }
}
