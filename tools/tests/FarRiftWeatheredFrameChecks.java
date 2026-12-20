package dev.riftstrata.world.farrift;
import java.util.*;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.HoneycombItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.WeatheringCopper;
import net.minecraft.world.level.block.state.BlockState;

final class FarRiftWeatheredFrameChecks {
    private static void need(boolean yes,String message){if(!yes)throw new AssertionError(message);}
    private static final BlockPos CENTER = new BlockPos(83,91,44);
    private static BlockPos bracket(Direction.Axis axis,int sign){
        return CENTER.offset(axis==Direction.Axis.X?2*sign:0,1,axis==Direction.Axis.Z?2*sign:0);
    }
    private static Map<BlockPos,BlockState> core(){
        Map<BlockPos,BlockState> p=new HashMap<>();
        p.put(CENTER,Blocks.LODESTONE.defaultBlockState());p.put(CENTER.above(3),Blocks.AMETHYST_BLOCK.defaultBlockState());
        return p;
    }
    public static void main(String[] args){
        SharedConstants.tryDetectVersion();Bootstrap.bootStrap();
        List<BlockState> real=new ArrayList<>();
        for(Block b=Blocks.CUT_COPPER;b!=null;b=WeatheringCopper.getNext(b).orElse(null)){
            var s=b.defaultBlockState();real.add(s);real.add(HoneycombItem.getWaxed(s).orElseThrow());
        }
        need(real.size()==8&&new HashSet<>(real).size()==8,"actual vanilla oxidation and wax chain");
        int pro=0, reject=0;
        for(var axis:List.of(Direction.Axis.X,Direction.Axis.Z)){
            for(var a:real)for(var b:real){
                var p=core();p.put(bracket(axis,-1),a);p.put(bracket(axis,1),b);var calls=new ArrayList<BlockPos>();
                need(FarRiftPortal.frameAxis(CENTER,k->{calls.add(k);return p.getOrDefault(k,Blocks.AIR.defaultBlockState());})
                    .orElseThrow()==axis,"intact aged pair");
                need(calls.size()<=6&&new HashSet<>(calls).size()==calls.size(),"only six known loaded probes");pro++;
            }
            for(var b:List.of(Blocks.COPPER_BLOCK,Blocks.OXIDIZED_COPPER,Blocks.WAXED_OXIDIZED_COPPER,
                    Blocks.CUT_COPPER_SLAB,Blocks.EXPOSED_CUT_COPPER_STAIRS,Blocks.WAXED_CUT_COPPER_SLAB,
                    Blocks.REDSTONE_BLOCK,Blocks.AIR,Blocks.WATER,Blocks.AMETHYST_BLOCK)){
                for(int side:List.of(-1,1)){
                    var p=core();p.put(bracket(axis,side),b.defaultBlockState());
                    p.put(bracket(axis,-side),Blocks.OXIDIZED_CUT_COPPER.defaultBlockState());
                    need(FarRiftPortal.frameAxis(CENTER,p::get).isEmpty(),"wrong bracket "+b+" "+side);reject++;
                }
            }
            var p=core();p.put(bracket(axis,-1),Blocks.WAXED_OXIDIZED_CUT_COPPER.defaultBlockState());
            need(FarRiftPortal.frameAxis(CENTER,p::get).isEmpty(),"unloaded expected support");reject++;
            p.put(bracket(axis,1),Blocks.WEATHERED_CUT_COPPER.defaultBlockState());
            for(BlockPos m:List.of(CENTER,CENTER.above(3))){
                var absent=new HashMap<>(p);absent.remove(m);
                need(FarRiftPortal.frameAxis(CENTER,absent::get).isEmpty(),"unloaded stone or cap");reject++;
            }
        }
        System.out.printf("PASS actual vanilla aged+waxed states, %d allowed pairs and %d shape/unloaded rejections%n",pro,reject);
    }
}
