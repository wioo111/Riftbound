package dev.crafts281qa;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlastFurnaceBlockEntity;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/** Private dedicated-server fixture; no assets or class from this mod go into complete.jar. */
@Mod("crafts281qa")
public final class Crafts281Observer {
    private ServerLevel world;
    private ServerPlayer player;
    private EmbeddedChannel wire;
    private BlockPos origin;
    private int assertions,phase;
    private long start;
    private boolean cold;
    public Crafts281Observer(){MinecraftForge.EVENT_BUS.addListener(this::boot);MinecraftForge.EVENT_BUS.addListener(this::tick);}
    private void check(String label,boolean result){
        if(!result)throw new AssertionError(label);
        System.out.println("CRAFTS281_ASSERT "+(++assertions)+" "+label);
    }
    private static Item item(String id){return Objects.requireNonNull(ForgeRegistries.ITEMS.getValue(new ResourceLocation("riftstrata",id)),id);}
    private BlockPos at(int i){return origin.offset((i%4)-1,0,2+i/4);}
    private BlastFurnaceBlockEntity furnace(int i){return (BlastFurnaceBlockEntity)world.getBlockEntity(at(i));}
    private void hand(ItemStack stack){player.setItemInHand(InteractionHand.MAIN_HAND,stack);}
    private boolean click(int slot,boolean sneak){
        var pos=at(slot);player.setShiftKeyDown(sneak);
        return MinecraftForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(player,InteractionHand.MAIN_HAND,pos,
            new BlockHitResult(Vec3.atCenterOf(pos),Direction.NORTH,pos,false)));
    }
    private ItemStack worn(String key){
        var stack=new ItemStack(item(key));stack.setDamageValue(stack.getMaxDamage()-7);return stack;
    }
    private void insert(int slot,String id){
        hand(worn(id));check("placed one by hand slot "+slot,click(slot,false)&&player.getMainHandItem().isEmpty()&&furnace(slot).getItem(0).is(item(id)));
    }
    private void setupPlayer(){
        var server=world.getServer();
        player=new ServerPlayer(server,world,new GameProfile(UUID.randomUUID(),"Crafts281Synthetic"));
        var conn=new Connection(PacketFlow.SERVERBOUND);
        wire=new EmbeddedChannel(conn);conn.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();
        server.getPlayerList().placeNewPlayer(conn,player);
        player.setGameMode(GameType.SURVIVAL);
        player.setNoGravity(true);
        player.teleportTo(world,origin.getX()+.5,origin.getY(),origin.getZ()+.5,0,0);
    }
    private void boot(ServerStartedEvent e){
        if(!Boolean.getBoolean("riftstrata.qa281"))return;
        var s=e.getServer();
        if(!s.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().endsWith("Crafts281Synthetic"))
            throw new IllegalArgumentException("private fixture requires its own synthetic world");
        try{
            world=s.overworld();cold=Boolean.getBoolean("riftstrata.qa281.cold");
            var spawn=world.getSharedSpawnPos();
            origin=new BlockPos(((spawn.getX()>>4)<<4)+7,220,((spawn.getZ()>>4)<<4)+7);
            setupPlayer();
            if(cold){
                check("restart retained original confirmed-but-unspent slots",
                    furnace(8).getItem(0).is(item("gravedigger_shovel"))&&furnace(8).getItem(1).is(Items.COAL));
                hand(ItemStack.EMPTY);
                check("restart invalidated confirmation; ordinary empty click stays vanilla",!click(8,true));
                start=world.getGameTime();phase=2;return;
            }
            for(int i=0;i<=8;i++){
                world.setBlock(at(i).below(),Blocks.STONE.defaultBlockState(),2);
                world.setBlock(at(i),Blocks.BLAST_FURNACE.defaultBlockState(),3);
            }
            recipeChecks();
            cacheChecks();
            drop("star_deer","raw_venison",null,false,2,true);
            drop("star_deer","cooked_venison","raw_venison",true,2,true);
            drop("rock_shell","rock_shell_fragment",null,false,3,true);
            drop("copper_sentinel","rusted_iron_parts","scrap_copper_parts",false,3,false);
            drop("void_eel","raw_eel",null,false,2,true);
            drop("abyss_stalker","raw_shark",null,false,3,true);
            drop("wreck_hermit","raw_crab",null,false,2,true);
            drop("ruin_scavenger","rusted_iron_parts",null,false,2,true);
            int previous=world.getGameRules().getRule(GameRules.RULE_DOMOBLOOT).get()?1:0;
            world.getGameRules().getRule(GameRules.RULE_DOMOBLOOT).set(false,s);
            drop("star_deer","raw_venison",null,false,0,true);
            world.getGameRules().getRule(GameRules.RULE_DOMOBLOOT).set(previous==1,s);
            var actual=furnace(0);actual.setItem(0,new ItemStack(item("rusted_iron_parts")));actual.setItem(1,new ItemStack(Items.COAL));
            var ignored=furnace(1);ignored.setItem(0,worn("gravedigger_shovel"));ignored.setItem(1,new ItemStack(Items.COAL));
            hand(ItemStack.EMPTY);check("automatic/GUI weapon input cannot confirm",!click(1,true));
            furnace(2).setItem(1,new ItemStack(Items.COAL));insert(2,"gravedigger_shovel");
            check("hand insertion alone does not consume",furnace(2).getItem(1).is(Items.COAL)&&furnace(2).getItem(2).isEmpty());
            check("empty hands sneak confirmed 58",click(2,true));
            furnace(3).setItem(1,new ItemStack(Items.LAVA_BUCKET));insert(3,"funeral_bell_axe");
            check("empty hands sneak confirmed 59",click(3,true));
            furnace(4).setItem(1,new ItemStack(Items.COAL));insert(4,"gravedigger_shovel");
            check("replace scenario initially confirmed",click(4,true));
            furnace(4).setItem(0,furnace(4).getItem(0).copy());
            furnace(5).setItem(1,new ItemStack(Items.COAL));insert(5,"funeral_bell_axe");
            check("full-output scenario initially confirmed",click(5,true));
            furnace(5).setItem(2,new ItemStack(Items.IRON_NUGGET,63));
            var renamed=worn("funeral_bell_axe");renamed.setHoverName(net.minecraft.network.chat.Component.literal("Keep"));
            hand(renamed);check("named tool does not move from hand",!click(6,false)&&player.getMainHandItem()==renamed&&furnace(6).getItem(0).isEmpty());
            var enhanced=worn("gravedigger_shovel");enhanced.enchant(Enchantments.UNBREAKING,1);
            hand(enhanced);check("enchanted tool stays with player",!click(6,false)&&player.getMainHandItem()==enhanced);
            var special=worn("gravedigger_shovel");special.getOrCreateTag().putInt("RiftstrataUpgrade",1);
            hand(special);check("upgrade metadata protected",!click(6,false)&&player.getMainHandItem()==special);
            var threshold=worn("gravedigger_shovel");threshold.setDamageValue(threshold.getMaxDamage()-((threshold.getMaxDamage()+3)/4));
            hand(threshold);check("at or above quarter durability protected",!click(6,false)&&player.getMainHandItem()==threshold);
            furnace(7).setItem(1,new ItemStack(Items.COAL));insert(7,"funeral_bell_axe");
            start=world.getGameTime();phase=1;
        }catch(Throwable x){fail(x);}
    }
    private void recipeChecks(){
        String[] input={"rusted_iron_parts","scrap_copper_parts","armor_piercing_arrow","ringing_arrow"};
        Item[] output={Items.IRON_NUGGET,Items.COPPER_INGOT,Items.IRON_NUGGET,Items.COPPER_INGOT};
        for(int i=0;i<4;i++){
            var box=new SimpleContainer(new ItemStack(item(input[i])));
            var recipe=world.getRecipeManager().getRecipeFor(RecipeType.BLASTING,box,world).orElseThrow();
            var result=recipe.assemble(box,world.registryAccess());
            check("real recipe manager #"+(54+i),result.is(output[i])&&result.getCount()==(i==0?2:1)
                &&recipe.getCookingTime()==100&&recipe.getExperience()==0);
        }
        for(var key:List.of("funeral_bell_axe","gravedigger_shovel"))
            check("no automatic recipe for "+key,world.getRecipeManager().getRecipeFor(RecipeType.BLASTING,new SimpleContainer(worn(key)),world).isEmpty());
        var slot=new SimpleContainer(new ItemStack(item("raw_venison")));
        var cooked=world.getRecipeManager().getRecipeFor(RecipeType.SMELTING,slot,world).orElseThrow().assemble(slot,world.registryAccess());
        check("in-game raw venison cooks to cooked venison",cooked.is(item("cooked_venison"))&&cooked.getCount()==1);
        var dummy=new AbstractContainerMenu(null,-1){
            @Override public ItemStack quickMoveStack(Player p,int i){return ItemStack.EMPTY;}
            @Override public boolean stillValid(Player p){return true;}
        };
        var grid=new TransientCraftingContainer(dummy,2,2);
        grid.setItem(0,cooked);grid.setItem(1,new ItemStack(Items.POTATO));grid.setItem(2,new ItemStack(Items.CARROT));grid.setItem(3,new ItemStack(Items.BOWL));
        var stew=world.getRecipeManager().getRecipeFor(RecipeType.CRAFTING,grid,world).orElseThrow().assemble(grid,world.registryAccess());
        check("actual cooked venison and native vegetables make one stew",stew.is(item("hunter_stew"))&&stew.getCount()==1);
    }
    private void cacheChecks(){
        for(String group:List.of("wild_badlands","wilderness"))for(String type:List.of("hunter","mine")){
            var tbl=world.getServer().getLootData().getLootTable(new ResourceLocation("riftstrata","chests/"+group+"/"+type));
            Item find=item(type.equals("hunter")?"raw_venison":"scrap_copper_parts");
            boolean seen=false;
            for(long i=1;i<=24;i++){
                var params=new LootParams.Builder(world).withParameter(LootContextParams.ORIGIN,Vec3.atCenterOf(origin)).create(LootContextParamSets.CHEST);
                var rows=tbl.getRandomItems(params,i).stream().filter(s->s.is(find)).toList();
                if(!rows.isEmpty()){seen=true;if(rows.size()!=1||rows.get(0).getCount()>(type.equals("hunter")?2:3))throw new AssertionError("duplicate/excess loot "+group+"/"+type);}
            }
            check("native cache modifier matched separately without duplicate "+group+"/"+type,seen);
        }
    }
    private void drop(String mob,String expected,String other,boolean fire,int max,boolean strict){
        var id=Objects.requireNonNull(ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation("riftstrata",mob)));
        var entity=(Mob)id.create(world);check("created native "+mob,entity!=null);
        Vec3 center=Vec3.atCenterOf(origin.offset(6,0,0));
        entity.moveTo(center.x,center.y,center.z,0,0);entity.setNoAi(true);world.addFreshEntity(entity);
        if(fire)entity.setSecondsOnFire(10);
        var deaths=world.getEntitiesOfClass(ItemEntity.class,new AABB(center,center).inflate(2));deaths.forEach(ItemEntity::discard);
        entity.hurt(world.damageSources().playerAttack(player),200);
        var drops=world.getEntitiesOfClass(ItemEntity.class,new AABB(center,center).inflate(2));
        int wanted=drops.stream().map(ItemEntity::getItem).filter(s->s.is(item(expected))).mapToInt(ItemStack::getCount).sum();
        int alternate=other==null?0:drops.stream().map(ItemEntity::getItem).filter(s->s.is(item(other))).mapToInt(ItemStack::getCount).sum();
        check("new drop range and mutual exclusion "+mob+"/"+expected,max==0?wanted==0:
                strict?wanted>=1&&wanted<=max&&alternate==0:(wanted>0) != (alternate>0) && wanted<=2&&alternate<=3);
        drops.forEach(ItemEntity::discard);
    }
    private void tick(TickEvent.ServerTickEvent e){
        if(phase<=0||e.phase!=TickEvent.Phase.END)return;
        if(wire!=null){Object packet;while((packet=wire.readOutbound())!=null)ReferenceCountUtil.release(packet);}
        if(world.getGameTime()-start<125)return;
        try{
            if(phase==2){
                check("no wrong post-restart consumption even after 125 ticks",
                  furnace(8).getItem(0).is(item("gravedigger_shovel"))&&furnace(8).getItem(1).is(Items.COAL)&&furnace(8).getItem(2).isEmpty());
                System.out.println("CRAFTS281_COLD_PASS "+assertions);phase=0;return;
            }
            check("real native blast furnace yields two with no leftover input",furnace(0).getItem(0).isEmpty()&&furnace(0).getItem(2).is(Items.IRON_NUGGET)&&furnace(0).getItem(2).getCount()==2);
            check("unowned input and fuel not consumed",furnace(1).getItem(0).is(item("gravedigger_shovel"))&&furnace(1).getItem(1).is(Items.COAL)&&furnace(1).getItem(2).isEmpty());
            check("58 consumed one tool/fuel and produced four",furnace(2).getItem(0).isEmpty()&&furnace(2).getItem(1).isEmpty()&&furnace(2).getItem(2).getCount()==4);
            check("59 produced six and returned lava container",furnace(3).getItem(0).isEmpty()&&furnace(3).getItem(1).is(Items.BUCKET)&&furnace(3).getItem(2).getCount()==6);
            check("same value replacement cancels without fuel or output",!furnace(4).getItem(0).isEmpty()&&furnace(4).getItem(1).is(Items.COAL)&&furnace(4).getItem(2).isEmpty());
            check("full output preserved fuel and weapon",!furnace(5).getItem(0).isEmpty()&&furnace(5).getItem(1).is(Items.COAL)&&furnace(5).getItem(2).getCount()==63);
            check("manual insertion without confirmation never cooks",!furnace(7).getItem(0).isEmpty()&&furnace(7).getItem(1).is(Items.COAL)&&furnace(7).getItem(2).isEmpty());
            furnace(8).setItem(1,new ItemStack(Items.COAL));insert(8,"gravedigger_shovel");
            check("confirmed fixture prepared for sudden cold boundary before cook",click(8,true));
            System.out.println("CRAFTS281_WARM_PASS "+assertions);phase=0;
        }catch(Throwable x){fail(x);}
    }
    private void fail(Throwable x){phase=0;x.printStackTrace();System.out.println("CRAFTS281_FAIL "+assertions+" "+x);}
}
