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
        if (level.dimension()!=Level.OVERWORLD || time<13000 || time>=23000 || p.getXRot()>-30) {
            p.displayClientMessage(Component.translatable("item.riftstrata.suspicious_lens.hint"),true);
            return InteractionResultHolder.fail(stack);
        }
        var eye=Riftstrata.EYE.get().create(level);
        if (eye==null) return InteractionResultHolder.fail(stack);
        Vec3 pos=p.position().add(Vec3.directionFromRotation(0,p.getYRot()).scale(9)).add(0,5,0);
        eye.moveTo(pos.x,pos.y,pos.z,p.getYRot()+180,0);
        String error=null;
        if (level.getDifficulty()==Difficulty.PEACEFUL || !level.canSeeSky(p.blockPosition()))
            error="riftstrata.eye.night";
        else if (!level.getEntitiesOfClass(CthulhuEye.class,p.getBoundingBox().inflate(48)).isEmpty())
            error="riftstrata.eye.near";
        else if (!dev.riftstrata.combat.RayFlight.clear(eye,Vec3.ZERO) ||
                !level.noCollision(eye,eye.getBoundingBox().inflate(1)) || !eye.hasLineOfSight(p) ||
                !level.addFreshEntity(eye)) error="riftstrata.eye.space";
        if (error!=null) {
            p.displayClientMessage(Component.translatable(error),true);
            return InteractionResultHolder.fail(stack);
        }
        if (!p.getAbilities().instabuild) stack.shrink(1);
        eye.beginArrival();
        eye.playSound(net.minecraft.sounds.SoundEvents.PHANTOM_SWOOP,1,.72f);
        return InteractionResultHolder.consume(stack);
    }
}
