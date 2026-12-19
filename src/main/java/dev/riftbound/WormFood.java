package dev.riftbound;

import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;

final class WormFood extends dev.riftbound.world.ResonantItem {
    WormFood() { super(new Properties().stacksTo(16).rarity(Rarity.UNCOMMON),
            "corruption_rift",net.minecraft.world.level.block.Blocks.CRYING_OBSIDIAN,
            net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE,20); }
    @Override public InteractionResultHolder<ItemStack> use(Level world,Player player,InteractionHand hand) {
        var stack=player.getItemInHand(hand);
        if (world.isClientSide) return InteractionResultHolder.success(stack);
        if (world.getDifficulty()==Difficulty.PEACEFUL || !player.onGround() ||
                !world.getEntitiesOfClass(Eater.class,player.getBoundingBox().inflate(72)).isEmpty()) {
            player.displayClientMessage(Component.translatable("riftbound.worm.blocked"),true);
            return InteractionResultHolder.fail(stack);
        }
        if (world.dimension()!=Level.OVERWORLD || !world.getBiome(player.blockPosition()).is(
                new net.minecraft.resources.ResourceLocation("riftbound","corruption"))) {
            player.displayClientMessage(Component.translatable("item.riftbound.worm_food.hint"),true);
            return InteractionResultHolder.fail(stack);
        }
        var boss=Riftbound.EATER.get().create(world);
        if (boss==null) return InteractionResultHolder.fail(stack);
        boss.moveTo(player.getX(),player.getY(),player.getZ(),player.getYRot(),0);
        if (!world.addFreshEntity(boss)) return InteractionResultHolder.fail(stack);
        commit(player,stack);
        boss.beginArrival();
        boss.playSound(net.minecraft.sounds.SoundEvents.WARDEN_ROAR,1,.7f);
        return InteractionResultHolder.consume(stack);
    }
}
