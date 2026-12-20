package dev.riftstrata.world.ancient;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

public final class AncientGradeTest {
    private static NoiseColumn ground(int walkY, BlockState ground, int roofY) {
        BlockState[] blocks = new BlockState[24];
        for (int i=0;i<blocks.length;i++) blocks[i]=i<walkY?Blocks.STONE.defaultBlockState():Blocks.AIR.defaultBlockState();
        blocks[walkY-1]=ground;
        if(roofY>=0) blocks[roofY]=Blocks.STONE.defaultBlockState();
        return new NoiseColumn(0,blocks);
    }
    private static NoiseColumn stone(int walkY) {
        return ground(walkY,Blocks.STONE.defaultBlockState(),-1);
    }
    private static void accept(String name, NoiseColumn a, NoiseColumn b, int y, boolean expected) {
        if(AncientWaystationStructure.walkable(a,b,y)!=expected) throw new AssertionError(name);
    }
    private static void cellar(String name, boolean safe, BlockState replace, int... ys) {
        var b = new BlockState[24];
        java.util.Arrays.fill(b, Blocks.STONE.defaultBlockState());
        for (int y:ys) b[y]=replace;
        if (AncientWaystationStructure.drySupportedRailColumn(new NoiseColumn(0,b),3)!=safe) {
            throw new AssertionError(name);
        }
    }
    public static void main(String[] args) {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        var stone=Blocks.STONE.defaultBlockState();
        accept("flat",stone(10),stone(10),10,true);
        accept("1 up then 1 up",stone(11),stone(12),10,true);
        accept("1 down then 1 down",stone(9),stone(8),10,true);
        accept("2 up at mouth",stone(12),stone(12),10,false);
        accept("2 down at mouth",stone(8),stone(8),10,false);
        accept("back of apron falls off",stone(10),stone(8),10,false);
        accept("back of apron rises too sharply",stone(10),stone(12),10,false);
        accept("unsafe powder snow",ground(10,Blocks.POWDER_SNOW.defaultBlockState(),-1),stone(10),10,false);
        accept("submerged landing",ground(10,Blocks.WATER.defaultBlockState(),-1),stone(10),10,false);
        accept("near ceiling",ground(10,stone,11),stone(10),10,false);
        accept("far ceiling",stone(10),ground(10,stone,11),10,false);
        accept("base-rock over rise",ground(10,stone,12),stone(11),10,false);
        cellar("dry ground",true,stone);
        cellar("thin crevice",true,Blocks.AIR.defaultBlockState(),5,6,7);
        cellar("cliff or open cave",false,Blocks.AIR.defaultBlockState(),5,6,7,8);
        cellar("unsupported floor",false,Blocks.AIR.defaultBlockState(),2);
        cellar("sampled lava",false,Blocks.LAVA.defaultBlockState(),6);
        cellar("sampled water",false,Blocks.WATER.defaultBlockState(),7);
        cellar("do not cut reinforced deepslate",false,Blocks.REINFORCED_DEEPSLATE.defaultBlockState(),8);
        System.out.println("PASS 12 approach and 7 railway NoiseColumn cases");
    }
}
