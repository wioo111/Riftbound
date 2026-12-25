package dev.riftstrata.world.ancient;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.pools.JigsawPlacement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/** Ancient survey landmark: native original host and source, structure-led local support and actual exterior. */
public final class AncientWatchtowerStructure extends Structure {
    private static final int SIDE=7, HEIGHT=13;
    private static final Codec<AncientWatchtowerStructure> CODEC=RecordCodecBuilder.create(i->i.group(
            settingsCodec(i),StructureTemplatePool.CODEC.fieldOf("start_pool").forGetter(s->s.startPool))
            .apply(i,AncientWatchtowerStructure::new));
    private static final DeferredRegister<StructureType<?>> TYPES=DeferredRegister.create(Registries.STRUCTURE_TYPE,"riftstrata");
    private static final RegistryObject<StructureType<AncientWatchtowerStructure>> TYPE=TYPES.register("ancient_watchtower",()->()->CODEC);
    private final Holder<StructureTemplatePool> startPool;
    private AncientWatchtowerStructure(StructureSettings s,Holder<StructureTemplatePool> p){super(s);startPool=p;}
    public static void register(IEventBus bus){TYPES.register(bus);}
    @Override public StructureType<?> type(){return TYPE.get();}

    public dev.riftstrata.world.reshape.AdaptiveStockSurfaceStructure.Plan nativePlan(GenerationContext c,net.minecraft.world.level.chunk.ChunkGeneratorStructureState confined){
        var kind=dev.riftstrata.world.reshape.AdaptiveSurfacePiece.Family.WATCHTOWER;
        if(!(c.chunkGenerator() instanceof NoiseBasedChunkGenerator n)||!n.stable(NoiseGeneratorSettings.OVERWORLD)
                ||startPool.value().size()!=1||startPool.unwrapKey().filter(k->k.location().toString().equals("riftstrata:ancient/watchtower")).isEmpty())
            return new dev.riftstrata.world.reshape.AdaptiveStockSurfaceStructure.Plan(dev.riftstrata.world.reshape.AdaptiveStockSurfaceStructure.Status.UNKNOWN,null,null,null);
        var result=JigsawPlacement.addPieces(c,startPool,Optional.empty(),1,
                new BlockPos(c.chunkPos().getMiddleBlockX(),-1,c.chunkPos().getMiddleBlockZ()),false,
                Optional.of(Heightmap.Types.WORLD_SURFACE_WG),16);
        return dev.riftstrata.world.reshape.AdaptiveStockSurfaceStructure.reserve(c,
                dev.riftstrata.world.reshape.AdaptiveStockSurfaceStructure.adapt(c,result,kind),confined);
    }
    @Override protected Optional<GenerationStub> findGenerationPoint(GenerationContext c){
        return dev.riftstrata.world.reshape.AdaptiveStockSurfaceStructure.stub(nativePlan(c,null));
    }
}
