package dev.riftstrata.world.wildlife;

import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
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
 * Caller invokes once per 80 ticks per visible hunting actor, excluding cooldown/recovery.
 */
final class WendigoPresence {
    private WendigoPresence() {}

    static void disturb(LongNightBeast.Wendigo hunter) {
        if (!(hunter.level() instanceof ServerLevel world) || !hunter.isAlive()) return;
        // Stagger by stable ID; at most one tiny query per 80 ticks/mob.
        if (Math.floorMod(hunter.tickCount+hunter.getId(),80)!=0) return;
        var target=hunter.getTarget();
        if (target==null || !target.isAlive() || !hunter.hasLineOfSight(target)) return;
        // Nearby wild animals may flee briefly through existing vanilla navigation.
        // Never interfere with tame, leashed, breeding or rider-controlled animals.
        List<Animal> animals=world.getEntitiesOfClass(Animal.class,hunter.getBoundingBox().inflate(7,3,7),
                a -> a.isAlive() && !a.isBaby() && !a.isInLove() && !a.isLeashed()
                    && !a.isPassenger() && !a.isVehicle()
                    && !(a instanceof TamableAnimal t && t.isTame())
                    && a.getNavigation().isDone() && a.hasLineOfSight(hunter));
        animals.stream().sorted(Comparator.comparingDouble(a -> a.distanceToSqr(hunter))).limit(4).forEach(a -> {
            Vec3 away=DefaultRandomPos.getPosAway(a,6,3,hunter.position());
            if (away!=null && world.hasChunkAt(BlockPos.containing(away)))
                a.getNavigation().moveTo(away.x,away.y,away.z,1.2);
        });
        // Live bark flakes from the first nearby actual trunk, never modify existing
        // wood or claim a permanent scar. Expansion cannot force a new chunk.
        BlockPos at=hunter.blockPosition();
        for(int dy=2;dy<=3;dy++) for(int dx=-2;dx<=2;dx++) for(int dz=-2;dz<=2;dz++) {
            if (Math.abs(dx)+Math.abs(dz)>3) continue;
            BlockPos bark=at.offset(dx,dy,dz);
            if (!world.hasChunkAt(bark)) continue;
            var state=world.getBlockState(bark);
            if (!state.is(BlockTags.LOGS)) continue;
            world.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK,state),
                    bark.getX()+.5,bark.getY()+.35,bark.getZ()+.5,5,.3,.08,.3,.05);
            BlockPos ground=at.below();
            hunter.markHuntTrace(bark,world.hasChunkAt(ground)&&world.getBlockState(ground).isFaceSturdy(world,ground,net.minecraft.core.Direction.UP)?ground:null);
            // A few pale brittle fragments appear close to actual ground only.
            if (world.hasChunkAt(at.below()) && !world.getBlockState(at.below()).isAir())
                world.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK,Blocks.BONE_BLOCK.defaultBlockState()),
                        hunter.getX(),hunter.getY()+.1,hunter.getZ(),3,.4,.04,.4,.01);
            return;
        }
    }
}
