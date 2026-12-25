package dev.riftstrata.world.wayfinding;

import dev.riftstrata.world.badlands.BadlandsProductionTown;
import java.util.HashSet;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.Vec3;

/** Records a specific deep-cache objective, never infers clearing the whole town. No timer, new map tag or global progress bar. */
final class TownRewardHistory {
    private static final ResourceLocation TOWN=new ResourceLocation("riftstrata","wild_badlands_settlement");
    private static final ResourceLocation SEAL=new ResourceLocation("riftstrata","old_king_seal");
    private static final String ROWS="RiftstrataRecoveredTownSeals",PROVENANCE="RiftstrataBadlandsCacheOrigin";
    private static final int LIMIT=64;
    private TownRewardHistory(){}
    private static boolean owns(ServerPlayer p,ItemStack key){
        if(ItemStack.isSameItemSameTags(p.containerMenu.getCarried(),key))return true;
        var inv=p.getInventory();
        for(int slot=0;slot<inv.getContainerSize();slot++)if(ItemStack.isSameItemSameTags(inv.getItem(slot),key))return true;
        return false;
    }
    static void record(ServerPlayer p,BadlandsProductionTown.Instance site,BlockPos chest,ItemStack receipt){
        var l=p.serverLevel();if(!l.getServer().isSameThread()||!l.dimension().equals(Level.OVERWORLD)
                ||!p.isAlive()||p.isSpectator()||p.isCreative()||p instanceof net.minecraftforge.common.util.FakePlayer
                ||receipt.isEmpty()||receipt.getCount()!=1||!SEAL.equals(BuiltInRegistries.ITEM.getKey(receipt.getItem()))
                ||!site.world(new BlockPos(110,10,8)).equals(chest)||p.distanceToSqr(Vec3.atCenterOf(chest))>64)return;
        var chunk=l.getChunkSource().getChunkNow(chest.getX()>>4,chest.getZ()>>4);
        if(chunk==null||!(chunk.getBlockEntity(chest) instanceof ChestBlockEntity cache)
                ||!(p.containerMenu instanceof ChestMenu menu)||menu.getContainer()!=cache
                ||BadlandsProductionTown.loadedInstance(l,chunk).filter(site::equals).isEmpty())return;
        var signature=site.save();signature.putLong("Seed",l.getSeed());signature.putString("Dimension",l.dimension().location().toString());
        if(!signature.equals(receipt.getTagElement(PROVENANCE))||!owns(p,receipt))return;
        var persist=p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        var records=persist.getList(ROWS,Tag.TAG_COMPOUND);if(records.size()>LIMIT)return;
        long root=site.root().toLong(),entry=site.entryFeet().asLong(),seed=l.getSeed();
        for(int j=0;j<records.size();j++)if(matches(records.getCompound(j),seed,root,entry))return;
        if(records.size()==LIMIT)records.remove(0);
        CompoundTag row=new CompoundTag();row.putByte("v",(byte)1);row.putLong("root",root);row.putLong("entry",entry);row.putLong("seed",seed);
        records.add(row);persist.put(ROWS,records);p.getPersistentData().put(Player.PERSISTED_NBT_TAG,persist);
    }
    private static boolean valid(CompoundTag t,long seed){
        return t.contains("v",Tag.TAG_BYTE)&&t.getByte("v")==1&&t.contains("seed",Tag.TAG_LONG)&&seed==t.getLong("seed")
                &&t.contains("root",Tag.TAG_LONG)&&t.contains("entry",Tag.TAG_LONG);
    }
    private static boolean matches(CompoundTag row,long seed,long root,long entry){
        return valid(row,seed)&&row.getLong("root")==root&&row.getLong("entry")==entry;
    }
    static boolean held(ServerPlayer p,ItemStack stack,ResourceLocation target){
        if(!TOWN.equals(target)||!stack.is(Items.FILLED_MAP)||!target.equals(FieldRouteReading.target(stack)))return false;
        var tag=stack.getTagElement(VillageWayfinding.MAP_TAG);
        if(tag==null)return false;
        boolean survey=VillageWayfinding.isSurvey(stack);
        if(survey&&!tag.contains("root",Tag.TAG_LONG))return false;
        return report(p,target,survey?tag.getLong("root"):null,BlockPos.of(tag.getLong("anchor")),survey&&!tag.getBoolean("sourceAnchor"));
    }
    private record Known(boolean earned,java.util.Set<BlockPos> entries){}
    private static Known known(ServerPlayer p,ResourceLocation target,@Nullable Long root,BlockPos at,boolean legacyCenter){
        var l=p.serverLevel();
        if(!TOWN.equals(target)||at==null||!l.dimension().equals(Level.OVERWORLD))return new Known(false,java.util.Set.of());
        var rows=p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getList(ROWS,Tag.TAG_COMPOUND);
        if(rows.isEmpty()||rows.size()>LIMIT)return new Known(false,java.util.Set.of());
        boolean earned=false;var completed=new HashSet<BlockPos>();
        for(int j=0;j<rows.size();j++){
            var row=rows.getCompound(j);if(!valid(row,l.getSeed()))continue;
            var entry=BlockPos.of(row.getLong("entry"));completed.add(entry);
            if(root!=null&&row.getLong("root")!=root.longValue())continue;
            if(entry.equals(at))earned=true;
            else if(legacyCenter&&root!=null){var c=new ChunkPos(root);if(at.equals(new BlockPos(c.getMiddleBlockX(),64,c.getMiddleBlockZ())))earned=true;}
        }
        return new Known(earned,completed);
    }
    /** Only influences optional NEW rows. Other players' shared merchant stock, prices and previous uses are never rewritten. */
    static java.util.List<VillageWayfinding.MerchantChart> preferred(ServerPlayer p,BlockPos vendor,java.util.List<VillageWayfinding.MerchantChart> charts){
        if(charts.isEmpty())return charts;
        var fresh=new java.util.ArrayList<VillageWayfinding.MerchantChart>();VillageWayfinding.MerchantChart revisited=null;
        for(var chart:charts){
            var target=chart.route().target();if(!TOWN.equals(target)){fresh.add(chart);continue;}
            var prior=known(p,target,chart.surveyRoot(),chart.anchor(),false);
            if(!prior.earned()){fresh.add(chart);continue;}
            var other=Wayfinding.nextUnrecordedEntrance(p.serverLevel(),vendor,target,prior.entries());
            if(other.isPresent())fresh.add(new VillageWayfinding.MerchantChart(chart.route(),other.get().position(),null));
            else revisited=chart;
        }
        if(revisited!=null)fresh.add(revisited);return java.util.List.copyOf(fresh);
    }
    static boolean report(ServerPlayer p,ResourceLocation target,@Nullable Long root,BlockPos at,boolean legacyCenter){
        var prior=known(p,target,root,at,legacyCenter);if(!prior.earned())return false;
        var next=Wayfinding.nextUnrecordedEntrance(p.serverLevel(),p.blockPosition(),target,prior.entries());
        if(next.isPresent())DirectionCue.point(p,next.get().position(),Component.translatable("riftstrata.wayfinding.field.seal_next_town"),ParticleTypes.END_ROD);
        else p.displayClientMessage(Component.translatable("riftstrata.wayfinding.field.seal_to_court"),true);
        return true;
    }
}
