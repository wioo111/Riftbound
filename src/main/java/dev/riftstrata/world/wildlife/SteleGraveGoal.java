package dev.riftstrata.world.wildlife;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

/** Native existing settlement grave markers, not a global or distant structure search. */
final class SteleGraveGoal extends Goal {
    private static final ResourceLocation SETTLEMENT = new ResourceLocation("riftstrata","wild_badlands_settlement");
    private static final BlockPos[] MARKERS = {
        new BlockPos(15,8,26),new BlockPos(18,8,26),new BlockPos(15,8,29),new BlockPos(18,8,29)
    };
    private final SteleBearer bearer;
    private long nextScan, until;
    private Path planned;
    private BlockPos stand;
    SteleGraveGoal(SteleBearer bearer) {
        this.bearer=bearer;setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK));
    }
    @Override public boolean canUse() {
        if (!(bearer.level() instanceof ServerLevel level) || bearer.getTarget()!=null
                || level.getGameTime()<nextScan || !bearer.onGround()) return false;
        nextScan=level.getGameTime()+100 + Math.floorMod(bearer.getId(),20);
        planned=null;stand=null;
        var markers=loadedMarkers(level);
        if(markers.isEmpty())return false; // don't invent a distant grave; let old wandering continue
        var neighbours=level.getEntitiesOfClass(SteleBearer.class,bearer.getBoundingBox().inflate(12,3,12),
                e->e!=bearer && e.isAlive());
        List<BlockPos> options=new ArrayList<>();
        for(BlockPos mark:markers) for(Direction d:Direction.Plane.HORIZONTAL) {
            BlockPos p=mark.relative(d,2).below();
            if(!clearStand(level,p) || options.contains(p)
                    || neighbours.stream().anyMatch(e->e.distanceToSqr(Vec3.atBottomCenterOf(p))<5.0))continue;
            options.add(p);
        }
        options.sort(Comparator.comparingDouble(p->bearer.distanceToSqr(Vec3.atBottomCenterOf(p))));
        // Real vanilla path attempts: maximum two. A blocked route rests, never teleports.
        for(int i=0;i<Math.min(2,options.size());i++) {
            BlockPos p=options.get(i);
            if(bearer.distanceToSqr(Vec3.atBottomCenterOf(p))<1.2){stand=p;return true;}
            Path path=bearer.getNavigation().createPath(p,0);
            if(path!=null && path.canReach()){stand=p;planned=path;return true;}
        }
        // Actual site encountered but blocked: reserve a short truly stationary rest.
        stand=bearer.blockPosition();return true;
    }
    @Override public void start() {
        until=bearer.level().getGameTime()+120;
        if(planned!=null)bearer.getNavigation().moveTo(planned,.66);
        else bearer.getNavigation().stop();
    }
    @Override public boolean canContinueToUse() {
        return stand!=null && bearer.getTarget()==null && bearer.isAlive() && bearer.level().getGameTime()<until
                && bearer.level().hasChunkAt(stand);
    }
    @Override public boolean requiresUpdateEveryTick(){return true;}
    @Override public void tick() {
        if(stand==null)return;
        // Stop rather than contend with another bearer's just-arrived body.
        if(bearer.tickCount%10==0 && bearer.level() instanceof ServerLevel level &&
                !level.getEntitiesOfClass(SteleBearer.class,new net.minecraft.world.phys.AABB(stand).inflate(1.4,1,1.4),
                    e->e!=bearer && e.isAlive()).isEmpty()){
            bearer.getNavigation().stop();until=Math.min(until,level.getGameTime()+20);
        }
        if(bearer.distanceToSqr(Vec3.atBottomCenterOf(stand))<1.2)bearer.getNavigation().stop();
    }
    @Override public void stop(){bearer.getNavigation().stop();planned=null;stand=null;}
    private List<BlockPos> loadedMarkers(ServerLevel level){
        var out=new ArrayList<BlockPos>(); var chunks=level.getChunkSource();
        var structure=level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(SETTLEMENT);
        if(structure==null)return out;
        var roots=new HashSet<Long>();
        ChunkPos center=bearer.chunkPosition();
        for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++){
            var c=chunks.getChunkNow(center.x+dx,center.z+dz);if(c==null)continue;
            if(c.getStartForStructure(structure)!=null)roots.add(c.getPos().toLong());
            var refs=c.getReferencesForStructure(structure);if(refs.size()>8)continue;
            for(var it=refs.iterator();it.hasNext();)roots.add(it.nextLong());
        }
        if(roots.size()>16)return out;
        for(long ref:roots){
            var c=chunks.getChunkNow(ChunkPos.getX(ref),ChunkPos.getZ(ref));if(c==null)continue;
            var start=c.getStartForStructure(structure);
            if(start==null || !start.isValid() || start.getPieces().size()>8)continue;
            for(var raw:start.getPieces()){
                if(!(raw instanceof PoolElementStructurePiece piece))continue;
                for(BlockPos local:MARKERS){
                    BlockPos mark=piece.getPosition().offset(StructureTemplate.transform(local,Mirror.NONE,piece.getRotation(),BlockPos.ZERO));
                    if(!piece.getBoundingBox().isInside(mark) || bearer.distanceToSqr(Vec3.atCenterOf(mark))>196
                            || !level.hasChunkAt(mark))continue;
                    // Exact real current grave material signature from the production settlement template.
                    if(level.getBlockState(mark).is(Blocks.ANDESITE_WALL)
                            && level.getBlockState(mark.below()).is(Blocks.POLISHED_ANDESITE))out.add(mark);
                }
            }
        }
        return out;
    }
    private static boolean clearStand(ServerLevel level,BlockPos p){
        if(!level.hasChunkAt(p) || !level.getWorldBorder().isWithinBounds(p))return false;
        for(int y=0;y<3;y++) if(!level.getBlockState(p.above(y)).isAir())return false;
        return level.getBlockState(p.below()).isFaceSturdy(EmptyBlockGetter.INSTANCE,p.below(),Direction.UP);
    }
}
