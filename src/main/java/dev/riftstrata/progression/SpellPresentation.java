package dev.riftstrata.progression;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Bounded, non-authoritative presentation for instant ranged casts. */
final class SpellPresentation {
    private static final DustParticleOptions AMETHYST = new DustParticleOptions(new Vector3f(.65F,.31F,.97F),.69F);
    private static final DustParticleOptions STARLIGHT = new DustParticleOptions(new Vector3f(.48F,.73F,1F),.76F);
    private static final DustParticleOptions CONTACT_DUST = new DustParticleOptions(new Vector3f(.67F,.65F,.72F),.55F);
    private static final Map<ServerPlayer,Long> FAILURE_CUE = new WeakHashMap<>();

    private SpellPresentation() {}

    static void manaDenied(ServerPlayer player) {
        // Only the requester hears the cue. Held-use spam cannot emit a sound each tick.
        long now=player.serverLevel().getGameTime();
        Long previous=FAILURE_CUE.get(player);
        if (previous!=null && now>=previous && now-previous<12) return;
        FAILURE_CUE.put(player,now);
        player.playNotifySound(SoundEvents.AMETHYST_BLOCK_HIT,SoundSource.PLAYERS,.38F,.52F);
    }

    static void release(ServerLevel world,ServerPlayer player,InteractionHand hand,boolean star) {
        // Keep the muzzle cue at the wrist, not at the viewer's near clipping plane.
        // Remains independent of the actual authoritative projectile start and ray.
        Vec3 look=player.getLookAngle();
        Vec3 right=Vec3.directionFromRotation(0,player.getYRot()+90);
        boolean mainRight=player.getMainArm()==HumanoidArm.RIGHT;
        double sign=(hand==InteractionHand.MAIN_HAND)==mainRight?1:-1;
        Vec3 point=player.getEyePosition().add(look.scale(.42)).add(right.scale(.30*sign)).add(0,-.26,0);
        world.sendParticles(star?STARLIGHT:AMETHYST,point.x,point.y,point.z,4,.09,.08,.09,.005);
        if (star) world.sendParticles(ParticleTypes.END_ROD,point.x,point.y,point.z,1,.018,.018,.018,.015);
    }

    static void trail(MagicBolt bolt,Vec3 previous,boolean star) {
        Vec3 current=bolt.position();
        double delta=current.distanceToSqr(previous);
        if (delta<.012 || delta>9) return; // exclude frozen projectiles and interpolation catch-up
        Vec3 rear=previous.lerp(current,.4);
        bolt.level().addParticle(star?STARLIGHT:AMETHYST,rear.x,rear.y,rear.z,0,0,0);
        if (star && bolt.tickCount%4==0) {
            Vec3 leading=previous.lerp(current,.77);
            bolt.level().addParticle(ParticleTypes.END_ROD,leading.x,leading.y,leading.z,0,0,0);
        }
    }

    static void surfaceContact(ServerLevel world,Vec3 hit,Direction face,boolean star) {
        var axis=face.getAxis();
        Vec3 outward=Vec3.atLowerCornerOf(face.getNormal());
        // Thin-layer chips sit outside the collision plane; neutral color never means target damage.
        Vec3 p=hit.add(outward.scale(.07));
        world.sendParticles(CONTACT_DUST,p.x,p.y,p.z,star?7:5,
                axis==Direction.Axis.X?.012:.15,axis==Direction.Axis.Y?.012:.15,
                axis==Direction.Axis.Z?.012:.15,.007);
    }

    static void quietEnd(ServerLevel world,Vec3 pos,boolean star) {
        world.sendParticles(star?STARLIGHT:AMETHYST,pos.x,pos.y,pos.z,3,.08,.08,.08,.004);
    }
}
