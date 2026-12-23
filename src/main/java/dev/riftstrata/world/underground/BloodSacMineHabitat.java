package dev.riftstrata.world.underground;

import dev.riftstrata.Riftstrata;
import dev.riftstrata.world.wildlife.AcidBeetle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import java.util.ArrayList;

/** Extra rare passive-looking crawler source only beside a live mine host in an actual loaded structure. */
final class BloodSacMineHabitat {
    private static final ResourceLocation MINE=new ResourceLocation(Riftstrata.ID,"expansion_mine");
    private BloodSacMineHabitat(){}
    static boolean matches(ServerLevel level,BlockPos at){
        if(!level.dimension().equals(Level.OVERWORLD)||!level.getWorldBorder().isWithinBounds(at))return false;
        var chunks=level.getChunkSource();
        var local=chunks.getChunkNow(at.getX()>>4,at.getZ()>>4);
        if(local==null||level.isOutsideBuildHeight(at.below())||!local.getBlockState(at).isAir()
                ||!local.getFluidState(at).isEmpty()||!local.getBlockState(at.above()).isAir())return false;
        var floor=local.getBlockState(at.below());
        if(floor.getBlock().hasDynamicShape()||!floor.getFluidState().isEmpty()
                ||!floor.isFaceSturdy(net.minecraft.world.level.EmptyBlockGetter.INSTANCE,at.below(),Direction.UP))return false;
        // Reserve maximum stable-scaled native body volume, not just an air point.
        double r=.84*1.1/2, x=at.getX()+.5,z=at.getZ()+.5,y=at.getY();
        AABB body=new AABB(x-r,y,z-r,x+r,y+.53*1.1,z+r);
        if(!level.getWorldBorder().isWithinBounds(body)||!level.noCollision(body)||level.containsAnyLiquid(body))return false;
        var structure=level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(MINE);
        if(structure==null)return false;
        var area=new AABB(at).inflate(8,3,8);
        var hosts=new ArrayList<AcidBeetle>(4);
        level.getEntities(EntityTypeTest.forClass(AcidBeetle.class),area,
                h->h.isAlive()&&h.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(at))<=64,hosts,4);
        if(hosts.isEmpty())return false;
        // Limit the extra local spawn to two existing living crawlers even if
        // vanilla's monster population cap has considerable spare capacity.
        var existing=new ArrayList<BloodSacCrawler>(2);
        level.getEntities(EntityTypeTest.forClass(BloodSacCrawler.class),area,BloodSacCrawler::isAlive,existing,2);
        if(existing.size()>=2)return false;
        if(matchesStart(local.getStartForStructure(structure),at,hosts))return true;
        var refs=local.getReferencesForStructure(structure);
        if(refs.size()>8)return false;
        for(var it=refs.iterator();it.hasNext();){
            long key=it.nextLong();
            var root=chunks.getChunkNow(ChunkPos.getX(key),ChunkPos.getZ(key));
            if(root!=null&&matchesStart(root.getStartForStructure(structure),at,hosts))return true;
        }
        return false;
    }
    private static boolean matchesStart(StructureStart start,BlockPos at,java.util.List<AcidBeetle> hosts){
        if(start==null||!start.isValid()||start.getPieces().size()>8||!inside(start,at))return false;
        for(var host:hosts)if(host.isAlive()&&inside(start,host.blockPosition()))return true;
        return false;
    }
    private static boolean inside(StructureStart start,BlockPos at){
        for(var piece:start.getPieces())if(piece.getBoundingBox().isInside(at))return true;
        return false;
    }
}
