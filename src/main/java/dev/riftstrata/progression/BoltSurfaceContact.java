package dev.riftstrata.progression;

import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** A neutral block-impact cue, independent of damage and projectile lifetime. */
final class BoltSurfaceContact {
    private static final DustParticleOptions CHIPS =
        new DustParticleOptions(new Vector3f(.67F, .65F, .72F), .55F);

    private BoltSurfaceContact() {}

    record Sample(Vec3 center, Vec3 spread, int count) {}

    static Sample sample(Vec3 hit, Direction face, boolean star) {
        var axis=face.getAxis();
        var outward=Vec3.atLowerCornerOf(face.getNormal());
        return new Sample(hit.add(outward.scale(.07)), new Vec3(axis==Direction.Axis.X ? .012 : .15,
            axis==Direction.Axis.Y ? .012 : .15, axis==Direction.Axis.Z ? .012 : .15), star ? 7 : 5);
    }

    static void emit(ServerLevel world, Vec3 hit, Direction face, boolean star) {
        var sample=sample(hit,face,star);
        var center=sample.center();
        var spread=sample.spread();
        world.sendParticles(CHIPS,center.x,center.y,center.z,sample.count(),spread.x,spread.y,spread.z,.007);
    }
}
