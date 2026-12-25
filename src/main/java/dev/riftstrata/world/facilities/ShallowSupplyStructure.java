package dev.riftstrata.world.facilities;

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

/** A shallow safety utility, separate from the deep trench and palace treasure routes. */
public final class ShallowSupplyStructure extends Structure {
    private static final Codec<ShallowSupplyStructure> CODEC=RecordCodecBuilder.create(i->i.group(
        settingsCodec(i),StructureTemplatePool.CODEC.fieldOf("start_pool").forGetter(s->s.pool)
    ).apply(i,ShallowSupplyStructure::new));
    private static final DeferredRegister<StructureType<?>> TYPES=DeferredRegister.create(Registries.STRUCTURE_TYPE,"riftstrata");
    private static final RegistryObject<StructureType<ShallowSupplyStructure>> TYPE=
        TYPES.register("shallow_supply",()->()->CODEC);
    private final Holder<StructureTemplatePool> pool;
    private ShallowSupplyStructure(StructureSettings settings,Holder<StructureTemplatePool> pool){
        super(settings);this.pool=pool;
    }
    public static void register(IEventBus bus){TYPES.register(bus);}
    @Override public StructureType<?> type(){return TYPE.get();}

    static boolean shallow(int depth){return depth>=11 && depth<=17;}
    static boolean continuous(int floor,int sea,IntPredicate water){
        if(!shallow(sea-floor))return false;
        for(int y=floor+1;y<sea;y++) if(!water.test(y))return false;
        return true;
    }
    @Override protected Optional<GenerationStub> findGenerationPoint(GenerationContext c) {
        var plan=nativePlan(c,null);
        if(plan.verdict()!=dev.riftstrata.world.reshape.NativeStructureProtection.Verdict.CLEAR||plan.pieces().isEmpty())return Optional.empty();
        return Optional.of(new GenerationStub(plan.point(),builder->plan.pieces().forEach(builder::addPiece)));
    }
    public dev.riftstrata.world.abyss.MarineAdaptivePiece.Plan nativePlan(GenerationContext c,net.minecraft.world.level.chunk.ChunkGeneratorStructureState confined){
        return FacilityAdaptiveAdmission.plan(c,pool,dev.riftstrata.world.abyss.MarineAdaptivePiece.Role.SUPPLY,confined);
    }

    private static boolean port(GenerationContext c,PoolElementStructurePiece root,int nearZ,int farZ,int y,int sea){
        for(int x=4;x<=5;x++){
            var near=column(c,root,x,nearZ);
            var far=column(c,root,x,farZ);
            for(int h=1;h<=3;h++)if(!wet(near,y+h)||!wet(far,y+h))return false;
            if(!far.getBlock(sea).isAir()||!continuous(y,sea,h->wet(far,h)))return false;
        }
        return true;
    }
    private static boolean wet(NoiseColumn col,int y){return col.getBlock(y).getFluidState().is(FluidTags.WATER);}
    private static NoiseColumn column(GenerationContext c,PoolElementStructurePiece root,int x,int z){
        var p=root.getPosition().offset(StructureTemplate.transform(new BlockPos(x,0,z),Mirror.NONE,
            root.getRotation(),BlockPos.ZERO));
        return c.chunkGenerator().getBaseColumn(p.getX(),p.getZ(),c.heightAccessor(),c.randomState());
    }
}
