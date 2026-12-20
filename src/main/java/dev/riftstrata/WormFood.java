package dev.riftstrata;

import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;

final class WormFood extends dev.riftstrata.world.ResonantItem {
    WormFood() { super(new Properties().stacksTo(16).rarity(Rarity.UNCOMMON),
            "corruption_rift",net.minecraft.world.level.block.Blocks.CRYING_OBSIDIAN,
            net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE,20); }
    @Override public InteractionResultHolder<ItemStack> use(Level world,Player player,InteractionHand hand) {
        var stack=player.getItemInHand(hand);
        if (world.isClientSide) return InteractionResultHolder.success(stack);
        if (world.getDifficulty()==Difficulty.PEACEFUL) return fail(player,stack,"riftstrata.ritual.non_peaceful");
        if (!player.onGround()) return fail(player,stack,"riftstrata.ritual.stand");
        if (!world.getEntitiesOfClass(Eater.class,player.getBoundingBox().inflate(72)).isEmpty())
            return fail(player,stack,"riftstrata.worm.near");
        if (world.dimension()!=Level.OVERWORLD) return fail(player,stack,"riftstrata.ritual.overworld");
        if (!world.getBiome(player.blockPosition()).is(
                new net.minecraft.resources.ResourceLocation("riftstrata","corruption")))
            return fail(player,stack,"riftstrata.worm.corruption");
        var boss=Riftstrata.EATER.get().create(world);
        if (boss==null) return fail(player,stack,"riftstrata.worm.retry");
        boss.moveTo(player.getX(),player.getY(),player.getZ(),player.getYRot(),0);
        if (!world.addFreshEntity(boss)) return fail(player,stack,"riftstrata.worm.retry");
        commit(player,stack);
        boss.beginArrival();
        boss.playSound(net.minecraft.sounds.SoundEvents.WARDEN_ROAR,1,.7f);
        return InteractionResultHolder.consume(stack);
    }
    private static InteractionResultHolder<ItemStack> fail(Player player,ItemStack stack,String message) {
        player.displayClientMessage(Component.translatable(message),true);
        return InteractionResultHolder.fail(stack);
    }
}
