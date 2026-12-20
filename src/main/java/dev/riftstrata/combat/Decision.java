package dev.riftstrata.combat;

import dev.riftstrata.FroststoneGuardian;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import static dev.riftstrata.combat.Action.*;

public final class Decision {
    private Decision() {}

    public static boolean clear(FroststoneGuardian boss, Vec3 offset) {
        var box = boss.getBoundingBox().move(offset);
        var world = boss.level();
        return world.getWorldBorder().isWithinBounds(box)
            && !world.getBlockCollisions(boss,box).iterator().hasNext()
            && world.getBlockCollisions(boss,box.move(0,-.35,0)).iterator().hasNext()
            && !world.containsAnyLiquid(box);
    }

    public static Action choose(FroststoneGuardian boss, LivingEntity target, Encounter state) {
        if (!boss.hasLineOfSight(target) || Math.abs(target.getY()-boss.getY()) > 2) return NONE;
        double distance = boss.distanceTo(target);
        double health = boss.getHealth()/boss.getMaxHealth();
        boolean second = boss.second();
        Action best = NONE;
        double score = -1;
        for (Action a : Action.values()) {
            if (a == NONE || a == AWAKEN || state.remaining(a)>0 || distance<a.min || distance>a.max
                    || a.phase > (second ? 2 : 1)) continue;
            if (a == ARMOR && (boss.armored() || health > .78)) continue;
            if (a == CHARGE || a == SPIKE || a == WAVE) {
                if (!boss.onGround() || boss.isInWater()) continue;
                if (a == CHARGE && !runway(boss, target)) continue;
                if (a != CHARGE && (!target.onGround() || Math.abs(target.getY()-boss.getY()) > .8)) continue;
            }
            double weight = switch (a) {
                case SWING -> 8;
                case SLAM -> distance > 3 ? 9 : 6;
                case SPIKE -> distance > 8 ? 11 : 7;
                case CHARGE -> second ? 12 : 9;
                case WAVE -> 10;
                case ARMOR -> health < .35 ? 13 : 6;
                case COMBO -> 11;
                default -> 0;
            };
            if (second && ((state.last == CHARGE && a == COMBO) || (state.last == COMBO && a == WAVE)
                    || (state.last == AWAKEN && a == WAVE))) weight += 15;
            if (state.last == a) weight -= 8;
            if (state.previous == a) weight -= 3;
            if (state.legacy == a) weight += 30;
            weight += boss.getRandom().nextFloat()*4;
            if (weight > score) { score = weight; best = a; }
        }
        return best;
    }

    private static boolean runway(FroststoneGuardian boss, LivingEntity target) {
        Vec3 dir = target.position().subtract(boss.position()).multiply(1,0,1).normalize();
        for (int i=1; i<=DASH_END-DASH_START+1; i++)
            if (!clear(boss,dir.scale(STEP*i))) return false;
        return true;
    }
}
