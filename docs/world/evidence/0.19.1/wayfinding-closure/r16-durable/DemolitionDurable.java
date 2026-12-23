package dev.riftstrata.world.wayfinding;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
public class DemolitionDurable {
 static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
 public static void main(String[] args){
  net.minecraft.SharedConstants.tryDetectVersion(); net.minecraft.server.Bootstrap.bootStrap();
  var t=new ResourceLocation("riftstrata","corruption_ravine");var u=new ResourceLocation("riftstrata","crimson_nest");var p=new BlockPos(10,50,10);
  var n=new CompoundTag();var l=new ListTag();var legacy=new CompoundTag();legacy.putString("Target",t.toString());legacy.putLong("Anchor",p.asLong());legacy.putString("Evidence","verified_corruption");legacy.putBoolean("Ruined",true);legacy.putBoolean("Demolished",true);l.add(legacy);n.put("Entries",l);
  WayfindingDirectory d=WayfindingDirectory.load(n);
  check(d.demolished(t,p),"legacy migration");
  for(int i=0;i<8;i++)d.note(t,new BlockPos(50+i*10,50,10),"verified_corruption",false,false);
  check(d.contains(t,p)&&d.invalid(t,p)&&d.demolished(t,p),"unrelated cache eviction");
  d=WayfindingDirectory.load(d.save(new CompoundTag()));
  check(d.invalid(t,p)&&d.demolished(t,p),"cold NBT");
  check(!d.demolished(u,p)&&!new WayfindingDirectory().demolished(t,p),"different target & dimension-directory isolation");
  d.note(t,p,"verified_corruption",true,false);check(d.demolished(t,p),"uncertain revisit");
  for(int i=0;i<4095;i++)d.note(u,new BlockPos(100+i,40,10),"verified_crimson",true,true);
  var overflow=new BlockPos(8192,50,10);
  d.note(u,overflow,"verified_crimson",true,true);
  check(d.demolished(t,p)&&d.invalid(u,overflow)&&!d.demolished(u,overflow),"bounded fail closed, no eviction");
  d.note(t,p,"verified_corruption",false,false);check(!d.invalid(t,p)&&!d.demolished(t,p),"same anchor actual recovery");
  d.note(u,overflow,"verified_crimson",true,true);check(d.demolished(u,overflow),"recovered slot permits next evidence");
  System.out.println("DEMOLITION_DURABLE PASS legacy eviction cold-read independent targets/directories capacity recovery");
 }
}
