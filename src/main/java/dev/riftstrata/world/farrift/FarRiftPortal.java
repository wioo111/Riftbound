package dev.riftstrata.world.farrift;

import dev.riftstrata.Riftstrata;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.FaceAttachedHorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Travel uses the ordinary player view-distance loader. We never request a
 * chunk, add a ticket, construct a destination platform or change inventory.
 * While the player is in the ceiling-free arrival envelope, only naturally
 * loaded candidate columns may be used for a landing.
 */
@Mod.EventBusSubscriber(modid = Riftstrata.ID)
public final class FarRiftPortal {
    public static final ResourceKey<Level> DIMENSION = ResourceKey.create(Registries.DIMENSION,
        new ResourceLocation(Riftstrata.ID, "far_rift"));
    private static final String ROOT = "riftstrata_far_rift";
    private static final BlockPos ISLAND_CENTER = BlockPos.ZERO;
    // Transient, weak-keyed per-player cues only; separate from shard travel cooldown.
    private static final WeakHashMap<ServerPlayer,Long> INSPECTION_CUES = new WeakHashMap<>();
    private static final WeakHashMap<ServerPlayer,Long> REPAIR_CUES = new WeakHashMap<>();
    private static final WeakHashMap<ServerPlayer,Long> RELAY_CUES = new WeakHashMap<>();

    private FarRiftPortal() {}

    @SubscribeEvent
    public static void onUse(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer player)) return;
        var level = player.serverLevel();
        if (player.isSpectator() || player.isPassenger() || player.isSleeping() || !player.isAlive()) return;
        if (event.getItemStack().isEmpty()) {
            if (level.dimension().equals(Level.OVERWORLD)
                    && player.getEyePosition().distanceToSqr(Vec3.atCenterOf(event.getPos())) <= 25) {
                // A real ring demonstrates what it needs in world space;
                // a completed ring shows its purple shard at the actual core.
                var center = event.getPos().immutable();
                var axis = frameAxis(level,center);
                if (axis.isPresent()
                        && cueRecipient(player,level,center)
                        && cueAvailable(INSPECTION_CUES,player,level)) {
                    var server = level.getServer();
                    server.tell(new TickTask(server.getTickCount(), () -> {
                        if (!event.isCanceled() && event.getUseBlock()!=Event.Result.DENY) {
                            if (repaired(level,center,axis.get())) readyCue(player,level,center,axis.get());
                            else damagedCue(player,level,center,axis.get());
                        }
                    }));
                }
            } else if (level.dimension().equals(DIMENSION) && !player.isShiftKeyDown()) {
                var center=event.getPos().immutable();
                if (relayCueRecipient(player,level,center)
                        && cueAvailable(RELAY_CUES,player,level) && relayCore(level,center)) {
                    var server=level.getServer();
                    server.tell(new TickTask(server.getTickCount(),()->{
                        if (!event.isCanceled() && event.getUseBlock()!=Event.Result.DENY)
                            inspectRelay(player,level,center);
                    }));
                }
            } else {
                keylessReturn(event, player, level);
            }
            return;
        }
        if (!event.getItemStack().is(Items.AMETHYST_SHARD)) return;
        if (player.getCooldowns().isOnCooldown(Items.AMETHYST_SHARD)
                && !isEmergencyReturn(level.dimension().equals(DIMENSION), player.isShiftKeyDown())) return;
        BlockPos pos = event.getPos();
        var state = existing(level, pos);
        if (state == null) return;
        // An ordinary failed use does not even allocate a persisted marker.
        var travel = player.getPersistentData().getCompound(ROOT).copy();
        if (travel.getBoolean("pending")) {
            acknowledge(event);
            return;
        }
        if (level.dimension().equals(Level.OVERWORLD) && state.is(Blocks.LODESTONE)) {
            var axis = frameAxis(level, pos);
            if (axis.isEmpty()) return; // ordinary lodestones still behave as normal
            boolean inspectAllowed = event.getUseBlock()!=Event.Result.DENY && event.getUseItem()!=Event.Result.DENY;
            acknowledge(event);
            if (!repaired(level, pos, axis.get())) {
                if (inspectAllowed) damagedCue(player,level,pos,axis.get());
                return;
            }
            ServerLevel dest = level.getServer().getLevel(DIMENSION);
            if (dest == null) {
                tell(player, "unavailable");
                return;
            }
            if (!preflight(player, travel)) {
                tell(player, "unavailable");
                return;
            }
            // Persist only an actual right-click on a completed ring.
            travel.putLong("gate", pos.asLong());
            travel.putLong("stand", player.blockPosition().asLong());
            travel.remove("rift_departure"); // the new pairing must earn its own safe arrival
            travel.putBoolean("pair", true);
            begin(player, travel, dest, ISLAND_CENTER, "enter");
        } else if (level.dimension().equals(DIMENSION) && state.is(Blocks.LODESTONE)
                && !player.isShiftKeyDown() && player.getEyePosition().distanceToSqr(Vec3.atCenterOf(pos)) <= 25
                && FarRiftRelay.isNaturalSocket(level, pos)) {
            boolean inspectAllowed=event.getUseBlock()!=Event.Result.DENY && event.getUseItem()!=Event.Result.DENY;
            acknowledge(event);
            if (!FarRiftRelay.restored(level, pos)) {
                if (inspectAllowed && relayCueRecipient(player,level,pos)) inspectRelay(player,level,pos);
                else tell(player,relayRepairable(level,pos)?"relay_repair":"unavailable");
                return;
            }
            if (!ReturnRoute.relayPaired(travel)) {
                tell(player, "relay_unpaired");
                return;
            }
            if (!preflight(player, travel)) {
                tell(player, "unavailable");
                return;
            }
            beginReturn(player, travel, ReturnRoute.PAIR);
        } else if (level.dimension().equals(DIMENSION)
                && (isRiftGround(state) || isSavedLandingFloor(player, travel, pos))) {
            boolean aperture = travel.contains("rift_departure", 4)
                && BlockPos.of(travel.getLong("rift_departure")).distSqr(pos) <= 16
                && BlockPos.of(travel.getLong("rift_departure")).distSqr(player.blockPosition()) <= 25;
            var route = ReturnRoute.choose(aperture, travel.getBoolean("pair"), player.isShiftKeyDown());
            if (route == ReturnRoute.PASS) return;
            acknowledge(event);
            if (!preflight(player, travel)) {
                tell(player, "unavailable");
                return;
            }
            beginReturn(player, travel, route);
        }
    }

    private static boolean cueRecipient(ServerPlayer player, ServerLevel level, BlockPos center) {
        return level.getServer().isSameThread() && Level.OVERWORLD.equals(level.dimension())
            && player.serverLevel()==level && player.isAlive() && !player.isRemoved()
            && !player.isSpectator() && !(player instanceof FakePlayer)
            && player.connection!=null && player.connection.isAcceptingMessages()
            && level.getServer().getPlayerList().getPlayer(player.getUUID())==player
            && player.getEyePosition().distanceToSqr(Vec3.atCenterOf(center))<=64;
    }

    private static boolean cueAvailable(WeakHashMap<ServerPlayer,Long> times, ServerPlayer player, ServerLevel level) {
        return level.getGameTime()>=times.getOrDefault(player,Long.MIN_VALUE);
    }

    private static void readyCue(ServerPlayer player, ServerLevel level, BlockPos center, Direction.Axis axis) {
        if (!cueRecipient(player,level,center) || !cueAvailable(INSPECTION_CUES,player,level)
                || frameAxis(level,center).filter(a->a==axis).isEmpty() || !repaired(level,center,axis)) return;
        INSPECTION_CUES.put(player,level.getGameTime()+40);
        tell(player, "ready");
        var shard=new ItemParticleOption(ParticleTypes.ITEM,new ItemStack(Items.AMETHYST_SHARD));
        level.sendParticles(player,shard,false,center.getX()+.5,center.getY()+1.15,center.getZ()+.5,
            8,.18,.28,.18,.015);
        player.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.BLOCKS,.55f,1.15f);
    }

    private static void damagedCue(ServerPlayer player, ServerLevel level, BlockPos center, Direction.Axis axis) {
        if (!cueRecipient(player,level,center) || !cueAvailable(INSPECTION_CUES,player,level)
                || frameAxis(level,center).filter(a->a==axis).isEmpty()) return;
        BlockPos first=side(center,axis,-2,2), second=side(center,axis,2,2);
        var a=existing(level,first); var b=existing(level,second);
        if (a==null || b==null || a.is(Blocks.CRYING_OBSIDIAN) && b.is(Blocks.CRYING_OBSIDIAN)) return;
        INSPECTION_CUES.put(player,level.getGameTime()+40);
        tell(player, "repair");
        var material=new BlockParticleOption(ParticleTypes.BLOCK,Blocks.CRYING_OBSIDIAN.defaultBlockState());
        if (!a.is(Blocks.CRYING_OBSIDIAN)) missingSocket(player,level,first,material);
        if (!b.is(Blocks.CRYING_OBSIDIAN)) missingSocket(player,level,second,material);
        player.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.BLOCKS,.55f,.75f);
    }

    private static void missingSocket(ServerPlayer player, ServerLevel level, BlockPos socket, BlockParticleOption material) {
        level.sendParticles(player,material,false,socket.getX()+.5,socket.getY()+.5,socket.getZ()+.5,
            8,.22,.22,.22,.015);
    }

    private static boolean relayCueRecipient(ServerPlayer player,ServerLevel level,BlockPos center) {
        return level.getServer().isSameThread() && DIMENSION.equals(level.dimension())
            && player.serverLevel()==level && player.isAlive() && !player.isRemoved()
            && !player.isSpectator() && !player.isPassenger() && !player.isSleeping()
            && !(player instanceof FakePlayer) && player.connection!=null && player.connection.isAcceptingMessages()
            && level.getServer().getPlayerList().getPlayer(player.getUUID())==player
            && player.getEyePosition().distanceToSqr(Vec3.atCenterOf(center))<=25;
    }

    private static boolean relayCore(ServerLevel level,BlockPos center) {
        var core=existing(level,center);
        return core!=null && core.is(Blocks.LODESTONE) && FarRiftRelay.isNaturalSocket(level,center);
    }

    // True only for the authored single missing/off switch. Broken foundation,
    // lamp, blocked top or incorrectly mounted lever must never suggest that
    // merely fitting a lever will repair the whole station.
    private static boolean relayRepairable(ServerLevel level,BlockPos center) {
        var foot=existing(level,center.below());var lamp=existing(level,center.above());
        var lever=existing(level,center.above(2));
        return foot!=null && foot.is(Blocks.CHISELED_DEEPSLATE)
            && lamp!=null && lamp.is(Blocks.REDSTONE_LAMP) && lever!=null
            && (lever.isAir() && lever.getFluidState().isEmpty()
                || lever.is(Blocks.LEVER) && lever.getValue(FaceAttachedHorizontalDirectionalBlock.FACE)==AttachFace.FLOOR
                    && !lever.getValue(LeverBlock.POWERED));
    }

    /** One read-only, private cue at the authentic relay's physical switch. */
    private static void inspectRelay(ServerPlayer player,ServerLevel level,BlockPos center) {
        if (!relayCueRecipient(player,level,center) || !cueAvailable(RELAY_CUES,player,level)
                || !relayCore(level,center)) return;
        RELAY_CUES.put(player,level.getGameTime()+40);
        if (FarRiftRelay.restored(level,center)) {
            var travel=player.getPersistentData().getCompound(ROOT);
            if (travel.getBoolean("pending")) {tell(player,"unavailable");return;}
            if (!ReturnRoute.relayPaired(travel)) {tell(player,"relay_unpaired");return;}
            // Lamp is solid above the lodestone: show the key outside its real
            // side face toward the viewer, never buried inside the lamp.
            Vec3 c=Vec3.atCenterOf(center);
            Vec3 delta=player.getEyePosition().subtract(c);
            double max=Math.max(Math.abs(delta.x),Math.abs(delta.z));
            Vec3 at=max<.01 ? c.add(0,3,0) : c.add(delta.x*.7/max,0,delta.z*.7/max);
            var air=existing(level,BlockPos.containing(at));
            if(air==null || !air.isAir() || !air.getFluidState().isEmpty()) {
                at=c.add(0,3,0);air=existing(level,BlockPos.containing(at));
            }
            if(air==null || !air.isAir() || !air.getFluidState().isEmpty())return;
            level.sendParticles(player,new ItemParticleOption(ParticleTypes.ITEM,new ItemStack(Items.AMETHYST_SHARD)),
                false,at.x,at.y,at.z,8,.12,.18,.12,.015);
            relayChime(player,center,1.15f);
            return;
        }
        if(!relayRepairable(level,center)) {
            tell(player,"unavailable"); // truthful fallback for structural damage
            return;
        }
        BlockPos switchPos=center.above(2);
        var lever=existing(level,switchPos);
        if (lever.isAir()) {
            level.sendParticles(player,new ItemParticleOption(ParticleTypes.ITEM,new ItemStack(Items.LEVER)),
                false,switchPos.getX()+.5,switchPos.getY()+.25,switchPos.getZ()+.5,8,.18,.20,.18,.015);
        } else {
            // An installed, unpowered floor lever: direct attention to its actual handle.
            level.sendParticles(player,ParticleTypes.ELECTRIC_SPARK,false,switchPos.getX()+.5,
                switchPos.getY()+.35,switchPos.getZ()+.5,6,.13,.16,.13,.015);
        }
        relayChime(player,switchPos,.8f);
    }

    private static void relayChime(ServerPlayer player,BlockPos at,float pitch) {
        player.connection.send(new ClientboundSoundPacket(Holder.direct(SoundEvents.AMETHYST_BLOCK_CHIME),
            SoundSource.BLOCKS,at.getX()+.5,at.getY()+.5,at.getZ()+.5,.55f,pitch,player.getRandom().nextLong()));
    }

    /** A finite, local four-center check only after ordinary survival placement of the final repair. */
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void repairPlaced(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)
                || !(event.getEntity() instanceof ServerPlayer player)
                || player.isCreative() || !event.getPlacedBlock().is(Blocks.CRYING_OBSIDIAN)
                || event.getBlockSnapshot().getReplacedBlock().is(Blocks.CRYING_OBSIDIAN)) return;
        BlockPos socket=event.getPos().immutable();
        for (Direction.Axis axis : new Direction.Axis[]{Direction.Axis.X,Direction.Axis.Z})
            for (int sign : new int[]{-2,2}) {
                BlockPos center=side(socket,axis,sign,-2);
                if (!cueRecipient(player,level,center) || !cueAvailable(REPAIR_CUES,player,level)
                        || frameAxis(level,center).filter(a->a==axis).isEmpty()
                        || !repaired(level,center,axis)) continue;
                var server=level.getServer();
                server.tell(new TickTask(server.getTickCount(),()->{
                    // The event can still be vetoed by a later LOWEST listener.
                    // Re-read both actual sockets after the native placement commits.
                    if (event.isCanceled() || !cueRecipient(player,level,center)
                            || !cueAvailable(REPAIR_CUES,player,level)
                            || frameAxis(level,center).filter(a->a==axis).isEmpty()
                            || !repaired(level,center,axis)) return;
                    REPAIR_CUES.put(player,level.getGameTime()+40);
                    tell(player, "ready");
                    level.sendParticles(ParticleTypes.REVERSE_PORTAL,center.getX()+.5,center.getY()+1.2,center.getZ()+.5,
                        12,.35,.55,.35,.035);
                    level.playSound(null,center,SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.BLOCKS,.75f,1.2f);
                }));
                return;
            }
    }

    // A lost key must not force a death, but this fallback belongs to the proven arrival only.
    private static void keylessReturn(PlayerInteractEvent.RightClickBlock event, ServerPlayer player, ServerLevel level) {
        if (!level.dimension().equals(DIMENSION) || !player.isShiftKeyDown()) return;
        BlockPos clicked = event.getPos();
        var travel = player.getPersistentData().getCompound(ROOT).copy();
        if (!ReturnRoute.keylessAtSavedDeparture(travel, clicked, player.blockPosition())) return;
        var ground = existing(level, clicked);
        if (ground == null || (!isRiftGround(ground) && !isSavedLandingFloor(player, travel, clicked))) return;
        acknowledge(event);
        if (travel.getBoolean("pending")) return;
        if (!preflight(player, travel)) {
            tell(player, "unavailable");
            return;
        }
        begin(player, travel, level.getServer().overworld(), BlockPos.of(travel.getLong("safe_overworld")), KEYLESS_SPAWN);
    }

    private static final String KEYLESS_SPAWN = "keyless_spawn";

    // Both authentic apertures share #199's border/missing-coordinate fallback.
    private static void beginReturn(ServerPlayer player, CompoundTag travel, ReturnRoute route) {
        ServerLevel dest = player.serverLevel().getServer().overworld();
        BlockPos originalGate = null;
        if (route == ReturnRoute.PAIR) {
            if (travel.contains("gate", 4)) originalGate = BlockPos.of(travel.getLong("gate"));
            route = route.withOriginalGateAvailable(ReturnRoute.availableReturnGate(originalGate, dest, dest.getWorldBorder()));
        }
        boolean paired = route == ReturnRoute.PAIR;
        var target = paired ? originalGate : BlockPos.of(travel.getLong("safe_overworld"));
        begin(player, travel, dest, target, paired ? "return" : "spawn");
    }

    /** Keep the existing explicit crouch-to-spawn escape available during cooldown. */
    static boolean isEmergencyReturn(boolean inFarRift, boolean crouching) {
        return inFarRift && crouching;
    }

    enum ReturnRoute {
        PASS, PAIR, SPAWN;

        /** A moved border or absent legacy coordinate must not block the verified spawn escape. */
        ReturnRoute withOriginalGateAvailable(boolean available) {
            return this == PAIR && !available ? SPAWN : this;
        }

        static boolean availableReturnGate(BlockPos gate, net.minecraft.world.level.LevelHeightAccessor height,
                net.minecraft.world.level.border.WorldBorder border) {
            return gate != null && !height.isOutsideBuildHeight(gate) && border.isWithinBounds(gate);
        }

        static boolean relayPaired(CompoundTag travel) {
            return travel.getBoolean("pair") && travel.contains("gate", 4) && travel.contains("stand", 4)
                && travel.contains("rift_departure", 4);
        }

        static boolean keylessAtSavedDeparture(CompoundTag travel, BlockPos clicked, BlockPos player) {
            if (!relayPaired(travel)) return false;
            BlockPos departure = BlockPos.of(travel.getLong("rift_departure"));
            return departure.distSqr(clicked) <= 16 && departure.distSqr(player) <= 25;
        }

        static boolean spawnPhase(String phase) {
            return phase.equals("spawn") || phase.equals(KEYLESS_SPAWN);
        }

        static boolean keepsPair(String phase) {
            return phase.equals("enter") || phase.equals(KEYLESS_SPAWN);
        }

        /** Sneak-use explicitly requests the protected spawn route, even at a paired aperture. */
        static ReturnRoute choose(boolean aperture, boolean hasPair, boolean crouching) {
            if (crouching) return SPAWN;
            if (!aperture) return PASS;
            return hasPair ? PAIR : SPAWN;
        }
    }

    private static void acknowledge(PlayerInteractEvent.RightClickBlock event) {
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }

    private static CompoundTag state(ServerPlayer player) {
        var data = player.getPersistentData();
        if (!data.contains(ROOT, 10)) data.put(ROOT, new CompoundTag());
        return data.getCompound(ROOT);
    }

    static boolean isRiftGround(BlockState s) {
        return s.is(Blocks.END_STONE) || s.is(Blocks.SMOOTH_BASALT)
            || s.is(Blocks.COBBLED_DEEPSLATE) || s.is(Blocks.MOSS_BLOCK);
    }

    /** The landing search may select safe non-native flooring (e.g. a repaired
     * island platform). It must not strand the player who loses their shard.
     * Only the exact floor below this player's authenticated saved arrival
     * is added; all ordinary ground, distance, and safety checks still apply. */
    private static boolean isSavedLandingFloor(ServerPlayer player, CompoundTag travel, BlockPos clicked) {
        ServerLevel level = player.serverLevel();
        if (!level.dimension().equals(DIMENSION)
                || !ReturnRoute.keylessAtSavedDeparture(travel, clicked, player.blockPosition())) return false;
        BlockPos departure = BlockPos.of(travel.getLong("rift_departure"));
        return clicked.equals(departure.below()) && isSafe(level, departure);
    }

    static Optional<BlockPos> savedDeparture(ServerPlayer player) {
        var travel = player.getPersistentData().getCompound(ROOT);
        return ReturnRoute.relayPaired(travel) && !travel.getBoolean("pending")
            ? Optional.of(BlockPos.of(travel.getLong("rift_departure"))) : Optional.empty();
    }

    private static void tell(ServerPlayer p, String key) {
        p.displayClientMessage(Component.translatable("riftstrata.far_rift." + key), true);
    }

    private static boolean preflight(ServerPlayer p, CompoundTag data) {
        var source = p.serverLevel();
        var local = p.blockPosition();
        // Never remove a person from an already unsafe position or without a
        // verified normal-world escape. Both are read-only and loaded-only.
        if (!isSafe(source, local)) return false;
        var overworld = source.getServer().overworld();
        var emergency = findLanding(overworld, overworld.getSharedSpawnPos(), 10);
        if (emergency.isEmpty()) return false;
        data.putLong("source_safe", local.asLong());
        data.putString("source_dimension", source.dimension().location().toString());
        data.putLong("safe_overworld", emergency.get().asLong());
        return true;
    }

    private static void begin(ServerPlayer player, CompoundTag data, ServerLevel dest, BlockPos target, String phase) {
        if (!dest.getWorldBorder().isWithinBounds(target)) {
            tell(player, "unavailable");
            return;
        }
        // Out of build height; block geometry cannot intersect the envelope.
        // Ordinary player registration drives local chunk loads, never a forced ticket.
        int high = dest.getMaxBuildHeight() + 20;
        var carrier = player.getPersistentData();
        var previous = carrier.contains(ROOT, 10) ? carrier.getCompound(ROOT).copy() : null;
        data.putBoolean("pending", true);
        data.putString("phase", phase);
        data.putLong("target", target.asLong());
        data.putInt("wait_ticks", 0);
        carrier.put(ROOT, data);
        player.teleportTo(dest, target.getX() + .5, high, target.getZ() + .5, player.getYRot(), player.getXRot());
        if (!player.serverLevel().dimension().equals(dest.dimension())) {
            if (previous == null) carrier.remove(ROOT); else carrier.put(ROOT, previous);
            tell(player, "unavailable");
            return;
        }
        tell(player, "crossing");
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0;
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer p)) return;
        if (!p.getPersistentData().contains(ROOT, 10) || !state(p).getBoolean("pending")) {
            updraft(p);
            FarRiftWayfinding.followSavedDeparture(p);
            return;
        }
        var data = state(p);
        var level = p.serverLevel();
        String phase = data.getString("phase");
        if (!p.isAlive() || (!phase.equals("enter") && !level.dimension().equals(Level.OVERWORLD))
                || (phase.equals("enter") && !level.dimension().equals(DIMENSION))) {
            data.remove("pending"); // e.g. a respawn or teleport from another mod
            return;
        }
        BlockPos target = BlockPos.of(data.getLong("target"));
        p.fallDistance = 0;
        p.setDeltaMovement(Vec3.ZERO);
        int age = FarRiftLandingClock.next(data.getInt("wait_ticks"));
        data.putInt("wait_ticks", age);

        double x = target.getX() + .5, z = target.getZ() + .5;
        int envelope = level.getMaxBuildHeight() + 20;
        if (p.getY() < envelope - 3 || p.getY() > envelope + 2
                || Math.abs(p.getX()-x) > 1 || Math.abs(p.getZ()-z) > 1)
            p.connection.teleport(x, envelope, z, p.getYRot(), p.getXRot());

        if (!FarRiftLandingClock.sample(age)) return;
        Optional<BlockPos> landing = Optional.empty();
        if (phase.equals("return")) {
            var axis = frameAxis(level, target);
            if (axis.isPresent() && repaired(level, target, axis.get())) {
                BlockPos stand = BlockPos.of(data.getLong("stand"));
                if (stand.distSqr(target) <= 100 && isSafe(level, stand)) landing = Optional.of(stand);
                if (landing.isEmpty()) landing = findLanding(level, target, 4);
            }
        } else {
            landing = findLanding(level, target, ReturnRoute.spawnPhase(phase) ? 10 : 5);
        }
        if (landing.isPresent()) {
            var at = landing.get();
            data.remove("pending");
            if (!ReturnRoute.keepsPair(phase)) data.putBoolean("pair", false);
            if (phase.equals("enter")) data.putLong("rift_departure", at.asLong());
            p.connection.teleport(at.getX()+.5, at.getY(), at.getZ()+.5, p.getYRot(), p.getXRot());
            p.fallDistance = 0;
            p.getCooldowns().addCooldown(Items.AMETHYST_SHARD, 20);
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, at.getX()+.5, at.getY()+1, at.getZ()+.5,
                14, .33, .48, .33, .07);
            level.playSound(null, at, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, .7f, 1.1f);
            if (phase.equals("enter")) {
                FarRiftWayfinding.arrival(p, at);
                if (data.contains("gate", net.minecraft.nbt.Tag.TAG_LONG))
                    dev.riftstrata.encounter.RiftResonance.opened(level.getServer().overworld(), BlockPos.of(data.getLong("gate")));
            } else {
                // All committed returns end that journey's resonance; spawn/keyless returns
                // still keep their original pairing and do not change the travel destination.
                if (data.contains("gate", net.minecraft.nbt.Tag.TAG_LONG))
                    dev.riftstrata.encounter.RiftResonance.closed(level, BlockPos.of(data.getLong("gate")));
                else if (phase.equals("return")) dev.riftstrata.encounter.RiftResonance.closed(level, target);
                tell(p, "returned");
            }
        } else if (FarRiftLandingClock.recover(age)) {
            recover(p, level, data, age);
        }
    }

    private static void recover(ServerPlayer p, ServerLevel current, CompoundTag data, int age) {
        var server = current.getServer();
        var overworld = server.overworld();
        var emergency = BlockPos.of(data.getLong("safe_overworld"));
        Optional<BlockPos> home = isSafe(overworld, emergency) ? Optional.of(emergency)
            : findLanding(overworld, overworld.getSharedSpawnPos(), 10);
        ServerLevel target = overworld;
        if (home.isEmpty()) {
            var sourceId = ResourceLocation.tryParse(data.getString("source_dimension"));
            if (sourceId != null) {
                var source = server.getLevel(ResourceKey.create(Registries.DIMENSION, sourceId));
                var before = BlockPos.of(data.getLong("source_safe"));
                if (source != null && isSafe(source, before)) {
                    target = source;
                    home = Optional.of(before);
                }
            }
        }
        if (home.isEmpty()) {
            // Concurrent administrative terrain/border changes erased both
            // previously safe places. Retain the bounded holding envelope; do not
            // repeatedly cross dimensions or write emergency terrain.
            if (age % 60 == 0) tell(p, "waiting");
            return;
        }
        BlockPos at = home.get();
        p.teleportTo(target, at.getX()+.5, at.getY(), at.getZ()+.5, p.getYRot(), p.getXRot());
        if (p.serverLevel().dimension().equals(target.dimension())) {
            data.remove("pending");
            if (target.dimension().equals(Level.OVERWORLD)) {
                var phase = data.getString("phase");
                if (!phase.equals(KEYLESS_SPAWN)) data.putBoolean("pair", false);
                // A return that safely lands at the emergency destination still ends this journey.
                if (!phase.equals("enter") && data.contains("gate", net.minecraft.nbt.Tag.TAG_LONG))
                    dev.riftstrata.encounter.RiftResonance.closed(target, BlockPos.of(data.getLong("gate")));
            }
            p.fallDistance = 0;
            tell(p, "fallback");
        }
    }

    /** No areas or entities scanned: at most six blocks of the current column, only over a visible airstone. */
    private static void updraft(ServerPlayer p) {
        var level = p.serverLevel();
        if (!level.dimension().equals(DIMENSION) || !FarRiftUpdraft.pulse(p.tickCount) || !p.isAlive()
            || p.isSleeping() || p.onGround() || p.isSpectator()
            || p.isFallFlying() || p.isPassenger() || p.isInWaterOrBubble() || p.isInLava() || p.getAbilities().flying) return;
        BlockPos feet = p.blockPosition();
        for (int depth=1; depth<=FarRiftUpdraft.PROBE_DEPTH; depth++) {
            var below = existing(level, feet.below(depth));
            if (below == null) return;
            if (below.isAir()) continue;
            if (below.is(Blocks.AMETHYST_BLOCK)) {
                var support = existing(level, feet.below(depth+1));
                if (support == null || !(support.is(Blocks.END_STONE) || support.is(Blocks.SMOOTH_BASALT))) return;
                Vec3 prior = p.getDeltaMovement();
                double up = FarRiftUpdraft.raise(prior.y);
                if (up > prior.y) {
                    p.setDeltaMovement(prior.x, up, prior.z);
                    p.hurtMarked = true;
                    p.fallDistance = 0;
                }
                level.sendParticles(ParticleTypes.GLOW, feet.getX()+.5, feet.getY(), feet.getZ()+.5,
                    2, .16, .12, .16, 0);
            }
            return; // first non-air, not a volume scan
        }
    }

    /** Local shard gesture only: inspect a four-block envelope without generating or loading terrain. */
    public static Optional<BlockPos> nearbyFrame(ServerLevel level, BlockPos feet) {
        if (!level.dimension().equals(Level.OVERWORLD)) return Optional.empty();
        BlockPos best = null;
        double nearest = 16.01;
        for (BlockPos probe : BlockPos.betweenClosed(feet.offset(-4, -2, -4), feet.offset(4, 2, 4))) {
            double distance = probe.distSqr(feet);
            if (distance >= nearest || frameAxis(level, probe).isEmpty()) continue;
            best = probe.immutable();
            nearest = distance;
        }
        return Optional.ofNullable(best);
    }

    public enum ResonanceFrame { UNLOADED, DAMAGED, REPAIRED }

    /** Reads only the same finite repaired-ring proof used for actual entry. */
    public static ResonanceFrame resonanceFrame(ServerLevel level, BlockPos center) {
        if (!Level.OVERWORLD.equals(level.dimension()) || level.isOutsideBuildHeight(center)
            || !level.getWorldBorder().isWithinBounds(center)) return ResonanceFrame.DAMAGED;
        for (BlockPos p : new BlockPos[]{center, center.east(2), center.west(2), center.north(2), center.south(2)}) {
            if (level.getChunkSource().getChunkNow(p.getX() >> 4,p.getZ() >> 4) == null)
                return ResonanceFrame.UNLOADED;
        }
        var axis = frameAxis(level,center);
        return axis.isPresent() && repaired(level,center,axis.get()) ? ResonanceFrame.REPAIRED : ResonanceFrame.DAMAGED;
    }

    static Optional<Direction.Axis> frameAxis(ServerLevel level, BlockPos center) {
        return frameAxis(center, pos -> existing(level, pos));
    }

    static Optional<Direction.Axis> frameAxis(BlockPos center, Function<BlockPos, BlockState> read) {
        var lodestone = read.apply(center);
        if (lodestone == null || !lodestone.is(Blocks.LODESTONE)) return Optional.empty();
        var cap = read.apply(center.above(3));
        if (cap == null || !cap.is(Blocks.AMETHYST_BLOCK)) return Optional.empty();
        for (Direction.Axis axis : new Direction.Axis[]{Direction.Axis.X, Direction.Axis.Z}) {
            if (cutCopperSupport(read.apply(side(center, axis, -2, 1)))
                && cutCopperSupport(read.apply(side(center, axis, 2, 1)))) return Optional.of(axis);
        }
        return Optional.empty();
    }

    // The naturally placed cut-copper brackets weather unless a player waxes them.
    // Stairs/slabs and other copper shapes still do not match the original frame.
    public static boolean cutCopperSupport(BlockState s) {
        return s != null && (s.is(Blocks.CUT_COPPER) || s.is(Blocks.EXPOSED_CUT_COPPER)
            || s.is(Blocks.WEATHERED_CUT_COPPER) || s.is(Blocks.OXIDIZED_CUT_COPPER)
            || s.is(Blocks.WAXED_CUT_COPPER) || s.is(Blocks.WAXED_EXPOSED_CUT_COPPER)
            || s.is(Blocks.WAXED_WEATHERED_CUT_COPPER) || s.is(Blocks.WAXED_OXIDIZED_CUT_COPPER));
    }

    private static BlockPos side(BlockPos center, Direction.Axis axis, int side, int height) {
        return center.offset(axis == Direction.Axis.X ? side : 0, height, axis == Direction.Axis.Z ? side : 0);
    }

    static boolean repaired(ServerLevel level, BlockPos center, Direction.Axis axis) {
        return matches(level, side(center, axis, -2, 2), Blocks.CRYING_OBSIDIAN)
            && matches(level, side(center, axis, 2, 2), Blocks.CRYING_OBSIDIAN);
    }

    private static boolean matches(ServerLevel level, BlockPos p, net.minecraft.world.level.block.Block block) {
        BlockState s = existing(level, p);
        return s != null && s.is(block);
    }

    /** Never fall through to Level.getBlockState on an unloaded column. */
    static BlockState existing(ServerLevel level, BlockPos p) {
        if (level.isOutsideBuildHeight(p) || !level.getWorldBorder().isWithinBounds(p)) return null;
        var chunk = level.getChunkSource().getChunkNow(p.getX() >> 4, p.getZ() >> 4);
        return chunk == null ? null : chunk.getBlockState(p);
    }

    static boolean isSafe(ServerLevel level, BlockPos at) {
        var feet = existing(level, at);
        var head = existing(level, at.above());
        var floorPos = at.below();
        var floor = existing(level, floorPos);
        return feet != null && feet.isAir() && head != null && head.isAir() && floor != null
            && floor.getFluidState().isEmpty() && floor.isFaceSturdy(level, floorPos, Direction.UP)
            && !floor.is(Blocks.MAGMA_BLOCK) && !floor.is(Blocks.CACTUS)
            && !floor.is(Blocks.CAMPFIRE) && !floor.is(Blocks.SOUL_CAMPFIRE);
    }

    static Optional<BlockPos> findLanding(ServerLevel level, BlockPos center, int radius) {
        for (int r = 0; r <= radius; r++) for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
            if (Math.max(Math.abs(dx),Math.abs(dz)) != r) continue;
            int x = center.getX()+dx, z = center.getZ()+dz;
            var chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
            if (chunk == null) continue;
            int y = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x & 15, z & 15) + 1;
            var at = new BlockPos(x, y, z);
            if (isSafe(level, at)) return Optional.of(at);
        }
        return Optional.empty();
    }
}
