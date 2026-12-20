package dev.riftstrata.world.echoes;

import dev.riftstrata.Riftstrata;
import java.lang.ref.WeakReference;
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
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Watches only specific natural conduit cores that players actually tried to repair. */
@Mod.EventBusSubscriber(modid = Riftstrata.ID)
public final class TidalEcho {
    private static final ResourceLocation TRENCH = new ResourceLocation(Riftstrata.ID, "abyss_trench");
    private static final String TRENCH_TEMPLATE = "riftstrata:abyss/trench", THERMAL_TEMPLATE = "riftstrata:abyss/thermal";
    private static final String TRENCH_LIVING = "riftstrata:abyss/trench_living", THERMAL_LIVING = "riftstrata:abyss/thermal_living";
    private static final BlockPos TEMPLATE_CORE = new BlockPos(25, 13, 6);
    private static final BlockPos TEMPLATE_GAP = new BlockPos(25, 13, 8);
    private static final BlockPos FRAME_FINGERPRINT = new BlockPos(25, 13, 4);
    private static final int MAX = 8, POLL = 20, PULSE = 100;

    private TidalEcho() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void framePlaced(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !Level.OVERWORLD.equals(level.dimension())
                || !(event.getEntity() instanceof ServerPlayer person) || person instanceof FakePlayer
                || person.isCreative() || person.isSpectator() || !frame(event.getPlacedBlock())
                || event.getPos().getY() > level.getSeaLevel() - 5) return;
        BlockPos placed = event.getPos();
        BlockPos core = naturalCoreForGap(level, placed).core();
        if (core == null) return;
        var chunk = level.getChunkSource().getChunkNow(core.getX() >> 4, core.getZ() >> 4);
        if (chunk == null || !chunk.getBlockState(core).is(Blocks.CONDUIT)
                || !(chunk.getBlockEntity(core) instanceof ConduitBlockEntity conduit) || conduit.isActive()) return;
        Data data = Data.get(level);
        if (data.entries.size() < MAX && data.entries.putIfAbsent(core,
                new Period(level.getGameTime() + TidalEchoClock.WAIT, false, placed.immutable())) == null) data.setDirty();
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
            var step = TidalEchoClock.check(now, period.expiry(), period.active(), TidalEchoClock.Core.UNLOADED, period.inactiveSince());
            if (step != TidalEchoClock.Step.STOP) {
                var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
                var gap = period.gap();
                var gapChunk = level.getChunkSource().getChunkNow(gap.getX() >> 4, gap.getZ() >> 4);
                if (chunk == null || gapChunk == null) {
                    if (period.inactiveSince() != TidalEchoClock.UNOBSERVED)
                        entry.setValue(period.withInactiveSince(TidalEchoClock.UNOBSERVED, null));
                    continue;
                }
                boolean validFrame = chunk.getBlockState(pos).is(Blocks.CONDUIT) && frame(gapChunk.getBlockState(gap));
                var conduit = validFrame && chunk.getBlockEntity(pos) instanceof ConduitBlockEntity be ? be : null;
                var core = !validFrame || (conduit == null && period.active())
                    ? TidalEchoClock.Core.ABSENT
                    : conduit != null && conduit.isActive() ? TidalEchoClock.Core.ACTIVE : TidalEchoClock.Core.INACTIVE;
                long prior = period.inactiveCore() != null && period.inactiveCore().get() == conduit
                    ? period.inactiveSince() : TidalEchoClock.UNOBSERVED;
                long inactiveSince = TidalEchoClock.observeInactive(now, period.active(), core, prior);
                if (inactiveSince != period.inactiveSince() || inactiveSince != TidalEchoClock.UNOBSERVED && prior == TidalEchoClock.UNOBSERVED)
                    entry.setValue(period.withInactiveSince(inactiveSince, conduit));
                step = TidalEchoClock.check(now, period.expiry(), period.active(), core, inactiveSince);
                boolean ongoingPulse = step == TidalEchoClock.Step.KEEP && period.active() && core == TidalEchoClock.Core.ACTIVE
                        && (period.expiry() - now) % PULSE == 0;
                if (step == TidalEchoClock.Step.START || ongoingPulse) {
                    var site = naturalCoreForGap(level, gap);
                    var action = TidalEchoClock.effect(pos.equals(site.core()), site.unavailable());
                    if (action == TidalEchoClock.Effect.WAIT) continue; // Keep the original finite deadline.
                    if (action == TidalEchoClock.Effect.DROP) step = TidalEchoClock.Step.STOP;
                    else if (ongoingPulse) pulse(level, pos);
                }
            }
            if (step == TidalEchoClock.Step.STOP) {
                it.remove();
                changed = true;
            } else if (step == TidalEchoClock.Step.START) {
                entry.setValue(new Period(now + TidalEchoClock.ACTIVE, true, period.gap()));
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
                candidate -> candidate.isAlive() && candidate.isInWater() && !candidate.isPersistenceRequired() && !candidate.fromBucket() && !candidate.hasCustomName())) {
            var delta = Vec3.atCenterOf(pos).subtract(fish.position()).multiply(1, .2, 1);
            if (delta.lengthSqr() <= 2 || delta.lengthSqr() > 25) continue;
            // isInWater is cached from the entity tick; a fish can already be across a dry edge.
            BlockPos current = BlockPos.containing(fish.position());
            var currentChunk = level.getChunkSource().getChunkNow(current.getX() >> 4, current.getZ() >> 4);
            if (currentChunk == null || !currentChunk.getFluidState(current).is(FluidTags.WATER)) continue;
            var nudge = delta.normalize().scale(.09);
            BlockPos near = BlockPos.containing(fish.position().add(nudge.scale(4)));
            var chunk = level.getChunkSource().getChunkNow(near.getX() >> 4, near.getZ() >> 4);
            if (chunk == null || !chunk.getFluidState(near).is(FluidTags.WATER)
                    || !chunk.getBlockState(near).is(Blocks.WATER)) continue;
            fish.setDeltaMovement(fish.getDeltaMovement().add(nudge).scale(.95));
            if (++changed == 3) break;
        }
    }

    private record NaturalSite(BlockPos core, boolean unavailable) {
        static final NaturalSite UNAVAILABLE = new NaturalSite(null, true);
        static final NaturalSite MISMATCH = new NaturalSite(null, false);
    }

    private static NaturalSite naturalCoreForGap(ServerLevel level, BlockPos placed) {
        var type = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(TRENCH);
        var chunks = level.getChunkSource();
        var chunk = chunks.getChunkNow(placed.getX() >> 4, placed.getZ() >> 4);
        if (type == null) return NaturalSite.MISMATCH;
        if (chunk == null) return NaturalSite.UNAVAILABLE;
        var refs = chunk.getReferencesForStructure(type);
        if (refs.size() > 8) return NaturalSite.UNAVAILABLE;
        boolean unavailable = false;
        boolean knownCanonicalMismatch = false;
        for (var it = refs.iterator(); it.hasNext();) {
            long ref = it.nextLong();
            var root = chunks.getChunkNow(ChunkPos.getX(ref), ChunkPos.getZ(ref));
            if (root == null) {
                unavailable = true;
                continue;
            }
            var start = root.getStartForStructure(type);
            if (start == null || !start.isValid() || start.getPieces().size() != 1
                    || !(start.getPieces().get(0) instanceof PoolElementStructurePiece piece)) continue;
            var box = piece.getBoundingBox();
            if (!box.isInside(placed) || !placed.equals(LoadedTemplateAnchor.world(piece, TEMPLATE_GAP))) continue;
            String template = LoadedTemplateAnchor.templateId(level, piece);
            if (!TRENCH_TEMPLATE.equals(template) && !THERMAL_TEMPLATE.equals(template)
                    && !TRENCH_LIVING.equals(template) && !THERMAL_LIVING.equals(template)) continue;
            BlockPos core = LoadedTemplateAnchor.world(piece, TEMPLATE_CORE);
            if (!box.isInside(core)) continue;
            // The pre-conduit 0.12 templates reused these IDs; the native support/frame distinguish them.
            var footprint = LoadedTemplateAnchor.world(piece, FRAME_FINGERPRINT);
            var frameChunk = chunks.getChunkNow(footprint.getX() >> 4, footprint.getZ() >> 4);
            if (!chunk.getBlockState(placed.below()).is(Blocks.SHROOMLIGHT)) knownCanonicalMismatch = true;
            else if (frameChunk == null) unavailable = true;
            else if (frameChunk.getBlockState(footprint).is(Blocks.PRISMARINE)) return new NaturalSite(core, false);
            else knownCanonicalMismatch = true;
        }
        return TidalEchoClock.deferOrigin(unavailable, knownCanonicalMismatch)
                ? NaturalSite.UNAVAILABLE : NaturalSite.MISMATCH;
    }

    private record Period(long expiry, boolean active, BlockPos gap, long inactiveSince,
                          WeakReference<ConduitBlockEntity> inactiveCore) {
        Period(long expiry, boolean active, BlockPos gap) {
            this(expiry, active, gap, TidalEchoClock.UNOBSERVED, null);
        }

        Period withInactiveSince(long since, ConduitBlockEntity core) {
            return new Period(expiry, active, gap, since, since == TidalEchoClock.UNOBSERVED ? null : new WeakReference<>(core));
        }
    }

    private static final class Data extends SavedData {
        final LinkedHashMap<BlockPos, Period> entries = new LinkedHashMap<>();

        static Data get(ServerLevel level) {
            return level.getDataStorage().computeIfAbsent(Data::load, Data::new, "riftstrata_tidal_echo");
        }

        static Data load(CompoundTag tag) {
            var data = new Data();
            var saved = tag.getList("Cores", Tag.TAG_COMPOUND);
            for (int i = 0; i < saved.size() && i < MAX; i++) {
                var nbt = saved.getCompound(i);
                if (!nbt.contains("Pos", Tag.TAG_LONG) || !nbt.contains("Gap", Tag.TAG_LONG)
                        || !nbt.contains("Expiry", Tag.TAG_LONG) || nbt.getLong("Expiry") <= 0) continue;
                var core = BlockPos.of(nbt.getLong("Pos"));
                var gap = BlockPos.of(nbt.getLong("Gap"));
                if (ConduitFrameLayout.canonicalHorizontalGap(gap.getX() - core.getX(), gap.getY() - core.getY(),
                        gap.getZ() - core.getZ())) data.entries.putIfAbsent(core,
                    new Period(nbt.getLong("Expiry"), nbt.getBoolean("Active"), gap));
            }
            return data;
        }

        @Override public CompoundTag save(CompoundTag tag) {
            var saved = new ListTag();
            entries.forEach((pos, period) -> {
                var nbt = new CompoundTag();
                nbt.putLong("Pos", pos.asLong());
                nbt.putLong("Gap", period.gap().asLong());
                nbt.putLong("Expiry", period.expiry());
                nbt.putBoolean("Active", period.active());
                saved.add(nbt);
            });
            tag.put("Cores", saved);
            return tag;
        }
    }
}
