package dev.riftstrata.progression;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.joml.Vector3f;
import java.util.List;

final class CrystalItem extends Item {
    private final boolean life;

    CrystalItem(boolean life) {
        super(new Properties().rarity(Rarity.UNCOMMON));
        this.life = life;
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(life ? "riftstrata.progression.life_hint" : "riftstrata.progression.mana_hint"));
        if (flag.isAdvanced()) tooltip.add(Component.translatable(life ? "riftstrata.progression.life_full_hint"
            : "riftstrata.progression.mana_full_hint"));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer serverPlayer) {
            String type = life ? "life" : "mana";
            if (!PlayerProgression.grow(serverPlayer, life)) {
                player.displayClientMessage(Component.translatable("riftstrata.progression." + type + "_limit"), true);
                return InteractionResultHolder.fail(stack);
            }
            if (!player.isCreative()) stack.shrink(1);
            level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, player.getSoundSource(),
                1, life ? .75f : 1.45f);
            if (life) level.playSound(null, player.blockPosition(), SoundEvents.WARDEN_HEARTBEAT, player.getSoundSource(), .55f, 1.5f);
            var color = life ? new Vector3f(.8f, .13f, .27f) : new Vector3f(.38f, .43f, 1);
            serverPlayer.serverLevel().sendParticles(new DustParticleOptions(color, 1.15f), player.getX(),
                player.getY() + 1, player.getZ(), 26, .38, .52, .38, 0);
            player.displayClientMessage(Component.translatable("riftstrata.progression." + type + "_grown",
                life ? (int) player.getMaxHealth() : PlayerProgression.getMaxMana(player)), true);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }
}
