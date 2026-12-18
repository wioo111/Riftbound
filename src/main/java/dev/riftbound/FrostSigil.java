package dev.riftbound;

import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;

public final class FrostSigil extends Item {
    FrostSigil() { super(new Properties().stacksTo(16).rarity(Rarity.UNCOMMON)); }

    @Override public void appendHoverText(ItemStack stack, net.minecraft.world.level.Level level,
            java.util.List<net.minecraft.network.chat.Component> tooltip, TooltipFlag flag) {
        tooltip.add(net.minecraft.network.chat.Component.translatable("riftbound.sigil.hint")
            .withStyle(net.minecraft.ChatFormatting.AQUA));
    }

    @Override public InteractionResult useOn(UseOnContext ctx) {
        var world = ctx.getLevel();
        var player = ctx.getPlayer();
        var base = ctx.getClickedPos();
        if (player == null || ctx.getClickedFace()!=Direction.UP || world.getDifficulty()==Difficulty.PEACEFUL
                || !world.getBlockState(base).isFaceSturdy(world,base,Direction.UP)) return InteractionResult.FAIL;
        if (world.isClientSide) return InteractionResult.SUCCESS;
        var boss = Riftbound.TYPE.get().create(world);
        if (boss == null) return InteractionResult.FAIL;
        boss.moveTo(base.getX()+.5,base.getY()+1,base.getZ()+.5,player.getYRot()+180,0);
        var box = boss.getBoundingBox();
        if (!world.noCollision(boss,box) || world.containsAnyLiquid(box)
                || !world.getEntities(boss,box,e -> e.isAlive() && !e.isSpectator()).isEmpty()
                || !world.getEntitiesOfClass(FroststoneGuardian.class,box.inflate(32)).isEmpty()) {
            player.displayClientMessage(Component.translatable("riftbound.blocked"),true);
            return InteractionResult.FAIL;
        }
        if (!world.addFreshEntity(boss)) return InteractionResult.FAIL;
        if (!player.getAbilities().instabuild) ctx.getItemInHand().shrink(1);
        boss.playSound(SoundEvents.BEACON_ACTIVATE,1,.7f);
        return InteractionResult.CONSUME;
    }
}
