package dev.riftstrata.world.crafts5;

import dev.riftstrata.Riftstrata;
import dev.riftstrata.world.wildweapons.WildDispensers;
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
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** A single registration entry for #285. No separate UI or vanilla registrations. */
public final class RedstoneCrafts {
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, Riftstrata.ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, Riftstrata.ID);

    public static final RegistryObject<Block> BLOOD = block("blood_moon_sensor", () -> CircuitBlock.bloodMoon(
        BlockBehaviour.Properties.copy(Blocks.DAYLIGHT_DETECTOR).noOcclusion()));
    public static final RegistryObject<Block> ANOMALY = block("anomaly_detector", () -> CircuitBlock.anomaly(
        BlockBehaviour.Properties.copy(Blocks.COPPER_BLOCK)));
    public static final RegistryObject<Block> STARLIGHT = block("starlight_lamp", () -> new StarlightLamp(
        BlockBehaviour.Properties.copy(Blocks.REDSTONE_LAMP).lightLevel(s -> s.getValue(StarlightLamp.LEVEL))));
    public static final RegistryObject<Block> BELL = block("spirit_bell", () -> new SpiritBellBlock(
        BlockBehaviour.Properties.copy(Blocks.COPPER_BLOCK).noOcclusion()));
    public static final RegistryObject<Block> RIFT = block("rift_sensor", () -> CircuitBlock.rift(
        BlockBehaviour.Properties.copy(Blocks.CHISELED_DEEPSLATE)));
    public static final RegistryObject<Block> BEACON = block("miner_beacon_lamp", () ->
        new LanternBlock(BlockBehaviour.Properties.copy(Blocks.LANTERN).lightLevel(s -> 14)));

    private RedstoneCrafts() {}
    private static RegistryObject<Block> block(String id, Supplier<Block> factory) {
        var block = BLOCKS.register(id, factory);
        ITEMS.register(id, () -> new BlockItem(block.get(), new Item.Properties()) {
            @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
                lines.add(Component.translatable("tooltip.riftstrata." + id));
            }
        });
        return block;
    }
    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener(RedstoneCrafts::setup);
        modBus.addListener(RedstoneCrafts::creative);
    }
    private static void setup(FMLCommonSetupEvent e) { e.enqueueWork(WildDispensers::register); }
    private static void creative(BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey() == CreativeModeTabs.REDSTONE_BLOCKS) {
            for (var block : List.of(BLOOD, ANOMALY, STARLIGHT, BELL, RIFT)) e.accept(block.get());
        } else if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) e.accept(BEACON.get());
    }
}
