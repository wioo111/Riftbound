package dev.riftstrata.encounter;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.core.BlockPos;
public final class TremorNeighborsContract {
 static int checks;
 static void check(boolean b) {if(!b)throw new AssertionError();checks++;}
 static long pos(int x,int z){return ChunkPos.asLong(x,z);}
 static LongOpenHashSet ref(long... p){return new LongOpenHashSet(p);}
 public static void main(String[] args) {
   for(int cx=-2;cx<=2;cx++) for(int cz=-2;cz<=2;cz++) {
     long adjacent=pos(cx+1,cz), corner=pos(cx-1,cz+1);
     var seen=ref();
     check(TremorHint.mergeReferences(seen,ref())&&seen.isEmpty());
     check(TremorHint.mergeReferences(seen,ref(adjacent))&&seen.contains(adjacent));
     check(TremorHint.mergeReferences(seen,ref(adjacent,corner))&&seen.size()==2);
     for(int k=2;k<8;k++)check(TremorHint.mergeReferences(seen,ref(pos(cx+k,cz-3))));
     check(seen.size()==8 && TremorHint.mergeReferences(seen,ref(adjacent,corner)));
     check(!TremorHint.mergeReferences(seen,ref(pos(cx+9,cz))) && seen.size()==8);
     var oversize=ref();for(int k=0;k<9;k++)oversize.add(pos(cx+k,cz-4));
     check(!TremorHint.mergeReferences(ref(),oversize));
   }
   for(int base:new int[]{-32,-16,0,16,32}) {
     var to=new BlockPos(base+5,20,0);
     var before=new BlockPos(base-1,20,0); var after=new BlockPos(base,20,0);
     check(TremorHint.betterTarget(to.distSqr(before),576,to,null,true));
     check(TremorHint.betterTarget(to.distSqr(after),576,to,null,true));
     check(!TremorHint.betterTarget(625,576,to,null,true));
     check(!TremorHint.betterTarget(576,576,to,null,true));
     check(!TremorHint.betterTarget(9,576,to,null,true));
     check(TremorHint.betterTarget(36,36,to,to.east(),true));
     check(!TremorHint.betterTarget(36,36,to,to.east(),false));
   }
   System.out.println("PASS "+checks+" mapped assertions: signed seams, original distance gates, deterministic tie, eight-root cap");
 }
}
