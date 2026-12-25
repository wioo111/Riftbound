package dev.riftstrata.world.wayfinding;

import dev.riftstrata.world.badlands.BadlandsAdaptiveApproach;
import dev.riftstrata.world.lostvillage.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;

/** The southern village lane must join real, reversible outside terrain before the doorway is promised. */
final class LostVillageMapRoute {
    static boolean open(ServerLevel level,LostVillageProductionStructure.Instance village){
        int mode=village.adaptiveApproachMode();
        if(mode!=BadlandsAdaptiveApproach.DRY&&mode!=BadlandsAdaptiveApproach.WATER)return false;
        Map<Long,LevelChunk> seen=new HashMap<>();
        java.util.function.Predicate<BlockPos> proof=p->{
            if(level.isOutsideBuildHeight(p)||!level.getWorldBorder().isWithinBounds(p))return false;
            var pos=new ChunkPos(p);if(seen.containsKey(pos.toLong()))return true;
            var c=level.getChunkSource().getChunkNow(pos.x,pos.z);
            if(c==null||LostVillageProductionStructure.loadedInstance(level,c).filter(village::equals).isEmpty())return false;
            seen.put(pos.toLong(),c);return true;
        };
        // Reverse the authored arrival walk: first courtyard corner, timber gate, then southern outside road.
        int x=65,z=121;
        while(true){
            var q=village.world(new BlockPos(x,25,z));if(!proof.test(q))return false;
            var c=seen.get(new ChunkPos(q).toLong());var f=c.getBlockState(q.below());
            if(!(f.is(Blocks.COARSE_DIRT)||f.is(Blocks.PACKED_MUD))||!c.getBlockState(q).isAir()||!c.getBlockState(q.above()).isAir())return false;
            if(x==72&&z==143)break;
            if(z<128||x==72)z++;else x++;
        }
        return BadlandsMapRoute.apron(level,LostVillageApproach.plan(village),mode,new BlockPos(72,25,143),
                village::world,village::world,proof,Blocks.COBBLESTONE,Blocks.COBBLESTONE_STAIRS);
    }
    private LostVillageMapRoute(){}
}
