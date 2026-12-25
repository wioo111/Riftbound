package dev.riftstrata.world.lostvillage;

import dev.riftstrata.world.badlands.BadlandsAdaptiveApproach;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import java.util.*;

/** Reuses the exact guarded ordinary stair/ladder approach with a rural masonry
 * palette and a coordinate translation to the authored southern lane. */
public final class LostVillageApproach {
    private LostVillageApproach(){}
    static BlockPos move(BlockPos p){return p.offset(-6,-10,-80);}
    public static BadlandsAdaptiveApproach.Plan plan(LostVillageProductionStructure.Instance i){
        var p=BadlandsAdaptiveApproach.plan(i.adaptiveApproachEnd()+10,i.adaptiveApproachMode(),i.adaptiveApproachEndX());
        var cells=new ArrayList<BadlandsAdaptiveApproach.Cell>();
        for(var c:p.cells()){
            var state=c.state();
            if(state.is(Blocks.RED_SANDSTONE))state=Blocks.COBBLESTONE.defaultBlockState();
            else if(state.is(Blocks.RED_SANDSTONE_STAIRS))state=Blocks.COBBLESTONE_STAIRS.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,state.getValue(BlockStateProperties.HORIZONTAL_FACING));
            cells.add(new BadlandsAdaptiveApproach.Cell(move(c.local()),state,c.foundation()));
        }
        var nodes=p.nodes().stream().map(n->new BadlandsAdaptiveApproach.Node(move(n.feet()),n.kind())).toList();
        return new BadlandsAdaptiveApproach.Plan(List.copyOf(cells),nodes,p.outside().map(n->new BadlandsAdaptiveApproach.Node(move(n.feet()),n.kind())),p.lastZ()-80);
    }
    public static boolean fits(LostVillageProductionStructure.Instance i,int min,int max){
        if(!i.valid()||i.adaptiveApproachEnd()+10>384||i.adaptiveApproachEnd()+10< -384)return false;
        for(var c:plan(i).cells()){
            var q=i.world(c.local());if(q.getY()<=min||q.getY()>=max)return false;
            var cp=new net.minecraft.world.level.ChunkPos(q);
            if(Math.abs(cp.x-i.root().x)>8||Math.abs(cp.z-i.root().z)>8)return false;
        }return true;
    }
}
