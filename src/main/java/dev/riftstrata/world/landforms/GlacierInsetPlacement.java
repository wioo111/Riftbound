package dev.riftstrata.world.landforms;

import com.mojang.serialization.Codec;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegisterEvent;

/** One central Glacier position per original square draw: no extra RNG, searches, or writes. */
@Mod.EventBusSubscriber(modid = "riftstrata", bus = Mod.EventBusSubscriber.Bus.MOD)
public final class GlacierInsetPlacement extends PlacementModifier {
    private static final GlacierInsetPlacement INSTANCE = new GlacierInsetPlacement();
    private static final Codec<GlacierInsetPlacement> CODEC = Codec.unit(INSTANCE);
    private static final PlacementModifierType<GlacierInsetPlacement> TYPE = () -> CODEC;
    private static final ResourceLocation ID = new ResourceLocation("riftstrata", "glacier_inset");

    private GlacierInsetPlacement() {}

    @SubscribeEvent
    public static void registerType(RegisterEvent event) {
        event.register(Registries.PLACEMENT_MODIFIER_TYPE, ID, () -> TYPE);
    }

    static int reserve(int rawX, int rawZ) {
        if ((rawX == 7 || rawX == 8) && rawZ >= 5 && rawZ <= 10)
            return (rawX - 7) * 6 + rawZ - 5;
        int preserved = rawX < 7 ? 0 : rawX > 8 ? 12 : (rawX - 7) * 6 + Math.min(6, Math.max(0, rawZ - 5));
        return (16 * rawX + rawZ - preserved) % 12;
    }

    @Override
    public Stream<BlockPos> getPositions(PlacementContext context, RandomSource random, BlockPos anchor) {
        // Identical to vanilla InSquarePlacement: exactly two nextInt(16) calls.
        int slot = reserve(random.nextInt(16), random.nextInt(16));
        // Only biome decoration supplies a chart-aligned anchor. Reject other origins
        // rather than rounding an arbitrary foreign point into a different chunk.
        if ((anchor.getX() & 15) != 0 || (anchor.getZ() & 15) != 0) return Stream.empty();
        return Stream.of(anchor.offset(7 + slot / 6, 0, 5 + slot % 6));
    }

    @Override public PlacementModifierType<?> type() { return TYPE; }
}
