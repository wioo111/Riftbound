package dev.riftstrata.world.underground;

import dev.riftstrata.world.wildlife.AcidBeetle;
import dev.riftstrata.combat.RayFlight;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** No extra globally ticking state. A real loaded solid ceiling with physical space below. */
final class CorrosionRoost {
    private static final int[][] COLUMNS={{0,0},{2,0},{0,2},{-2,0},{0,-2},{2,2},{-2,-2},{2,-2},{-2,2}};
    private static final DustParticleOptions ACID=new DustParticleOptions(new Vector3f(.48f,.66f,.20f),.69f);
    private CorrosionRoost(){}
    static Vec3 hanging(CorrosionWing wing,BlockPos roof){
        return new Vec3(roof.getX()+.5,roof.getY()-wing.getBbHeight()-.04,roof.getZ()+.5);
    }
    static boolean support(CorrosionWing wing,BlockPos roof){
        if(!(wing.level() instanceof ServerLevel level) || level.isOutsideBuildHeight(roof)
                || !level.hasChunkAt(roof) || !level.getWorldBorder().isWithinBounds(roof))return false;
        var state=level.getBlockState(roof);
        if(!state.getFluidState().isEmpty() || state.getBlock().hasDynamicShape()
                || !state.isFaceSturdy(EmptyBlockGetter.INSTANCE,roof,Direction.DOWN))return false;
        return true;
    }
    static boolean suitable(CorrosionWing wing,BlockPos roof){
        if(!support(wing,roof) || !(wing.level() instanceof ServerLevel level))return false;
        // One-cell headroom alone isn't enough: keep an extra clear launch cell.
        for(int i=1;i<=2;i++){BlockPos p=roof.below(i);if(!level.hasChunkAt(p) ||
                !level.getBlockState(p).isAir())return false;}
        Vec3 at=hanging(wing,roof);
        // Folded mesh extends ~.91m along its tail/long snout in local
        // yaw; conservatively require an actual clear square around it.
        AABB hull=new AABB(at.x-.95,at.y-.02,at.z-.95,at.x+.95,
                roof.getY()-.02,at.z+.95);
        if (!level.hasChunksAt(BlockPos.containing(hull.minX,hull.minY,hull.minZ),
                BlockPos.containing(hull.maxX,hull.maxY,hull.maxZ)) || !level.noCollision(wing,hull))return false;
        for(BlockPos p:BlockPos.betweenClosed(BlockPos.containing(hull.minX,hull.minY,hull.minZ),BlockPos.containing(hull.maxX,hull.maxY,hull.maxZ)))
            if(!level.getBlockState(p).getFluidState().isEmpty())return false;
        // Existing roof reservations are local entity state, not a global lease table.
        // A selection starts within ten blocks and approaches directly, so one bounded query
        // covers both a nearby occupant and another wing approaching the same exact roof.
        AABB contact=hull.inflate(.55,1,.55);
        var conflicts=new java.util.ArrayList<CorrosionWing>(1);
        level.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(CorrosionWing.class),
                hull.inflate(10,10,10),other->other!=wing&&other.isAlive()
                        &&(other.reservesRoost(roof)||other.getBoundingBox().intersects(contact)),conflicts,1);
        return conflicts.isEmpty();
    }
    /** Max 9×7 checked cells each staggered search; favor actual nearby acid beetle colonies. */
    static BlockPos select(CorrosionWing wing, Vec3 home){
        if(!(wing.level() instanceof ServerLevel level))return null;
        var beetles=new java.util.ArrayList<AcidBeetle>(8);
        level.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(AcidBeetle.class),
                wing.getBoundingBox().inflate(10,8,10),AcidBeetle::isAlive,beetles,8);
        BlockPos origin=BlockPos.containing(home);BlockPos result=null;double score=Double.POSITIVE_INFINITY;
        for(int[] offset:COLUMNS)for(int y=1;y<=7;y++){
            BlockPos roof=origin.offset(offset[0],y,offset[1]);
            if(!level.hasChunkAt(roof))break;
            var state=level.getBlockState(roof);
            if(state.isAir())continue;
            if(!suitable(wing,roof))break;
            Vec3 location=hanging(wing,roof);
            double distance=location.distanceToSqr(wing.position());
            if(distance>100)break;
            // APPROACH flies straight to its roof. Reject an obstructed route
            // before ranking its otherwise suitable endpoint.
            if(distance>.0004){
                Vec3 travel=location.subtract(wing.position());
                AABB transit=wing.getBoundingBox().expandTowards(travel);
                if(!level.hasChunksAt(BlockPos.containing(transit.minX-1,transit.minY,transit.minZ-1),
                        BlockPos.containing(transit.maxX+1,transit.maxY,transit.maxZ+1))
                        ||!RayFlight.clear(wing,travel))break;
            }
            double colony=beetles.stream().filter(b->b.getY()<location.y)
                .mapToDouble(b->b.position().distanceToSqr(location)).min().orElse(100);
            double ranking=distance+.17*Math.min(100,colony);
            if(ranking<score){score=ranking;result=roof.immutable();}
            break;
        }
        return result;
    }
    /** Cosmetic drip falls only while actually attached; wet/blocked/unknown paths stop.
     * Landing flecks and hiss are not attack damage, a potion or world erosion. */
    static void drip(CorrosionWing wing){
        if(!(wing.level() instanceof ServerLevel level))return;
        BlockPos start=wing.blockPosition();BlockPos hit=null;
        for(int down=1;down<=7;down++){
            BlockPos p=start.below(down);if(!level.hasChunkAt(p))return;
            var s=level.getBlockState(p);if(!s.getFluidState().isEmpty())return;
            if(!s.getCollisionShape(level,p).isEmpty()){hit=p;break;}
        }
        if(hit==null)return;
        Vec3 from=wing.position().add(0,.14,0);
        Vec3 down=new Vec3(from.x,hit.getY()-.02,from.z);
        // Exact vertical shape hit, not the center of a guessed block (stairs,
        // slabs and partial collision shapes therefore do not fake a puddle).
        var contact=level.clip(new net.minecraft.world.level.ClipContext(from,down,
                net.minecraft.world.level.ClipContext.Block.COLLIDER,
                net.minecraft.world.level.ClipContext.Fluid.ANY,wing));
        if(contact.getType()!=net.minecraft.world.phys.HitResult.Type.BLOCK
                || contact.getDirection()!=Direction.UP || !contact.getBlockPos().equals(hit))return;
        Vec3 at=contact.getLocation();
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.DRIPPING_WATER,
                from.x,from.y,from.z,2,.08,.04,.08,.01);
        // Actual traced landing and sound share exactly the same position.
        level.sendParticles(ACID,at.x,at.y+.06,at.z,3,.08,.025,.08,0);
        level.playSound(null,at.x,at.y,at.z,CorrosionWingSounds.DRIP.get(),
                net.minecraft.sounds.SoundSource.HOSTILE,.45f,.95f);
    }
}
