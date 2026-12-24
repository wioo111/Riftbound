package dev.riftstrata.world.landforms;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.Level;
import java.util.LinkedHashMap;
import java.util.Map;

/** Closed cave window, not a free-flowing water source or a carved canal. */
final class CaveCascade extends Feature<NoneFeatureConfiguration> {
    private static final int MIN_Y=-42, MAX_Y=34, MAX_CHECKS=32; 
    private static final int[] AXIS={5,7,9,10};
    CaveCascade() { super(NoneFeatureConfiguration.CODEC); }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        // Registered late decoration; keep the Sky/Starfall anchor separate from actual placement.
        if (!(ctx.level() instanceof WorldGenRegion level)
                || !Level.OVERWORLD.equals(level.getLevel().dimension())) return false;
        var center=level.getCenter();
        var o=ctx.origin();
        if (center.x!=(o.getX()>>4) || center.z!=(o.getZ()>>4)) return false;
        var chunk=level.getChunk(center.x,center.z);
        if (chunk.isUpgrading() || chunk.isOldNoiseGeneration() || !chunk.getAllStarts().isEmpty() || !chunk.getAllReferences().isEmpty()) return false;
        int low=Math.max(MIN_Y, level.getMinBuildHeight()+1);
        int high=Math.min(MAX_Y,level.getMaxBuildHeight()-4);
        if (low>high) return false;
        // Fixed interleaved centres, no calls to either feature RNG. At most 16 x 77
        // cheap floor/air reads and 32 expensive masks, with no reads across the centre chunk.
        int attempted=0;
        for(int x0:AXIS) for(int z0:AXIS) {
            int x=center.getMinBlockX()+x0, z=center.getMinBlockZ()+z0;
            // Test the finite vertical band; reject solid/wet feet before resolving biome.
            for(int y=low;y<=high;y++){
                var p=new BlockPos(x,y,z);
                if(!dry(level,p) || !support(level,p.below()) || !host(level,p)) continue;
                if (++attempted>MAX_CHECKS) return false;
                if (placeAt(level,p)) return true;
            }
        }
        return false;
    }

    private static boolean placeAt(WorldGenRegion level, BlockPos o) {
        if (!host(level,o)) return false;
        if (!CaveCascadeShape.fits(o.getX()&15,o.getZ()&15) || !CaveCascadeShape.ready(
                (dx,dy,dz)->dry(level,o.offset(dx,dy,dz)),
                (dx,dy,dz)->support(level,o.offset(dx,dy,dz)),
                (dx,dy,dz)->host(level,o.offset(dx,dy,dz)))) return false;
        // Qualify the cave as naturally damp. Preserve these existing native source cells;
        // placed sealed water is a separate pair, never a drain connection to the aquifer.
        if (!nearNaturalWater(level,o)) return false;
        if (!CaveCascadeShape.preservesFlatThroughRoutes(
                (dx,dy,dz)->dry(level,o.offset(dx,dy,dz)),
                (dx,dy,dz)->support(level,o.offset(dx,dy,dz)))) return false;
        var before=new LinkedHashMap<BlockPos,BlockState>();
        for (var c:CaveCascadeShape.containment()) {
            var p=o.offset(c.x(),c.y(),c.z());
            if(!level.ensureCanWrite(p))return false;
            before.put(p,level.getBlockState(p));
        }
        for (var c:CaveCascadeShape.liquid()) {
            var p=o.offset(c.x(),c.y(),c.z());
            if(!level.ensureCanWrite(p))return false;
            before.put(p,level.getBlockState(p));
        }
        for (var c:CaveCascadeShape.containment())
            if (!level.setBlock(o.offset(c.x(),c.y(),c.z()),state(c.material()),2)) return restore(level,before);
        if (!CaveCascadeShape.sealReady((dx,dy,dz)->sealed(level,o.offset(dx,dy,dz))))
            return restore(level,before);

        // No water before the whole solid seal exists. Lower falling cell first.
        for (var c:CaveCascadeShape.liquid())
            if (!level.setBlock(o.offset(c.x(),c.y(),c.z()),state(c.material()),2)) return restore(level,before);
        for (var c:CaveCascadeShape.liquid()) {
            var at=o.offset(c.x(),c.y(),c.z());
            var fluid=level.getFluidState(at).getType();
            level.scheduleTick(at,fluid,fluid.getTickDelay(level));
        }
        return true;
    }

    private static boolean restore(WorldGenRegion level, Map<BlockPos,BlockState> before) {
        for (var e:before.entrySet()) {
            if (!level.getBlockState(e.getKey()).equals(e.getValue())
                    && !level.setBlock(e.getKey(),e.getValue(),2))
                throw new IllegalStateException("Cascade could not restore its prevalidated footprint");
        }
        return false;
    }

    private static boolean nearNaturalWater(WorldGenRegion level, BlockPos o) {
        int count=0;
        for(int dy=-2;dy<=4;dy++) for(int dx=-4;dx<=4;dx++) for(int dz=-4;dz<=4;dz++) {
            if(Math.abs(dx)+Math.abs(dz)<2) continue;
            var s=level.getBlockState(o.offset(dx,dy,dz));
            if(s.is(Blocks.WATER) && s.getFluidState().getType()==Fluids.WATER
                    && s.getFluidState().isSource() && ++count==2) return true;
        }
        return false;
    }

    private static BlockState state(CaveCascadeShape.Material m) {
        return switch (m) {
            case TUFF -> Blocks.TUFF.defaultBlockState();
            case CALCITE -> Blocks.CALCITE.defaultBlockState();
            case GLASS -> Blocks.GLASS.defaultBlockState();
            case SOURCE -> Fluids.WATER.getSource(false).createLegacyBlock();
            case FALLING -> Fluids.FLOWING_WATER.getFlowing(8,true).createLegacyBlock();
        };
    }

    private static boolean dry(WorldGenRegion l,BlockPos p) {
        var s=l.getBlockState(p);
        return s.getFluidState().isEmpty() && s.isAir();
    }

    private static boolean support(WorldGenRegion l,BlockPos p) {
        var s=l.getBlockState(p);
        return (s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(Blocks.CALCITE)
                || s.is(Blocks.DRIPSTONE_BLOCK) || s.is(Blocks.MOSS_BLOCK))
            && s.getFluidState().isEmpty() && s.isFaceSturdy(l,p,Direction.UP);
    }

    private static boolean sealed(WorldGenRegion l,BlockPos p) {
        var s=l.getBlockState(p);
        return (s.is(Blocks.GLASS) || s.is(Blocks.TUFF) || s.is(Blocks.CALCITE))
            && s.getFluidState().isEmpty() && s.isCollisionShapeFullBlock(l,p);
    }

    private static boolean host(WorldGenRegion l,BlockPos p) {
        var b=l.getBiome(p);
        return b.is(Biomes.LUSH_CAVES) || b.is(Biomes.DRIPSTONE_CAVES);
    }
}
