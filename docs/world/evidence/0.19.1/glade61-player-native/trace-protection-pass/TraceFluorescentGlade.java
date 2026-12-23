package dev.riftstrata.world.landforms;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Chunk-local, static forest light only; no new fluid, block type, loot or tick. */
final class FluorescentGlade extends Feature<NoneFeatureConfiguration> {
    FluorescentGlade() { super(NoneFeatureConfiguration.CODEC); }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        if (!(ctx.level() instanceof WorldGenRegion level)) return false;
        var p=ctx.origin();
        var center=level.getCenter();
        if ((p.getX() >> 4) != center.x || (p.getZ() >> 4) != center.z) return false;
        var chunk=level.getChunk(center.x,center.z);
        if(chunk.getClass()!=ProtoChunk.class || chunk.isOldNoiseGeneration()
                || chunk.getStatus().isOrAfter(ChunkStatus.FULL)) return false;
        if(!FluorescentGladePlan.fresh(chunk.isUpgrading(),!chunk.getAllStarts().isEmpty(),
                !chunk.getAllReferences().isEmpty())) return false;
        final boolean trace=center.x==31 && center.z==-126;
        if(trace)System.out.println("GLAD61TRACE BEGIN origin="+p.toShortString()+" chunk=31,-126");
        // The original heightmap/RNG position remains the first choice when admissible.
        // At most four rotations per site, up to five in-chunk sites, for each of two fixed profiles.
        // Preserve every full-height success, irrespective of which fallback centre it uses.
        var full=pick(level,p,center.x,center.z,false,trace);
        final var chosen=full!=null?full:pick(level,p,center.x,center.z,true,trace);
        if(chosen==null) {if(trace)System.out.println("GLAD61TRACE NO_PLAN");return false;}
        var before=trace ? snapshot(level,chosen,center.x,center.z) : null;
        final boolean result=FluorescentGladePlan.visits(chosen.low(),(x,y,z,k)->{
            var block=switch(k) {
                case LOG -> Blocks.OAK_LOG.defaultBlockState();
                case LIGHT -> Blocks.SHROOMLIGHT.defaultBlockState();
                case LEAVES -> Blocks.AZALEA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT,true);
            };
            return level.setBlock(at(chosen.origin(),x,y,z,chosen.turn()),block,2);
        });
        if(trace) proof(level,chosen,before,result);
        return result;
    }
    private record Placement(BlockPos origin,int turn,boolean low) {}

    private static Placement pick(WorldGenRegion level,BlockPos p,int cx,int cz,boolean low,boolean trace) {
        return FluorescentGladePlan.firstSite(p.getX(),p.getZ(),cx,cz,(x,z)->{
            var trial=x==p.getX() && z==p.getZ() ? p
                : new BlockPos(x,level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z),z);
            if(trial.getY()-1 < level.getMinBuildHeight() || trial.getY()+(low?2:4) >= level.getMaxBuildHeight()) return null;
            for(int turn=0;turn<4;turn++) {
                boolean accepted=ready(level,trial,turn,low);
                if(trace)candidate(level,trial,turn,low,accepted);
                if(accepted)return new Placement(trial,turn,low);
            }
            return null;
        });
    }

    private static BlockPos at(BlockPos p,int x,int y,int z,int turn){
        return p.offset(FluorescentGladePlan.rotX(x,z,turn),y,FluorescentGladePlan.rotZ(x,z,turn));
    }

    private static boolean ready(WorldGenRegion level,BlockPos p,int turn,boolean low){
        // Keep all six legacy habitat checks, the walk strip and every write in the same frame.
        if (!habitat(level,p) || !habitat(level,at(p,-4,0,0,turn)) || !habitat(level,at(p,4,0,1,turn))
                || !habitat(level,at(p,-3,0,-3,turn)) || !habitat(level,at(p,3,0,-2,turn))
                || !habitat(level,at(p,0,0,3,turn))) return false;
        if (!FluorescentGladePlan.ready((x,y,z)->soil(level,at(p,x,y,z,turn)),
                (x,y,z)->dry(level,at(p,x,y,z,turn)),low)) return false;
        // Reject all unwritable destinations before writing a single decorative block.
        return FluorescentGladePlan.visits(low,(x,y,z,k)->level.ensureCanWrite(at(p,x,y,z,turn)));
    }

    // Diagnostics only. Reading has no effect on ready(), returns, draws or block writes.
    private static void candidate(WorldGenRegion level,BlockPos p,int turn,boolean low,boolean accepted) {
        var bad=new java.util.ArrayList<String>();
        for(int[] off:new int[][]{{0,0},{-4,0},{4,1},{-3,-3},{3,-2},{0,3}}){
            var q=at(p,off[0],0,off[1],turn);
            if(!habitat(level,q))bad.add("host:"+q.toShortString());
        }
        for(int[] off:new int[][]{{-3,-3},{3,-2},{0,3}}){
            var q=at(p,off[0],-1,off[1],turn);
            if(!soil(level,q))bad.add("root:"+q.toShortString()+":"+level.getBlockState(q));
        }
        int reach=3;var lanes=new StringBuilder();
        for(int i=-4;i<=4;i++){
            int safe=0;
            for(int j=0;j<=1;j++){
                var q=at(p,i,-1,j,turn);
                if(soil(level,q)&&dry(level,q.above())&&dry(level,q.above(2)))safe|=1<<j;
                else bad.add("lane@"+i+","+j+":"+level.getBlockState(q)+"/"+level.getBlockState(q.above())+"/"+level.getBlockState(q.above(2)));
            }
            reach&=safe;if(safe==3&&reach!=0)reach=3;lanes.append(safe);
        }
        FluorescentGladePlan.visits(low,(x,y,z,k)->{
            var q=at(p,x,y,z,turn);if(!dry(level,q))bad.add("occupied:"+q.toShortString()+":"+level.getBlockState(q));return true;});
        System.out.println("GLAD61TRACE TRIAL origin="+p.toShortString()+" low="+low+" turn="+turn+" accepted="+accepted+" reach="+reach+" lanes="+lanes+" blockers="+bad);
    }
    private record Snapshot(java.util.Map<BlockPos,net.minecraft.world.level.block.state.BlockState> air,
                            java.util.Map<BlockPos,net.minecraft.world.level.block.state.BlockState> rest){}
    private static Snapshot snapshot(WorldGenRegion level,Placement chosen,int cx,int cz) {
        var focus=new java.util.LinkedHashMap<BlockPos,net.minecraft.world.level.block.state.BlockState>();
        var rest=new java.util.LinkedHashMap<BlockPos,net.minecraft.world.level.block.state.BlockState>();
        FluorescentGladePlan.visits(chosen.low(),(x,y,z,k)->{var p=at(chosen.origin(),x,y,z,chosen.turn());focus.put(p,level.getBlockState(p));return true;});
        for(int x=cx*16;x<cx*16+16;x++)for(int z=cz*16;z<cz*16+16;z++)for(int y=55;y<=75;y++){
            var q=new BlockPos(x,y,z);if(!focus.containsKey(q))rest.put(q,level.getBlockState(q));
        }
        return new Snapshot(focus,rest);
    }
    private static void proof(WorldGenRegion level,Placement chosen,Snapshot before,boolean placed) {
        final int[] ready={0,0};
        FluorescentGladePlan.visits(chosen.low(),(x,y,z,k)->{
            var q=at(chosen.origin(),x,y,z,chosen.turn());
            var prior=before.air().get(q);var now=level.getBlockState(q);
            var want=switch(k){
                case LOG -> Blocks.OAK_LOG.defaultBlockState();
                case LIGHT -> Blocks.SHROOMLIGHT.defaultBlockState();
                case LEAVES -> Blocks.AZALEA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT,true);
            };
            if(prior.isAir()&&prior.getFluidState().isEmpty())ready[0]++;
            if(now.equals(want))ready[1]++;
            System.out.println("GLAD61TRACE WRITE xyz="+q.getX()+","+q.getY()+","+q.getZ()+" prior="+prior+" final="+now+" exact="+now.equals(want));
            return true;
        });
        int changed=0,protectedCount=0;
        for(var e:before.rest().entrySet()){
            if(!e.getValue().isAir())protectedCount++;
            if(!e.getValue().equals(level.getBlockState(e.getKey())))changed++;
        }
        System.out.println("GLAD61TRACE PROOF origin="+chosen.origin().toShortString()+" turn="+chosen.turn()+" low="+chosen.low()+" real_return="+placed
             +" pre_air="+ready[0]+" post_exact="+ready[1]+" untouched_comparisons="+before.rest().size()+" occupied_controls="+protectedCount+" other_delta="+changed);
    }

    private static boolean habitat(WorldGenRegion level,BlockPos p) {
        var b=level.getBiome(p);
        return b.is(Biomes.DARK_FOREST) || b.is(Biomes.OLD_GROWTH_PINE_TAIGA);
    }
    private static boolean dry(WorldGenRegion level,BlockPos p) {
        var s=level.getBlockState(p);
        return s.isAir() && s.getFluidState().isEmpty();
    }
    private static boolean soil(WorldGenRegion level,BlockPos p) {
        var s=level.getBlockState(p);
        return (s.is(Blocks.GRASS_BLOCK)||s.is(Blocks.DIRT)||s.is(Blocks.COARSE_DIRT)||s.is(Blocks.PODZOL)||s.is(Blocks.MOSS_BLOCK))
                && s.getFluidState().isEmpty() && s.isFaceSturdy(level,p,Direction.UP);
    }
}
