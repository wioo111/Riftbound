package dev.riftbound.world;

import dev.riftbound.Eater;
import dev.riftbound.Riftbound;
import dev.riftbound.encounter.EncounterScheduler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

/** A placeable-by-worldgen only seal; interruption does not consume it. */
@Mod.EventBusSubscriber(modid = Riftbound.ID)
public final class CorruptionSeal extends Block {
    private static final BooleanProperty SPENT = BooleanProperty.create("spent");
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, Riftbound.ID);
    private static final net.minecraftforge.registries.RegistryObject<Block> SEAL =
        BLOCKS.register("corruption_seal", CorruptionSeal::new);
    private static final EncounterScheduler SCHEDULER =
        new EncounterScheduler("riftbound_corruption_seal", new EncounterRules(), 400);

    // No BlockItem: no new inventory stack, recipe or required equipment.
    public static void register(IEventBus bus) { BLOCKS.register(bus); }

    private CorruptionSeal() {
        super(BlockBehaviour.Properties.of().strength(2.4F).sound(SoundType.AMETHYST)
            .lightLevel(state -> state.getValue(SPENT) ? 2 : 9));
        registerDefaultState(stateDefinition.any().setValue(SPENT, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SPENT);
    }

    @Override public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                           InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || player.isSpectator()) return InteractionResult.PASS;
        if (level instanceof ServerLevel server) {
            if (state.getValue(SPENT)) {
                show(player, "corruption.spent");
                return InteractionResult.CONSUME;
            }
            if (!valid(server, player, pos) || !SCHEDULER.requestAt(server, player, pos)) {
                show(player, "corruption.busy");
                return InteractionResult.CONSUME;
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @SubscribeEvent public static void tick(TickEvent.LevelTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.level instanceof ServerLevel level
                && level.dimension().equals(Level.OVERWORLD)) SCHEDULER.tick(level);
    }

    @SubscribeEvent public static void onRemoval(EntityLeaveLevelEvent event) {
        if (event.getLevel() instanceof ServerLevel level && event.getEntity().getType() == Riftbound.EATER.get()) {
            Entity.RemovalReason reason = event.getEntity().getRemovalReason();
            if (reason == Entity.RemovalReason.KILLED || reason == Entity.RemovalReason.DISCARDED)
                SCHEDULER.finish(level, event.getEntity().getUUID());
        }
    }

    private static void show(Player player, String key) {
        player.displayClientMessage(Component.translatable("riftbound." + key), true);
    }

    private static boolean eligible(ServerLevel level, Player player) {
        return level.dimension().equals(Level.OVERWORLD) && level.getDifficulty() != Difficulty.PEACEFUL
            && player.isAlive() && !player.isSpectator();
    }

    private static boolean valid(ServerLevel world, Player player, BlockPos site) {
        if (!eligible(world, player) || !site.closerToCenterThan(player.position(), 34)
                || !world.hasChunksAt(site.offset(-2, 0, -2), site.offset(2, 4, 2))) return false;
        BlockState seal = world.getBlockState(site);
        AABB clearance = new AABB(site.above()).inflate(.4, 0, .4).expandTowards(0, 1, 0);
        return seal.is(SEAL.get()) && !seal.getValue(SPENT)
            && world.getWorldBorder().isWithinBounds(clearance) && world.noCollision(clearance)
            && !world.containsAnyLiquid(clearance)
            && world.getEntitiesOfClass(Eater.class, player.getBoundingBox().inflate(72), eater ->
                eater.getType() == Riftbound.EATER.get() && eater.isAlive()).isEmpty();
    }

    private static final class EncounterRules implements EncounterScheduler.Rules {
        @Override public boolean canStart(ServerLevel level, Player player, boolean manual) {
            // This region's warning starts only through interaction with a generated seal.
            return manual && eligible(level, player);
        }
        @Override public BlockPos findSite(ServerLevel level, Player player) { return null; }
        @Override public void warn(ServerLevel level, Player player, BlockPos site) {
            show(player, "corruption.warning");
            level.sendParticles(ParticleTypes.DRAGON_BREATH, site.getX() + .5, site.getY() + 1.1,
                site.getZ() + .5, 26, .9, .2, .9, .015);
            level.playSound(null, site, SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 2, .6F);
        }
        @Override public Eater spawn(ServerLevel level, Player player, BlockPos site) {
            if (site == null || !valid(level, player, site)) return null;
            Eater eater = Riftbound.EATER.get().create(level);
            if (eater != null) eater.moveTo(site.getX() + .5, site.getY() + 1.03, site.getZ() + .5, 0, 0);
            return eater;
        }
        @Override public void started(ServerLevel level, Player player, BlockPos site) {
            BlockState state = level.getBlockState(site);
            if (state.is(SEAL.get())) level.setBlock(site, state.setValue(SPENT, true), Block.UPDATE_ALL);
            level.playSound(null, site, SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 2, .65F);
        }
        @Override public boolean needsOfflineRefund() { return false; }
        @Override public void refund(Player player) { show(player, "corruption.interrupted"); }
    }
}
