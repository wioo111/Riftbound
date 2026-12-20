package dev.riftstrata.world.dungeon;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import java.util.function.IntPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pools.JigsawPlacement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/** One vanilla root placed only on a supported, fully submerged candidate seabed. */
public final class SunkenPalaceStructure extends Structure {
    private static final Codec<SunkenPalaceStructure> CODEC = RecordCodecBuilder.create(i -> i.group(
        settingsCodec(i), StructureTemplatePool.CODEC.fieldOf("start_pool").forGetter(s -> s.startPool)
    ).apply(i, SunkenPalaceStructure::new));
    private static final DeferredRegister<StructureType<?>> TYPES =
        DeferredRegister.create(Registries.STRUCTURE_TYPE, "riftstrata");
    private static final RegistryObject<StructureType<SunkenPalaceStructure>> TYPE =
        TYPES.register("sunken_palace", () -> () -> CODEC);
    private final Holder<StructureTemplatePool> startPool;

    private SunkenPalaceStructure(StructureSettings settings, Holder<StructureTemplatePool> startPool) {
        super(settings);
        this.startPool=startPool;
    }

    public static void register(IEventBus bus) { TYPES.register(bus); }
    @Override public StructureType<?> type() { return TYPE.get(); }

    static boolean pressure(int bottom,int roof,IntPredicate water) {
        for(int y=bottom;y<=roof;y++) if(!water.test(y)) return false;
        return true;
    }

    static boolean lowerInterior(BlockState state) {
        return state.is(Blocks.STONE) || state.is(Blocks.WATER);
    }

    static boolean adjacentWetLanes(IntPredicate wetLane) {
        boolean previous=false;
        for(int index=0;index<3;index++) {
            boolean clear=wetLane.test(index);
            if(previous && clear) return true;
            previous=clear;
        }
        return false;
    }

    @Override protected Optional<GenerationStub> findGenerationPoint(GenerationContext c) {
        var start=new BlockPos(c.chunkPos().getMiddleBlockX(),-1,c.chunkPos().getMiddleBlockZ());
        // Depth one includes its connector-free root on Forge 1.20.1.
        var result=JigsawPlacement.addPieces(c,startPool,Optional.empty(),1,start,false,
            Optional.of(Heightmap.Types.OCEAN_FLOOR_WG),28);
        if(result.isEmpty()) return Optional.empty();
        var stub=result.get();
        var builder=stub.getPiecesBuilder();
        var pieces=builder.build().pieces();
        if(pieces.size()!=1 || !(pieces.get(0) instanceof PoolElementStructurePiece root)) return Optional.empty();
        // This only reserves possible competing XZ envelopes; never asks for their chunks.
        if (PalaceOceanReservations.blocksPalace(c,root.getBoundingBox(),root.getPosition(),root.getRotation())) return Optional.empty();
        int floor=root.getPosition().getY(), sea=c.chunkGenerator().getSeaLevel();
        if(floor < c.heightAccessor().getMinBuildHeight()+4 || floor+14>=sea) return Optional.empty();
        // Sample every fixed support/roof column; reject cave air, ridges/floors too high or any dry breach.
        for(int x:new int[]{3,9,15}) for(int z:new int[]{3,11,19}) {
            var column=column(c,root,x,z);
            var mud=column.getBlock(floor-1);
            var at=column.getBlock(floor);
            if(mud.isAir() || !mud.getFluidState().isEmpty() || at.isAir()
                    // Only the two lower cells inside the authored interior may contain vanilla seabed stone.
                    || !pressure(floor+2,floor+3,y->lowerInterior(column.getBlock(y)))
                    || !pressure(floor+4,floor+12,y->wet(column,y))) return Optional.empty();
        }
        // The active raised front also provides the way out; both variant fronts keep
        // two adjacent wet lanes. The rear remains sealed, but its reservation is unchanged.
        if(!mouth(c,root,PalaceOceanReservations.FRONT_A,PalaceOceanReservations.FRONT_NEAR,PalaceOceanReservations.FRONT_FAR,floor)
                || !mouth(c,root,PalaceOceanReservations.FRONT_B,PalaceOceanReservations.FRONT_NEAR,PalaceOceanReservations.FRONT_FAR,floor)) return Optional.empty();
        return Optional.of(new GenerationStub(stub.position(),Either.right(builder)));
    }

    private static boolean mouth(GenerationContext c,PoolElementStructurePiece root,int x,int a,int b,int y) {
        return adjacentWetLanes(index->{
            int lane=x-1+index;
            var near=column(c,root,lane,a);
            var far=column(c,root,lane,b);
            return pressure(y+3,y+5,h->wet(near,h) && wet(far,h));
        });
    }

    private static boolean wet(NoiseColumn column,int y) {
        return column.getBlock(y).getFluidState().is(FluidTags.WATER);
    }

    private static NoiseColumn column(GenerationContext c,PoolElementStructurePiece root,int x,int z) {
        BlockPos p=root.getPosition().offset(StructureTemplate.transform(
            new BlockPos(x,0,z),Mirror.NONE,root.getRotation(),BlockPos.ZERO));
        return c.chunkGenerator().getBaseColumn(p.getX(),p.getZ(),c.heightAccessor(),c.randomState());
    }
}
