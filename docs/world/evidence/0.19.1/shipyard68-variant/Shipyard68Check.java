package dev.riftstrata.world.farrift;

import java.io.File;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

public final class Shipyard68Check {
    public static void main(String[] args)throws Exception{
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        CompoundTag old=NbtIo.readCompressed(new File(args[0])), variant=NbtIo.readCompressed(new File(args[1]));
        expect(LostShipyardStructure.authoredFootprint(old));
        expect(!LostShipyardStructure.authoredFootprint(old,true));
        expect(LostShipyardStructure.authoredFootprint(variant,true));
        expect(!LostShipyardStructure.authoredFootprint(variant));
        var broken=variant.copy();
        var list=broken.getList("blocks",Tag.TAG_COMPOUND);
        list.set(0,list.getCompound(1).copy());
        expect(!LostShipyardStructure.authoredFootprint(broken,true));
        broken=variant.copy();
        for(Tag t:broken.getList("blocks",Tag.TAG_COMPOUND)){
            var block=(CompoundTag)t;
            if(block.contains("nbt")) block.getCompound("nbt").putString("LootTable","minecraft:empty");
        }
        expect(!LostShipyardStructure.authoredFootprint(broken,true));
        System.out.println("SHIPYARD68_MAPPED_NBT_PASS both_selected=2 mismatched_or_tampered_rejected=4");
    }
    private static void expect(boolean result){if(!result)throw new AssertionError();}
}
