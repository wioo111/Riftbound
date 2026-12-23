package dev.riftstrata.world.wayfinding;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
public class DemolitionTransition {
 static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
 public static void main(String[] args){
  WayfindingDirectory d=new WayfindingDirectory();
  var key=new ResourceLocation("riftstrata","corruption_ravine");
  var x=new BlockPos(10,50,10);var y=new BlockPos(12,50,10);
  d.note(key,x,"verified_corruption",false,false);
  d.note(key,x,"verified_corruption",true,false);
  check(d.invalid(key,x)&&!d.demolished(key,x),"temporary blockage never qualifies");
  d.note(key,x,"verified_corruption",true,true);
  check(d.demolished(key,x),"confirmed loss qualifies");
  d.note(key,y,"verified_corruption",true,false);
  check(!d.demolished(key,y),"neighbor control independent");
  d.note(key,x,"verified_corruption",true,false);
  check(d.demolished(key,x),"temporary revisit erased demolition without confirmed restoration");
  var nbt=d.save(new CompoundTag());
  var row=nbt.getList("Entries",10).stream().map(e->(CompoundTag)e).filter(e->e.getLong("Anchor")==x.asLong()).findFirst().orElseThrow();
  check(row.getBoolean("Demolished"),"persisted demolition");
  d.note(key,x,"verified_corruption",false,false);
  check(!d.demolished(key,x)&&!d.invalid(key,x),"confirmed same anchor recovery clears");
  System.out.println("DEMOLITION_TRANSITIONS PASS temporary/confirmed/separate/revisit/saved/restored");
 }
}
