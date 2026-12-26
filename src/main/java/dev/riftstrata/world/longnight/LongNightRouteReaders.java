package dev.riftstrata.world.longnight;

import dev.riftstrata.Riftstrata;
import dev.riftstrata.world.wayfinding.VillageWayfinding;
import dev.riftstrata.world.wayfinding.Wayfinding;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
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
    private static final List<String> RURAL_BOARD=List.of("retreat","cellar","bell_tower","old_well").stream()
            .map(k->"riftstrata.lost_village.board."+k).toList();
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
        if (existing instanceof SignBlockEntity sign && pos.equals(site.anchor(LongNightVillages.SIGN))) {
            if (!stockBoard(sign,site.fullVillage())) return;
        } else if (!pos.equals(site.anchor(LongNightVillages.LECTERN)) || !state.is(Blocks.LECTERN)
                || state.getValue(LecternBlock.HAS_BOOK)) return;
        var target=site.id().equals(LongNightVillages.LOST)?OLD_RAILS :
            site.id().equals(LongNightVillages.CURSED)?VillageWayfinding.CORRUPTION:ANCIENT;
        Wayfinding.requestMerchant(level,pos,target);
        // Follow is actively initiated by a player reading the sign/lectern; N1 owns the retry budget.
        Wayfinding.follow(player,target);
        var chart=VillageWayfinding.chart(level,pos,target);
        if (chart.isPresent()) {
            var anchor=chart.get().anchor();
            // The physical board labels the village. Route evidence can expire when terrain
            // changes, so only the player's current interaction gets the dynamic direction.
            player.displayClientMessage(Component.translatable("riftstrata.wayfinding.entrance",direction(pos,anchor)),true);
        } else {
            player.displayClientMessage(VillageWayfinding.areaLead(level,pos,target),true);
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.CONSUME);
    }
    private static boolean stockBoard(SignBlockEntity sign,boolean fullVillage) {
        return !sign.isWaxed() && stockText(sign.getFrontText(),sign.getBackText(),fullVillage);
    }
    static boolean stockText(SignText front,SignText back,boolean fullVillage) {
        var blank=Component.Serializer.toJsonTree(Component.literal(""));
        for (boolean filtered : new boolean[]{false,true}) {
            for (int i=0;i<4;i++){
                var expected=fullVillage||i==0
                        ? Component.Serializer.toJsonTree(Component.translatable(fullVillage?RURAL_BOARD.get(i):STOCK_LABEL))
                        : blank;
                // The native JSON decoder creates a value-empty Style distinct from Style.EMPTY.
                // Compare canonical component JSON, including args, fallback, siblings and styles,
                // and also check the actual blank lines of both native text/filter views.
                if(!Component.Serializer.toJsonTree(front.getMessage(i,filtered)).equals(expected)
                        ||!Component.Serializer.toJsonTree(back.getMessage(i,filtered)).equals(blank))return false;
            }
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
