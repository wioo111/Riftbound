package dev.riftstrata.world.stealth;

import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipBlockStateContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gameevent.EntityPositionSource;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.gameevent.GameEventListener;
import net.minecraft.world.level.gameevent.PositionSource;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;

/** One bounded listener per opted-in mob. No level-wide collection, target UUID or save state. */
public final class SoundMemory implements GameEventListener {
    public enum Category { STEP, ACTION, IMPACT, LIGHT, FIGHT, BELL, VISUAL_LOSS }
    public record Cue(Category category, Vec3 origin, long time, double score, @Nullable UUID emitter) {}
    public static final int TTL = 76;
    private static final ResourceLocation QUIET_BELL = new ResourceLocation("riftstrata", "silent_copper_bell");

    private final Mob owner;
    private final PositionSource source;
    private final Category[] accepts;
    private final boolean rejectQuietSteps;
    private Cue latest;
    private Cue previousImpact;

    public SoundMemory(Mob owner, Category... accepts) {
        this(owner,false,accepts);
    }

    /** Opt-in for observers that must hear an ordinary step at emission time. */
    public SoundMemory(Mob owner, boolean rejectQuietSteps, Category... accepts) {
        this.owner = owner;
        this.source = new EntityPositionSource(owner, 0);
        this.accepts = accepts.clone();
        this.rejectQuietSteps = rejectQuietSteps;
    }

    public @Nullable Cue current(long now) {
        return latest != null && now - latest.time() <= TTL ? latest : null;
    }

    @Override public PositionSource getListenerSource() { return source; }
    @Override public int getListenerRadius() { return 16; }

    @Override
    public boolean handleGameEvent(ServerLevel level, GameEvent event, GameEvent.Context context, Vec3 origin) {
        Entity emitter = context.sourceEntity();
        if (!owner.isAlive() || owner.isNoAi() || emitter == owner || owner.getTarget() != null) return false;
        if (emitter instanceof Player player && (player.isCreative() || player.isSpectator())) return false;

        Category category;
        double radius;
        if (event == GameEvent.STEP && emitter instanceof Player player) {
            category = Category.STEP;
            boolean quiet=quietMovement(player);
            if(rejectQuietSteps && quiet)return false;
            radius = quiet ? 2.0 : player.isSprinting() ? 9 : 4.5;
        } else if (event == GameEvent.PROJECTILE_LAND || event == LocalSound.LURE.get()) {
            category = Category.IMPACT;
            radius = event == GameEvent.PROJECTILE_LAND ? 11 : 16;
        } else if (event == LocalSound.BELL.get()) {
            category = Category.BELL;
            radius = 14;
        } else if (event == GameEvent.BLOCK_PLACE && context.affectedState() != null &&
                (context.affectedState().is(Blocks.TORCH) || context.affectedState().is(Blocks.WALL_TORCH) ||
                 context.affectedState().is(Blocks.SOUL_TORCH) || context.affectedState().is(Blocks.SOUL_WALL_TORCH))) {
            category = Category.LIGHT;
            radius = 12;
        } else if (event == GameEvent.ENTITY_DAMAGE || event == GameEvent.ENTITY_DIE) {
            category = Category.FIGHT;
            radius = 9;
        } else if (event == GameEvent.EXPLODE || event == GameEvent.BLOCK_DESTROY || event == LocalSound.ANVIL.get()) {
            category = Category.ACTION;
            radius = event == GameEvent.EXPLODE ? 16 : event == LocalSound.ANVIL.get() ? 14 : 13;
        } else if (event == GameEvent.HIT_GROUND || event == GameEvent.CONTAINER_OPEN ||
                event == GameEvent.BLOCK_OPEN || event == GameEvent.CONTAINER_CLOSE) {
            category = Category.ACTION;
            radius = 8;
        } else return false;
        boolean acceptsCategory = false;
        for (Category c : accepts) if (c == category) { acceptsCategory = true; break; }
        if (!acceptsCategory) return false;

        double distance = owner.position().distanceTo(origin);
        if (distance > radius) return false;
        if (context.affectedState() != null && context.affectedState().is(BlockTags.OCCLUDES_VIBRATION_SIGNALS)) return false;
        if (occludedByWool(level, origin, owner.getEyePosition())) return false;

        long now = level.getGameTime();
        UUID id = emitter == null ? null : emitter.getUUID();
        double score = radius - distance;
        if (category == Category.IMPACT && previousImpact != null
                && now - previousImpact.time() <= 3 && origin.distanceToSqr(previousImpact.origin()) <= 1
                && java.util.Objects.equals(id, previousImpact.emitter())) {
            // Forge impact can be observed before vanilla emits the same projectile's landing.
            // Only upgrade a still-pending observation, retain the time/identity of one landing.
            if (latest == previousImpact && score > previousImpact.score()) {
                latest = previousImpact = new Cue(category, origin, previousImpact.time(), score, id);
            }
            return false;
        }
        Cue candidate = new Cue(category, origin, now, score, id);
        if (category == Category.IMPACT) previousImpact = candidate;
        // Keep the clearer lead within a tick (or over a burst of weak footsteps).
        Cue lead = current(now);
        if (lead != null && now - lead.time() < 8 && score <= lead.score()
                && (category == Category.STEP || now == lead.time())) return false;
        latest = candidate;
        return true;
    }

    private static boolean quietMovement(Player p) {
        return p.isCrouching() || QUIET_BELL.equals(ForgeRegistries.ITEMS.getKey(p.getOffhandItem().getItem()));
    }

    public static boolean occludedByWool(ServerLevel level, Vec3 from, Vec3 to) {
        // Vanilla's six almost-coincident center rays avoid leaking through voxel seams.
        Vec3 a = Vec3.atCenterOf(BlockPos.containing(from)), b = Vec3.atCenterOf(BlockPos.containing(to));
        for (Direction d : Direction.values()) {
            Vec3 offset = Vec3.atLowerCornerOf(d.getNormal()).scale(1.0E-5);
            if (level.isBlockInLine(new ClipBlockStateContext(a.add(offset), b,
                    state -> state.is(BlockTags.OCCLUDES_VIBRATION_SIGNALS))).getType() != HitResult.Type.BLOCK) return false;
        }
        return true;
    }
}
