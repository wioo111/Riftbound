package dev.riftstrata.world.wildlife;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** Narrow cross-module queries for weapons. No changes to vanilla mobs or bosses. */
public final class WildCreatureTraits {
    private WildCreatureTraits() {}
    public static boolean isUnawareOf(LivingEntity target, Player player) {
        return target instanceof WildMonster mob && mob.isAlive() && mob.getTarget() != player;
    }
    public static boolean isGuardExposed(LivingEntity target) {
        return target instanceof IronMaskPrisoner prisoner && prisoner.guardExposed();
    }
    public static boolean isSpectral(LivingEntity target) {
        return target instanceof RedCladGhost || LongNightCreatures.isSpectral(target);
    }
    public static boolean disperseSpectral(LivingEntity target, int ticks) {
        if (target.level().isClientSide || ticks <= 0) return false;
        if (target instanceof RedCladGhost ghost) {
            ghost.revealFor(Math.min(ticks, 120));
            return true;
        }
        return LongNightCreatures.disperseSpectral(target, target.position());
    }
}
