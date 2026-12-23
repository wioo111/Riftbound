package privateqa.dungeon68;
import net.minecraft.core.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.structure.templatesystem.*;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;

@Mod("riftwild275qa")
public final class DungeonRoomsObserver {
 record Loot(int x,int y,int z,String id){}
 record Case(String id,int[][][] segments,Loot[] loot,int[][] water,int[][] dry){}
 static final Case[] CASES={
new Case("expansion_prison_1",new int[][][]{{{14,1,8},{13,1,8},{12,1,8},{11,1,8},{10,1,8},{9,1,8},{8,1,8},{7,1,8},{6,1,8},{5,1,8},{4,1,8},{3,1,8},{2,1,8},{1,1,8},{1,1,7},{1,1,6},{1,1,5},{1,1,4},{1,1,3},{1,1,2}},{{1,1,2},{2,1,2},{3,1,2},{4,1,2},{5,1,2},{5,1,3},{6,1,3},{7,1,3}},{{7,1,3},{8,1,3},{9,1,3},{10,1,3},{11,1,3},{12,1,3},{13,1,3},{13,1,4},{13,1,5},{13,1,6},{13,1,7},{13,1,8},{14,1,8}}},new Loot[]{new Loot(3,1,18,"riftstrata:chests/wilderness/iron_cells")},new int[][]{},new int[][]{}),
new Case("library_courtyard_1",new int[][][]{{{14,1,8},{13,1,8},{12,1,8},{11,1,8},{10,1,8},{10,1,7},{10,1,6},{10,1,5},{10,1,4},{10,1,3},{9,1,3},{8,1,3},{7,1,3},{6,1,3},{6,1,2},{5,1,2},{4,1,2}},{{4,1,2},{5,1,2},{6,1,2},{7,1,2},{8,1,2},{8,1,3},{9,1,3},{10,1,3}},{{10,1,3},{11,1,3},{12,1,3},{13,1,3},{13,1,4},{13,1,5},{13,1,6},{13,1,7},{13,1,8},{14,1,8}}},new Loot[]{new Loot(3,1,18,"riftstrata:chests/wilderness/library")},new int[][]{},new int[][]{}),
new Case("expansion_mine_1",new int[][][]{{{12,1,1},{11,1,1},{10,1,1},{9,1,1},{8,1,1},{7,1,1},{6,1,1},{5,1,1},{4,1,1},{4,1,2},{4,1,3},{4,1,4},{4,1,5}},{{4,1,5},{4,1,6},{4,1,7},{4,1,8},{5,1,8},{6,1,8},{7,1,8}},{{7,1,8},{8,1,8},{9,1,8},{10,1,8},{11,1,8},{11,1,7},{12,1,7},{12,1,6},{12,1,5},{12,1,4},{12,1,3},{12,1,2},{12,1,1}}},new Loot[]{new Loot(12,1,8,"riftstrata:archaeology/mine"),new Loot(3,1,17,"riftstrata:chests/wilderness/mine")},new int[][]{},new int[][]{}),
new Case("expansion_corrupt_altar_1",new int[][][]{{{13,1,15},{12,1,15},{11,1,15},{10,1,15},{9,1,15},{8,1,15},{7,1,15},{7,1,14},{7,1,13},{7,1,12},{6,1,12},{5,1,12},{4,1,12},{4,1,11},{4,1,10},{4,1,9}},{{4,1,9},{4,1,10},{4,1,11},{4,1,12},{5,1,12},{6,1,12},{7,1,12}},{{7,1,12},{8,1,12},{9,1,12},{10,1,12},{11,1,12},{12,1,12},{13,1,12},{13,1,13},{13,1,14},{13,1,15}}},new Loot[]{new Loot(3,1,18,"riftstrata:chests/wilderness/altar")},new int[][]{},new int[][]{}),
new Case("expansion_sunken_palace_1",new int[][][]{{{13,3,0},{12,3,0},{12,3,1},{11,3,1},{10,3,1},{9,3,1},{8,3,1},{7,3,1},{6,3,1},{5,3,1},{4,3,1},{4,2,1},{4,1,1},{4,1,2},{4,1,3},{4,1,4},{4,1,5},{4,1,6},{4,1,7},{4,1,8},{4,1,9}},{{4,1,9},{4,1,10},{4,1,11},{4,1,12},{5,1,12},{5,1,13},{6,1,13},{7,1,13}},{{7,1,13},{8,1,13},{9,1,13},{9,2,13},{9,3,13},{9,3,12},{9,3,11},{9,3,10},{9,3,9},{9,3,8},{9,3,7},{9,3,6},{9,3,5},{9,3,4},{9,3,3},{10,3,3},{11,3,3},{12,3,3},{13,3,3},{13,3,2},{13,3,1},{13,3,0}}},new Loot[]{new Loot(3,1,18,"minecraft:chests/underwater_ruin_big"),new Loot(10,6,19,"riftstrata:chests/wilderness/palace")},new int[][]{{4,1,9},{4,1,10},{4,1,11},{4,1,12},{5,1,12},{5,1,13},{6,1,13},{7,1,13}},new int[][]{}),
new Case("micro_ice_temple_1",new int[][][]{{{9,1,3},{9,1,2},{9,1,1},{9,1,2},{9,1,3},{8,1,3},{7,1,3}},{{7,1,3},{8,1,3},{9,1,3},{9,1,2},{9,1,1},{9,1,2},{9,1,3}}},new Loot[]{new Loot(4,1,4,"riftstrata:archaeology/ice"),new Loot(8,1,2,"riftstrata:chests/crafts/ice_temple_record")},new int[][]{},new int[][]{{9,1,2},{9,2,2}})
 };
 ServerLevel w; int idx,wait,age,passed; boolean done,placed;
 BlockPos origin; StructureTemplate template;
 public DungeonRoomsObserver(){if(Boolean.getBoolean("rooms68.enabled")){var b=MinecraftForge.EVENT_BUS;b.addListener(this::start);b.addListener(this::tick);}}
 static void out(String s){System.out.println("ROOM68 "+s);}
 void start(ServerStartedEvent e){w=e.getServer().overworld();out("START controlled actual StructureTemplate; no natural-generation or human movement claim");}
 void finish(boolean pass,String why){if(done)return;done=true;out("RESULT pass="+pass+" cases="+passed+" reason="+why);out("COMPLETE_FOR_STOP");}
 void check(boolean ok,String why){if(!ok)throw new IllegalStateException(why);}
 boolean full(BlockPos a,Vec3i size){for(int x=a.getX()>>4;x<=(a.getX()+size.getX())>>4;x++)for(int z=a.getZ()>>4;z<=(a.getZ()+size.getZ())>>4;z++)if(w.getChunkSource().getChunkNow(x,z)==null)return false;return true;}
 BlockPos pos(int[] v){return origin.offset(v[0],v[1],v[2]);}
 // Native player standing body; sampled continuously along unit cardinal segments.
 AABB body(double x,double y,double z){return EntityType.PLAYER.getDimensions().makeBoundingBox(origin.getX()+x+.5,origin.getY()+y,origin.getZ()+z+.5);}
 void verify(Case c){
 int cells=0,samples=0,water=0,dry=0,loot=0,supported=0;
 for(int[][] seg:c.segments()){
 for(int i=0;i<seg.length;i++){
 int[] a=seg[i];BlockPos p=pos(a);
 check(w.noCollision(body(a[0],a[1],a[2])),c.id()+" occupied body "+p);cells++;
 if(!c.id().contains("palace")){check(w.getBlockState(p.below()).isFaceSturdy(w,p.below(),Direction.UP),c.id()+" no floor support "+p);supported++;}
 if(i>0){int[] b=seg[i-1];check(Math.abs(a[0]-b[0])+Math.abs(a[1]-b[1])+Math.abs(a[2]-b[2])==1,"non-cardinal witness");
 for(int j=1;j<8;j++){double t=j/8d;check(w.noCollision(body(b[0]+(a[0]-b[0])*t,b[1]+(a[1]-b[1])*t,b[2]+(a[2]-b[2])*t)),c.id()+" swept body "+p+" sample="+j);samples++;}}}}
 for(int[] v:c.water()){BlockPos p=pos(v);check(w.getFluidState(p).is(FluidTags.WATER),c.id()+" water lost "+p);water++;}
 for(int[] v:c.dry()){BlockPos p=pos(v);check(w.getBlockState(p).isAir()&&w.getFluidState(p).isEmpty(),c.id()+" dry bay obstructed "+p);dry++;}
 for(Loot l:c.loot()){BlockPos p=origin.offset(l.x(),l.y(),l.z());BlockEntity be=w.getBlockEntity(p);check(be!=null,c.id()+" missing block entity "+p);String found=be.saveWithoutMetadata().getString("LootTable");check(l.id().equals(found),c.id()+" loot changed "+p+" expected="+l.id()+" found="+found);out("LOOT template="+c.id()+" local="+l.x()+","+l.y()+","+l.z()+" table="+found);loot++;}
 out("CASE PASS template=riftstrata:ancient/"+c.id()+" origin="+origin+" cells="+cells+" swept="+samples+" groundSupport="+supported+" water="+water+" dry="+dry+" originalLoot="+loot);
 }
 void tick(TickEvent.ServerTickEvent e){if(w==null||done||e.phase!=TickEvent.Phase.END)return;try{
 if(++age>480){finish(false,"bounded tick timeout");return;}
 if(idx==CASES.length){finish(passed==6,"six distinct arm1 native routes");return;}
 Case c=CASES[idx];
 if(!placed){
 if(template==null){template=w.getStructureManager().get(new ResourceLocation("riftstrata","ancient/"+c.id())).orElseThrow();BlockPos s=w.getSharedSpawnPos();origin=new BlockPos((s.getX()>>4)*16-32+(idx%3)*32,72,(s.getZ()>>4)*16-16+(idx/3)*32);out("LOADED_TEMPLATE "+c.id()+" size="+template.getSize()+" origin="+origin);}
 check(w.getForcedChunks().isEmpty(),"unexpected forced chunks");
 if(!full(origin,template.getSize()))return;
 check(template.placeInWorld(w,origin,origin,new StructurePlaceSettings().setIgnoreEntities(true),w.getRandom(),Block.UPDATE_CLIENTS),"native placement failed "+c.id());placed=true;wait=0;out("PLACED controlled="+c.id());return;
 }
 if(++wait<12)return;
 check(full(origin,template.getSize()),"lost loaded footprint");
 verify(c);passed++;idx++;placed=false;template=null;
 }catch(Throwable t){t.printStackTrace();finish(false,t.toString());}}
}
