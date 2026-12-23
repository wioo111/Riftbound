package dev.riftstrata.world.wayfinding;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;

/** Pure directory persistence checks, not a native world/spyglass test. */
public class LandmarkDirectoryContract {
 static final String E="verified_landmark_area";
 static final ResourceLocation ID=new ResourceLocation("riftstrata","far_rift_palace"), OTHER=new ResourceLocation("riftstrata","lost_village");
 static int checks;
 static void check(boolean b,String why){if(!b)throw new AssertionError(why);checks++;}
 static int size(WayfindingDirectory d){return d.save(new CompoundTag()).getList("Entries",Tag.TAG_COMPOUND).size();}
 static CompoundTag row(WayfindingDirectory d,int i){return d.save(new CompoundTag()).getList("Entries",Tag.TAG_COMPOUND).getCompound(i);}
 static BlockPos p(int i){return new BlockPos(i*32,90,i*16);}
 public static void main(String[] a){
  net.minecraft.SharedConstants.tryDetectVersion();net.minecraft.server.Bootstrap.bootStrap();
  var d=new WayfindingDirectory();
  d.note(ID,p(0),E,false);check(size(d)==0,"generic note cannot manufacture landmark");
  d.observeLandmarkRoot(OTHER,100L,p(0));check(size(d)==0,"wrong target rejected");
  d.observeLandmarkRoot(ID,100L,null);check(size(d)==0,"unknown root rejected");
  d.observeLandmarkRoot(ID,100L,p(0));check(size(d)==1&&row(d,0).getLong("LandmarkRoot")==100L,"witnessed root stored");
  check(!d.contains(ID,p(0))&&d.near(ID,p(0)).isEmpty(),"landmark invisible to entrance validation");
  d.observeLandmarkRoot(ID,100L,p(0));check(size(d)==1,"repeat idempotent");
  var cold=WayfindingDirectory.load(d.save(new CompoundTag()));check(size(cold)==1&&row(cold,0).getLong("LandmarkRoot")==100L,"cold same root");
  cold.observeLandmarkRoot(ID,101L,null);check(size(cold)==1,"different missing root preserves known");
  cold.observeLandmarkRoot(ID,100L,p(1));check(size(cold)==1&&row(cold,0).getLong("Anchor")==p(1).asLong(),"changed root updates only its own center");
  cold.observeLandmarkRoot(ID,100L,null);check(size(cold)==0,"actual known root absence removes only record");
  var broken=d.save(new CompoundTag());broken.getList("Entries",Tag.TAG_COMPOUND).getCompound(0).remove("LandmarkRoot");
  check(size(WayfindingDirectory.load(broken))==0,"malformed new row fails closed");
  for(int i=0;i<9;i++)cold.observeLandmarkRoot(ID,200L+i,p(i));
  check(size(cold)==8 && row(cold,0).getLong("LandmarkRoot")==201L,"eight root cap");
  var legacy=new WayfindingDirectory();legacy.note(OTHER,p(5),"verified_lost_village",false);
  check(legacy.contains(OTHER,p(5))&&row(legacy,0).getString("Evidence").equals("verified_lost_village")&&!row(legacy,0).contains("LandmarkRoot"),"legacy entrance untouched");
  check(WayfindingDirectory.load(legacy.save(new CompoundTag())).contains(OTHER,p(5)),"legacy save reload");
  var priority=new WayfindingDirectory();
  for(int i=0;i<8;i++)priority.note(ID,p(i),"verified_fixture_entrance",false);
  priority.observeLandmarkRoot(ID,500L,p(20));check(size(priority)==8&&priority.contains(ID,p(0)),"eight genuine entrances outrank ninth area");
  var total=new WayfindingDirectory();
  for(String id:new String[]{"lost_village","expansion_mine","ancient_waystation","far_rift_ring","ice_temple","shallow_library","expansion_prison","expansion_corrupt_altar","expansion_sunken_palace","abandoned_farm","coastal_lighthouse","shallow_supply"}){
    var target=new ResourceLocation("riftstrata",id);
    for(int i=0;i<8;i++)total.note(target,p(i),"verified_fixture_entrance",false);
  }
  total.observeLandmarkRoot(ID,600L,p(30));check(size(total)==96&&total.contains(OTHER,p(0)),"global cap rejects area before evicting genuine entrance");
  var same=new WayfindingDirectory();same.note(ID,p(2),"verified_fixture_entrance",false);same.observeLandmarkRoot(ID,400L,p(2));
  check(size(same)==1&&same.contains(ID,p(2))&&!row(same,0).contains("LandmarkRoot"),"same anchor entrance remains");
  System.out.println("LANDMARK_DIRECTORY_CONTRACT "+checks+" checks PASS (storage only)");
 }
}
