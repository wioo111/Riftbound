package dev.riftbound.combat;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

// Distances are measured on the horizontal plane, from the attacker's center.
public record Strike(int impact, int duration, int recovery, double radius, float damage, double arcDegrees) {
    public Strike {
        if (impact < 1 || duration <= impact || recovery < 0 || radius <= 0 || damage <= 0
                || arcDegrees <= 0 || arcDegrees > 360) throw new IllegalArgumentException("Invalid strike");
    }

    public void resolve(Mob mob, float yaw) {
        if (mob.level().isClientSide) return;
        Vec3 forward = Vec3.directionFromRotation(0, yaw);
        for (Player player : mob.level().getEntitiesOfClass(Player.class, mob.getBoundingBox().inflate(radius, 2, radius))) {
            Vec3 delta = player.position().subtract(mob.position());
            if (!mob.canAttack(player) || player.isCreative() || player.isSpectator()
                    || Math.abs(delta.y) > 2 || delta.horizontalDistanceSqr() > radius * radius
                    || !mob.hasLineOfSight(player)) continue;
            if (arcDegrees < 360 && delta.horizontalDistanceSqr() > 0.01
                    && forward.dot(delta.multiply(1, 0, 1).normalize()) < Math.cos(Math.toRadians(arcDegrees / 2))) continue;
            if (player.hurt(mob.damageSources().mobAttack(mob), damage))
                player.knockback(arcDegrees == 360 ? .8 : .35, -delta.x, -delta.z);
        }
    }
}
