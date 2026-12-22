package dev.riftstrata.world.wayfinding;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/** A short private cue, with a direction in words so neither sound nor particles is required. */
public final class DirectionCue {
    private static final String[] BEARINGS = {
        "east", "southeast", "south", "southwest", "west", "northwest", "north", "northeast"
    };

    private DirectionCue() {}

    public static void point(ServerPlayer player, BlockPos target, Component instruction, ParticleOptions particle) {
        point(player, target, instruction, particle, SoundEvents.AMETHYST_BLOCK_CHIME);
    }

    public static void point(ServerPlayer player, BlockPos target, Component instruction, ParticleOptions particle,
            SoundEvent sound) {
        Vec3 delta = Vec3.atCenterOf(target).subtract(player.position());
        String bearing = bearing(delta.x, delta.z);
        String elevation = Math.abs(delta.y) < 4 ? "level" : delta.y > 0 ? "up" : "down";
        player.displayClientMessage(Component.translatable("riftstrata.direction_cue.report", instruction,
            Component.translatable("riftstrata.direction_cue." + bearing),
            Component.translatable("riftstrata.direction_cue." + elevation)), true);
        Vec3 axis = Vec3.atCenterOf(target).subtract(player.getEyePosition()).normalize();
        // Place sound behind the player's ears only when the actual target is behind them.
        // Never send success feedback for a target without a verified coordinate.
        Vec3 eye = player.getEyePosition();
        Vec3 at = eye.add(axis.scale(3));
        player.connection.send(new ClientboundSoundPacket(Holder.direct(sound),
            SoundSource.PLAYERS, at.x, at.y, at.z, .55f, .9f, player.getRandom().nextLong()));
        for (int step = 1; step <= 3; step++) {
            Vec3 point = eye.add(axis.scale(step * .8));
            player.serverLevel().sendParticles(player, particle, false, point.x, point.y, point.z, 1, 0, 0, 0, 0);
        }
    }

    static String bearing(double x, double z) {
        if (Math.abs(x) < 2 && Math.abs(z) < 2) return "here";
        int octant = (int)Math.round(Math.atan2(z, x) * 4 / Math.PI);
        return BEARINGS[Math.floorMod(octant, 8)];
    }
}
