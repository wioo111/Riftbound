package dev.riftbound.encounter;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.GameRules;

/** Uses existing local night mobs and normal line of sight; never spawns more mobs. */
final class BloodNight {
    static final int WARNING = 200, ACTIVE = 1400;
    private BloodNight() {}

    static boolean allowed(ServerLevel level) {
        return level.getDifficulty() != Difficulty.PEACEFUL
            && level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)
            && !level.isThundering();
    }

    static boolean mayWarn(ServerLevel level) {
        long phase = Math.floorMod(level.getDayTime(), 24000L);
        return allowed(level) && phase >= 13500 && phase <= 19500;
    }

    static void pulse(ServerLevel level, Player player, boolean first) {
        if (!(player instanceof ServerPlayer serverPlayer)) return;
        BloodNightNetwork.send(serverPlayer, true);
        if (!level.canSeeSky(player.blockPosition())) return;
        if (first) level.playSound(null, player.blockPosition(), SoundEvents.ZOMBIE_AMBIENT,
            SoundSource.AMBIENT, 1.3f, .55f);
        Mob selected = null;
        double distance = 16 * 16;
        int inspected = 0;
        for (var mob : level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(16, 6, 16),
                candidate -> (candidate instanceof Zombie || candidate instanceof Skeleton)
                        && candidate.isAlive() && !candidate.isNoAi() && candidate.getTarget() == null)) {
            if (++inspected > 16) break;
            BlockPos pos = mob.blockPosition();
            double next = mob.distanceToSqr(player);
            if (next < distance && level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) != null
                    && level.canSeeSky(pos) && mob.canAttack(player) && mob.hasLineOfSight(player)) {
                selected = mob;
                distance = next;
            }
        }
        if (selected != null) selected.setTarget(serverPlayer);
    }
}
