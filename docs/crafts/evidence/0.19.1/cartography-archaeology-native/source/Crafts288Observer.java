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
        e.getDispatcher().register(Commands.literal("crafts288weights").requires(c->c.hasPermission(4)).executes(c->{
            runWeights(c.getSource().getLevel());return Command.SINGLE_SUCCESS;
        }));
        e.getDispatcher().register(Commands.literal("crafts288cold").requires(c->c.hasPermission(4))
          .then(Commands.argument("old",com.mojang.brigadier.arguments.IntegerArgumentType.integer(0))
          .then(Commands.argument("replacement",com.mojang.brigadier.arguments.IntegerArgumentType.integer(0)).executes(c->{
            var l=c.getSource().getLevel();var oldId=com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c,"old");var expected=com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c,"replacement");
            var cache=dev.riftstrata.world.wayfinding.Wayfinding.rechartedMap(l,oldId);
            check(cache.is(Items.FILLED_MAP)&&MapItem.getMapId(cache)==expected&&MapItem.getSavedData(cache,l)!=null,"I19 cold persisted replacement ID and map data");
            var p=FakePlayerFactory.get(l,new GameProfile(UUID.fromString("d4fd359e-1ce8-4919-aa74-6475d01d0288"),"Crafts288Synthetic"));
            var desk=BlockPos.containing(c.getSource().getPosition());l.setBlockAndUpdate(desk,Blocks.CARTOGRAPHY_TABLE.defaultBlockState());p.getInventory().clearContent();
            var menu=new CartographyTableMenu(7,p.getInventory(),ContainerLevelAccess.create(l,desk));
            var old=new ItemStack(Items.FILLED_MAP);old.getOrCreateTag().putInt("map",oldId);
            var proof=old.getOrCreateTagElement(VillageWayfinding.MAP_TAG);
            proof.putString("target","riftstrata:corruption_ravine");proof.putString("dimension",l.dimension().location().toString());proof.putLong("anchor",new BlockPos(512,62,0).asLong());
            check(MapItem.getSavedData(old,l)!=null,"I19 original map still exists after restart");
            var replacement=take(menu,p,old,new ItemStack(Items.COMPASS),false);
            check(ItemStack.isSameItemSameTags(cache,replacement)&&!menu.getSlot(0).hasItem()&&!menu.getSlot(1).hasItem(),"I19 native menu repeats precisely same cached map after cold restart and only one cost");
            System.out.println("CRAFTS288 COLD_DONE old="+oldId+" replacement="+expected);return Command.SINGLE_SUCCESS;
          }))));
        e.getDispatcher().register(Commands.literal("crafts288qa").requires(s -> s.hasPermission(4)).executes(c -> {
            var level=c.getSource().getLevel();
            if (!level.getServer().getWorldData().getLevelName().contains("Synthetic"))
                throw new IllegalStateException("private fixture requires isolated world");
            var loc=BlockPos.containing(c.getSource().getPosition());
            var actor=new net.minecraft.server.level.ServerPlayer(level.getServer(),level,new GameProfile(UUID.fromString("d4fd359e-1ce8-4919-aa74-6475d01d0288"),"Crafts288Synthetic"));
            var conn=new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
            var wire=new io.netty.channel.embedded.EmbeddedChannel(conn);conn.setProtocol(net.minecraft.network.ConnectionProtocol.PLAY);wire.runPendingTasks();
            level.getServer().getPlayerList().placeNewPlayer(conn,actor);actor.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);actor.teleportTo(level,loc.getX()+.5,loc.getY()+1,loc.getZ()+.5,0,0);
            try{check(!actor.isCreative()&&!actor.isSpectator(),"actual ServerPlayer survival cartography");run(level,loc,actor);}
            finally{level.getServer().getPlayerList().remove(actor);wire.finishAndReleaseAll();}

            return Command.SINGLE_SUCCESS;
        }));
    }
    static void runWeights(ServerLevel l){
        // Controlled directory inputs contain explicit witnessed destination records, not newly generated structures.
        // Same native loot seed at near/far origin makes case-by-case 8% fallback observable.
        var actor=FakePlayerFactory.getMinecraft(l);
        var near=new net.minecraft.world.phys.Vec3(0.5,70,0.5);
        var far=new net.minecraft.world.phys.Vec3(100000.5,70,100000.5);
        var sites=java.util.List.of("village","mine","ancient","wreck","ice");
        var common=java.util.List.of("minecraft:iron_nugget","minecraft:iron_nugget","minecraft:iron_nugget","minecraft:prismarine_shard","minecraft:blue_ice");
        var useful=java.util.List.of(java.util.Set.of("riftstrata:ringing_arrow"),java.util.Set.of("riftstrata:scrap_copper_parts","riftstrata:rusted_iron_parts"),java.util.Set.of("riftstrata:scrap_copper_parts","riftstrata:rusted_iron_parts"),java.util.Set.of("minecraft:prismarine_crystals"),java.util.Set.of("riftstrata:silverlight_arrow"));
        var rare=java.util.List.of("riftstrata:record_last_bell","riftstrata:miners_lamp","riftstrata:miners_lamp","riftstrata:record_sunken_ship","riftstrata:record_snowline");
        var targets=java.util.List.of("lost_village","expansion_mine","expansion_mine","deep_sea_trench","ice_temple");
        var anchors=java.util.List.of(new BlockPos(640,70,144),new BlockPos(704,55,160),new BlockPos(704,55,160),new BlockPos(768,40,176),new BlockPos(832,90,192));
        int n=2048;
        for(int j=0;j<sites.size();j++){
            var t=l.getServer().getLootData().getLootTable(new ResourceLocation("riftstrata","archaeology/"+sites.get(j)));
            var p1=new net.minecraft.world.level.storage.loot.LootParams.Builder(l).withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN,near).withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.THIS_ENTITY,actor).create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.ARCHAEOLOGY);
            var p2=new net.minecraft.world.level.storage.loot.LootParams.Builder(l).withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN,far).withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.THIS_ENTITY,actor).create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.ARCHAEOLOGY);
            int[] count=new int[4];int fallback=0,alts=0;
            for(int i=1;i<=n;i++){
              long seed=i*1797991L;
              var a=t.getRandomItems(p1,seed);var b=t.getRandomItems(p2,seed);
              if(a.size()!=1||b.size()!=1||a.get(0).getCount()!=1||b.get(0).getCount()!=1)throw new AssertionError("one native loot output each "+sites.get(j));
              var x=a.get(0);var y=b.get(0);
              String sx=BuiltInRegistries.ITEM.getKey(x.getItem()).toString(),sy=BuiltInRegistries.ITEM.getKey(y.getItem()).toString();
              if(x.is(Items.FILLED_MAP)){
                var mark=x.getTagElement(VillageWayfinding.MAP_TAG);
                if(mark==null||!mark.getString("target").equals("riftstrata:"+targets.get(j))||mark.getLong("anchor")!=anchors.get(j).asLong()||!mark.getString("dimension").equals("minecraft:overworld")||MapItem.getSavedData(x,l)==null||!useful.get(j).contains(sy))throw new AssertionError("proof or exact fallback mismatch "+sites.get(j)+" "+seed+" "+sx+" "+sy);
                count[2]++;fallback++;
              }else if(sx.equals(common.get(j))){
                if(!sx.equals(sy))throw new AssertionError("common differs near/far");
                count[0]++;
              }else if(useful.get(j).contains(sx)){
                if(!sx.equals(sy))throw new AssertionError("utility differs near/far");
                count[1]++; if(sx.equals("riftstrata:rusted_iron_parts"))alts++;
              }else if(sx.equals(rare.get(j))){
                if(!sx.equals(sy))throw new AssertionError("rare differs near/far");
                count[3]++;
              }else throw new AssertionError("uncontracted loot "+sx);
              if(y.is(Items.FILLED_MAP))throw new AssertionError("false far map");
            }
            if(fallback!=count[2]||count[0]<n*.59||count[0]>n*.71||count[1]<n*.19||count[1]>n*.31||count[2]<n*.05||count[2]>n*.11||count[3]<n*.007||count[3]>n*.038)throw new AssertionError("unexpected distribution "+sites.get(j)+" "+java.util.Arrays.toString(count));
            if(j==1||j==2)check(alts>0&&alts<count[1],"both useful mine/ancient material alternatives actually drawn");
            System.out.println("ARCH288_WEIGHTS_PASS "+sites.get(j)+" n="+n+" common="+count[0]+" useful="+count[1]+" proofMap="+count[2]+" rare="+count[3]+" exactFarFallback="+fallback+" alternate="+alts);
        }
        System.out.println("ARCH288_WEIGHTS_DONE 10240 native paired seeds, 20480 loot draws");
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

    static void run(ServerLevel l,BlockPos desk,net.minecraft.world.entity.player.Player p) {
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
        // 960 old native BrushableBlockEntity cases already captured in C2; paired native weight/directory checks run independently.
        if (Boolean.getBoolean("riftstrata.qa288.rechart")) rechart(l,menu,p);
        System.out.println("CRAFTS288 DONE");
    }
}
