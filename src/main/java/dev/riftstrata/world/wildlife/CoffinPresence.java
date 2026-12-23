package dev.riftstrata.world.wildlife;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;

/** Local trace and sound cues tied to an existing coffin revenant's real actions. */
final class CoffinPresence {
    private CoffinPresence() {}

    /** Call once from the existing server AI; never from an all-mob listener. */
    static void walk(LongNightBeast.Coffin coffin) {
        if (!(coffin.level() instanceof ServerLevel world) || !coffin.isAlive() || !coffin.onGround()) return;
        double dx=coffin.getX()-coffin.xo,dz=coffin.getZ()-coffin.zo;
        double d=dx*dx+dz*dz;
        if(d<.0036 || d>1 || Math.floorMod(coffin.tickCount+coffin.getId(),14)!=0) return;
        double x=coffin.getX()-dx*1.3,z=coffin.getZ()-dz*1.3,y=coffin.getY()+.08;
        BlockPos at=BlockPos.containing(x,y,z);
        if (!world.hasChunkAt(at) || !world.getBlockState(at.below()).isSolidRender(world,at.below())) return;
        // Local short wood and parchment-colored fragments are never item drops.
        world.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK,Blocks.OAK_PLANKS.defaultBlockState()),x,y,z,3,.14,.02,.14,.01);
        world.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK,Blocks.WHITE_WOOL.defaultBlockState()),x,y+.05,z,1,.09,.02,.09,.01);
        coffin.cue("creak",.42f);
    }
    static boolean canAnswerShriek(LongNightBeast.Coffin coffin) {
        // Called ONLY from the existing Shrieker recruitment predicate. No
        // second responder, summons, spells, target setter or timer reset.
        return coffin.isAlive() && coffin.getTarget()==null && !coffin.preparing() && !coffin.recovering();
    }
    /** Source is only the existing front guard's actual negative damage branch. */
    static void guardKnock(LongNightBeast.Coffin coffin) { if(!coffin.level().isClientSide) coffin.cue("knock",.62f); }
    /** Existing actual axe/fire interrupt: visual clip + cue, no new damage or time. */
    static void breakCue(LongNightBeast.Coffin coffin,boolean fire) {
        if(!coffin.level().isClientSide) {
            coffin.triggerAnim("body",fire?"break_fire":"break_axe");
            coffin.cue("splinter",fire?.54f:.76f);
        }
    }
}
