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
    /** Restore the old cartographer book/map fallback inside the new native loot wrapper. */
    static boolean cartographerSource(ServerLevel level,BlockPos at){
        if(!level.getServer().isSameThread()||!net.minecraft.world.level.Level.OVERWORLD.equals(level.dimension())
                ||level.isOutsideBuildHeight(at)||!level.getWorldBorder().isWithinBounds(at))return false;
        var local=level.getChunkSource().getChunkNow(at.getX()>>4,at.getZ()>>4);if(local==null)return false;
        var v=LostVillageProductionStructure.loadedFinalInstance(level,local).orElse(null);if(v==null)return false;
        var original=LostVillageProductionStructure.sourceMarker("cartographer_cache");if(original.isEmpty()||!v.world(original.get()).equals(at))return false;
        var block=local.getBlockState(at);
        return block.is(Blocks.CHEST)&&block.getValue(net.minecraft.world.level.block.ChestBlock.FACING)==v.world(net.minecraft.core.Direction.EAST)
            &&local.getBlockEntity(at) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity;
    }
    // A short way round the actual wheels. The tempting straight line from the south hits an overhead axle.
    private static final int[][] WAGON={{72,25,142},{82,25,142},{82,25,136},{82,26,135},{82,26,133},{81,26,133},{81,26,132}};
    static @javax.annotation.Nullable WayfindingTargets.FieldInteraction wagon(ServerLevel level,BlockPos gate,BlockPos actor){
        if(actor.distSqr(gate)>36)return null;
        var local=level.getChunkSource().getChunkNow(gate.getX()>>4,gate.getZ()>>4);if(local==null)return null;
        var village=LostVillageProductionStructure.loadedFinalInstance(level,local).filter(i->i.entryFeet().equals(gate)).orElse(null);
        if(village==null||!open(level,village))return null;
        var run=new WagonWalk(level,village);BlockPos old=null;
        for(var end:WAGON){
            var dest=new BlockPos(end[0],end[1],end[2]);
            if(old==null){if(!run.step(dest))return null;old=dest;continue;}
            int dx=Integer.signum(dest.getX()-old.getX()),dy=Integer.signum(dest.getY()-old.getY()),dz=Integer.signum(dest.getZ()-old.getZ());
            if(Math.abs(dx)+Math.abs(dz)!=1||dy!=0&&(Math.abs(dest.getX()-old.getX())+Math.abs(dest.getZ()-old.getZ())!=1||Math.abs(dest.getY()-old.getY())!=1))return null;
            while(!old.equals(dest)){
                var next=old.offset(dx,dy,dz);
                if(!run.step(next)||dy!=0&&(!run.air(old.above(2))||!run.air(next.above(2))))return null;
                old=next;
            }
        }
        var at=village.world(new BlockPos(82,26,132));var c=run.chunk(at);if(c==null)return null;
        var state=c.getBlockState(at);var be=c.getBlockEntity(at);
        if(!(be instanceof net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity box))return null;
        boolean boxLid=state.is(Blocks.CHEST)&&be instanceof net.minecraft.world.level.block.entity.ChestBlockEntity
                &&!net.minecraft.world.level.block.ChestBlock.isChestBlockedAt(level,at);
        if(!boxLid&&!(state.is(Blocks.BARREL)&&be instanceof net.minecraft.world.level.block.entity.BarrelBlockEntity))return null;
        var saved=box.saveWithoutMetadata();
        if(saved.contains("LootTable")){
            if(!"riftstrata:chests/reshape/lost_village/road_supply".equals(saved.getString("LootTable")))return null;
        }else if(box.isEmpty())return null; // do not suggest a looted cart, and never unpack a sealed cache to inspect it
        return new WayfindingTargets.FieldInteraction("lost.road_supply",at);
    }
    private static class WagonWalk{
        final ServerLevel level;final LostVillageProductionStructure.Instance v;final Map<Long,LevelChunk> parts=new HashMap<>();
        WagonWalk(ServerLevel l,LostVillageProductionStructure.Instance i){level=l;v=i;}
        LevelChunk chunk(BlockPos at){
            if(level.isOutsideBuildHeight(at)||!level.getWorldBorder().isWithinBounds(at))return null;
            long k=ChunkPos.asLong(at.getX()>>4,at.getZ()>>4);var c=parts.get(k);
            if(c==null){c=level.getChunkSource().getChunkNow(at.getX()>>4,at.getZ()>>4);
                if(c==null||LostVillageProductionStructure.loadedFinalInstance(level,c).filter(v::equals).isEmpty())return null;parts.put(k,c);}
            return c;
        }
        boolean air(BlockPos local){var q=v.world(local);var c=chunk(q);return c!=null&&c.getBlockState(q).isAir();}
        boolean step(BlockPos local){
            var q=v.world(local);var c=chunk(q);if(c==null)return false;var floor=c.getBlockState(q.below());
            return (floor.is(Blocks.COARSE_DIRT)||floor.is(Blocks.PACKED_MUD)||floor.is(Blocks.GRASS_BLOCK)
                    ||floor.is(Blocks.SPRUCE_PLANKS)||floor.is(Blocks.SPRUCE_LOG))&&air(local)&&air(local.above());
        }
    }
    private LostVillageMapRoute(){}
}
