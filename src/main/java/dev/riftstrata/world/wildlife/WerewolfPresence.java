package dev.riftstrata.world.wildlife;

import java.util.Comparator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.phys.Vec3;

/** Local actual werewolf activity: no global state, no spawned items, no block mutations. */
final class WerewolfPresence {
    private WerewolfPresence() {}

    /** Only use from the existing natural spawn predicate; never gate admin/ritual spawns. */
    static boolean fullMoon(ServerLevel level) {
        return level.isNight() && level.getMoonPhase()==0;
    }
    /** Trigger short local flee via vanilla navigation. Only real hunting activity can trigger it. */
    static void hunting(LongNightBeast.Werewolf wolf) {
        if (!(wolf.level() instanceof ServerLevel world) || !wolf.isAlive()) return;
        var target=wolf.getTarget();
        if (target==null || !target.isAlive() || !wolf.hasLineOfSight(target)) return;
        if (Math.floorMod(wolf.tickCount+wolf.getId(),60)!=0) return;
        world.getEntitiesOfClass(Animal.class,wolf.getBoundingBox().inflate(5,2,5),
                a -> a.isAlive() && !a.isLeashed() && !a.isInLove() && !a.isPassenger() && !a.isVehicle()
                 && !(a instanceof TamableAnimal t && t.isTame()) && a.getNavigation().isDone() && a.hasLineOfSight(wolf))
            .stream().sorted(Comparator.comparingDouble(a->a.distanceToSqr(wolf))).limit(3).forEach(a->{
                Vec3 away=DefaultRandomPos.getPosAway(a,5,3,wolf.position());
                if (away!=null && world.hasChunkAt(BlockPos.containing(away))) a.getNavigation().moveTo(away.x,away.y,away.z,1.15);
            });
    }
    /** Actual grounded motion or slide only. Bounded particles disappear normally; no farmable drops. */
    static void scuff(LongNightBeast.Werewolf wolf) {
        if (!(wolf.level() instanceof ServerLevel world) || !wolf.isAlive() || !wolf.onGround()) return;
        BlockPos ground=wolf.blockPosition().below();
        if (!world.hasChunkAt(ground)) return;
        var state=world.getBlockState(ground);
        if (state.isAir() || !state.getFluidState().isEmpty() || state.getCollisionShape(world,ground).isEmpty()) return;
        wolf.markScuff(ground);
        Vec3 backwards=wolf.getLookAngle().multiply(-.52,0,-.52);
        var pos=wolf.position().add(backwards);
        world.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK,state),pos.x,pos.y+.05,pos.z,6,.25,.06,.22,.04);
        // A few short-lived gray fur specks trail the same actual contact, not inventory objects.
        world.sendParticles(ParticleTypes.ASH,pos.x,pos.y+.12,pos.z,2,.12,.02,.12,.015);
    }
}
