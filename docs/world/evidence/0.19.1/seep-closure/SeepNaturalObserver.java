package dev.riftstrata.world.landforms;

import java.util.HashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.QuartPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SeaPickleBlock;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Private QA only. Watch a predeclared, inclusive chunk rectangle, at most 256. */
@Mod.EventBusSubscriber(modid="riftstrata",bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class SeepNaturalObserver {
    private static final HashSet<Long> SEEN=new HashSet<>();
    @SubscribeEvent
    public static void loaded(ChunkEvent.Load event) {
        if(!(event.getLevel() instanceof ServerLevel l)||!Level.OVERWORLD.equals(l.dimension())
           ||!(event.getChunk() instanceof LevelChunk c))return;
        String config=System.getProperty("qa.seep.rect","");
        if(config.isEmpty())return;
        String[] a=config.split(",");
        if(a.length!=4)throw new IllegalArgumentException("qa.seep.rect=cx0,cz0,cx1,cz1");
        int x0=Integer.parseInt(a[0]),z0=Integer.parseInt(a[1]),x1=Integer.parseInt(a[2]),z1=Integer.parseInt(a[3]);
        if(x1<x0||z1<z0||((long)x1-x0+1)*((long)z1-z0+1)>256)throw new IllegalArgumentException("unbounded seep observer");
        int cx=c.getPos().x,cz=c.getPos().z;
        if(cx<x0||cx>x1||cz<z0||cz>z1||!SEEN.add(c.getPos().toLong()))return;
        int hits=0;
        // The vent writes smooth basalt within the same chunk. Cheap palette
        // test prevents scanning interiors of chunks without the signature.
        for(var section:c.getSections())if(section.maybeHas(s->s.is(Blocks.SMOOTH_BASALT))) {
            for(int u=3;u<=12;u++)for(int v=3;v<=12;v++)for(int y=18;y<=46;y++){
                BlockPos root=new BlockPos(cx*16+u,y,cz*16+v);
                for(int rot=0;rot<4;rot++){
                    var first=MineralSeepPlan.rot(new MineralSeepPlan.Cell(-2,0,0),rot);
                    if(!c.getBlockState(root.offset(first.x(),first.y(),first.z())).is(Blocks.SMOOTH_BASALT))continue;
                    if(!signature(c,root,rot))continue;
                    hits++;
                    System.out.printf("QA_SEEP_NATURAL seed=%d chunk=%d,%d origin=%d,%d,%d rot=%d writes=14 amendedContained=%s approachNeg=%s approachPos=%s freshEvent=%s%n",
                       l.getSeed(),cx,cz,root.getX(),y,root.getZ(),rot,
                       MineralSeepPlan.contained(root.getX(),root.getZ(),cx,cz),route(c,root,rot,-1),route(c,root,rot,1),event.isNewChunk());
                }
            }
            break;
        }
        System.out.printf("QA_SEEP_SCANNED seed=%d chunk=%d,%d hits=%d freshEvent=%s%n",l.getSeed(),cx,cz,hits,event.isNewChunk());
    }
    private static boolean signature(LevelChunk c,BlockPos p,int turn) {
        for(var row:MineralSeepPlan.SHAPE) {
            var r=MineralSeepPlan.rot(row.at(),turn);var s=c.getBlockState(p.offset(r.x(),r.y(),r.z()));
            boolean ok=switch(row.block()) {
                case BASALT -> s.is(Blocks.SMOOTH_BASALT);
                case CALCITE -> s.is(Blocks.CALCITE);
                case TUFF -> s.is(Blocks.TUFF);
                case PICKLE_1,PICKLE_2,PICKLE_3 -> s.is(Blocks.SEA_PICKLE)&&s.getValue(SeaPickleBlock.WATERLOGGED)
                    &&s.getValue(SeaPickleBlock.PICKLES)==1+row.block().ordinal()-MineralSeepPlan.Kind.PICKLE_1.ordinal();
            };
            if(!ok)return false;
        }
        return true;
    }
    private static boolean route(LevelChunk c,BlockPos p,int turn,int sign) {
        for(int x=0;x<=1;x++)for(int nz=1;nz<=4;nz++)for(int y=-1;y<=3;y++) {
            var r=MineralSeepPlan.rot(new MineralSeepPlan.Cell(x,y,nz*sign),turn);
            var q=p.offset(r.x(),r.y(),r.z());
            if((q.getX()>>4)!=c.getPos().x||(q.getZ()>>4)!=c.getPos().z)return false;
            var s=c.getBlockState(q);
            if(y==-1) {
                if(!(s.is(Blocks.STONE)||s.is(Blocks.DEEPSLATE)||s.is(Blocks.ANDESITE)||s.is(Blocks.CLAY)||s.is(Blocks.SAND)||s.is(Blocks.GRAVEL))
                   ||!s.getFluidState().isEmpty()||!s.isFaceSturdy(c,q,Direction.UP))return false;
                if(s.is(Blocks.SAND)||s.is(Blocks.GRAVEL)){
                    var lower=c.getBlockState(q.below());
                    if(!lower.getFluidState().isEmpty()||!lower.isFaceSturdy(c,q.below(),Direction.UP))return false;
                }
            } else {
                if(!s.is(Blocks.WATER)||!s.getFluidState().is(Fluids.WATER)||!s.getFluidState().isSource())return false;
                var h=c.getNoiseBiome(QuartPos.fromBlock(q.getX()),QuartPos.fromBlock(q.getY()),QuartPos.fromBlock(q.getZ()));
                if(!(h.is(Biomes.DEEP_OCEAN)||h.is(Biomes.DEEP_COLD_OCEAN)||h.is(Biomes.DEEP_LUKEWARM_OCEAN)))return false;
            }
        }
        return true;
    }
}

