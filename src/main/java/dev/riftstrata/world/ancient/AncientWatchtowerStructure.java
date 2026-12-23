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

/** Ancient survey landmark. A single new-generation root; no live chunk queries or old-world edits. */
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

    @Override protected Optional<GenerationStub> findGenerationPoint(GenerationContext c){
        if(!(c.chunkGenerator() instanceof NoiseBasedChunkGenerator n)||!n.stable(NoiseGeneratorSettings.OVERWORLD)
                ||startPool.value().size()!=1||!avoidsWaystation(c))return Optional.empty();
        var result=JigsawPlacement.addPieces(c,startPool,Optional.empty(),1,
                new BlockPos(c.chunkPos().getMiddleBlockX(),-1,c.chunkPos().getMiddleBlockZ()),false,
                Optional.of(Heightmap.Types.WORLD_SURFACE_WG),16);
        if(result.isEmpty())return Optional.empty();
        var stub=result.get();var builder=stub.getPiecesBuilder();var pieces=builder.build().pieces();
        if(pieces.size()!=1||!(pieces.get(0) instanceof PoolElementStructurePiece r)||!r.getJunctions().isEmpty())return Optional.empty();
        var b=r.getBoundingBox();
        if(b.getXSpan()!=SIDE||b.getZSpan()!=SIDE||b.getYSpan()!=HEIGHT
                ||(b.minX()>>4)!=c.chunkPos().x||(b.maxX()>>4)!=c.chunkPos().x
                ||(b.minZ()>>4)!=c.chunkPos().z||(b.maxZ()>>4)!=c.chunkPos().z)return Optional.empty();
        int y=r.getPosition().getY();
        if(y<=c.chunkGenerator().getSeaLevel()||y-1<c.heightAccessor().getMinBuildHeight()
                ||y+HEIGHT>=c.heightAccessor().getMaxBuildHeight())return Optional.empty();
        var h=stub.position();
        if(!c.validBiome().test(c.chunkGenerator().getBiomeSource().getNoiseBiome(QuartPos.fromBlock(h.getX()),QuartPos.fromBlock(y+2),
                QuartPos.fromBlock(h.getZ()),c.randomState().sampler())))return Optional.empty();
        var cache=new HashMap<Long,NoiseColumn>();
        for(int x=0;x<SIDE;x++)for(int z=0;z<SIDE;z++){
            var p=world(r,x,z);var col=column(c,p,cache);
            if(!stable(col.getBlock(y-1),p.atY(y-1)))return Optional.empty();
            // Two actual full masonry courses occupy y and y+1. Natural terrain
            // may coincide with either foundation course, but never any playable
            // space. Every one of the 49 columns still has hard support.
            for(int k=0;k<=1;k++)if(!col.getBlock(y+k).isAir()&&!stable(col.getBlock(y+k),p.atY(y+k)))return Optional.empty();
            for(int k=2;k<HEIGHT;k++)if(!col.getBlock(y+k).isAir())return Optional.empty();
        }
        if(!approach(c,r,y+1,cache,-1)&&!approach(c,r,y+1,cache,1))return Optional.empty();
        return Optional.of(new GenerationStub(h,Either.right(builder)));
    }

    private static boolean avoidsWaystation(GenerationContext c){
        var reg=c.registryAccess().registryOrThrow(Registries.STRUCTURE_SET);
        // All checks are on random-spread candidate coordinates. They never locate/load structures.
        // Ancient waystations can extend across several chunks; village and small surface ruins are
        // separately kept clear to reduce the chance of a new landmark replacing navigable buildings.
        if(!avoids(c,reg,"riftstrata",Map.of("ancient_waystations",5),false))return false;
        if(!avoids(c,reg,"riftstrata",Map.of("abandoned_farm",1,"shallow_supply",1,"far_rift_gate",1,"long_night_villages",4,"shallow_library",2),true))return false;
        return avoids(c,reg,"minecraft",Map.of("villages",3,"pillager_outposts",2),false);
    }
    private static boolean avoids(GenerationContext c,net.minecraft.core.Registry<net.minecraft.world.level.levelgen.structure.StructureSet> reg,
                                  String ns,Map<String,Integer> sets,boolean optional){
        for(var entry:sets.entrySet()){
            var held=reg.getHolder(ResourceKey.create(Registries.STRUCTURE_SET,new ResourceLocation(ns,entry.getKey())));
            if(held.isEmpty()&&optional)continue;
            if(held.isEmpty()||!(held.get().value().placement() instanceof RandomSpreadStructurePlacement p))return false;
            int x=c.chunkPos().x,z=c.chunkPos().z,d=entry.getValue();
            for(int gx=Math.floorDiv(x-d,p.spacing());gx<=Math.floorDiv(x+d,p.spacing());gx++)
                for(int gz=Math.floorDiv(z-d,p.spacing());gz<=Math.floorDiv(z+d,p.spacing());gz++){
                    var q=p.getPotentialStructureChunk(c.seed(),gx*p.spacing(),gz*p.spacing());
                    if(Math.abs(q.x-x)<=d&&Math.abs(q.z-z)<=d)return false;
                }
        }
        return true;
    }
    private static boolean approach(GenerationContext c,PoolElementStructurePiece r,int y,HashMap<Long,NoiseColumn> cache,int d){
        // At least one complete ordinary 2-block external lane; both template entries remain open.
        for(int lane=2;lane<=3;lane++){
            var near=world(r,lane,d<0?-1:SIDE);var far=world(r,lane,d<0?-2:SIDE+1);
            var a=column(c,near,cache);var b=column(c,far,cache);
            for(int yy=y;yy<=y+2;yy++)if(stand(a,near,yy))
                for(int zz=yy-1;zz<=yy+1;zz++)if(stand(b,far,zz)
                        && (zz==yy||(zz>yy?a:b).getBlock(Math.max(yy,zz)+1).isAir())
                        && (yy>=y+1||a.getBlock(y+2).isAir()))return true;
        }
        return false;
    }
    private static boolean stand(NoiseColumn col,BlockPos p,int y){
        return stable(col.getBlock(y-1),p.atY(y-1))&&col.getBlock(y).isAir()&&col.getBlock(y+1).isAir();
    }
    private static boolean stable(net.minecraft.world.level.block.state.BlockState s,BlockPos p){
        return !(s.getBlock() instanceof FallingBlock)&&!s.is(Blocks.POWDER_SNOW)&&!s.is(Blocks.BEDROCK)
                &&!s.is(Blocks.REINFORCED_DEEPSLATE)&&s.getFluidState().isEmpty()
                &&s.isFaceSturdy(EmptyBlockGetter.INSTANCE,p,Direction.UP)
                &&s.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE,p);
    }
    private static BlockPos world(PoolElementStructurePiece r,int x,int z){
        return r.getPosition().offset(StructureTemplate.transform(new BlockPos(x,0,z),Mirror.NONE,r.getRotation(),BlockPos.ZERO));
    }
    private static NoiseColumn column(GenerationContext c,BlockPos p,HashMap<Long,NoiseColumn> cache){
        long key=((long)p.getX()<<32)|Integer.toUnsignedLong(p.getZ());
        return cache.computeIfAbsent(key,k->c.chunkGenerator().getBaseColumn(p.getX(),p.getZ(),c.heightAccessor(),c.randomState()));
    }
}
