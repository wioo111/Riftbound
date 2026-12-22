package fixture.crafts288;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.Command;
import dev.riftstrata.world.wayfinding.VillageWayfinding;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.inventory.CartographyTableMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BrushableBlockEntity;
import net.minecraft.world.level.saveddata.maps.MapDecoration;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.fml.common.Mod;

@Mod("crafts288qa")
public final class Crafts288Observer {
    public Crafts288Observer() {
        if (Boolean.getBoolean("riftstrata.qa288")) MinecraftForge.EVENT_BUS.addListener(this::commands);
    }
    private void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("crafts288qa").requires(s -> s.hasPermission(4)).executes(c -> {
            var level=c.getSource().getLevel();
            if (!level.getServer().getWorldData().getLevelName().contains("Synthetic"))
                throw new IllegalStateException("private fixture requires isolated world");
            run(level,BlockPos.containing(c.getSource().getPosition()));
            return Command.SINGLE_SUCCESS;
        }));
    }
    static void check(boolean b,String what) {
        if (!b) throw new AssertionError(what);
        System.out.println("CRAFTS288 PASS "+what);
    }
    private static ItemStack take(CartographyTableMenu menu,net.minecraft.world.entity.player.Player viewer, ItemStack map,ItemStack reagent,boolean quick) {
        menu.getSlot(0).set(map);
        menu.getSlot(1).set(reagent);
        var got = quick ? menu.getSlot(2).getItem().copy() : menu.getSlot(2).safeTake(64,64,viewer);
        if (quick && !menu.quickMoveStack(viewer,2).isEmpty()) {
            for (var item:viewer.getInventory().items)
                if (item.is(Items.FILLED_MAP)) { got=item.copy();break; }
        }
        return got;
    }
    static ItemStack route(ServerLevel l, BlockPos anchor) {
        var map=MapItem.create(l,anchor.getX(),anchor.getZ(),(byte)2,true,true);
        MapItemSavedData.addTargetDecoration(map,anchor,"+",MapDecoration.Type.TARGET_X);
        var proof=map.getOrCreateTagElement(VillageWayfinding.MAP_TAG);
        proof.putString("target","riftstrata:corruption_ravine");
        proof.putString("dimension",l.dimension().location().toString());
        proof.putLong("anchor",anchor.asLong());
        return map;
    }

    private static void rechart(ServerLevel l,CartographyTableMenu menu,net.minecraft.world.entity.player.Player p) {
        var old=new BlockPos(512,62,0);
        var knownNew=new BlockPos(640,68,0);
        var obstruction=new BlockPos(544,71,0);
        var interrupted=route(l,obstruction);
        check(take(menu,p,interrupted,new ItemStack(Items.COMPASS),false).isEmpty()
                && menu.getSlot(0).hasItem() && menu.getSlot(1).hasItem(),"I19 saved obstruction (not demolition) refuses replacement/cost");
        var issued=route(l,old);
        for (int i=0;i<p.getInventory().items.size();i++) p.getInventory().items.set(i,new ItemStack(Items.COBBLESTONE,64));
        menu.getSlot(0).set(issued.copy());
        menu.getSlot(1).set(new ItemStack(Items.COMPASS));
        check(menu.getSlot(2).hasItem() && menu.quickMoveStack(p,2).isEmpty()
                && menu.getSlot(0).hasItem() && menu.getSlot(1).hasItem()
                && dev.riftstrata.world.wayfinding.Wayfinding.rechartedMap(l,MapItem.getMapId(issued)).isEmpty(),
                "I19 full inventory no cost, no allocated replacement");
        p.getInventory().clearContent();
        var first=take(menu,p,issued.copy(),new ItemStack(Items.COMPASS),false);
        check(first.is(Items.FILLED_MAP) && !MapItem.getMapId(first).equals(MapItem.getMapId(issued))
                && first.getTagElement(VillageWayfinding.MAP_TAG).getLong("anchor")==knownNew.asLong()
                && !menu.getSlot(0).hasItem() && !menu.getSlot(1).hasItem(),"I19 observed-demolition fixture same target, one cost and exact different anchor");
        var id=MapItem.getMapId(first);
        var second=take(menu,p,issued.copy(),new ItemStack(Items.COMPASS),false);
        check(second.is(Items.FILLED_MAP) && id.equals(MapItem.getMapId(second))
                && ItemStack.isSameItemSameTags(first,second),"I19 old map copy reuses exact replacement map id and proof");
        check(issued.getTagElement(VillageWayfinding.MAP_TAG).getLong("anchor")==old.asLong(),"I19 old held map stays unchanged");
        System.out.println("CRAFTS288 RECHART_IDS original="+MapItem.getMapId(issued)+" replacement="+id);
    }

    static void run(ServerLevel l,BlockPos desk) {
        var p=FakePlayerFactory.get(l,new GameProfile(UUID.fromString("d4fd359e-1ce8-4919-aa74-6475d01d0288"),"Crafts288Synthetic"));
        p.moveTo(desk.getX()+.5,desk.getY()+1,desk.getZ()+.5);
        l.setBlockAndUpdate(desk,Blocks.CARTOGRAPHY_TABLE.defaultBlockState());
        var menu=new CartographyTableMenu(7,p.getInventory(),ContainerLevelAccess.create(l,desk));
        var anchor=desk.offset(42,0,-14);
        var map=MapItem.create(l,anchor.getX(),anchor.getZ(),(byte)2,true,true);
        MapItemSavedData.addTargetDecoration(map,anchor,"+",MapDecoration.Type.TARGET_X);
        var proof=map.getOrCreateTagElement(VillageWayfinding.MAP_TAG);
        proof.putString("target","riftstrata:corruption_ravine");
        proof.putString("dimension",l.dimension().location().toString());
        proof.putLong("anchor",anchor.asLong());
        var copy=take(menu,p,map.copy(),new ItemStack(Items.MAP),false);
        check(copy.getCount()==2 && MapItem.getMapId(copy).equals(MapItem.getMapId(map))
                && proof.equals(copy.getTagElement(VillageWayfinding.MAP_TAG)),"I16 two maps/same id/destination");
        check(!menu.getSlot(0).hasItem() && !menu.getSlot(1).hasItem(),"I16 vanilla costs spent once");
        var scaled=take(menu,p,map.copy(),new ItemStack(Items.PAPER),false);
        check(MapItem.getSavedData(scaled,l).scale==3 && !MapItem.getMapId(scaled).equals(MapItem.getMapId(map))
                && proof.equals(scaled.getTagElement(VillageWayfinding.MAP_TAG)),"I17 paper scales same route");
        var locked=take(menu,p,map.copy(),new ItemStack(Items.GLASS_PANE),false);
        check(MapItem.getSavedData(locked,l).locked && proof.equals(locked.getTagElement(VillageWayfinding.MAP_TAG)),"I18 locks map and preserves route");
        var rejected=take(menu,p,locked.copy(),new ItemStack(Items.PAPER),false);
        check(rejected.isEmpty() && menu.getSlot(0).hasItem() && menu.getSlot(1).hasItem(),"I17 locked scale no cost");
        check(menu.getSlot(1).mayPlace(new ItemStack(Items.COMPASS)),"I19 original compass input");
        var lodestone=new ItemStack(Items.COMPASS);
        lodestone.getOrCreateTag().putLong("LodestonePos",0);
        check(!menu.getSlot(1).mayPlace(lodestone),"I19 rejects bound compass");
        var unchanged=take(menu,p,map.copy(),new ItemStack(Items.COMPASS),false);
        check(unchanged.isEmpty() && menu.getSlot(0).hasItem() && menu.getSlot(1).hasItem(),"I19 unknown or untouched anchor no cost");
        check(BuiltInRegistries.LOOT_FUNCTION_TYPE.getOptional(new ResourceLocation("riftstrata","archaeology_reward")).isPresent(),
                "I44–47 loot function registered on Forge");
        int total=0, exactVillageCharts=0;
        boolean witnessed=Boolean.getBoolean("riftstrata.qa288.villageChart");
        String[] sites={"village","mine","ancient","wreck","ice"};
        for (int i=0;i<sites.length;i++) {
            String site=sites[i];
            Set<ResourceLocation> results=new HashSet<>();
            for(int seed=1;seed<=192;seed++) {
                var pos=desk.offset(i+2,0,2);
                l.setBlockAndUpdate(pos,Blocks.DEEPSLATE.defaultBlockState());
                l.setBlockAndUpdate(pos.below(),Blocks.STONE.defaultBlockState());
                l.setBlockAndUpdate(pos,(site.equals("wreck")?Blocks.SUSPICIOUS_SAND:Blocks.SUSPICIOUS_GRAVEL).defaultBlockState());
                var tile=(BrushableBlockEntity)l.getBlockEntity(pos);
                tile.setLootTable(new ResourceLocation("riftstrata","archaeology/"+site),seed*1797991L);
                tile.brush(l.getGameTime(),p,Direction.UP);
                var item=tile.getItem();
                if (item.getCount()!=1) throw new AssertionError("absent or non-single result: "+site+" "+item);
                if (item.is(Items.FILLED_MAP)) {
                    var mark=item.getTagElement(VillageWayfinding.MAP_TAG);
                    if (!witnessed || !site.equals("village") || mark==null
                            || !"riftstrata:lost_village".equals(mark.getString("target"))
                            || mark.getLong("anchor")!=new BlockPos(640,70,144).asLong()
                            || !"minecraft:overworld".equals(mark.getString("dimension"))
                            || MapItem.getSavedData(item,l)==null) throw new AssertionError("unverified brush chart "+site);
                    exactVillageCharts++;
                }
                results.add(BuiltInRegistries.ITEM.getKey(item.getItem()));
                total++;
            }
            check(results.size()>=3,"actual BrushableBlockEntity "+site+" outcomes "+results);
        }
        check(total==960,"single-item results, no false-chart roll in synthetic fixture");
        if (witnessed) check(exactVillageCharts>0,"I44 actual brush fills same-dimension witnessed other-village chart "+exactVillageCharts+"/192");
        if (Boolean.getBoolean("riftstrata.qa288.rechart")) rechart(l,menu,p);
        System.out.println("CRAFTS288 DONE");
    }
}
