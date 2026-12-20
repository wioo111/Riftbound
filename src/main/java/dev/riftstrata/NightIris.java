package dev.riftstrata;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;

final class NightIris extends Item {
    NightIris() { super(new Properties().stacksTo(1).rarity(Rarity.RARE)); }
    @Override public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(getDescriptionId() + ".hint").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("riftstrata.progression.night_iris_upgrade").withStyle(ChatFormatting.DARK_GRAY));
    }
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player p,InteractionHand hand) {
        if (!level.isClientSide) {
            p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION,1200,0));
            p.getCooldowns().addCooldown(this,1800);
        }
        return InteractionResultHolder.sidedSuccess(p.getItemInHand(hand),level.isClientSide);
    }
}
