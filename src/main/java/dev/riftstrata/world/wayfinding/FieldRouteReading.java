package dev.riftstrata.world.wayfinding;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;

/** An existing map or found journal can be checked on the trail. Vanilla still owns reading, map IDs and all copies. */
final class FieldRouteReading {
    private static final String CLUE="RiftstrataFieldClue";
    private FieldRouteReading(){}

    static void mark(ItemStack book,ServerLevel level,ResourceLocation target){
        if(VillageWayfinding.routeFor(target)==null||!level.dimension().equals(Level.OVERWORLD))return;
        var tag=book.getOrCreateTagElement(CLUE);
        tag.putInt("v",1);tag.putString("target",target.toString());
    }

    /** Do not seize player-authored books, ordinary maps, or entries in other mods' namespaces. */
    @Nullable static ResourceLocation target(ItemStack stack){
        ResourceLocation target=null;
        if(stack.is(Items.FILLED_MAP)){
            var tag=stack.getTagElement(VillageWayfinding.MAP_TAG);
            if(tag==null||MapItem.getMapId(stack)==null||!tag.contains("anchor",Tag.TAG_LONG)
                    ||!Level.OVERWORLD.location().toString().equals(tag.getString("dimension")))return null;
            target=VillageWayfinding.mapTarget(stack);
        }else if(stack.is(Items.WRITTEN_BOOK)){
            var tag=stack.getTag();if(tag==null||!"Riftstrata".equals(tag.getString("author"))
                    ||!"Wayfinding / 寻路".equals(tag.getString("title")))return null;
            var mark=stack.getTagElement(CLUE);
            if(mark!=null){
                if(!mark.contains("v",Tag.TAG_INT)||mark.getInt("v")!=1)return null;
                target=ResourceLocation.tryParse(mark.getString("target"));
            }else if(tag.contains("RiftstrataCartographerClue",Tag.TAG_BYTE)&&tag.getBoolean("RiftstrataCartographerClue"))
                target=VillageWayfinding.CORRUPTION; // already issued by the old cartographer chest
        }
        return target!=null&&VillageWayfinding.routeFor(target)!=null?target:null;
    }

    @Nullable static Wayfinding.Result marked(ServerLevel level,ItemStack held,ResourceLocation route){
        if(!held.is(Items.FILLED_MAP)||!level.dimension().equals(Level.OVERWORLD)||!route.equals(target(held)))return null;
        var tag=held.getTagElement(VillageWayfinding.MAP_TAG);
        var anchor=BlockPos.of(tag.getLong("anchor"));
        if(!level.getWorldBorder().isWithinBounds(anchor)||level.isOutsideBuildHeight(anchor))return null;
        if(!VillageWayfinding.isSurvey(held))
            return Wayfinding.saleEntrance(level,route,anchor)?new Wayfinding.Result(Wayfinding.Status.ENTRANCE,level.dimension(),anchor,"current_held_entrance"):null;
        if(!tag.contains("root",Tag.TAG_LONG)||!Wayfinding.saleAnchor(level,route,tag.getLong("root"),anchor,!tag.getBoolean("sourceAnchor")))return null;
        return new Wayfinding.Result(Wayfinding.Status.AREA,level.dimension(),anchor,"current_held_area",tag.getLong("root"));
    }

    static void feedback(ServerPlayer player,ItemStack held,ResourceLocation id,Wayfinding.Result r,boolean original){
        var route=VillageWayfinding.routeFor(id);if(route==null)return;
        var name=Component.translatable(route.shortKey());
        var l=player.serverLevel();
        if(r.position()!=null&&l.dimension().equals(r.dimension())&&TownRewardHistory.report(player,id,r.surveyRoot(),r.position(),false))return;
        boolean honest=r.position()!=null&&l.dimension().equals(r.dimension())&&!l.isOutsideBuildHeight(r.position())
                &&l.getWorldBorder().isWithinBounds(r.position())&&(r.status()==Wayfinding.Status.ENTRANCE?
                Wayfinding.saleEntrance(l,id,r.position()):r.status()==Wayfinding.Status.AREA&&(original
                ||r.surveyRoot()!=null&&Wayfinding.saleAnchor(l,id,r.surveyRoot(),r.position())
                ||!WayfindingTargets.isSurveyTarget(id)&&"generated_structure_area".equals(r.evidence())));
        if(honest&&r.status()==Wayfinding.Status.ENTRANCE)Wayfinding.followEntrance(player,id,r.position());
        if(!honest){
            var next=Component.translatable("riftstrata.wayfinding.clue."+route.clue());
            player.displayClientMessage(VillageWayfinding.fieldStatus(route,r,next),true);
            if(WayfindingTargets.crystal(WayfindingTargets.get(id)))Wayfinding.follow(player,id);
        }else if(held.is(Items.FILLED_MAP)&&!original){
            var exact=r.status()==Wayfinding.Status.ENTRANCE;
            var text=Component.translatable("riftstrata.wayfinding.field.alternate_"+(exact?"entrance":"area"),name);
            if(exact)DirectionCue.point(player,r.position(),text,ParticleTypes.END_ROD);
            else {DirectionCue.pointArea(player,r.position(),text,ParticleTypes.END_ROD);Wayfinding.followArea(player,id,r.surveyRoot());}
        }else if(r.status()==Wayfinding.Status.AREA){
            DirectionCue.pointArea(player,r.position(),Component.translatable("riftstrata.summon_sensing.area",name),ParticleTypes.END_ROD);
            Wayfinding.followArea(player,id,r.surveyRoot());
        }else if(player.blockPosition().distSqr(r.position())>72*72||!SummonSensing.traceApproach(player,id.getPath(),r.position()))
            DirectionCue.point(player,r.position(),Component.translatable("riftstrata.summon_sensing.entrance",name),ParticleTypes.END_ROD);
    }
}
