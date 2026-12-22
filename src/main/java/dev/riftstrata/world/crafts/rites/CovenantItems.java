package dev.riftstrata.world.crafts.rites;

import dev.riftstrata.HintedItem;
import dev.riftstrata.Riftstrata;
import dev.riftstrata.world.wildweapons.WildBottle;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.cauldron.CauldronInteraction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Single registration entry for the #287 work line. */
public final class CovenantItems {
    private static final DeferredRegister<Block> WARD_BLOCKS=DeferredRegister.create(ForgeRegistries.BLOCKS,Riftstrata.ID);
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(ForgeRegistries.ITEMS,Riftstrata.ID);
    public static final RegistryObject<Block> WARD_BLOCK=WARD_BLOCKS.register("ward_candle",
            ()->new WardCandle(BlockBehaviour.Properties.copy(Blocks.CANDLE)
                    .lightLevel(s->s.getValue(net.minecraft.world.level.block.CandleBlock.LIT)
                        ?3*s.getValue(net.minecraft.world.level.block.CandleBlock.CANDLES):0)));
    public static final RegistryObject<Item> WARD_CANDLE=ITEMS.register("ward_candle",
            ()->new BlockItem(WARD_BLOCK.get(),new Item.Properties()){
                @Override public void appendHoverText(ItemStack s,Level l,List<Component> lines,TooltipFlag f){
                    lines.add(Component.translatable("item.riftstrata.ward_candle.hint"));
                }
            });
    public static final RegistryObject<Item> FROST_BOTTLE=ITEMS.register("frost_bottle",FrostBottle::new);
    private CovenantItems(){}
    public static void register(IEventBus bus){
         WARD_BLOCKS.register(bus);ITEMS.register(bus);
        CraftsDraughts.register(bus);SoulFireRites.register();WardCandle.register();
        bus.addListener(CovenantItems::setup);
        bus.addListener(CovenantItems::creative);
    }
    public static boolean wardNearby(ServerLevel level,BlockPos at){return WardCandle.nearby(level,at);}
    private static void creative(BuildCreativeModeTabContentsEvent e){
        if(e.getTabKey()==CreativeModeTabs.TOOLS_AND_UTILITIES)e.accept(FROST_BOTTLE.get());
        if(e.getTabKey()==CreativeModeTabs.FUNCTIONAL_BLOCKS)e.accept(WARD_CANDLE.get());
    }
    private static void setup(FMLCommonSetupEvent e){
        e.enqueueWork(()->{
            addWater(item("corruption_rock"),Items.DEEPSLATE);
            addWater(item("crimson_rock"),Items.RED_TERRACOTTA);
            addWater(item("rusted_iron_parts"),Items.IRON_NUGGET);
            CauldronInteraction.POWDER_SNOW.putIfAbsent(Items.GLASS_BOTTLE,(s,l,p,player,h,in)->
                    process(s,l,p,player,h,in,FROST_BOTTLE.get(),true));
        });
    }
    private static Item item(String id){return ForgeRegistries.ITEMS.getValue(new ResourceLocation(Riftstrata.ID,id));}
    private static void addWater(Item in,Item result){
        if(in!=null&&in!=Items.AIR)CauldronInteraction.WATER.putIfAbsent(in,(s,l,p,player,h,stack)->
                process(s,l,p,player,h,stack,result,false));
    }
    private static InteractionResult process(BlockState s,Level l,BlockPos pos,Player p,InteractionHand hand,
                                             ItemStack input,Item output,boolean snow){
        if(!s.is(snow?Blocks.POWDER_SNOW_CAULDRON:Blocks.WATER_CAULDRON)
                ||!s.hasProperty(LayeredCauldronBlock.LEVEL)||s.getValue(LayeredCauldronBlock.LEVEL)<1
                ||input.isEmpty()||p.isSpectator())return InteractionResult.PASS;
        if(l instanceof ServerLevel){
            if(l.getBlockState(pos)!=s||p.getItemInHand(hand)!=input)return InteractionResult.FAIL;
            var result=new ItemStack(output);
            LayeredCauldronBlock.lowerFillLevel(s,l,pos);
            if(!p.getAbilities().instabuild){
                input.shrink(1);
                if(input.isEmpty())p.setItemInHand(hand,result);else p.getInventory().placeItemBackInInventory(result);
            }else if(!p.getInventory().contains(result))p.getInventory().placeItemBackInInventory(result);
            l.playSound(null,pos,SoundEvents.BOTTLE_FILL,SoundSource.BLOCKS,.75f,snow?1.3f:.95f);
        }
        return InteractionResult.sidedSuccess(l.isClientSide());
    }
    private static final class FrostBottle extends HintedItem {
        FrostBottle(){super(new Item.Properties().stacksTo(16));}
        @Override public InteractionResultHolder<ItemStack> use(Level l,Player p,InteractionHand hand){
            var stack=p.getItemInHand(hand);
            if(!l.isClientSide()&&(!WildBottle.throwFrom(l,p,stack,1.15f)))return InteractionResultHolder.fail(stack);
            return InteractionResultHolder.sidedSuccess(stack,l.isClientSide());
        }
    }
}
