package dev.riftstrata.world.crafts;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class CraftStonework {
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, "riftstrata");
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, "riftstrata");
    private static final List<RegistryObject<Item>> BUILDING = new ArrayList<>();

    static {
        family("frost_rock", Blocks.PACKED_ICE, Blocks.STONE);
        family("corruption_rock", Blocks.DEEPSLATE, Blocks.DEEPSLATE);
        family("crimson_rock", Blocks.RED_TERRACOTTA, Blocks.RED_TERRACOTTA);
        family("abyss_rock", Blocks.PRISMARINE, Blocks.PRISMARINE);
    }

    private CraftStonework() {}

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        bus.addListener(CraftStonework::creative);
    }

    private static void creative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.BUILDING_BLOCKS) {
            for (RegistryObject<Item> item : BUILDING) event.accept(item.get());
        }
    }

    private static BlockBehaviour.Properties properties(Block source) {
        return BlockBehaviour.Properties.copy(source).requiresCorrectToolForDrops();
    }

    private static void family(String base, Block raw, Block finished) {
        // Use packed ice's sound without inheriting its slippery surface or other ice behavior.
        add(base, () -> new Block(properties(finished).sound(raw.defaultBlockState().getSoundType())), base + ".source");
        add("polished_" + base, () -> new Block(properties(finished)), "polished");
        RegistryObject<Block> bricks = add(base + "_bricks", () -> new Block(properties(finished)), "finished");
        add(base + "_brick_stairs", () -> new StairBlock(() -> bricks.get().defaultBlockState(), properties(finished)), "finished");
        add(base + "_brick_slab", () -> new SlabBlock(properties(finished)), "finished");
        add(base + "_brick_wall", () -> new WallBlock(properties(finished)), "finished");
        add("chiseled_" + base, () -> new Block(properties(finished)), "finished");
    }

    private static RegistryObject<Block> add(String name, Supplier<? extends Block> factory, String hint) {
        RegistryObject<Block> block = BLOCKS.register(name, factory);
        BUILDING.add(ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()) {
            @Override
            public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
                lines.add(Component.translatable("tooltip.riftstrata.stonework." + hint).withStyle(net.minecraft.ChatFormatting.GRAY));
            }
        }));
        return block;
    }
}
