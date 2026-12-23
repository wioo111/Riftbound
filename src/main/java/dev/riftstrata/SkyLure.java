package dev.riftstrata;

import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;

public final class SkyLure extends HintedItem {
    SkyLure() { super(new Properties().stacksTo(16).rarity(Rarity.UNCOMMON)); }

    // Vanilla isWithinBounds(AABB) tests overlap, not containment. The entire
    // summon volume must fit so a large ray cannot appear across the world border.
    static boolean fullyInside(net.minecraft.world.level.border.WorldBorder border,
                               net.minecraft.world.phys.AABB volume) {
        return volume.minX >= border.getMinX() && volume.maxX <= border.getMaxX()
            && volume.minZ >= border.getMinZ() && volume.maxZ <= border.getMaxZ();
    }

    @Override public InteractionResult useOn(UseOnContext ctx) {
        var p=ctx.getPlayer();
        var w=ctx.getLevel();
        if (p==null) return InteractionResult.FAIL;
        if (w.isClientSide) return InteractionResult.SUCCESS;
        var base=ctx.getClickedPos().above();
        long time=Math.floorMod(w.getDayTime(),24000L);
        String requirement = w.dimension()!=net.minecraft.world.level.Level.OVERWORLD ? "riftstrata.lure.overworld"
            : base.getY()<100 ? "riftstrata.lure.altitude"
            : time<11000 || time>=14000 ? "riftstrata.lure.dusk" : null;
        if (requirement!=null) {
            p.displayClientMessage(Component.translatable(requirement),true);
            return InteractionResult.FAIL;
        }
        var ray=Riftstrata.RAY.get().create(w);
        if (ray==null) {
            p.displayClientMessage(Component.translatable("riftstrata.lure.failed"),true);
            return InteractionResult.FAIL;
        }
        ray.moveTo(base.getX()+.5,base.getY()+6,base.getZ()+.5,p.getYRot()+180,0);
        var space=ray.getBoundingBox().inflate(2,1,2).expandTowards(0,-5,0);
        String problem=null;
        if (w.getDifficulty()==Difficulty.PEACEFUL) problem="peaceful";
        else if (!w.getEntitiesOfClass(RiftRay.class,space.inflate(40),e->!(e instanceof RayPup)).isEmpty()) problem="near";
        else if (!w.canSeeSky(base)) problem="sky";
        else if (space.maxY>=w.getMaxBuildHeight()) problem="ceiling";
        else if (!w.noCollision(space) || w.containsAnyLiquid(space)) problem="space";
        else if (!fullyInside(w.getWorldBorder(), space)) problem="border";
        else if (!w.addFreshEntity(ray)) problem="failed";
        if (problem!=null) {
            p.displayClientMessage(Component.translatable("riftstrata.lure."+problem),true);
            return InteractionResult.FAIL;
        }
        if (!p.getAbilities().instabuild) ctx.getItemInHand().shrink(1);
        ray.beginArrival();
        ray.playSound(Riftstrata.CALL.get(),1,1);
        return InteractionResult.CONSUME;
    }
}
