package dev.riftstrata.world.landforms;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
public class CrystalEntranceCheck {
 static int checks;
 static void eq(Object a,Object b){checks++;if(!Objects.equals(a,b))throw new AssertionError(a+" != "+b);}
 static BlockPos pos(BlockPos b,int r,int x,int y,int z){return switch(r){
  case 1 -> b.offset(15-z,y,x);case 2 -> b.offset(15-x,y,15-z);case 3 -> b.offset(z,y,15-x);default -> b.offset(x,y,z);};}
 public static void main(String[] unused){
  SharedConstants.tryDetectVersion(); Bootstrap.bootStrap();
  for(int r=0;r<4;r++)for(boolean g:new boolean[]{false,true})for(int floor:new int[]{-45,-28,0,17}){
   int cx=-2,cz=-3;
   if(CrystalRoomShape.gallery(cx,cz,floor)!=g)cz++;
   var b=new BlockPos(cx<<4,floor,cz<<4);
   var m=new HashMap<BlockPos,BlockState>();
   for(int x=7;x<=8;x++)for(int z=10;z<=13;z++){
    m.put(pos(b,r,x,0,z),(z==11?Blocks.CALCITE:Blocks.DEEPSLATE).defaultBlockState());
    for(int y=1;y<=3;y++)m.put(pos(b,r,x,y,z),(z==11?Blocks.CAVE_AIR:Blocks.AIR).defaultBlockState());
   }
   for(int z:new int[]{4,9}) for(int y=0;y<=3;y++)
    m.put(pos(b,r,CrystalRoomShape.lightWall(g,z),y,z),new Block[]{Blocks.CALCITE,Blocks.CALCITE,Blocks.SHROOMLIGHT,Blocks.TUFF}[y].defaultBlockState());
   for(int x:new int[]{3,12})for(int z:new int[]{3,6,9}){
    int h=CrystalRoomShape.crystalBaseHeight(g,x,z);
    m.put(pos(b,r,x,0,z),Blocks.CALCITE.defaultBlockState());
    for(int y=1;y<=h;y++)m.put(pos(b,r,x,y,z),Blocks.AMETHYST_BLOCK.defaultBlockState());
    m.put(pos(b,r,x,h+1,z),Blocks.AMETHYST_CLUSTER.defaultBlockState().setValue(BlockStateProperties.FACING,Direction.UP));
   }
   var at=pos(b,r,7,1,11);var player=pos(b,r,8,1,13);
   eq(CrystalEntranceWitness.observe(player,m::get),at);
   eq(CrystalEntranceWitness.observe(pos(b,r,7,1,14),m::get),null);
   eq(CrystalEntranceWitness.recheck(at,m::get),CrystalEntranceWitness.Check.OPEN);
   var slab=pos(b,r,8,0,13);
   var prior=m.put(slab,Blocks.STONE_SLAB.defaultBlockState());
   eq(CrystalEntranceWitness.observe(player,m::get),null);
   eq(CrystalEntranceWitness.recheck(at,m::get),CrystalEntranceWitness.Check.BLOCKED);
   m.put(slab,prior);
   var hard=pos(b,r,7,2,11);prior=m.put(hard,Blocks.STONE.defaultBlockState());
   eq(CrystalEntranceWitness.recheck(at,m::get),CrystalEntranceWitness.Check.BLOCKED);
   m.put(hard,prior);
   var faux=pos(b,r,7,3,11);prior=m.put(faux,Blocks.AIR.defaultBlockState());
   eq(CrystalEntranceWitness.observe(player,m::get),null);
   m.put(faux,prior);
   var deco=pos(b,r,CrystalRoomShape.lightWall(g,9),2,9);
   m.remove(deco);
   eq(CrystalEntranceWitness.observe(player,m::get),null);
   eq(CrystalEntranceWitness.recheck(at,m::get),CrystalEntranceWitness.Check.OPEN);
   var first=pos(b,r,7,0,11);var second=pos(b,r,8,0,11);
   m.put(first,Blocks.AIR.defaultBlockState());
   eq(CrystalEntranceWitness.recheck(at,m::get),CrystalEntranceWitness.Check.BLOCKED);
   m.remove(second);
   eq(CrystalEntranceWitness.recheck(at,m::get),CrystalEntranceWitness.Check.UNKNOWN);
   m.put(second,Blocks.AIR.defaultBlockState());
   eq(CrystalEntranceWitness.recheck(at,m::get),CrystalEntranceWitness.Check.DEMOLISHED);
  }
  System.out.println("CRYSTAL_WITNESS_PASS checks="+checks+" scoped real blockstates; no world-JVM/game");
 }
}
