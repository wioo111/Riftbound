package dev.riftstrata.world.wildlife;

import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Local, server-authoritative ecology cues for one actual Wendigo.
 * No block changes, dropped bone items, forced chunks, global scans or permanent effects.
 * Caller invokes once per 80 ticks per actual actor, excluding cooldown/recovery.
 */
final class WendigoPresence {
    private WendigoPresence() {}

    private static boolean loadedSight(ServerLevel world, Animal a, LongNightBeast.Wendigo hunter) {
        BlockPos first=a.blockPosition(), second=hunter.blockPosition();
        return world.hasChunksAt(new BlockPos(Math.min(first.getX(),second.getX())-1,first.getY(),Math.min(first.getZ(),second.getZ())-1),
                new BlockPos(Math.max(first.getX(),second.getX())+1,second.getY(),Math.max(first.getZ(),second.getZ())+1));
    }

    static void disturb(LongNightBeast.Wendigo hunter) {
        if (!(hunter.level() instanceof ServerLevel world) || !hunter.isAlive()) return;
        // Stagger by stable ID; at most one tiny query per 80 ticks/mob.
        if (Math.floorMod(hunter.tickCount+hunter.getId(),80)!=0) return;
        var target=hunter.getTarget();
        boolean hunting=target!=null && target.isAlive() && hunter.hasLineOfSight(target);
        // Actual wildlife can see the hunter even before it sees a player.
        // No target (or lost sight of an old target) is not an ecological exemption.
        // Nearby wild animals may flee briefly through existing vanilla navigation.
        // Never interfere with tame, leashed, breeding or rider-controlled animals.
        List<Animal> animals=world.getEntitiesOfClass(Animal.class,hunter.getBoundingBox().inflate(7,3,7),
                a -> a.isAlive() && !a.isBaby() && !a.isInLove() && !a.isLeashed()
                    && !a.isPassenger() && !a.isVehicle()
                    && !(a instanceof TamableAnimal t && t.isTame())
                    && a.getNavigation().isDone() && (hunting || loadedSight(world,a,hunter))
                    && a.hasLineOfSight(hunter));
        animals.stream().sorted(Comparator.comparingDouble(a -> a.distanceToSqr(hunter))).limit(4).forEach(a -> {
            BlockPos center=a.blockPosition();
            if(!world.hasChunksAt(center.offset(-6,0,-6),center.offset(6,0,6)))return;
            Vec3 away=DefaultRandomPos.getPosAway(a,6,3,hunter.position());
            if (away!=null && world.hasChunkAt(BlockPos.containing(away))
                    && (hunting || away.distanceToSqr(hunter.position())>a.distanceToSqr(hunter)+.25))
                a.getNavigation().moveTo(away.x,away.y,away.z,1.2);
        });
        // Retain the target-visible trace path. Before a hunt, require real
        // grounded locomotion; standing idle or teleporting is not a tree strike.
        if(!hunting && !hunter.walkedLastTick())return;
        // Live bark flakes from the first nearby actual trunk, never modify existing
        // wood or claim a permanent scar. Expansion cannot force a new chunk.
        BlockPos at=hunter.blockPosition();
        for(int dy=2;dy<=3;dy++) for(int dx=-2;dx<=2;dx++) for(int dz=-2;dz<=2;dz++) {
            if (Math.abs(dx)+Math.abs(dz)>3) continue;
            BlockPos bark=at.offset(dx,dy,dz);
            if (!world.hasChunkAt(bark)) continue;
            var state=world.getBlockState(bark);
            if (!state.is(BlockTags.LOGS)) continue;
            Vec3 reachFrom=hunter.position().add(0,hunter.getBbHeight()*.68,0);
            for(Direction face:Direction.Plane.HORIZONTAL) {
                BlockPos adjacent=bark.relative(face);
                if(!world.hasChunkAt(adjacent)||!world.getBlockState(adjacent).isAir())continue;
                Vec3 normal=Vec3.atLowerCornerOf(face.getNormal());
                Vec3 surface=Vec3.atCenterOf(bark).add(normal.scale(.5));
                // The extended arm reaches at most 1.45 horizontally and 1.65 in 3D.
                Vec3 reach=surface.subtract(reachFrom);
                if(reach.horizontalDistanceSqr()>1.45*1.45 || reach.lengthSqr()>1.65*1.65)continue;
                Vec3 lateral=reach.multiply(1,0,1);
                if(lateral.horizontalDistanceSqr()>.04 && Vec3.directionFromRotation(0,hunter.yBodyRot)
                        .dot(lateral.normalize())<-.25)continue;
                // Only the first actual loaded collision may establish the mark.
                // Use a very short endpoint inside the log, never traverse an unloaded voxel.
                Vec3 inside=surface.subtract(normal.scale(.02));
                boolean touched=BlockGetter.traverseBlocks(reachFrom,inside,world,(level,p)->{
                    if(!level.hasChunkAt(p))return Boolean.FALSE;
                    var hit=level.getBlockState(p).getCollisionShape(level,p,CollisionContext.of(hunter))
                        .clip(reachFrom,inside,p);
                    if(hit==null)return null;
                    return p.equals(bark)&&hit.getDirection()==face;
                },level->Boolean.FALSE);
                if(!touched)continue;
                if(!hunting)
                    world.playSound(null,surface.x,surface.y,surface.z,hunter.creatureSound("branch"),
                            net.minecraft.sounds.SoundSource.HOSTILE,.45F,.98F);
                world.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK,state),
                    surface.x,surface.y,surface.z,5,.10,.08,.10,.05);
                BlockPos ground=at.below();
                hunter.markHuntTrace(bark,face,world.hasChunkAt(ground)&&world.getBlockState(ground).isFaceSturdy(world,ground,Direction.UP)?ground:null);
                // A few pale brittle fragments appear close to actual supported ground only.
                if (world.hasChunkAt(ground) && world.getBlockState(ground).isFaceSturdy(world,ground,Direction.UP))
                    world.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK,Blocks.BONE_BLOCK.defaultBlockState()),
                            hunter.getX(),hunter.getY()+.1,hunter.getZ(),3,.4,.04,.4,.01);
                return;
            }
        }
    }
}
