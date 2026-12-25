package dev.riftstrata.world.farrift;

import dev.riftstrata.Riftstrata;
import dev.riftstrata.encounter.ObservatoryReadout;
import dev.riftstrata.world.wayfinding.DirectionCue;
import dev.riftstrata.world.wayfinding.Wayfinding;
import dev.riftstrata.world.wayfinding.VillageWayfinding;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

/** Uses the existing aperture, vanilla crouch and spyglass; never alters a travel record or world block. */
@Mod.EventBusSubscriber(modid = Riftstrata.ID)
public final class FarRiftWayfinding {
    private static final String TEXT = "riftstrata.far_rift_wayfinding.";
    private static final Map<ServerPlayer, Crouch> CROUCH = new WeakHashMap<>();
    private static final Map<ServerPlayer, Integer> SHARD = new WeakHashMap<>();
    private static final Map<ServerPlayer, Integer> GLASS = new WeakHashMap<>();
    private static final Landmark[] SITES = {
        new Landmark("far_rift_palace", "palace", new Vector3f(1f, .71f, .12f)),
        new Landmark("far_rift_village", "village", new Vector3f(.15f, .90f, .72f)),
        new Landmark("far_rift_whale", "whale", new Vector3f(.95f, .95f, 1f)),
        new Landmark("far_rift_shipyard", "shipyard", new Vector3f(.25f, .58f, 1f))
    };

    private record Landmark(String id, String name, Vector3f color) {}
    private record Crouch(boolean held, int cue) {}

    private FarRiftWayfinding() {}

    static void arrival(ServerPlayer player, BlockPos at) {
        // The location has just passed FarRiftPortal.isSafe and is recorded for this exact player.
        DirectionCue.point(player, at, message("arrive"),
            new DustParticleOptions(new Vector3f(.8f, .3f, 1f), 1f));
    }

    static void followSavedDeparture(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator() || player.isSleeping() || player instanceof FakePlayer
            || player.connection == null || !player.connection.isAcceptingMessages()) return;
        if (!player.serverLevel().dimension().equals(FarRiftPortal.DIMENSION)) {
            CROUCH.remove(player);
            return;
        }
        boolean held = player.isShiftKeyDown();
        Crouch prior = CROUCH.get(player);
        if (prior != null && held == prior.held()) return;
        int last = prior != null ? prior.cue() : Integer.MIN_VALUE;
        if (!held || (!player.getMainHandItem().isEmpty() && !player.getMainHandItem().is(Items.AMETHYST_SHARD))
                || (last != Integer.MIN_VALUE && player.tickCount >= last && player.tickCount - last < 100)) {
            CROUCH.put(player, new Crouch(held, last));
            return;
        }
        CROUCH.put(player, new Crouch(true, pointDeparture(player) ? player.tickCount : last));
    }

    /** Explicit crouch-air shard feedback is optional; nearby empty-hand and shard block actions are unchanged. */
    public static boolean senseReturn(ServerPlayer player) {return senseReturn(player,false);}
    /** A held overworld chart can point to this player's actual recorded way home, never a projected overworld coordinate. */
    public static boolean senseReturn(ServerPlayer player,boolean overworldRecord) {
        if (!player.serverLevel().dimension().equals(FarRiftPortal.DIMENSION)
                || FarRiftPortal.savedDeparture(player).isEmpty()) return false;
        Integer last = SHARD.get(player);
        Crouch passive = CROUCH.get(player);
        if ((last != null && player.tickCount >= last && player.tickCount - last < 32)
                || (passive != null && passive.cue() >= 0 && player.tickCount >= passive.cue()
                    && player.tickCount - passive.cue() < 20)) return true;
        SHARD.put(player, player.tickCount);
        return pointDeparture(player,overworldRecord);
    }

    private static boolean pointDeparture(ServerPlayer player){return pointDeparture(player,false);}
    private static boolean pointDeparture(ServerPlayer player,boolean overworldRecord) {
        var departure = FarRiftPortal.savedDeparture(player);
        if (departure.isEmpty()) return false;
        BlockPos at = departure.get();
        var level = player.serverLevel();
        if (!level.getWorldBorder().isWithinBounds(at)) {
            // The original emergency shard-on-rift-ground route remains available.
            player.displayClientMessage(returnMessage("border",overworldRecord), true);
            return true;
        }
        var floor = FarRiftPortal.existing(level, at.below());
        String text = player.blockPosition().distSqr(at) <= 25
            ? (floor != null && FarRiftPortal.isRiftGround(floor)) || FarRiftPortal.isSafe(level, at) ? "return_close" : "return_obstructed"
            : "return_far";
        DirectionCue.point(player, at, returnMessage(text,overworldRecord),
            new DustParticleOptions(new Vector3f(.8f, .3f, 1f), 1f));
        return true;
    }

    private static Component returnMessage(String key,boolean record){
        var line=message(key);return record?Component.translatable("riftstrata.wayfinding.field.rift_return",line):line;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void telescope(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player instanceof FakePlayer
            || !player.isAlive() || player.isSpectator() || !player.isShiftKeyDown()
            || event.getHand() != InteractionHand.MAIN_HAND || !event.getItemStack().is(Items.SPYGLASS)
            || Math.abs(player.getXRot()) >= 30) return;
        ServerLevel level = player.serverLevel();
        boolean far = level.dimension().equals(FarRiftPortal.DIMENSION);
        if (!far && !level.dimension().equals(Level.OVERWORLD)) return;
        Integer last = GLASS.get(player);
        if (last != null && player.tickCount >= last && player.tickCount - last < 40) return;
        GLASS.put(player, player.tickCount);
        if (!far) {
            sightOverworld(player, level);
            return;
        }
        if (!nearStockLens(level, player.blockPosition())) {
            player.displayClientMessage(message("no_tower"), true);
            return;
        }
        // For a landmark, a real generated StructureStart suffices for a horizontal bearing.
        // A predicted biome or potential placement must never masquerade as an existing landmark.
        Vec3 look = Vec3.directionFromRotation(0, player.getYRot());
        Landmark best = null;
        BlockPos bestPos = null;
        double bestAlignment = .82; // within roughly 35 degrees
        var origin = player.blockPosition();
        // The fifth bearing is this player's actual paired arrival, not a structure
        // prediction. Reading the saved coordinate never loads its remote chunk.
        BlockPos returnAt = FarRiftPortal.savedDeparture(player).orElse(null);
        if (returnAt != null && !level.isOutsideBuildHeight(returnAt)
                && level.getWorldBorder().isWithinBounds(returnAt)) {
            Vec3 delta = Vec3.atCenterOf(returnAt).subtract(player.position()).multiply(1, 0, 1);
            boolean horizontallyHere = Math.abs(delta.x) < 2 && Math.abs(delta.z) < 2;
            if (horizontallyHere && origin.distSqr(returnAt) <= 25) {
                // A locally reachable arrival takes precedence over a horizontal bearing.
                pointDeparture(player);
                return;
            }
            // A vertically distant point directly above/below the lens has no useful
            // horizontal bearing: do not normalize a near-zero vector into a false direction.
            if (!horizontallyHere) {
                double alignment = delta.normalize().dot(look);
                if (alignment > bestAlignment) {
                    bestAlignment = alignment;
                    bestPos = returnAt;
                }
            }
        }
        for (Landmark site : SITES) {
            var result = Wayfinding.requestLandmark(level, origin, new ResourceLocation(Riftstrata.ID, site.id()));
            BlockPos at = result.position();
            boolean generated = result.status() == Wayfinding.Status.ENTRANCE
                || (result.status() == Wayfinding.Status.AREA && result.evidence().equals("generated_structure_area"));
            if (!generated || at == null || !level.dimension().equals(result.dimension())) continue;
            Vec3 step = Vec3.atCenterOf(at).subtract(player.position()).multiply(1, 0, 1).normalize();
            double angle = step.dot(look);
            if (angle > bestAlignment) {
                bestAlignment = angle;
                best = site;
                bestPos = at;
            }
        }
        if (bestPos == null) {
            player.displayClientMessage(message("no_landmark"), true);
            return;
        }
        if (best == null) {
            // Reuse the existing local arrival check when close; a distant saved point
            // is only a horizontal lead and never implies a traversable void crossing.
            if (origin.distSqr(bestPos) <= 25) pointDeparture(player);
            else DirectionCue.pointArea(player, bestPos, message("return_landmark"),
                    new DustParticleOptions(new Vector3f(.8f, .3f, 1f), 1f));
        } else {
            DirectionCue.pointArea(player, bestPos, message(best.name()), new DustParticleOptions(best.color(), 1f));
        }
        // Let vanilla actually raise and zoom the spyglass. The existing upward whale gesture is untouched.
    }

    /** Conservative optical check. Inspect actual resident cells only; opaque/unknown or absent floor cannot be seen. */
    static boolean visibleFooting(ServerPlayer viewer,BlockPos feet,int range){
        var level=viewer.serverLevel();var floor=feet.below();Vec3 eye=viewer.getEyePosition();
        Vec3 face=new Vec3(floor.getX()+.5,floor.getY()+.99,floor.getZ()+.5);var ray=face.subtract(eye);
        if(range<1||range>192||ray.lengthSqr()<1||ray.lengthSqr()>range*(double)range
                ||ray.normalize().dot(viewer.getLookAngle())<.86)return false;
        return net.minecraft.world.level.BlockGetter.traverseBlocks(eye,face,level,(world,at)->{
            if(world.isOutsideBuildHeight(at))return Boolean.FALSE;
            var c=world.getChunkSource().getChunkNow(at.getX()>>4,at.getZ()>>4);if(c==null)return Boolean.FALSE;
            var s=c.getBlockState(at);
            if(at.equals(floor))return !s.isAir()&&s.getFluidState().isEmpty()&&s.isCollisionShapeFullBlock(c,at);
            // Be conservative with foliage, water and shapes whose occlusion depends on neighbours.
            return s.isAir()||s.is(Blocks.GLASS)?null:Boolean.FALSE;
        },world->Boolean.FALSE);
    }

    private static void sightOverworld(ServerPlayer player, ServerLevel level) {
        var origin = player.blockPosition();
        // An underground viewer gets no above-ground bearing. Ordinary spyglass zoom always continues.
        if (!level.canSeeSky(origin)) return;
        Vec3 look = Vec3.directionFromRotation(0, player.getYRot());
        double best = .86;
        BlockPos match = null;
        VillageWayfinding.Route label = null;
        int range = Math.min(192, level.getServer().getPlayerList().getViewDistance() * 16);
        for (var route : VillageWayfinding.routes()) {
            // Collect existing bearings. Recheck only the best-aligned one below; never start searches while panning.
            var result = Wayfinding.resolve(level, origin, route.target());
            var at = result.position();
            boolean confirmed = result.status() == Wayfinding.Status.ENTRANCE
                || (result.status() == Wayfinding.Status.AREA && result.evidence().equals("generated_structure_area"));
            if (at == null || !confirmed || !level.dimension().equals(result.dimension())) continue;
            Vec3 delta = Vec3.atCenterOf(at).subtract(player.position()).multiply(1, 0, 1);
            if (delta.lengthSqr() < 9 || delta.lengthSqr() > range * range) continue;
            double alignment = delta.normalize().dot(look);
            if (alignment <= best) continue;
            best = alignment;
            match = at;
            label = route;
        }
        var site=match==null?null:Wayfinding.observedOverworldSite(level,label.target(),match);
        if (site == null) {
            player.displayClientMessage(message("view_open_land"), true);
            return;
        }
        // A genuine site behind a ridge, underwater or underground gives a bearing, not a sighting.
        // Only call it visible when the player actually faces and can see its verified entrance floor.
        boolean visible=site.status()==Wayfinding.Status.ENTRANCE&&visibleFooting(player,match,range);
        String key=visible?TEXT+"sight_landmark":"riftstrata.summon_sensing.area";
        DirectionCue.pointArea(player,match,Component.translatable(key,Component.translatable(label.shortKey())),ParticleTypes.END_ROD);
    }

    private static boolean nearStockLens(ServerLevel level, BlockPos center) {
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-2, -3, -2), center.offset(2, 3, 2))) {
            var state = FarRiftPortal.existing(level, pos);
            if (state != null && state.is(Blocks.TINTED_GLASS) && ObservatoryReadout.isLens(level, pos)) return true;
        }
        return false;
    }

    private static Component message(String key) { return Component.translatable(TEXT + key); }
}
