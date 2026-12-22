package dev.riftstrata.world.longnight;

import dev.riftstrata.Riftstrata;
import dev.riftstrata.world.wayfinding.VillageWayfinding;
import dev.riftstrata.world.wayfinding.Wayfinding;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Read a natural village marker. Checks player-edited text before asking for a route. */
@Mod.EventBusSubscriber(modid=Riftstrata.ID)
public final class LongNightRouteReaders {
    private static final String STOCK_LABEL="block.riftstrata.long_night.entrance";
    private static final ResourceLocation OLD_RAILS=new ResourceLocation(Riftstrata.ID,"expansion_mine");
    private static final ResourceLocation ANCIENT=new ResourceLocation(Riftstrata.ID,"ancient_waystation");
    private static final List<String> COMPASS=List.of("n","ne","e","se","s","sw","w","nw");
    private LongNightRouteReaders() {}

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void readRoute(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player instanceof FakePlayer
                || !(event.getLevel() instanceof ServerLevel level) || !player.isAlive() || player.isSpectator()
                || event.getHand()!=InteractionHand.MAIN_HAND || !event.getItemStack().isEmpty()
                || player.isShiftKeyDown() || player.distanceToSqr(Vec3.atCenterOf(event.getPos()))>25.0) return;
        var pos=event.getPos();
        var chunk=level.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4);
        if (chunk==null) return;
        var state=chunk.getBlockState(pos);
        var existing=chunk.getBlockEntity(pos);
        if (!(existing instanceof SignBlockEntity) && !state.is(Blocks.LECTERN)) return;
        var found=LongNightVillages.siteAt(level,pos);
        if (found.isEmpty()) return;
        var site=found.get();
        SignBlockEntity board=null;
        if (existing instanceof SignBlockEntity sign && pos.equals(site.anchor(LongNightVillages.SIGN))) {
            if (!stockBoard(sign)) return;
            board=sign;
        } else if (!pos.equals(site.anchor(LongNightVillages.LECTERN)) || !state.is(Blocks.LECTERN)
                || state.getValue(LecternBlock.HAS_BOOK)) return;
        var target=site.id().equals(LongNightVillages.LOST)?OLD_RAILS :
            site.id().equals(LongNightVillages.CURSED)?VillageWayfinding.CORRUPTION:ANCIENT;
        Wayfinding.request(level,pos,target);
        // Follow is actively initiated by a player reading the sign/lectern; N1 owns the retry budget.
        Wayfinding.follow(player,target);
        var chart=VillageWayfinding.chart(level,pos,target);
        if (chart.isPresent()) {
            var anchor=chart.get().anchor();
            if (board!=null && level.mayInteract(player,pos)) {
                var old=board.getFrontText();
                board.setText(old.setMessage(0,Component.literal(VillageWayfinding.RESERVED_SIGN)),true);
                if (!VillageWayfinding.refreshReservedSign(level,pos,pos,target)) board.setText(old,true);
            }
            player.displayClientMessage(Component.translatable("riftstrata.wayfinding.entrance",direction(pos,anchor)),true);
        } else {
            player.displayClientMessage(VillageWayfinding.areaLead(level,pos,target),true);
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.CONSUME);
    }
    private static boolean stockBoard(SignBlockEntity sign) {
        if (sign.isWaxed()) return false;
        for (boolean filtered : new boolean[]{false,true}) {
            var label=sign.getFrontText().getMessage(0,filtered);
            if (!(label.getContents() instanceof TranslatableContents key) || !key.getKey().equals(STOCK_LABEL)
                    || !label.getSiblings().isEmpty() || !label.getStyle().isEmpty()) return false;
            for (int i=1;i<4;i++) if (!sign.getFrontText().getMessage(i,filtered).getString().isBlank()) return false;
            for (int i=0;i<4;i++) if (!sign.getBackText().getMessage(i,filtered).getString().isBlank()) return false;
        }
        return true;
    }
    private static Component direction(BlockPos from,BlockPos to) {
        double x=(double)to.getX()-from.getX(), z=(double)to.getZ()-from.getZ();
        if (x*x+z*z<=16) return Component.translatable("riftstrata.wayfinding.dir.near");
        int sector=Math.floorMod((int)Math.round(Math.atan2(x,-z)*4/Math.PI),8);
        return Component.translatable("riftstrata.wayfinding.dir."+COMPASS.get(sector));
    }
}
