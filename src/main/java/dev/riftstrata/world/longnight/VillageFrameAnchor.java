package dev.riftstrata.world.longnight;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/** Repairs only the authored village frame and two exact Badlands hunter display anchors during placement. */
public final class VillageFrameAnchor extends StructureProcessor {
    private static final VillageFrameAnchor INSTANCE = new VillageFrameAnchor();
    private static final Codec<VillageFrameAnchor> CODEC = Codec.unit(INSTANCE);
    private static final DeferredRegister<StructureProcessorType<?>> TYPES =
        DeferredRegister.create(Registries.STRUCTURE_PROCESSOR, "riftstrata");
    private static final RegistryObject<StructureProcessorType<?>> TYPE =
        TYPES.register("long_night_frame_anchor", () -> (StructureProcessorType<VillageFrameAnchor>) () -> CODEC);

    public static void register(IEventBus bus) { TYPES.register(bus); }
    public static StructureProcessor stockProcessor(){return INSTANCE;}
    private VillageFrameAnchor() {}
    @Override protected StructureProcessorType<?> getType() { return TYPE.get(); }

    @Override public StructureTemplate.StructureEntityInfo processEntity(LevelReader level, BlockPos origin,
        StructureTemplate.StructureEntityInfo original, StructureTemplate.StructureEntityInfo current,
        StructurePlaceSettings settings, StructureTemplate template) {
        var tag = current.nbt;
        boolean villageFrame = original.blockPos.equals(LongNightVillages.FRAME)
            && "minecraft:item_frame".equals(tag.getString("id"))
            && tag.contains("TileX", Tag.TAG_INT) && tag.contains("TileY", Tag.TAG_INT) && tag.contains("TileZ", Tag.TAG_INT)
            && tag.getInt("TileX") == 18 && tag.getInt("TileY") == 7 && tag.getInt("TileZ") == 15;
        if (!villageFrame && !hunterFrame(original.blockPos, tag)) return current;
        var copy = tag.copy();
        copy.putInt("TileX", current.blockPos.getX());
        copy.putInt("TileY", current.blockPos.getY());
        copy.putInt("TileZ", current.blockPos.getZ());
        return new StructureTemplate.StructureEntityInfo(current.pos, current.blockPos, copy);
    }
    private static boolean hunterFrame(BlockPos local, net.minecraft.nbt.CompoundTag tag) {
        if (!"minecraft:item_frame".equals(tag.getString("id"))
            || !tag.contains("RiftstrataHunterProp", Tag.TAG_BYTE) || tag.getByte("RiftstrataHunterProp") != 1
            || !tag.contains("TileX", Tag.TAG_INT) || !tag.contains("TileY", Tag.TAG_INT) || !tag.contains("TileZ", Tag.TAG_INT)
            || tag.getInt("TileX") != local.getX() || tag.getInt("TileY") != local.getY()
            || tag.getInt("TileZ") != local.getZ() || !tag.contains("Facing", Tag.TAG_BYTE)
            || !tag.contains("Item", Tag.TAG_COMPOUND) || tag.getBoolean("Fixed") || tag.getBoolean("Invulnerable")) return false;
        var item = tag.getCompound("Item");
        if (!item.contains("Count", Tag.TAG_BYTE) || item.getByte("Count") != 1) return false;
        if (local.equals(new BlockPos(8, 9, 15))) {
            return tag.getByte("Facing") == 3 && "minecraft:arrow".equals(item.getString("id")) && !item.contains("tag");
        }
        if (local.equals(new BlockPos(8, 9, 9))) {
            return tag.getByte("Facing") == 2 && "minecraft:shield".equals(item.getString("id"))
                && item.contains("tag", Tag.TAG_COMPOUND)
                && item.getCompound("tag").contains("Damage", Tag.TAG_INT)
                && item.getCompound("tag").getInt("Damage") == 335;
        }
        return false;
    }
}
