package dev.riftbound;

import net.minecraft.world.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;

final class NightIris extends Item {
    NightIris() { super(new Properties().stacksTo(1).rarity(Rarity.RARE)); }
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player p,InteractionHand hand) {
        if (!level.isClientSide) {
            p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION,1200,0));
            p.getCooldowns().addCooldown(this,1800);
        }
        return InteractionResultHolder.sidedSuccess(p.getItemInHand(hand),level.isClientSide);
    }
}
