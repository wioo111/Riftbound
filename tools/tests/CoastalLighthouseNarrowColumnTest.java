package dev.riftstrata.world.facilities;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Offline fixtures using actual Java 17/Forge-mapped vanilla NoiseColumn and block states. */
public final class CoastalLighthouseNarrowColumnTest {
    private static int passed;
    private static NoiseColumn column(Object... entries) {
        var states=new BlockState[40];
        Arrays.fill(states,Blocks.AIR.defaultBlockState());
        for(int i=0;i<entries.length;i+=2) states[(Integer)entries[i]-45]=(BlockState)entries[i+1];
        return new NoiseColumn(45,states);
    }
    private static void expect(String label,boolean actual) {
        if(!actual)throw new AssertionError(label);
        ++passed;
        System.out.println("PASS ["+label+"]");
    }
    public static void main(String[] args){
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        var stone=Blocks.STONE.defaultBlockState();
        // A standalone vanilla bootstrap does not run Forge's LiquidBlock registry-supplier phase.
        // Bind the exact vanilla fluid tag carriers and verify they are non-empty before gating.
        BuiltInRegistries.FLUID.bindTags(Map.of(
            FluidTags.WATER,List.of(Fluids.WATER.builtInRegistryHolder(),Fluids.FLOWING_WATER.builtInRegistryHolder())));

        var water=Blocks.BUBBLE_COLUMN.defaultBlockState();

        var soaked=Blocks.OAK_STAIRS.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED,true);
        water.initCache();
        soaked.initCache();
        int y=63,sea=63;
        expect("fixture native water and soaked step actually present",
            !water.getFluidState().isEmpty() && water.getFluidState().is(FluidTags.WATER)
            && !soaked.getFluidState().isEmpty() && soaked.getFluidState().is(FluidTags.WATER));
        expect("span 11 x 15, facing alternatives retain 5-block water margin",
            CoastalLighthouseStructure.WIDTH==11&&CoastalLighthouseStructure.DEPTH==15&&CoastalLighthouseStructure.OCEAN_INSET==5);
        expect("ordinary dry solid support", CoastalLighthouseStructure.foundationColumn(column(62,stone),y));
        expect("lowest allowed support of same interval", CoastalLighthouseStructure.foundationColumn(column(61,stone),y));
        expect("one below minimum support rejected", !CoastalLighthouseStructure.foundationColumn(column(60,stone),y));
        expect("unbacked deck rejected", !CoastalLighthouseStructure.foundationColumn(column(),y));
        expect("single wet column with solid footing rejected", !CoastalLighthouseStructure.foundationColumn(column(62,stone,64,water),y));
        expect("waterlogged stair with solid base rejected", !CoastalLighthouseStructure.foundationColumn(column(62,stone,63,soaked),y));
        expect("low headroom fails", !CoastalLighthouseStructure.foundationColumn(column(62,stone,65,stone),y));
        expect("high headroom fails", !CoastalLighthouseStructure.foundationColumn(column(62,stone,66,stone),y));
        expect("allowed sea-relative endpoints", CoastalLighthouseStructure.shoreHeight(60,sea,320)&&CoastalLighthouseStructure.shoreHeight(68,sea,320));
        expect("out-of-height rejects either side", !CoastalLighthouseStructure.shoreHeight(59,sea,320)&&!CoastalLighthouseStructure.shoreHeight(69,sea,320));
        expect("exact roof-height boundary rejects", !CoastalLighthouseStructure.shoreHeight(63,sea,84)&&CoastalLighthouseStructure.shoreHeight(63,sea,85));
        expect("two native liquid layers pass ocean-depth part", CoastalLighthouseStructure.twoDeepWater(column(62,water,61,water),sea));
        expect("single native water layer fails", !CoastalLighthouseStructure.twoDeepWater(column(62,water,61,stone),sea));
        expect("opposite near/far ordinary dry walk",CoastalLighthouseStructure.walkLane(column(63,stone),column(63,stone),64));
        expect("walking slope one-block up",CoastalLighthouseStructure.walkLane(column(63,stone),column(64,stone),64));
        expect("walking slope one-block down",CoastalLighthouseStructure.walkLane(column(63,stone),column(62,stone),64));
        expect("two-block route lip fails",!CoastalLighthouseStructure.walkLane(column(63,stone),column(61,stone),64));
        expect("opposite doorway submerged fails",!CoastalLighthouseStructure.walkLane(column(63,stone,64,water),column(63,stone),64));
        expect("opposite approach head obstruction fails",!CoastalLighthouseStructure.walkLane(column(63,stone,64,stone,65,stone,66,stone,67,stone,68,stone),column(63,stone),64));
        for(int x:new int[]{1,5,9}) for(int z:new int[]{1,7,13}){
            var footing=column(62,stone);
            boolean valid=true;
            for(int a:new int[]{1,5,9}) for(int b:new int[]{1,7,13})
                valid &= CoastalLighthouseStructure.foundationColumn((x==a&&z==b)?column(62,stone,63,water):footing,y);
            expect("each individual wet corner/edge/centre vetoes nine-point AND at "+x+","+z,!valid);
        }
        System.out.println("COAST_NARROW_NATIVE_CHECKS="+passed);
    }
}




