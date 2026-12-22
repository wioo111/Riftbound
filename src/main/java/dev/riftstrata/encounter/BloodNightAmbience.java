package dev.riftstrata.encounter;

import dev.riftstrata.Riftstrata;
import dev.riftstrata.world.longnight.LongNightVillages;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Local, descriptive atmosphere; never moves villagers, edits doors, changes spawns or manages time. */
@Mod.EventBusSubscriber(modid = Riftstrata.ID)
public final class BloodNightAmbience {
    private static final BlockPos TOWER = new BlockPos(4, 15, 11); // canonical masonry corner
    private static final BlockPos BOARDS = new BlockPos(9, 7, 10); // canonical smithy wall
    private static final Map<ServerPlayer, Played> PLAYED = new WeakHashMap<>();
    private record Played(long lostDay, long quietDay) {
        private static final Played NEVER = new Played(Long.MIN_VALUE, Long.MIN_VALUE);
    }

    private BloodNightAmbience() {}

    @SubscribeEvent
    public static void sample(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)
                || !player.isAlive() || player.isSpectator() || player.isSleeping()
                || Math.floorMod(player.tickCount + player.getId(), 120) != 37) return;
        if (player.connection == null || !player.connection.isAcceptingMessages()) return;
        ServerLevel level = player.serverLevel();
        if (!level.dimension().equals(Level.OVERWORLD)) return;
        var phase = BloodNight.phase(level);
        if (phase == BloodNight.Phase.NONE || phase == BloodNight.Phase.OMEN) return;
        long day = Math.floorDiv(level.getDayTime(), 24000L);
        Played last = PLAYED.getOrDefault(player, Played.NEVER);
        BlockPos feet = player.blockPosition();
        var building = LongNightVillages.siteAt(level, feet);
        if (building.isPresent() && building.get().id().equals(LongNightVillages.LOST)) {
            if (last.lostDay() == day) return;
            var tower = building.get().anchor(TOWER);
            var boards = building.get().anchor(BOARDS);
            var column = loaded(level, tower);
            var board = loaded(level, boards);
            if (column == null || !column.is(Blocks.MOSSY_COBBLESTONE)
                || board == null || !board.is(BlockTags.PLANKS)
                || tower.distSqr(feet) > 28 * 28) return;
            sound(player, tower, SoundEvents.BELL_RESONATE, .40f, .64f);
            if (boards.distSqr(feet) <= 20 * 20)
                sound(player, boards, SoundEvents.WOODEN_DOOR_CLOSE, .28f, .74f);
            player.displayClientMessage(Component.translatable("riftstrata.blood_ambience.empty_tower"), true);
            PLAYED.put(player, new Played(day, last.quietDay()));
        } else if (phase == BloodNight.Phase.RISING && last.quietDay() != day && level.isVillage(feet)
                && !level.getEntitiesOfClass(Villager.class, player.getBoundingBox().inflate(14, 4, 14),
                    Villager::isSleeping).isEmpty()) {
            // Vanilla POI/brain owns their homes, doors and sleep. We report a real quieting, and leave it quiet.
            player.displayClientMessage(Component.translatable("riftstrata.blood_ambience.quiet_homes"), true);
            PLAYED.put(player, new Played(last.lostDay(), day));
        }
    }

    private static net.minecraft.world.level.block.state.BlockState loaded(ServerLevel level, BlockPos pos) {
        if (level.isOutsideBuildHeight(pos) || !level.getWorldBorder().isWithinBounds(pos)) return null;
        var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        return chunk == null ? null : chunk.getBlockState(pos);
    }

    private static void sound(ServerPlayer player, BlockPos at, SoundEvent sound, float volume, float pitch) {
        player.connection.send(new ClientboundSoundPacket(Holder.direct(sound), SoundSource.AMBIENT,
            at.getX() + .5, at.getY() + .5, at.getZ() + .5, volume, pitch, player.getRandom().nextLong()));
    }
}
