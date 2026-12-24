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
import net.minecraft.util.Mth;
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
    private long nextScan, until, lastProgress;
    private Vec3 progressPosition;
    private int progressNode;
    private Path planned;
    private BlockPos stand, marker;
    private record GraveStand(BlockPos marker, BlockPos stand) {}
    SteleGraveGoal(SteleBearer bearer) {
        this.bearer=bearer;setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK));
    }
    @Override public boolean canUse() {
        if (!(bearer.level() instanceof ServerLevel level) || bearer.getTarget()!=null
                || level.getGameTime()<nextScan || !bearer.onGround()) return false;
        nextScan=level.getGameTime()+100 + Math.floorMod(bearer.getId(),20);
        planned=null;stand=null;marker=null;
        var markers=loadedMarkers(level);
        if(markers.isEmpty())return false; // don't invent a distant grave; let old wandering continue
        // Two seekers can approach the same grave from opposite sides. 14+5+sqrt(5)+5+14 < 41.
        var neighbours=level.getEntitiesOfClass(SteleBearer.class,bearer.getBoundingBox().inflate(41),
                e->e!=bearer && e.isAlive());
        List<GraveStand> options=new ArrayList<>();
        // The original 2-cell centers can be too close to the actual grave wall
        // for the 1.05-wide body. Admit a short fixed set of genuine outer approaches.
        for(BlockPos mark:markers) for(Direction d:Direction.Plane.HORIZONTAL) {
            Direction side=d.getClockWise();
            for(BlockPos p:List.of(mark.relative(d,2).below(),mark.relative(d,3).relative(side).below(),
                    mark.relative(d,3).relative(side.getOpposite()).below(),mark.relative(d,5).below())){
                if(!clearStand(level,p) || options.stream().anyMatch(o->o.stand().equals(p))
                        || neighbours.stream().anyMatch(e->occupiedOrReserved(e,p)))continue;
                options.add(new GraveStand(mark,p));
            }
        }
        options.sort(Comparator.comparingDouble(o->bearer.distanceToSqr(Vec3.atBottomCenterOf(o.stand()))));
        // Real vanilla path attempts: maximum two. A blocked route rests, never teleports.
        for(int i=0;i<Math.min(2,options.size());i++) {
            GraveStand option=options.get(i); BlockPos p=option.stand();
            if(atStand(level,p,1.2)){stand=p;marker=option.marker();return true;}
            Path path=bearer.getNavigation().createPath(p,0);
            if(path!=null && path.canReach()){stand=p;marker=option.marker();planned=path;return true;}
        }
        // Actual site encountered but blocked: reserve a short truly stationary rest.
        stand=bearer.blockPosition();return true;
    }
    @Override public void start() {
        long now=bearer.level().getGameTime();
        until=now+120; // stationary rest, not the travel budget
        if(planned!=null){
            // The 1.05-wide bearer moves slowly around the grave walls. Give
            // an actual native path a bounded node-proportional travel allowance.
            until=now+Mth.clamp(120+40*planned.getNodeCount(),200,600);
            lastProgress=now;
            progressPosition=bearer.position();
            progressNode=planned.getNextNodeIndex();
            if(!bearer.getNavigation().moveTo(planned,.66)){
                marker=null;stand=bearer.blockPosition();planned=null;until=now+120;
            }
        }
        if(planned==null)bearer.getNavigation().stop();
        bearer.graveStand=marker==null?null:stand;
    }
    @Override public boolean canContinueToUse() {
        return stand!=null && bearer.getTarget()==null && bearer.isAlive() && bearer.level().getGameTime()<until
                && bearer.level().hasChunkAt(stand)
                && (marker==null || (bearer.level() instanceof ServerLevel level && validMarker(level,marker)
                && clearStand(level,stand) && (planned!=null || atStand(level,stand,2.25))));
    }
    @Override public boolean requiresUpdateEveryTick(){return true;}
    @Override public void tick() {
        if(stand==null)return;
        // Only actual arrival starts the full 120-tick stationary vigil.
        // If native navigation ends early or neither nodes nor actual position
        // progress for 90 ticks, release rather than hold a blocked grave.
        if(marker!=null && planned!=null){
            long now=bearer.level().getGameTime();
            if((bearer.level() instanceof ServerLevel level && atStand(level,stand,1.2)) || completedNearby()){
                bearer.getNavigation().stop();planned=null;until=now+120;
            }else{
                Path current=bearer.getNavigation().getPath();
                if((current==planned && current.getNextNodeIndex()>progressNode)
                        || bearer.position().distanceToSqr(progressPosition)>=.1225){
                    progressPosition=bearer.position();lastProgress=now;
                    if(current==planned)progressNode=current.getNextNodeIndex();
                }
                if(bearer.getNavigation().isDone() || now-lastProgress>=90){
                    bearer.getNavigation().stop();
                    bearer.graveStand=null;marker=null;planned=null;stand=bearer.blockPosition();
                    until=Math.min(until,now+20);return;
                }
            }
        }
        // Stop rather than contend with another bearer's just-arrived body.
        if(bearer.tickCount%10==0 && bearer.level() instanceof ServerLevel level &&
                !level.getEntitiesOfClass(SteleBearer.class,new net.minecraft.world.phys.AABB(stand).inflate(1.4,1,1.4),
                    e->e!=bearer && e.isAlive()).isEmpty()){
            bearer.getNavigation().stop();bearer.graveStand=null;
            marker=null;planned=null;stand=bearer.blockPosition();until=Math.min(until,level.getGameTime()+20);
        }
        // Do not pre-empt a still-travelling path simply because it passes over
        // a nominal stand at the wrong floor or while airborne.
        if(planned==null)bearer.getNavigation().stop();
    }
    private boolean completedNearby(){
        // Vanilla targets the path node with a width-dependent body offset,
        // not always the nominal block center. Only actual path completion
        // at the exact intended end node may accept that small discrepancy.
        if(!planned.canReach() || !planned.isDone() || planned.getEndNode()==null
                || !planned.getEndNode().asBlockPos().equals(stand)
                || !(bearer.level() instanceof ServerLevel level))return false;
        return atStand(level,stand,2.25);
    }

    private boolean atStand(ServerLevel level,BlockPos at,double maxDistanceSqr){
        // A nearby coordinate is not a stationary vigil if on another floor,
        // in mid-air, outside the border, or intersecting an actual obstacle.
        if(!bearer.onGround() || Math.abs(bearer.getY()-at.getY())>.25
                || bearer.distanceToSqr(Vec3.atBottomCenterOf(at))>maxDistanceSqr)return false;
        var body=bearer.getBoundingBox();
        return level.hasChunksAt(Mth.floor(body.minX),Mth.floor(body.minZ),Mth.floor(body.maxX),Mth.floor(body.maxZ))
                && level.getWorldBorder().isWithinBounds(body) && level.noCollision(bearer,body);
    }
    @Override public void stop(){
        // A completed vigil must release MOVE long enough for the existing native stroll.
        // Combat, invalid footing/marker, and abandoned navigation retain their original retry.
        if(bearer.level() instanceof ServerLevel level && bearer.isAlive() && bearer.getTarget()==null
                && marker!=null && stand!=null && planned==null && level.getGameTime()>=until
                && atStand(level,stand,2.25) && validMarker(level,marker) && clearStand(level,stand)){
            long now=level.getGameTime();
            nextScan=Math.max(nextScan,now+160+Math.floorMod(bearer.getId(),20));
        }
        bearer.getNavigation().stop();planned=null;stand=null;marker=null;bearer.graveStand=null;progressPosition=null;
    }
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
                    if(validMarker(level,mark))out.add(mark);
                }
            }
        }
        return out;
    }
    private static boolean occupiedOrReserved(SteleBearer other,BlockPos p) {
        return other.distanceToSqr(Vec3.atBottomCenterOf(p))<5.0
                || (other.graveStand!=null && other.graveStand.distSqr(p)<5.0);
    }
    private static boolean validMarker(ServerLevel level,BlockPos mark) {
        return level.hasChunkAt(mark) && level.getBlockState(mark).is(Blocks.ANDESITE_WALL)
                && level.getBlockState(mark.below()).is(Blocks.POLISHED_ANDESITE);
    }
    private boolean clearStand(ServerLevel level,BlockPos p){
        if(!level.hasChunkAt(p) || !level.getWorldBorder().isWithinBounds(p))return false;
        for(int y=0;y<3;y++) if(!level.getBlockState(p.above(y)).isAir())return false;
        if(!level.getBlockState(p.below()).isFaceSturdy(level,p.below(),Direction.UP))return false;
        var body=bearer.getBoundingBox().move(Vec3.atBottomCenterOf(p).subtract(bearer.position()));
        return level.hasChunksAt(Mth.floor(body.minX),Mth.floor(body.minZ),Mth.floor(body.maxX),Mth.floor(body.maxZ))
                && level.getWorldBorder().isWithinBounds(body) && level.noCollision(bearer,body);
    }
}
