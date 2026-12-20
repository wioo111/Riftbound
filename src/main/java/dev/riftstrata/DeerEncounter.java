package dev.riftstrata;

import dev.riftstrata.encounter.EncounterScheduler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Riftstrata.ID)
public final class DeerEncounter implements EncounterScheduler.Rules {
    static final TagKey<Block> BREAKABLE =
        TagKey.create(Registries.BLOCK, new ResourceLocation(Riftstrata.ID, "deerclops_breakable"));
    // Keep the prototype file name so pending and active UUIDs survive migration.
    static final EncounterScheduler SCHEDULER = new EncounterScheduler("riftstrata_winter", new DeerEncounter(), 24000);

    @SubscribeEvent public static void tick(TickEvent.LevelTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.level instanceof ServerLevel level
                && level.dimension().equals(Level.OVERWORLD)) SCHEDULER.tick(level);
    }

    // Only cheap, actionable checks here. The scheduler owns reservation, entity and site checks.
    private static String exposureFailure(ServerLevel level, Player player) {
        if (!level.dimension().equals(Level.OVERWORLD)) return "riftstrata.ritual.overworld";
        if (level.getDifficulty() == Difficulty.PEACEFUL) return "riftstrata.ritual.non_peaceful";
        if (player.isSpectator() || !player.isAlive()) return "riftstrata.deer.player_unavailable";
        if (!level.canSeeSky(player.blockPosition())) return "riftstrata.deer.open_sky";
        if (!player.onGround()) return "riftstrata.ritual.stand";
        return null;
    }

    private static String manualFailure(ServerLevel level, Player player) {
        String failure = exposureFailure(level, player);
        if (failure != null) return failure;
        BlockPos pos = player.blockPosition();
        if (!level.getBiome(pos).value().coldEnoughToSnow(pos)) return "riftstrata.deer.cold";
        long time = Math.floorMod(level.getDayTime(), 24000L);
        if (time < 13000 || time >= 23000) return "riftstrata.deer.wait_night";
        return null;
    }

    @Override public boolean canStart(ServerLevel level, Player player, boolean manual) {
        if ((manual ? manualFailure(level, player) : exposureFailure(level, player)) != null) return false;
        if (!manual && (player.isCreative() || !level.isNight() || !level.isRaining()
                || level.getBiome(player.blockPosition()).value().getPrecipitationAt(player.blockPosition()) != Biome.Precipitation.SNOW
                || !level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING))) return false;
        return level.getEntitiesOfClass(Deerclops.class, player.getBoundingBox().inflate(80),
            deer -> deer.isAlive() && !deer.isCorpse()).isEmpty();
    }

    @Override public BlockPos findSite(ServerLevel level, Player player) {
        for (int i = 0; i < 24; i++) {
            double angle = i * 2.4;
            int radius = 24 + i % 14;
            BlockPos sample = player.blockPosition().offset((int)(Math.cos(angle) * radius), 0,
                (int)(Math.sin(angle) * radius));
            if (!level.hasChunksAt(sample.offset(-2, 0, -2), sample.offset(2, 0, 2))) continue;
            BlockPos ground = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, sample);
            if (validSite(level, player, ground)) return ground;
        }
        return null;
    }

    private static boolean validSite(ServerLevel level, Player player, BlockPos pos) {
        if (pos == null || Math.abs(pos.getY() - player.getY()) > 9
                || !pos.closerToCenterThan(player.position(), 52)
                || !level.hasChunksAt(pos.offset(-2, 0, -2), pos.offset(2, 0, 2))
                || !level.canSeeSky(pos)) return false;
        AABB box = new AABB(pos).inflate(1, 0, 1).expandTowards(0, 5, 0);
        if (!level.getWorldBorder().isWithinBounds(box) || !level.noCollision(box)
                || level.containsAnyLiquid(box) || !level.getEntities(null, box).isEmpty()) return false;
        for (BlockPos block : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, -1, 1))) {
            var state = level.getBlockState(block);
            if (!state.isFaceSturdy(level, block, Direction.UP) || state.hasBlockEntity()
                    || state.is(Blocks.MAGMA_BLOCK) || state.is(Blocks.POWDER_SNOW)
                    || !state.getFluidState().isEmpty()) return false;
        }
        return true;
    }

    @Override public void warn(ServerLevel level, Player player, BlockPos site) {
        level.playSound(null, site, SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 4, .55f);
        player.displayClientMessage(Component.translatable("riftstrata.deer.warning"), true);
    }

    @Override public Deerclops spawn(ServerLevel level, Player player, BlockPos site) {
        if (!validSite(level, player, site)) site = findSite(level, player);
        if (site == null) return null;
        Deerclops deer = Riftstrata.DEER.get().create(level);
        if (deer == null) return null;
        deer.moveTo(site.getX() + .5, site.getY(), site.getZ() + .5, 0, 0);
        deer.arrive(findStructure(level, player.blockPosition()));
        return deer;
    }

    static BlockPos findStructure(ServerLevel level, BlockPos center) {
        if (!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) return null;
        BlockPos best = null;
        double distance = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-8, -2, -8), center.offset(8, 3, 8))) {
            if (!level.hasChunkAt(pos)) continue;
            var state = level.getBlockState(pos);
            if (!state.is(BREAKABLE) || state.is(net.minecraft.tags.BlockTags.LOGS)
                    || state.is(net.minecraft.tags.BlockTags.LEAVES) || state.hasBlockEntity()) continue;
            double candidate = pos.distSqr(center);
            if (candidate >= distance) continue;
            best = pos.immutable();
            distance = candidate;
        }
        return best;
    }

    @Override public void refund(Player player) {
        boolean returned = !player.getAbilities().instabuild;
        if (returned) {
            ItemStack stack = new ItemStack(Riftstrata.FLARE.get());
            if (!player.addItem(stack)) player.drop(stack, false);
        }
        player.displayClientMessage(Component.translatable(returned ? "riftstrata.deer.arrival_refunded"
            : "riftstrata.deer.arrival_cancelled"), true);
    }

    static boolean warm(LivingEntity entity) {
        if (!entity.canFreeze() || entity.isOnFire() || entity.isHolding(Riftstrata.UMBRELLA.get())) return true;
        BlockPos center = entity.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-3, -1, -3), center.offset(3, 1, 3))) {
            if (entity.level().hasChunkAt(pos) && CampfireBlock.isLitCampfire(entity.level().getBlockState(pos)))
                return true;
        }
        return false;
    }

    static final class Flare extends HintedItem {
        Flare() { super(new Properties().stacksTo(16)); }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (level instanceof ServerLevel server) {
                String failure = manualFailure(server, player);
                if (failure != null) {
                    player.displayClientMessage(Component.translatable(failure), true);
                    return InteractionResultHolder.fail(stack);
                }
                var result = SCHEDULER.requestWithResult(server, player, true);
                String refusal = switch (result) {
                    case BUSY -> "riftstrata.deer.busy";
                    // Manual environmental checks passed earlier in this same tick. The remaining rule
                    // condition is a living Deerclops already in the search area.
                    case CONDITIONS -> "riftstrata.deer.nearby";
                    case NO_SITE -> "riftstrata.deer.clear_site";
                    case ACCEPTED -> null;
                };
                if (refusal != null) {
                    player.displayClientMessage(Component.translatable(refusal), true);
                    return InteractionResultHolder.fail(stack);
                }
                if (!player.getAbilities().instabuild) stack.shrink(1);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
    }

    static final class Eyebrella extends HintedItem {
        Eyebrella() { super(new Properties().stacksTo(1).rarity(Rarity.RARE)); }

        @Override public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
            if (!level.isClientSide && entity instanceof Player player
                    && (selected || player.getOffhandItem() == stack)) {
                player.setTicksFrozen(0);
                if (player.tickCount % 20 == 0 && level.isRainingAt(player.blockPosition()))
                    player.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                        net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED, 45, 0, true, false));
            }
        }
    }
}
