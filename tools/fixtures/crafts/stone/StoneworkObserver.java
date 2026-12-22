package privateqa.stonework;

import java.util.List;
import java.util.Objects;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.DirectionalPlaceContext;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.block.state.properties.StairsShape;
import net.minecraft.world.level.block.state.properties.WallSide;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

@Mod("riftcraftsstoneqa")
public final class StoneworkObserver {
    private static final String[] FAMILIES={"frost_rock","corruption_rock","crimson_rock","abyss_rock"};
    private static final String[][] INGREDIENTS={
        {"stone","stone","stone","stone","ice","ice","snow_block","snow_block"},
        {"deepslate","deepslate","deepslate","deepslate","deepslate","deepslate","rotten_flesh","riftstrata:shadow_scale"},
        {"red_terracotta","red_terracotta","red_terracotta","red_terracotta","deepslate","deepslate","deepslate","redstone"},
        {"deepslate","deepslate","deepslate","deepslate","prismarine","prismarine","riftstrata:rock_shell_fragment","riftstrata:rock_shell_fragment"},
    };
    private static int count;
    public StoneworkObserver() { MinecraftForge.EVENT_BUS.register(StoneworkObserver.class); }
    private static void check(boolean test,String detail) {
        if(!test)throw new AssertionError(detail);
        System.out.println("CRAFTS3_NATIVE_ASSERT "+(++count)+" "+detail);
    }
    private static Block block(String path) {
        return Objects.requireNonNull(ForgeRegistries.BLOCKS.getValue(new ResourceLocation("riftstrata",path)));
    }
    private static ItemStack item(String path) {
        return new ItemStack(Objects.requireNonNull(ForgeRegistries.ITEMS.getValue(new ResourceLocation(path))));
    }
    private static ResourceLocation recipeId(int number,String id) {
        return new ResourceLocation("riftstrata","crafts/stonework/%03d_%s".formatted(number,id));
    }
    private static void recipes(ServerLevel w,int i) {
        String base=FAMILIES[i], smooth="polished_"+base;
        var menu=new AbstractContainerMenu(null,0) {
            public ItemStack quickMoveStack(Player p,int id) {return ItemStack.EMPTY;}
            public boolean stillValid(Player p) {return true;}
        };
        var grid=new TransientCraftingContainer(menu,3,3);
        for (int k=0;k<8;k++)grid.setItem(7-k,item(INGREDIENTS[i][k]));
        @SuppressWarnings("unchecked") var r=(Recipe<TransientCraftingContainer>)w.getRecipeManager().byKey(recipeId(42+i,base)).orElseThrow();
        var created=r.assemble(grid,w.registryAccess());
        check(r.matches(grid,w)&&created.is(block(base).asItem())&&created.getCount()==8,"28 gate workbench true "+base);
        grid.setItem(3,ItemStack.EMPTY);
        check(!r.matches(grid,w),"short input denied "+base);
        var input=new SimpleContainer(new ItemStack(block(base)));
        var smelt=(net.minecraft.world.item.crafting.SmeltingRecipe)w.getRecipeManager().byKey(recipeId(50+i,smooth)).orElseThrow();
        var output=smelt.assemble(input,w.registryAccess());
        check(smelt.matches(input,w)&&smelt.getCookingTime()==200&&output.is(block(smooth).asItem())&&output.getCount()==1,"native smelt 200 "+base);
        String[] products={base+"_bricks",base+"_brick_stairs",base+"_brick_slab",base+"_brick_wall","chiseled_"+base};
        for(int k=0;k<products.length;k++){
            var cut=(net.minecraft.world.item.crafting.StonecutterRecipe)w.getRecipeManager().byKey(recipeId(88+i*5+k,products[k])).orElseThrow();
            var material=new SimpleContainer(new ItemStack(block(k==4?smooth:base)));
            var invalid=new SimpleContainer(new ItemStack(block(k==4?base:smooth)));
            output=cut.assemble(material,w.registryAccess());
            check(cut.matches(material,w)&&!cut.matches(invalid,w)&&output.is(block(products[k]).asItem())&&output.getCount()==(k==2?2:1),
                  "native stonecutter exact and rejects wrong finish "+products[k]);
        }
    }
    private static void physical(ServerLevel w, BlockPos pad, int i) {
        String b=FAMILIES[i];
        var slab=(SlabBlock)block(b+"_brick_slab");
        var stairs=(StairBlock)block(b+"_brick_stairs");
        var wall=(WallBlock)block(b+"_brick_wall");
        for(int x=0;x<=6;x++)for(int z=0;z<=4;z++) {
            w.setBlockAndUpdate(pad.offset(x,-1,z),Blocks.STONE.defaultBlockState());
            w.setBlockAndUpdate(pad.offset(x,0,z),Blocks.AIR.defaultBlockState());
            w.setBlockAndUpdate(pad.offset(x,1,z),Blocks.AIR.defaultBlockState());
        }
        var pos=pad.offset(1,0,1);
        w.setBlockAndUpdate(pos,Blocks.WATER.defaultBlockState());
        var slabContext=new DirectionalPlaceContext(w,pos,Direction.DOWN,new ItemStack(slab),Direction.UP);
        var single=slab.getStateForPlacement(slabContext);
        check(single.getValue(SlabBlock.WATERLOGGED),"native slab retained water "+b);
        w.setBlockAndUpdate(pos,single);
        check(w.getFluidState(pos).getType()==Fluids.WATER,"native slab fluid state "+b);
        var doubled=slab.getStateForPlacement(slabContext);
        check(doubled.getValue(SlabBlock.TYPE)==SlabType.DOUBLE&&!doubled.getValue(SlabBlock.WATERLOGGED),"native slab doubles and clears water "+b);
        w.setBlockAndUpdate(pos,doubled);
        var drops=doubled.getDrops(new LootParams.Builder(w).withParameter(LootContextParams.ORIGIN,Vec3.atCenterOf(pos))
                .withParameter(LootContextParams.TOOL,new ItemStack(Items.DIAMOND_PICKAXE)));
        check(drops.stream().mapToInt(ItemStack::getCount).sum()==2&&drops.stream().allMatch(s->s.is(slab.asItem())),"double slab exact 2 drops "+b);
        var stairPos=pad.offset(3,0,1);
        w.setBlockAndUpdate(stairPos,stairs.defaultBlockState().setValue(StairBlock.FACING,Direction.EAST));
        w.setBlockAndUpdate(stairPos.east(),stairs.defaultBlockState().setValue(StairBlock.FACING,Direction.NORTH));
        check(w.getBlockState(stairPos).getValue(StairBlock.SHAPE)==StairsShape.OUTER_LEFT,"native outer turn "+b);
        w.setBlockAndUpdate(stairPos.east(),Blocks.AIR.defaultBlockState());
        w.setBlockAndUpdate(stairPos.west(),stairs.defaultBlockState().setValue(StairBlock.FACING,Direction.NORTH));
        check(w.getBlockState(stairPos).getValue(StairBlock.SHAPE)==StairsShape.INNER_LEFT,"native inner turn "+b);
        var wallPos=pad.offset(5,0,3);
        w.setBlockAndUpdate(wallPos,wall.defaultBlockState());
        w.setBlockAndUpdate(wallPos.east(),wall.defaultBlockState());
        check(w.getBlockState(wallPos).getValue(BlockStateProperties.EAST_WALL)!=WallSide.NONE,"native wall tag and join "+b);
        var raw=block(b).defaultBlockState();
        check(raw.requiresCorrectToolForDrops()&&raw.is(BlockTags.MINEABLE_WITH_PICKAXE),"native pickaxe tag "+b);
        check(raw.getDrops(new LootParams.Builder(w).withParameter(LootContextParams.ORIGIN,Vec3.atCenterOf(pos))
                .withParameter(LootContextParams.TOOL,new ItemStack(Items.DIAMOND_PICKAXE))).stream()
                .anyMatch(s->s.is(raw.getBlock().asItem())&&s.getCount()==1),"native rock loot exactly one "+b);
        for(Block candidate:List.of(block(b),slab,stairs,wall)) {
            boolean active=net.minecraft.core.cauldron.CauldronInteraction.WATER.containsKey(candidate.asItem());
            check(!active,"stone does not enter cauldron wash "+candidate);
        }
    }
    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        if(!Boolean.getBoolean("riftstrata.crafts3.qa"))return;
        event.getDispatcher().register(Commands.literal("riftcrafts3probe").requires(c->c.hasPermission(4)).executes(ctx->{
            var w=ctx.getSource().getLevel();
            if(!w.getServer().getWorldPath(LevelResource.ROOT).normalize().getFileName().toString().contains("Synthetic"))throw new IllegalStateException("Explicit private Synthetic world required");
            BlockPos origin=BlockPos.containing(ctx.getSource().getPosition());
            if(origin.getY()<250||origin.getY()>315)throw new IllegalArgumentException("Only isolated sky pads allowed");
            count=0;
            try {
                for(int i=0;i<4;i++){ recipes(w,i);physical(w,origin.offset(i*8,0,0),i); }
                System.out.println("CRAFTS3_NATIVE_PASS "+count);
            } catch(Throwable error) {
                error.printStackTrace();
                System.out.println("CRAFTS3_NATIVE_FAIL "+error);
                return 0;
            }
            return 1;
        }));
    }
}
