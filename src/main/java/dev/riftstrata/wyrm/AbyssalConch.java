package dev.riftstrata.wyrm;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class AbyssalConch extends dev.riftstrata.world.ResonantItem {
    AbyssalConch() { super(new Properties().stacksTo(16).rarity(Rarity.UNCOMMON),
            "abyss_trench",net.minecraft.world.level.block.Blocks.SEA_LANTERN,
            net.minecraft.world.effect.MobEffects.WATER_BREATHING,90); }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack held=player.getItemInHand(hand);
        if (!(level instanceof ServerLevel sea)) return InteractionResultHolder.success(held);
        if (player.isSpectator()) return fail(player,held,"spectator");
        if (sea.getDifficulty()==Difficulty.PEACEFUL) return fail(player,held,"peaceful");
        if (!EidolonWyrm.deep(sea, player.blockPosition())) return fail(player,held,"depth");
        if (!player.isUnderWater()) return fail(player,held,"submerge");
        // Require a real water column, including the gap between the old sample points.
        for (int i=1;i<16;i++) {
            if (!sea.getFluidState(player.blockPosition().above(i)).is(net.minecraft.tags.FluidTags.WATER))
                return fail(player,held,"column");
        }
        if (!sea.getEntitiesOfClass(EidolonWyrm.class, player.getBoundingBox().inflate(72), w->!w.juvenile()).isEmpty())
            return fail(player,held,"near");
        var wyrm=WyrmContent.ADULT.get().create(sea);
        if (wyrm==null) return fail(player,held,"failed");
        Vec3 chosen=null;
        for(int n=0;n<16;n++) {
            double angle=player.getYRot()*Math.PI/180+n*Math.PI/4;
            double radius=n<8?10.0:7.0;
            Vec3 point=player.position().add(Math.cos(angle)*radius,n<8?-2:1,Math.sin(angle)*radius);
            BlockPos pos=BlockPos.containing(point);
            if (!EidolonWyrm.deep(sea,pos) || !EidolonWyrm.fullyWet(sea,point,1.8)) continue;
            var box=AABB.ofSize(point.add(0,.9,0),2.15,1.8,2.15);
            if(!EidolonWyrm.loaded(sea,box) || !sea.getWorldBorder().isWithinBounds(box) || !sea.noCollision(wyrm,box)
                || !sea.getEntities(wyrm,box).isEmpty()) continue;
            chosen=point;
            break;
        }
        if(chosen==null) return fail(player,held,"water");
        wyrm.moveTo(chosen.x,chosen.y,chosen.z,player.getYRot()+180,0);
        wyrm.calledBy(player);
        if (!sea.addFreshEntity(wyrm)) return fail(player,held,"failed");
        commit(player,held);
        wyrm.beginArrival();
        player.getCooldowns().addCooldown(this,24);
        sea.playSound(null,chosen.x,chosen.y,chosen.z,SoundEvents.CONDUIT_ACTIVATE,SoundSource.HOSTILE,1.9f,.63f);
        return InteractionResultHolder.consume(held);
    }
    private static InteractionResultHolder<ItemStack> fail(Player player,ItemStack held,String reason) {
        player.displayClientMessage(Component.translatable("riftstrata.wyrm.call."+reason),true);
        return InteractionResultHolder.fail(held);
    }
}
