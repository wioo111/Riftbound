package dev.riftstrata;

import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

final class SuspiciousLens extends HintedItem {
    SuspiciousLens() { super(new Properties().stacksTo(16).rarity(Rarity.UNCOMMON)); }
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player p,InteractionHand hand) {
        var stack=p.getItemInHand(hand);
        if (level.isClientSide) return InteractionResultHolder.success(stack);
        long time=Math.floorMod(level.getDayTime(),24000L);
        if (level.dimension()!=Level.OVERWORLD) return refuse(p,stack,"overworld");
        if (time<13000 || time>=23000) return refuse(p,stack,"wait_night");
        if (p.getXRot()>-30) return refuse(p,stack,"look_up");
        var eye=Riftstrata.EYE.get().create(level);
        if (eye==null) return refuse(p,stack,"unavailable");
        Vec3 pos=p.position().add(Vec3.directionFromRotation(0,p.getYRot()).scale(9)).add(0,5,0);
        eye.moveTo(pos.x,pos.y,pos.z,p.getYRot()+180,0);
        if (level.getDifficulty()==Difficulty.PEACEFUL) return refuse(p,stack,"non_peaceful");
        if (!level.canSeeSky(p.blockPosition())) return refuse(p,stack,"open_sky");
        if (!level.getEntitiesOfClass(CthulhuEye.class,p.getBoundingBox().inflate(48)).isEmpty())
            return refuse(p,stack,"nearby");
        if (!dev.riftstrata.combat.RayFlight.clear(eye,Vec3.ZERO) ||
                !level.noCollision(eye,eye.getBoundingBox().inflate(1)) || !eye.hasLineOfSight(p))
            return refuse(p,stack,"clear_air");
        if (!level.addFreshEntity(eye)) return refuse(p,stack,"unavailable");
        if (!p.getAbilities().instabuild) stack.shrink(1);
        eye.beginArrival();
        eye.playSound(net.minecraft.sounds.SoundEvents.PHANTOM_SWOOP,1,.72f);
        return InteractionResultHolder.consume(stack);
    }
    private static InteractionResultHolder<ItemStack> refuse(Player player,ItemStack stack,String reason) {
        player.displayClientMessage(Component.translatable("riftstrata.eye."+reason),true);
        return InteractionResultHolder.fail(stack);
    }
}
