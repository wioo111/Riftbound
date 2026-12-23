package dev.riftstrata.encounter;

import dev.riftstrata.Riftstrata;
import dev.riftstrata.world.longnight.LongNightVillages;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Local, descriptive atmosphere; never moves villagers, edits doors, changes spawns or manages time. */
@Mod.EventBusSubscriber(modid = Riftstrata.ID)
public final class BloodNightAmbience {
    private static final BlockPos TOWER = new BlockPos(4, 15, 11); // canonical masonry corner
    private static final BlockPos BOARDS = new BlockPos(9, 7, 10); // canonical smithy wall
    private static final BlockPos CURSED_TORCH = new BlockPos(7, 6, 6);
    private static final BlockPos CURSED_LANTERN = new BlockPos(20, 6, 6);
    // Stock 1.20.1 sound samples: bell/door default to 16; all three anchor variants use 7.
    // These packets use volume below 1, so the client does not enlarge either radius.
    private static final int BELL_RADIUS = 16;
    private static final int BOARDS_RADIUS = 16;
    private static final int ANCHOR_RADIUS = 7;
    private static final SoundEvent TOWER_CHIME = cue("empty_bell");
    private static final SoundEvent BOARDS_CREAK = cue("old_boards");
    private static final SoundEvent LANTERN_HUM = cue("blue_lantern");
    private static final String PLAYED = "riftstrataLongNightAmbience";
    private static final String BELL_DAY = "bellDay";
    private static final String BOARDS_DAY = "boardsDay";
    private static final String QUIET_DAY = "quietDay";
    private static final String CURSED_DAY = "cursedDay";

    private static boolean played(CompoundTag days, String source, long day) {
        return days.contains(source, Tag.TAG_LONG) && days.getLong(source) == day;
    }

    private static void remember(ServerPlayer player, CompoundTag read, long day, String source) {
        read.putLong(source, day);
        var root = player.getPersistentData();
        var persisted = root.getCompound(Player.PERSISTED_NBT_TAG);
        persisted.put(PLAYED, read);
        root.put(Player.PERSISTED_NBT_TAG, persisted);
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
        long dayTime = level.getDayTime();
        long nightTick = Math.floorMod(dayTime, 24000L);
        boolean ordinaryNight = nightTick >= 13000 && nightTick < 23000;
        boolean bloodActive = phase != BloodNight.Phase.NONE && phase != BloodNight.Phase.OMEN;
        if (!ordinaryNight && !bloodActive) return;
        long day = Math.floorDiv(dayTime, 24000L);
        var days = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(PLAYED);
        BlockPos feet = player.blockPosition();
        Vec3 listener = player.getEyePosition();
        var building = LongNightVillages.siteAt(level, feet);
        if (ordinaryNight && building.isPresent() && building.get().id().equals(LongNightVillages.CURSED)) {
            if (!played(days, CURSED_DAY, day)) {
                var torch = building.get().anchor(CURSED_TORCH);
                var lantern = building.get().anchor(CURSED_LANTERN);
                var a = loaded(level, torch);
                var b = loaded(level, lantern);
                if (a != null && a.is(Blocks.REDSTONE_TORCH) && b != null && b.is(Blocks.SOUL_LANTERN)
                        && inSoundRange(listener, lantern, ANCHOR_RADIUS)) {
                    sound(player, lantern, LANTERN_HUM, .35f, .68f);
                    player.displayClientMessage(Component.translatable("riftstrata.blood_ambience.cursed_lantern"), true);
                    remember(player, days, day, CURSED_DAY);
                }
            }
            return;
        }
        if (!bloodActive) return;
        if (building.isPresent() && building.get().id().equals(LongNightVillages.LOST)) {
            if (played(days, BELL_DAY, day) && played(days, BOARDS_DAY, day)) return;
            var tower = building.get().anchor(TOWER);
            var boards = building.get().anchor(BOARDS);
            var column = loaded(level, tower);
            var board = loaded(level, boards);
            boolean bell = !played(days, BELL_DAY, day) && column != null && column.is(Blocks.MOSSY_COBBLESTONE)
                    && inSoundRange(listener, tower, BELL_RADIUS);
            boolean creak = !played(days, BOARDS_DAY, day) && board != null && board.is(BlockTags.PLANKS)
                    && inSoundRange(listener, boards, BOARDS_RADIUS);
            if (!bell && !creak) return;
            if (bell) sound(player, tower, TOWER_CHIME, .40f, .64f);
            if (creak) sound(player, boards, BOARDS_CREAK, .28f, .74f);
            player.displayClientMessage(Component.translatable(bell
                    ? (creak ? "riftstrata.blood_ambience.empty_tower" : "riftstrata.blood_ambience.empty_bell")
                    : "riftstrata.blood_ambience.old_boards"), true);
            if (bell) remember(player, days, day, BELL_DAY);
            if (creak) remember(player, days, day, BOARDS_DAY);
        } else if (phase == BloodNight.Phase.RISING && !played(days, QUIET_DAY, day) && level.isVillage(feet)
                && !level.getEntitiesOfClass(Villager.class, player.getBoundingBox().inflate(14, 4, 14),
                    Villager::isSleeping).isEmpty()) {
            // Vanilla POI/brain owns their homes, doors and sleep. We report a real quieting, and leave it quiet.
            player.displayClientMessage(Component.translatable("riftstrata.blood_ambience.quiet_homes"), true);
            remember(player, days, day, QUIET_DAY);
        }
    }

    private static net.minecraft.world.level.block.state.BlockState loaded(ServerLevel level, BlockPos pos) {
        if (level.isOutsideBuildHeight(pos) || !level.getWorldBorder().isWithinBounds(pos)) return null;
        var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        return chunk == null ? null : chunk.getBlockState(pos);
    }

    static boolean inSoundRange(Vec3 listener, BlockPos at, int radius) {
        return listener.distanceToSqr(at.getX() + .5, at.getY() + .5, at.getZ() + .5) < radius * radius;
    }

    private static SoundEvent cue(String name) {
        // Sent as a direct SoundEvent: client aliases preserve vanilla samples and supply truthful subtitles.
        return SoundEvent.createVariableRangeEvent(new ResourceLocation(Riftstrata.ID, "blood_ambience." + name));
    }

    private static void sound(ServerPlayer player, BlockPos at, SoundEvent sound, float volume, float pitch) {
        player.connection.send(new ClientboundSoundPacket(Holder.direct(sound), SoundSource.AMBIENT,
            at.getX() + .5, at.getY() + .5, at.getZ() + .5, volume, pitch, player.getRandom().nextLong()));
    }
}
