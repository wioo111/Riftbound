package dev.riftstrata.moon;

import dev.riftstrata.HintedItem;

import java.util.List;
import dev.riftstrata.Riftstrata;
import dev.riftstrata.progression.PlayerProgression;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.*;

public final class MoonContent {
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, Riftstrata.ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, Riftstrata.ID);
    public static final RegistryObject<EntityType<MoonLord>> MOON = ENTITIES.register("moon_lord",
        () -> EntityType.Builder.of(MoonLord::new, MobCategory.MONSTER).sized(1.47f,4.3f).clientTrackingRange(12).updateInterval(2).build("riftstrata:moon_lord"));
    public static final RegistryObject<EntityType<MoonTrueEye>> TRUE_EYE = ENTITIES.register("moon_true_eye",
        () -> EntityType.Builder.of(MoonTrueEye::new, MobCategory.MONSTER).sized(.58f,.58f).clientTrackingRange(10).updateInterval(2).build("riftstrata:moon_true_eye"));
    private static final RegistryObject<Item> EGG = ITEMS.register("moon_lord_spawn_egg", () -> new ForgeSpawnEggItem(MOON,0x376565,0x88f5cd,new Item.Properties()));
    private static final RegistryObject<Item> SIGIL = ITEMS.register("celestial_sigil", Sigil::new);
    private static final RegistryObject<Item> LUMINITE = ITEMS.register("luminite_shard", () -> new HintedItem(new Item.Properties().rarity(Rarity.RARE)));
    private static final RegistryObject<Item> WARD = ITEMS.register("lunar_ward", Ward::new);

    private MoonContent() {}
    public static void register(IEventBus bus) {
        ENTITIES.register(bus);
        ITEMS.register(bus);
        bus.addListener(MoonContent::attributes);
        bus.addListener(MoonContent::tabs);
    }
    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(MOON.get(), MoonLord.attributes().build());
        event.put(TRUE_EYE.get(), MoonTrueEye.attributes().build());
    }
    private static void tabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) event.accept(EGG.get());
        if (event.getTabKey() == CreativeModeTabs.INGREDIENTS) event.accept(LUMINITE.get());
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) { event.accept(SIGIL.get()); event.accept(WARD.get()); }
    }
    private static InteractionResultHolder<ItemStack> fail(Player player, ItemStack stack, String suffix) {
        player.displayClientMessage(Component.translatable("riftstrata.moon." + suffix), true);
        return InteractionResultHolder.fail(stack);
    }
    private static final class Sigil extends Item {
        Sigil() { super(new Properties().stacksTo(16).rarity(Rarity.RARE)); }
        @Override public void appendHoverText(ItemStack stack, Level world, List<Component> lines, TooltipFlag flags) {
            lines.add(Component.translatable("riftstrata.moon.sigil_hint"));
        }
        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (!(level instanceof ServerLevel world)) return InteractionResultHolder.success(stack);
            if (world.dimension() != Level.END) return fail(player,stack,"go_end");
            if (world.getDifficulty() == Difficulty.PEACEFUL) return fail(player,stack,"non_peaceful");
            var altar=player.blockPosition().below();
            if (!player.onGround()) return fail(player,stack,"land_on_altar");
            if (!world.getBlockState(altar).is(Blocks.OBSIDIAN))
                return fail(player,stack,"stand_obsidian");
            for (var side:net.minecraft.core.Direction.Plane.HORIZONTAL) {
                var arm=altar.relative(side);
                if (!world.hasChunkAt(arm)) return fail(player,stack,"altar_unloaded");
                if (!world.getBlockState(arm).is(Blocks.PURPUR_BLOCK)) return fail(player,stack,"add_purpur");
            }
            if (!world.getEntitiesOfClass(MoonLord.class, player.getBoundingBox().inflate(72), Entity::isAlive).isEmpty()) return fail(player,stack,"near");
            MoonLord boss = MOON.get().create(world);
            if (boss == null) return fail(player,stack,"retry");
            boolean reachedInsertion = false;
            for (int i = 0; i < 8; i++) {
                float heading = player.getYRot() + i * 45;
                Vec3 dest = player.position().add(Vec3.directionFromRotation(0, heading).scale(5));
                boss.moveTo(dest.x,dest.y,dest.z,heading + 180,0);
                boss.placeParts();
                AABB arena = boss.getBoundingBox().inflate(2.1,0,2.1);
                if (!MoonLord.loaded(world,arena) || !world.getWorldBorder().isWithinBounds(arena) ||
                    !world.noCollision(boss,arena) || world.containsAnyLiquid(arena) || !boss.hasLineOfSight(player)) continue;
                boss.setOwner(player.getUUID());
                reachedInsertion = true;
                if (!world.addFreshEntity(boss)) continue;
                if (!player.getAbilities().instabuild) stack.shrink(1);
                boss.beginArrival();
                boss.playSound(SoundEvents.BEACON_ACTIVATE,1,.6f);
                return InteractionResultHolder.consume(stack);
            }
            return fail(player,stack,reachedInsertion ? "retry" : "arena_clear");
        }
    }
    private static final class Ward extends Item {
        Ward() { super(new Properties().durability(188).rarity(Rarity.EPIC)); }
        @Override public void appendHoverText(ItemStack stack, Level world, List<Component> lines, TooltipFlag flags) {
            lines.add(Component.translatable("riftstrata.moon.ward_hint"));
        }
        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (!(level instanceof ServerLevel world)) return InteractionResultHolder.success(stack);
            if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResultHolder.fail(stack);
            if (player.hasEffect(MobEffects.DAMAGE_RESISTANCE)) return fail(player,stack,"protected");
            if (!PlayerProgression.cast(serverPlayer, stack, 12, 180)) return InteractionResultHolder.fail(stack);
            player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,80,0));
            world.sendParticles(ParticleTypes.END_ROD, player.getX(),player.getY()+1,player.getZ(),22,.56,.45,.56,.034);
            player.playSound(SoundEvents.AMETHYST_BLOCK_CHIME,1,.85f);
            stack.hurtAndBreak(1,player,p -> p.broadcastBreakEvent(hand));
            return InteractionResultHolder.consume(stack);
        }
    }
}
