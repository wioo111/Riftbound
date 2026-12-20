package dev.riftstrata.combat;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** One instant of damage. The renderer consumes the same dimensions as the server. */
public record Strike(int tick, Shape shape, double reach, double width, float damage) {
    public enum Shape { ARC, DISK, LINE, RING, CONTACT }

    public Strike {
        if (tick < 1 || reach <= 0 || width < 0 || damage <= 0) throw new IllegalArgumentException("Invalid strike");
    }

    public boolean contains(Vec3 delta, Vec3 forward) {
        double d2 = delta.horizontalDistanceSqr();
        double along = delta.dot(forward);
        if (Math.abs(delta.y) > 2) return false;
        return switch (shape) {
            case LINE -> along >= 0 && along <= reach && d2 - along*along <= width*width;
            case RING -> d2 >= width*width && d2 <= reach*reach && delta.y < .75;
            case ARC -> d2 <= reach*reach && along >= Math.sqrt(d2)*Math.cos(Math.toRadians(width/2));
            case CONTACT, DISK -> d2 <= reach*reach;
        };
    }

    public void resolve(Mob mob, Vec3 forward, java.util.Set<java.util.UUID> contacted) {
        if (mob.level().isClientSide) return;
        var area = mob.getBoundingBox().inflate(reach+widthMargin(), 2, reach+widthMargin());
        for (Player player : mob.level().getEntitiesOfClass(Player.class, area)) {
            Vec3 delta = player.position().subtract(mob.position());
            if (!mob.canAttack(player) || player.isCreative() || player.isSpectator()
                    || !contains(delta, forward) || !mob.hasLineOfSight(player)) continue;
            if (shape == Shape.CONTACT && !contacted.add(player.getUUID())) continue;
            if (player.hurt(mob.damageSources().mobAttack(mob), damage))
                player.knockback(shape == Shape.DISK ? .8 : .28, -delta.x, -delta.z);
        }
    }

    private double widthMargin() { return shape == Shape.LINE ? width : 0; }
}
