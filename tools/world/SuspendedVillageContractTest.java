package dev.riftstrata.world.farrift;

import java.io.File;
import java.util.Arrays;
import java.util.HashSet;
import java.util.function.BiFunction;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;

/** Standalone mapped JVM fixture: no Forge server, world, chunks or seeded terrain. */
public final class SuspendedVillageContractTest {
    public static void main(String[] args) throws Exception {
        SharedConstants.tryDetectVersion(); Bootstrap.bootStrap();
        var n=NbtIo.readCompressed(new File(args[0]));
        var layout=SuspendedVillageStructure.authoredBlocks(n).orElseThrow();
        if(layout.size()!=669)throw new AssertionError("template count");
        // The production guard receives this engine-roundtripped representation,
        // not the compressed authored NBT directly.
        var nativeTemplate=new net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate();
        nativeTemplate.load(net.minecraft.core.registries.BuiltInRegistries.BLOCK.asLookup(),n);
        var roundTrip=nativeTemplate.save(new net.minecraft.nbt.CompoundTag());
        if(!SuspendedVillageStructure.authoredBlocks(roundTrip).orElseThrow().equals(layout))
            throw new AssertionError("vanilla round-trip altered canonical placement");
        rejectEngineProperty(roundTrip,"minecraft:dark_oak_fence","waterlogged","true");
        rejectEngineProperty(roundTrip,"minecraft:dark_oak_fence","north","true");
        rejectEngineProperty(roundTrip,"minecraft:stripped_spruce_log","axis","x");
        var bad=n.copy();
        var first=bad.getList("blocks",10).getCompound(0);
        first.putInt("state",-1);
        if(SuspendedVillageStructure.authoredBlocks(bad).isPresent())throw new AssertionError("bad state index");
        bad=n.copy();
        var blocks=bad.getList("blocks",10);
        boolean altered=false;
        for(int i=0;i<blocks.size();i++)if(blocks.getCompound(i).contains("nbt")) {
            blocks.getCompound(i).getCompound("nbt").putString("LootTable","minecraft:chests/shipwreck_map");
            altered=true; break;
        }
        if(!altered || SuspendedVillageStructure.authoredBlocks(bad).isPresent())throw new AssertionError("altered reward");
        int count=0;
        var origin=new BlockPos(7,60,11);
        for(var r:Rotation.values()) {
            var exterior=new HashSet<BlockPos>();
            for(int x=7;x<=8;x++)for(int z:new int[]{-2,-1,19,20})
                exterior.add(CollapsedPalaceStructure.world(origin,r,x,0,z));
            var missing=CollapsedPalaceStructure.world(origin,r,8,0,9);
            var blocked=CollapsedPalaceStructure.world(origin,r,7,1,0);
            var approach=CollapsedPalaceStructure.world(origin,r,8,0,20);
            for(int variant=0;variant<4;variant++) {
                final int kind=variant;
                BiFunction<Integer,Integer,NoiseColumn> fixture=(x,z)->{
                    var cell=new BlockPos(x,60,z);
                    var s=new BlockState[20];
                    Arrays.fill(s,Blocks.AIR.defaultBlockState());
                    s[9]=Blocks.END_STONE.defaultBlockState();
                    if(exterior.contains(cell))s[10]=Blocks.END_STONE.defaultBlockState();
                    if(kind==1&&cell.equals(missing))s[9]=Blocks.AIR.defaultBlockState();
                    if(kind==2&&x==blocked.getX()&&z==blocked.getZ())s[11]=Blocks.SMOOTH_BASALT.defaultBlockState();
                    if(kind==3&&cell.equals(approach))s[10]=Blocks.AIR.defaultBlockState();
                    return new NoiseColumn(50,s);
                };
                if(SuspendedVillageStructure.terrain(origin,r,layout,fixture)!=(variant==0))
                    throw new AssertionError(r+" "+variant);
                count++;
            }
        }
        System.out.println("PASS "+count+" mapped terrain cases; 669 exact authored NBT cells; corrupt index and changed loot rejected");
    }

    private static void rejectEngineProperty(net.minecraft.nbt.CompoundTag engine,String block,String key,String bad) {
        var changed=engine.copy();
        var palette=changed.getList("palette",10);
        boolean found=false;
        for(int i=0;i<palette.size();i++) {
            var entry=palette.getCompound(i);
            if(!entry.getString("Name").equals(block))continue;
            var properties=entry.getCompound("Properties");
            if(!properties.contains(key,8)||properties.getString(key).equals(bad))
                throw new AssertionError("unproven native property baseline: "+key);
            properties.putString(key,bad);
            found=true;
        }
        if(!found||SuspendedVillageStructure.authoredBlocks(changed).isPresent())
            throw new AssertionError("changed authored default must reject: "+block+" "+key);
    }
}
