package dev.riftstrata.world;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.riftstrata.Riftstrata;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pools.JigsawPlacement;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/** Extend a buried authored ladder by at most eight blocks to a dry natural apron.
 * Existing starts still reference their old vanilla pieces and never execute this planner. */
public final class CrimsonNestStructure extends Structure {
    private static final int FIRST_JOIN=111, MAX_RISE=8;
    private static final String PATH="world/corruption/";
    private static final String PRESERVE="riftstrata:"+PATH+"preserve";
    private static final Codec<CrimsonNestStructure> CODEC=RecordCodecBuilder.create(i->i.group(
        settingsCodec(i),StructureTemplatePool.CODEC.fieldOf("start_pool").forGetter(x->x.pool),
        Codec.intRange(-110,-110).fieldOf("start_y_offset").forGetter(x->x.startY)
    ).apply(i,CrimsonNestStructure::new));
    private static final DeferredRegister<StructureType<?>> TYPES=
        DeferredRegister.create(Registries.STRUCTURE_TYPE,Riftstrata.ID);
    private static final RegistryObject<StructureType<CrimsonNestStructure>> TYPE=
        TYPES.register("crimson_nest",()->()->CODEC);
    private final Holder<StructureTemplatePool> pool;
    private final int startY;
    private CrimsonNestStructure(StructureSettings s,Holder<StructureTemplatePool> p,int y){super(s);pool=p;startY=y;}
    public static void register(IEventBus bus){TYPES.register(bus);}
    @Override public StructureType<?> type(){return TYPE.get();}

    @Override protected Optional<GenerationStub> findGenerationPoint(GenerationContext c) {
        // Match stock JigsawStructure's minimum-corner datum, height, RNG and pool.
        var layout=JigsawPlacement.addPieces(c,pool,Optional.empty(),1,
            new BlockPos(c.chunkPos().getMinBlockX(),startY,c.chunkPos().getMinBlockZ()),false,
            Optional.of(Heightmap.Types.WORLD_SURFACE_WG),48);
        if(layout.isEmpty() || !(c.chunkGenerator() instanceof NoiseBasedChunkGenerator gen))return layout;
        var stub=layout.get();
        var builder=stub.getPiecesBuilder();
        var pieces=builder.build().pieces();
        var result=new GenerationStub(stub.position(),Either.right(builder));
        if(pieces.size()!=1 || !(pieces.get(0) instanceof PoolElementStructurePiece root)
            ||root.getElement().getClass()!=SinglePoolElement.class)return Optional.of(result);
        var ops=RegistryOps.create(NbtOps.INSTANCE,c.registryAccess());
        var encoding=SinglePoolElement.CODEC.encodeStart(ops,(SinglePoolElement)root.getElement()).result();
        if(encoding.isEmpty()||!(encoding.get() instanceof CompoundTag row)
            || !PRESERVE.equals(row.getString("processors"))
            || !"rigid".equals(row.getString("projection")))return Optional.of(result);
        String id=row.getString("location");
        if(!id.equals("riftstrata:"+PATH+"nest_deep_0")&&!id.equals("riftstrata:"+PATH+"nest_deep_1"))
            return Optional.of(result);
        for(int[] shaft:new int[][]{{14,4,1},{20,25,-1}}){
            int x=shaft[0],z=shaft[1],dir=shaft[2];
            int rise=plan(c,gen,root,x,z,dir);
            if(rise==0)continue;
            var location=new ResourceLocation(Riftstrata.ID,PATH+"mouth_"+rise);
            if(c.structureTemplateManager().get(location).isEmpty())continue;
            var tag=new CompoundTag();
            tag.putString("location",location.toString());
            tag.putString("processors",PRESERVE);
            tag.putString("projection","rigid");
            var element=SinglePoolElement.CODEC.parse(ops,tag).result();
            if(element.isEmpty())continue;
            var origin=at(root,x-dir,FIRST_JOIN,z-dir);
            var rotation=dir==1?root.getRotation():root.getRotation().getRotated(Rotation.CLOCKWISE_180);
            var box=element.get().getBoundingBox(c.structureTemplateManager(),origin,rotation);
            if(box.getXSpan()!=3||box.getZSpan()!=3||box.getYSpan()!=rise+3
                || (box.minX()>>4)!=(box.maxX()>>4) || (box.minZ()>>4)!=(box.maxZ()>>4))continue;
            builder.addPiece(new PoolElementStructurePiece(c.structureTemplateManager(),element.get(),
                origin,element.get().getGroundLevelDelta(),rotation,box));
        }
        return Optional.of(result);
    }
    private static int plan(GenerationContext c,NoiseBasedChunkGenerator gen,
                            PoolElementStructurePiece root,int x,int z,int dir){
        var apron=at(root,x,FIRST_JOIN,z+2*dir);
        int grade=gen.getBaseHeight(apron.getX(),apron.getZ(),Heightmap.Types.WORLD_SURFACE_WG,
            c.heightAccessor(),c.randomState())-1;
        int join=apron.getY();
        int rise=grade-join+1; // standing top = grade+1
        if(rise<1||rise>MAX_RISE||grade+4>=c.heightAccessor().getMaxBuildHeight())return 0;
        var entrance=col(c,gen,at(root,x,FIRST_JOIN,z));
        if(!cuttable(entrance.getBlock(join)))return 0;
        boolean buried=false;
        for(int y=join;y<=grade;y++)buried|=ground(entrance.getBlock(y));
        if(!buried)return 0;
        for(int along=2;along<=3;along++){
            var sample=at(root,x,FIRST_JOIN,z+along*dir);
            int step=gen.getBaseHeight(sample.getX(),sample.getZ(),Heightmap.Types.WORLD_SURFACE_WG,
                c.heightAccessor(),c.randomState())-1;
            if(Math.abs(step-grade)>1)return 0;
            var bank=col(c,gen,sample);
            if(!ground(bank.getBlock(step)))return 0;
            for(int y=step+1;y<=Math.max(step,grade)+3;y++)if(!bank.getBlock(y).isAir())return 0;
        }
        for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++){
            var column=col(c,gen,at(root,x+dx,FIRST_JOIN,z+dz));
            for(int y=join;y<=grade+2;y++)if(!cuttable(column.getBlock(y)))return 0;
            // Only the existing solid authored back-wall row may key into dry natural stone.
            // The aperture, ladder clearance and hood layer above it keep their exact air guards.
            var shoulder=column.getBlock(grade+2);
            if(!shoulder.isAir() && (dz!=-dir || !ground(shoulder)))return 0;
            if(!column.getBlock(grade+3).isAir())return 0;
        }
        return rise;
    }
    private static boolean cuttable(BlockState s){return s.isAir()||ground(s);}
    private static boolean ground(BlockState s){
        return s.getFluidState().isEmpty()&&(s.is(Blocks.STONE)||s.is(Blocks.DEEPSLATE)||
            s.is(Blocks.ANDESITE)||s.is(Blocks.DIORITE)||s.is(Blocks.GRANITE)||s.is(Blocks.TUFF)||
            s.is(Blocks.DIRT)||s.is(Blocks.GRASS_BLOCK)||s.is(Blocks.COARSE_DIRT)||
            s.is(Blocks.TERRACOTTA)||s.is(Blocks.RED_TERRACOTTA)||s.is(Blocks.ORANGE_TERRACOTTA)||
            s.is(Blocks.YELLOW_TERRACOTTA)||s.is(Blocks.WHITE_TERRACOTTA)||s.is(Blocks.BROWN_TERRACOTTA)||
            s.is(Blocks.LIGHT_GRAY_TERRACOTTA));
    }
    private static NoiseColumn col(GenerationContext c,NoiseBasedChunkGenerator gen,BlockPos p){
        return gen.getBaseColumn(p.getX(),p.getZ(),c.heightAccessor(),c.randomState());
    }
    private static BlockPos at(PoolElementStructurePiece root,int x,int y,int z){
        return new BlockPos(x,y,z).rotate(root.getRotation()).offset(root.getPosition());
    }
}
