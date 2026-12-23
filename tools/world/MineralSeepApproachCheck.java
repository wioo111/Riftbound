package dev.riftstrata.world.landforms;
public final class MineralSeepApproachCheck {
 public static void main(String[] args){
  int n=0;
  for(int turn=0;turn<4;turn++){
   if(!MineralSeepPlan.ready(turn,p->true,p->true,p->true,p->true))throw new AssertionError("positive");
   for(int z:new int[]{-4,4})for(int x=0;x<=1;x++){
    var at=MineralSeepPlan.rot(new MineralSeepPlan.Cell(x,1,z),turn);
    var floor=MineralSeepPlan.rot(new MineralSeepPlan.Cell(x,-1,z),turn);
    if(MineralSeepPlan.ready(turn,p->!p.equals(at),p->true,p->true,p->true))throw new AssertionError("source gap");
    if(MineralSeepPlan.ready(turn,p->true,p->!p.equals(floor),p->true,p->true))throw new AssertionError("support gap");
    if(MineralSeepPlan.ready(turn,p->true,p->true,p->!p.equals(at),p->true))throw new AssertionError("host gap");
    if(!MineralSeepPlan.ready(turn,p->true,p->true,p->true,p->!p.equals(at)))throw new AssertionError("approach is read only");
    n+=4;
   }
  }
  if(!MineralSeepPlan.approachesContained(-12,4,-1,0,0)||!MineralSeepPlan.approachesContained(-12,4,-1,0,1)
    ||MineralSeepPlan.approachesContained(-13,4,-1,0,1)||MineralSeepPlan.approachesContained(-12,3,-1,0,0)
    ||!MineralSeepPlan.approachesContained(-13,4,-1,0,0)||!MineralSeepPlan.approachesContained(-12,3,-1,0,1)
    ||MineralSeepPlan.SHAPE.size()!=14)throw new AssertionError("control");
  System.out.println("PASS 4 rotations, "+n+" approach checks, chunk bounds and 14 unchanged writes");
 }
}
