package dev.riftstrata.world.landforms;
public final class MineralSeepRotationCheck {
 public static void main(String[] args){
  for(int cx:new int[]{-17,-1,0,11})for(int cz:new int[]{-31,-1,0,19})for(int r=0;r<4;r++){
   int base=0,amended=0;
   for(int u=0;u<16;u++)for(int v=0;v<16;v++){
    int x=cx*16+u,z=cz*16+v;
    boolean before=MineralSeepPlan.contained(x,z,cx,cz);
    boolean after=MineralSeepPlan.approachesContained(x,z,cx,cz,r);
    boolean wanted=u>=3&&u<=12&&v>=3&&v<=12&&((r&1)==0?v>=4&&v<=11:u>=4&&u<=11);
    if(after!=wanted||after&&!before)throw new AssertionError(cx+","+cz+"/"+r+"/"+u+","+v);
    if(before)base++;
    if(after)amended++;
   }
   if(base!=100||amended!=80)throw new AssertionError("admission");
  }
  if(MineralSeepPlan.SHAPE.size()!=14)throw new AssertionError("footprint");
  System.out.println("PASS 16384 position/rotation checks: 100 original, 80 per turn; 14 writes retained");
 }
}
