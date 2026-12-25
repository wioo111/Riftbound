package privateqa.craftreeval;

import com.mojang.authlib.GameProfile;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BrushableBlockEntity;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/** Isolated controlled native brush loot check, derived from historical Crafts288Observer.
 * No scripted maps, no real generated structure or player acquisition claim. */
@Mod("private_craft_reeval")
public final class NativeRecovery {
    private boolean started;
    private int age;
    static final Map<String,Set<String>> ALLOWED=Map.of(
        "village",Set.of("minecraft:iron_nugget","riftstrata:ringing_arrow","riftstrata:record_last_bell"),
        "mine",Set.of("minecraft:iron_nugget","riftstrata:scrap_copper_parts","riftstrata:rusted_iron_parts","riftstrata:miners_lamp"),
        "ancient",Set.of("minecraft:iron_nugget","riftstrata:scrap_copper_parts","riftstrata:rusted_iron_parts","riftstrata:miners_lamp"),
        "wreck",Set.of("minecraft:prismarine_shard","minecraft:prismarine_crystals","riftstrata:record_sunken_ship"),
        "ice",Set.of("minecraft:blue_ice","riftstrata:silverlight_arrow","riftstrata:record_snowline"));
    static void need(boolean ok,String message){if(!ok)throw new IllegalStateException(message);}
    public NativeRecovery(){MinecraftForge.EVENT_BUS.register(this);}
    @SubscribeEvent public void tick(TickEvent.ServerTickEvent e){
        if(!Boolean.getBoolean("qa.riftstrata.craftreeval")||e.phase!=TickEvent.Phase.END||started||++age<40)return;
        started=true;
        try{run(e.getServer().overworld());}catch(Throwable t){System.out.println("CRAFT_REEVAL HOLD "+t);t.printStackTrace();}
    }
    private static void run(ServerLevel level){
        var name=level.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).toAbsolutePath().normalize().getFileName().toString();
        need(name.equals("CraftReevalSynthetic"),"private controlled world only");
        need(!level.getServer().getWorldData().worldGenOptions().generateStructures(),"controlled no structure setting");
        var p=FakePlayerFactory.get(level,new GameProfile(UUID.fromString("d4fd359e-1ce8-4919-aa74-6475d01d0288"),"CraftReeval"));
        var start=level.getSharedSpawnPos();
        // This fixture is not a natural source test. It deliberately writes a supported laboratory tile
        // in an already resident default spawn chunk and uses vanilla's actual BrushableBlockEntity.brush.
        var lab=new BlockPos(start.getX(),level.getMaxBuildHeight()-8,start.getZ());
        need(level.getChunkSource().getChunkNow(lab.getX()>>4,lab.getZ()>>4)!=null,"laboratory default chunk unavailable");
        p.moveTo(lab.getX()+.5,lab.getY()+1,lab.getZ()+.5,0,0);
        int rows=0;
        for(String site:List.of("village","mine","ancient","wreck","ice")){
            var outcomes=new TreeMap<String,Integer>();
            for(int sample=1;sample<=192;sample++){
                level.setBlockAndUpdate(lab,Blocks.DEEPSLATE.defaultBlockState());
                level.setBlockAndUpdate(lab.below(),Blocks.STONE.defaultBlockState());
                level.setBlockAndUpdate(lab,site.equals("wreck")?Blocks.SUSPICIOUS_SAND.defaultBlockState():Blocks.SUSPICIOUS_GRAVEL.defaultBlockState());
                var tile=level.getBlockEntity(lab);
                need(tile instanceof BrushableBlockEntity,"actual native brushable BE missing");
                var brush=(BrushableBlockEntity)tile;
                var table=new ResourceLocation("riftstrata","archaeology/"+site);
                long seed=sample*1797991L;
                brush.setLootTable(table,seed);
                var before=brush.saveWithFullMetadata();
                need(before.getString("LootTable").equals(table.toString())&&before.getLong("LootTableSeed")==seed&&brush.getItem().isEmpty(),"unopened native table");
                brush.brush(level.getGameTime(),p,Direction.UP);
                var item=brush.getItem();
                var id=ForgeRegistries.ITEMS.getKey(item.getItem());
                need(id!=null&&item.getCount()==1&&!item.is(Items.FILLED_MAP)&&ALLOWED.get(site).contains(id.toString()),"actual non-single or unverified outcome "+site+" "+item);
                need(!brush.saveWithoutMetadata().contains("LootTable"),"native unpack did not consume table");
                outcomes.merge(id.toString(),1,Integer::sum);rows++;
                System.out.println("CRAFT_REEVAL BRUSH_ROW site="+site+" sample="+sample+" item="+id+" count=1 unopenedBefore=true consumedAfter=true");
            }
            need(outcomes.size()>=3,"insufficient actual native outcomes "+site+" "+outcomes);
            System.out.println("CRAFT_REEVAL BRUSH_SITE site="+site+" rows=192 outcomes="+outcomes);
        }
        level.removeBlock(lab,false);level.removeBlock(lab.below(),false);
        need(rows==960,"complete fixed controlled matrix");
        System.out.println("CRAFT_REEVAL CONTROL_COMPLETE rows="+rows+" nativeBrushMethod=true generatedStructure=false playerAcquisition=false mapPositive=false");
    }
}
