package dev.riftstrata.world.wayfinding;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
public class DemolitionCache {
 public static void main(String[] args){
   var d=new WayfindingDirectory(); var key=new ResourceLocation("riftstrata","corruption_ravine");
   var at=new BlockPos(10,50,10);
   d.note(key,at,"verified_corruption",true,true);
   for(int i=0;i<8;i++) d.note(key,new BlockPos(50+10*i,50,10),"verified_corruption",false,false);
   if(!d.demolished(key,at)) throw new AssertionError("eight unrelated entrance discoveries evicted witnessed permanent demolition");
 }
}
