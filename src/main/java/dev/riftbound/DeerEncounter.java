package dev.riftbound;

import dev.riftbound.encounter.EncounterScheduler;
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

@Mod.EventBusSubscriber(modid = Riftbound.ID)
public final class DeerEncounter implements EncounterScheduler.Rules {
    private static final net.minecraftforge.common.ForgeConfigSpec.Builder B=new net.minecraftforge.common.ForgeConfigSpec.Builder();
    static final net.minecraftforge.common.ForgeConfigSpec.BooleanValue NATURAL=B.define("naturalInvasion",true),
        BREAK=B.define("breakStructures",true), FOLIAGE=B.define("breakVegetation",true), COLD=B.define("localSnow",true);
    static final net.minecraftforge.common.ForgeConfigSpec.IntValue REST=B.defineInRange("naturalCooldownTicks",24000,200,2400000);
    static final net.minecraftforge.common.ForgeConfigSpec CONFIG=B.build();
    static final TagKey<Block> BREAKABLE =
        TagKey.create(Registries.BLOCK, new ResourceLocation(Riftbound.ID, "deerclops_breakable"));
    // Keep the prototype file name so pending and active UUIDs survive migration.
    static final EncounterScheduler SCHEDULER = new EncounterScheduler("riftbound_winter", new DeerEncounter(), REST::get);

    @SubscribeEvent public static void tick(TickEvent.LevelTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.level instanceof ServerLevel level
                && level.dimension().equals(Level.OVERWORLD)) SCHEDULER.tick(level);
    }

    @Override public boolean canStart(ServerLevel level, Player player, boolean manual) {
        if (!level.dimension().equals(Level.OVERWORLD) || level.getDifficulty() == Difficulty.PEACEFUL
                || player.isSpectator() || !player.isAlive() || !level.canSeeSky(player.blockPosition())) return false;
        if (!player.onGround()) return false;
        if (!manual && (!NATURAL.get() || player.isCreative() || !level.isNight() || !level.isRaining()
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
        player.displayClientMessage(Component.translatable("riftbound.deer.warning"), true);
    }

    @Override public Deerclops spawn(ServerLevel level, Player player, BlockPos site) {
        if (!validSite(level, player, site)) site=findSite(level,player);
        if (site==null) return null;
        Deerclops deer = Riftbound.DEER.get().create(level);
        if (deer == null) return null;
        deer.moveTo(site.getX() + .5, site.getY(), site.getZ() + .5, 0, 0);
        deer.arrive(findStructure(level, player.blockPosition()));
        return deer;
    }

    static BlockPos findStructure(ServerLevel level, BlockPos center) {
        if (!BREAK.get() || !level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) return null;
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
        if (!player.getAbilities().instabuild) {
            ItemStack stack = new ItemStack(Riftbound.FLARE.get());
            if (!player.addItem(stack)) player.drop(stack, false);
        }
        player.displayClientMessage(Component.translatable("riftbound.deer.fail"), true);
    }

    static boolean warm(LivingEntity entity) {
        if (!entity.canFreeze() || entity.isOnFire() || entity.isHolding(Riftbound.UMBRELLA.get())) return true;
        BlockPos center = entity.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-3, -1, -3), center.offset(3, 1, 3))) {
            if (entity.level().hasChunkAt(pos) && CampfireBlock.isLitCampfire(entity.level().getBlockState(pos)))
                return true;
        }
        return false;
    }

    static final class Flare extends Item {
        Flare() { super(new Properties().stacksTo(16)); }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (level instanceof ServerLevel server) {
                if (!SCHEDULER.request(server, player, true)) {
                    player.displayClientMessage(Component.translatable("riftbound.deer.fail"), true);
                    return InteractionResultHolder.fail(stack);
                }
                if (!player.getAbilities().instabuild) stack.shrink(1);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
    }

    static final class Eyebrella extends Item {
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
