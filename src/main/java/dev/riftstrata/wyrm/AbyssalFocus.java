package dev.riftstrata.wyrm;

import dev.riftstrata.progression.PlayerProgression;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class AbyssalFocus extends Item {
    public static final int BASE_MANA = 20, COOLDOWN_TICKS = 72;
    AbyssalFocus() { super(new Properties().durability(192).rarity(Rarity.EPIC)); }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        var stack=player.getItemInHand(hand);
        if (level.isClientSide) return InteractionResultHolder.success(stack);
        if (!(player instanceof ServerPlayer user)) return InteractionResultHolder.fail(stack);
        if (user.isPassenger()) return fail(player,stack,"dismount");
        if (!user.isUnderWater()) return fail(player,stack,"submerge");
        Vec3 dir=user.getLookAngle().normalize();
        // Check already-loaded water, clear blocks and world border before paying any mana.
        for (int i=1;i<=6;i++) {
            Vec3 shift=dir.scale(.45*i);
            var box=user.getBoundingBox().move(shift);
            if (!EidolonWyrm.loaded(level,box) || !level.getWorldBorder().isWithinBounds(box)
                || !level.noCollision(user,box) || !EidolonWyrm.fullyWet(level,user.position().add(shift),.7))
                return fail(player,stack,"water");
        }
        if (!PlayerProgression.cast(user,stack,BASE_MANA,COOLDOWN_TICKS)) return InteractionResultHolder.fail(stack);
        user.setDeltaMovement(dir.scale(1.55).add(0,.04,0));
        user.hurtMarked=true;
        stack.hurtAndBreak(1,user,p->p.broadcastBreakEvent(hand));
        user.serverLevel().sendParticles(ParticleTypes.BUBBLE,user.getX(),user.getY()+.35,user.getZ(),24,.25,.3,.25,.12);
        level.playSound(null,user.blockPosition(),SoundEvents.CONDUIT_AMBIENT,SoundSource.PLAYERS,1.3f,1.35f);
        return InteractionResultHolder.consume(stack);
    }

    public int getEnchantmentValue() { return 16; }

    private static InteractionResultHolder<ItemStack> fail(Player player,ItemStack stack,String cause) {
        player.displayClientMessage(Component.translatable("riftstrata.wyrm.focus."+cause),true);
        return InteractionResultHolder.fail(stack);
    }
}
