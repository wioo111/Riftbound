package dev.riftstrata.world.wayfinding;

import dev.riftstrata.Riftstrata;
import dev.riftstrata.world.farrift.FarRiftPortal;
import dev.riftstrata.world.farrift.FarRiftWayfinding;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/** Sensory use is separate from summoning, resonance, durability, inventory and vanilla cooldowns. */
@Mod.EventBusSubscriber(modid = Riftstrata.ID)
public final class SummonSensing {
    private static final String TEXT = "riftstrata.summon_sensing.";
    private static final Map<String, String> TARGETS = Map.of(
        "frost_sigil", "snow_fields", "hostile_flare", "snow_fields",
        "sky_lure", "highlands", "slime_crown", "swamp",
        "worm_food", "corruption_ravine", "bloody_spine", "crimson_nest",
        "abyssal_conch", "deep_sea_trench", "mechanical_worm", "ancient_waystation",
        "suspicious_lens", "sky", "celestial_sigil", "end"
    );
    // Tick-thread only and not persisted: it caps repeat traffic without disabling the original use.
    private static final Map<ServerPlayer, Integer> LAST = new WeakHashMap<>();
    private static final Map<ServerPlayer, Integer> LAST_RING_CHECK = new WeakHashMap<>();

    private SummonSensing() {}

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void sense(PlayerInteractEvent.RightClickItem event) {
        // Server-only cancellation: the normal client use packet must still be sent.
        if (!(event.getEntity() instanceof ServerPlayer player) || player instanceof FakePlayer
            || !player.isShiftKeyDown()
            || !player.isAlive() || player.isSpectator() || player.isSleeping()) return;
        var level = player.serverLevel();
        var item = ForgeRegistries.ITEMS.getKey(event.getItemStack().getItem());
        var held=event.getItemStack();
        var field=FieldRouteReading.target(held);
        String target = field==null?key(item):field.getPath();
        // The seal remains a normal offhand relic. Only an explicit main-hand, sneak-in-air gesture asks for the old rail line.
        boolean seal=item!=null&&item.equals(id("old_king_seal"));
        if(seal&&event.getHand()!=net.minecraft.world.InteractionHand.MAIN_HAND)return;
        boolean shard = event.getItemStack().is(Items.AMETHYST_SHARD);
        boolean tear = event.getItemStack().is(Items.GHAST_TEAR) && level.dimension().equals(Level.NETHER);
        if ((target == null && !shard && !tear) || !aimsAtAir(player, level)) return;
        Integer previous = LAST.get(player);
        boolean cooled = previous == null || player.tickCount < previous || player.tickCount - previous >= 24;
        BlockPos localGate = null;
        if (shard) {
            if (level.dimension().equals(FarRiftPortal.DIMENSION)) {
                if (FarRiftWayfinding.senseReturn(player)) accept(event);
                return;
            }
            // Confirm eligibility without requiring a purchased map. Outside the ring context, leave the vanilla item alone.
            if (!cooled || !level.dimension().equals(Level.OVERWORLD)) return;
            Integer ring = LAST_RING_CHECK.get(player);
            if (ring != null && player.tickCount >= ring && player.tickCount - ring < 24) return;
            LAST_RING_CHECK.put(player, player.tickCount);
            localGate = FarRiftPortal.nearbyFrame(level, player.blockPosition()).orElse(null);
            if (localGate == null) return;
            target = "far_rift_ring";
        }
        if (target == null && !tear) return;
        accept(event);
        if (!cooled) return;
        LAST.put(player, player.tickCount);
        Wayfinding.stopAwaitSense(player); // a newer accepted gesture supersedes an earlier unfinished reading
        if (tear) {
            tell(player, "wall");
            return;
        }
        if (localGate != null) {
            DirectionCue.point(player, localGate, Component.translatable(TEXT + "ring_close"), ParticleTypes.REVERSE_PORTAL);
            return;
        }
        if (target.equals("sky") || target.equals("end")) {
            tell(player, target);
            return;
        }
        if (!level.dimension().equals(Level.OVERWORLD)) {
            if(field!=null&&level.dimension().equals(FarRiftPortal.DIMENSION)){
                if(!FarRiftWayfinding.senseReturn(player,true))
                    player.displayClientMessage(Component.translatable("riftstrata.wayfinding.field.rift_unpaired"),true);
            }else if(field!=null&&level.dimension().equals(Level.NETHER)){
                player.displayClientMessage(Component.translatable("riftstrata.wayfinding.field.nether_return"),true);
            }else tell(player, "overworld");
            return;
        }
        var route = id(target);
        var origin = player.blockPosition();
        if(field!=null){
            if(TownRewardHistory.held(player,held,route))return;
            var mark=FieldRouteReading.marked(level,held,route);
            if(mark!=null){FieldRouteReading.feedback(player,held,route,mark,true);return;}
        }
        boolean surveyed=WayfindingTargets.isSurveyTarget(route);
        var result = checkedLead(() -> surveyed?Wayfinding.requestMerchant(level,origin,route):Wayfinding.request(level, origin, route),
                at -> Wayfinding.isInvalidated(level, route, at));
        if(surveyed)result=Wayfinding.currentLead(level,origin,route,result);
        if(field!=null){
            if("pending".equals(result.evidence())&&Wayfinding.awaitSense(player,origin,route,held)){tell(player,"listening");return;}
            FieldRouteReading.feedback(player,held,route,result,false);
            return;
        }
        if (result.position() == null || !level.dimension().equals(result.dimension())
            || result.status() == Wayfinding.Status.UNAVAILABLE) {
            if("pending".equals(result.evidence())){
                boolean listening=surveyed&&Wayfinding.awaitSense(player,origin,route,held);
                tell(player,listening?"listening":"pending");
            }else fallback(player,target,seal,result);
            return;
        }
        point(player,target,result,seal);
    }

    static void deliver(ServerPlayer p,ResourceLocation route,net.minecraft.world.item.ItemStack held,Wayfinding.Result result){
        if(held==null||held.isEmpty()||p.getMainHandItem()!=held&&p.getOffhandItem()!=held)return;
        var item=ForgeRegistries.ITEMS.getKey(held.getItem());if(item==null)return;
        boolean seal=item.equals(id("old_king_seal"));
        if(held.is(Items.FILLED_MAP)||held.is(Items.WRITTEN_BOOK)){
            if(route.equals(FieldRouteReading.target(held))){
                var mark=FieldRouteReading.marked(p.serverLevel(),held,route);
                FieldRouteReading.feedback(p,held,route,mark==null?result:mark,mark!=null);
            }
            return;
        }
        if(seal&&held!=p.getMainHandItem())return;
        if(result.status()==Wayfinding.Status.UNAVAILABLE){fallback(p,route.getPath(),seal,result);return;}
        point(p,route.getPath(),result,seal);
    }

    private static void fallback(ServerPlayer p,String target,boolean seal,Wayfinding.Result result){
        var clue=seal?Component.translatable("riftstrata.wayfinding.clue.copper_rails"):Component.translatable(TEXT+"fallback."+target);
        var route=VillageWayfinding.routeFor(id(target));
        p.displayClientMessage(route==null?clue:VillageWayfinding.fieldStatus(route,result,clue),true);
    }

    private static void point(ServerPlayer player,String target,Wayfinding.Result result,boolean seal){
        if(result.status()==Wayfinding.Status.ENTRANCE){
            var dest=id(target);
            if(VillageWayfinding.routeFor(dest)!=null)Wayfinding.followEntrance(player,dest,result.position());
            if(traceApproach(player,target,result.position()))return;
        }
        var format = result.status() == Wayfinding.Status.ENTRANCE ? "entrance" : "area";
        var cue = Component.translatable(TEXT + format, Component.translatable(TEXT + "target." + target));
        if (!seal&&target.equals("ancient_waystation"))
            cue = Component.translatable(TEXT + "optional", cue);
        if (result.status() == Wayfinding.Status.AREA) {
            DirectionCue.pointArea(player, result.position(), cue, ParticleTypes.END_ROD);
            Wayfinding.followArea(player,id(target),result.surveyRoot());
        } else DirectionCue.point(player, result.position(), cue, ParticleTypes.END_ROD);
    }

    // Active sensing can recheck already-loaded evidence without relying on a caught
    // player-break event. If a stale entrance is retired, one ordinary request may
    // return a different lead or queue the existing search. Never echo a second stale root.
    static Wayfinding.Result checkedLead(java.util.function.Supplier<Wayfinding.Result> request,
                                        java.util.function.Predicate<BlockPos> invalidated) {
        var result = request.get();
        if (result.status() != Wayfinding.Status.ENTRANCE || !invalidated.test(result.position())) return result;
        var next = request.get();
        return next.status() == Wayfinding.Status.ENTRANCE && invalidated.test(next.position())
                ? new Wayfinding.Result(Wayfinding.Status.UNAVAILABLE, next.dimension(), null, "invalidated_entrance")
                : next;
    }

    /** Route cues name existing physical traces from the selected templates. No old-world block is edited. */
    public static boolean traceApproach(ServerPlayer player, String target, BlockPos at) {
        if(!MarineEntranceRoute.readingRange(target,at,player.blockPosition()))return false;
        switch(target){
            case "corruption_ravine","crimson_nest","ancient_waystation","expansion_mine","deep_sea_trench","lost_village" -> {}
            default -> { return false; }
        }
        var particle = switch (target) {
            case "corruption_ravine" -> ParticleTypes.REVERSE_PORTAL;
            case "crimson_nest" -> ParticleTypes.CRIMSON_SPORE;
            case "ancient_waystation" -> ParticleTypes.ELECTRIC_SPARK;
            case "deep_sea_trench" -> ParticleTypes.GLOW;
            default -> ParticleTypes.END_ROD;
        };
        if(target.equals("lost_village")){
            var wagon=LostVillageMapRoute.wagon(player.serverLevel(),at,player.blockPosition());
            if(wagon!=null){DirectionCue.visibleTrace(player,wagon.position(),Component.translatable(TEXT+wagon.key()),particle);return true;}
        }
        if(target.equals("ancient_waystation")||target.equals("expansion_mine")||target.equals("deep_sea_trench")){
            var cue=WayfindingTargets.fieldDoorCue(player.serverLevel(),target,at,player.blockPosition());
            if(cue!=null){DirectionCue.visibleTrace(player,cue.position(),Component.translatable(TEXT+cue.key()),particle);return true;}
            if(target.equals("expansion_mine")||player.blockPosition().distSqr(at)>72*72)return false; // old layouts did not promise either new workshop
        }
        DirectionCue.visibleTrace(player,at,Component.translatable(TEXT+"near."+target),particle);
        return true;
    }

    private static void accept(PlayerInteractEvent.RightClickItem event) {
        event.setCancellationResult(InteractionResult.CONSUME);
        event.setCanceled(true);
    }

    private static boolean aimsAtAir(Player player, ServerLevel level) {
        // Forge may run the general item event after an unhandled block use as well.
        // Refuse the sensing gesture if there is a hit, or if its bounded ray enters an unloaded column.
        double reach = player.getBlockReach();
        if (reach > 16 || reach < 0) return false;
        Vec3 from = player.getEyePosition(), to = from.add(player.getLookAngle().scale(reach));
        BlockPos a = BlockPos.containing(from), b = BlockPos.containing(to);
        for (int x = (Math.min(a.getX(), b.getX()) >> 4); x <= (Math.max(a.getX(), b.getX()) >> 4); x++)
            for (int z = (Math.min(a.getZ(), b.getZ()) >> 4); z <= (Math.max(a.getZ(), b.getZ()) >> 4); z++)
                if (level.getChunkSource().getChunkNow(x, z) == null) return false;
        return player.pick(reach, 1, false).getType() == HitResult.Type.MISS;
    }

    private static String key(ResourceLocation item) {
        if(item==null||!Riftstrata.ID.equals(item.getNamespace()))return null;
        return item.getPath().equals("old_king_seal")?"ancient_waystation":TARGETS.get(item.getPath());
    }

    private static ResourceLocation id(String path) { return new ResourceLocation(Riftstrata.ID, path); }

    private static void tell(ServerPlayer player, String key) {
        player.displayClientMessage(Component.translatable(TEXT + key), true);
    }

    @SubscribeEvent
    public static void tip(ItemTooltipEvent event) {
        if(FieldRouteReading.target(event.getItemStack())!=null)
            event.getToolTip().add(Component.translatable("riftstrata.wayfinding.field.tip").withStyle(ChatFormatting.DARK_GRAY));
        else if (key(ForgeRegistries.ITEMS.getKey(event.getItemStack().getItem())) != null)
            event.getToolTip().add(Component.translatable(TEXT + "tooltip").withStyle(ChatFormatting.DARK_GRAY));
    }
}
