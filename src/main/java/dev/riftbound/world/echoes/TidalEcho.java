package dev.riftbound.world.echoes;

import dev.riftbound.Riftbound;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.animal.AbstractSchoolingFish;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ConduitBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Watches only specific natural conduit cores that players actually tried to repair. */
@Mod.EventBusSubscriber(modid = Riftbound.ID)
public final class TidalEcho {
    private static final ResourceLocation TRENCH = new ResourceLocation(Riftbound.ID, "abyss_trench");
    private static final int MAX = 8, POLL = 20, PULSE = 100;

    private TidalEcho() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void framePlaced(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !Level.OVERWORLD.equals(level.dimension())
                || !(event.getEntity() instanceof ServerPlayer person) || person instanceof FakePlayer
                || person.isCreative() || person.isSpectator() || !frame(event.getPlacedBlock())
                || event.getPos().getY() > level.getSeaLevel() - 5) return;
        BlockPos placed = event.getPos();
        if (!insideLoadedTrench(level, placed)) return;
        for (var offset : ConduitFrameLayout.OFFSETS) {
            BlockPos core = placed.offset(-offset.x(), -offset.y(), -offset.z());
            var chunk = level.getChunkSource().getChunkNow(core.getX() >> 4, core.getZ() >> 4);
            if (chunk == null || !chunk.getBlockState(core).is(Blocks.CONDUIT)
                    || !(chunk.getBlockEntity(core) instanceof ConduitBlockEntity conduit)
                    || conduit.isActive() || !insideLoadedTrench(level, core)) continue;
            Data data = Data.get(level);
            if (data.entries.size() < MAX && data.entries.putIfAbsent(core.immutable(),
                    new Period(level.getGameTime() + TidalEchoClock.WAIT, false)) == null) data.setDirty();
            return; // At most one natural core is watched per original placement.
        }
    }

    private static boolean frame(BlockState state) {
        return state.is(Blocks.PRISMARINE) || state.is(Blocks.PRISMARINE_BRICKS) || state.is(Blocks.DARK_PRISMARINE)
            || state.is(Blocks.SEA_LANTERN);
    }

    @SubscribeEvent public static void tick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)
                || !Level.OVERWORLD.equals(level.dimension()) || level.getGameTime() % POLL != 0) return;
        var data = Data.get(level);
        long now = level.getGameTime();
        boolean changed = false;
        for (Iterator<Map.Entry<BlockPos, Period>> it = data.entries.entrySet().iterator(); it.hasNext();) {
            var entry = it.next();
            var pos = entry.getKey();
            var period = entry.getValue();
            var step = TidalEchoClock.check(now, period.expiry(), period.active(), TidalEchoClock.Core.UNLOADED);
            if (step != TidalEchoClock.Step.STOP) {
                var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
                if (chunk == null) continue;
                var core = !chunk.getBlockState(pos).is(Blocks.CONDUIT) ? TidalEchoClock.Core.ABSENT
                    : chunk.getBlockEntity(pos) instanceof ConduitBlockEntity conduit && conduit.isActive()
                        ? TidalEchoClock.Core.ACTIVE : TidalEchoClock.Core.INACTIVE;
                step = TidalEchoClock.check(now, period.expiry(), period.active(), core);
                if (step == TidalEchoClock.Step.KEEP && period.active() && core == TidalEchoClock.Core.ACTIVE
                        && (period.expiry() - now) % PULSE == 0) pulse(level, pos);
            }
            if (step == TidalEchoClock.Step.STOP) {
                it.remove();
                changed = true;
            } else if (step == TidalEchoClock.Step.START) {
                entry.setValue(new Period(now + TidalEchoClock.ACTIVE, true));
                changed = true;
                pulse(level, pos);
            }
        }
        if (changed) data.setDirty();
    }

    private static void pulse(ServerLevel level, BlockPos pos) {
        level.sendParticles(ParticleTypes.BUBBLE, pos.getX() + .5, pos.getY() + .6, pos.getZ() + .5, 8, .8, .55, .8, .02);
        level.playSound(null, pos, SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, SoundSource.AMBIENT, .75f, .7f);
        int changed = 0;
        for (var fish : level.getEntitiesOfClass(AbstractSchoolingFish.class, new AABB(pos).inflate(5),
                candidate -> candidate.isAlive() && !candidate.isPersistenceRequired() && !candidate.fromBucket() && !candidate.hasCustomName())) {
            var delta = Vec3.atCenterOf(pos).subtract(fish.position()).multiply(1, .2, 1);
            if (delta.lengthSqr() <= 2 || delta.lengthSqr() > 25) continue;
            var nudge = delta.normalize().scale(.09);
            BlockPos near = BlockPos.containing(fish.position().add(nudge.scale(4)));
            var chunk = level.getChunkSource().getChunkNow(near.getX() >> 4, near.getZ() >> 4);
            if (chunk == null || !chunk.getFluidState(near).is(FluidTags.WATER)
                    || !chunk.getBlockState(near).is(Blocks.WATER)) continue;
            fish.setDeltaMovement(fish.getDeltaMovement().add(nudge).scale(.95));
            if (++changed == 3) break;
        }
    }

    private static boolean insideLoadedTrench(ServerLevel level, BlockPos pos) {
        var type = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(TRENCH);
        var chunks = level.getChunkSource();
        var chunk = chunks.getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (type == null || chunk == null) return false;
        var refs = chunk.getReferencesForStructure(type);
        if (refs.size() > 8) return false;
        for (var it = refs.iterator(); it.hasNext();) {
            long ref = it.nextLong();
            var root = chunks.getChunkNow(ChunkPos.getX(ref), ChunkPos.getZ(ref));
            if (root == null) continue;
            var start = root.getStartForStructure(type);
            if (start == null || !start.isValid() || start.getPieces().size() > 64) continue;
            for (var piece : start.getPieces()) if (piece.getBoundingBox().isInside(pos)) return true;
        }
        return false;
    }

    private record Period(long expiry, boolean active) {}

    private static final class Data extends SavedData {
        final LinkedHashMap<BlockPos, Period> entries = new LinkedHashMap<>();

        static Data get(ServerLevel level) {
            return level.getDataStorage().computeIfAbsent(Data::load, Data::new, "riftbound_tidal_echo");
        }

        static Data load(CompoundTag tag) {
            var data = new Data();
            var saved = tag.getList("Cores", Tag.TAG_COMPOUND);
            for (int i = 0; i < saved.size() && i < MAX; i++) {
                var nbt = saved.getCompound(i);
                if (nbt.contains("Pos", Tag.TAG_LONG) && nbt.contains("Expiry", Tag.TAG_LONG) && nbt.getLong("Expiry") > 0)
                    data.entries.putIfAbsent(BlockPos.of(nbt.getLong("Pos")),
                        new Period(nbt.getLong("Expiry"), nbt.getBoolean("Active")));
            }
            return data;
        }

        @Override public CompoundTag save(CompoundTag tag) {
            var saved = new ListTag();
            entries.forEach((pos, period) -> {
                var nbt = new CompoundTag();
                nbt.putLong("Pos", pos.asLong());
                nbt.putLong("Expiry", period.expiry());
                nbt.putBoolean("Active", period.active());
                saved.add(nbt);
            });
            tag.put("Cores", saved);
            return tag;
        }
    }
}
