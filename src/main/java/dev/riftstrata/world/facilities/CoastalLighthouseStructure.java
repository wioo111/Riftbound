package dev.riftstrata.world.facilities;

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
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pools.JigsawPlacement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/** A 7×7 dry-base beacon that only appears alongside a real visible coastal channel. */
public final class CoastalLighthouseStructure extends Structure {
    private static final int SIDE=7, TOWER_HEIGHT=21, LAMP_Y=16, MAX_SEA_DISTANCE=32, MAX_FIRST_WATER=5;
    private static final int[] MARINE_PROBES={5,8,11,16,24,32};
    private static final Codec<CoastalLighthouseStructure> CODEC=RecordCodecBuilder.create(i->i.group(
        settingsCodec(i),StructureTemplatePool.CODEC.fieldOf("start_pool").forGetter(x->x.startPool)
    ).apply(i,CoastalLighthouseStructure::new));
    private static final DeferredRegister<StructureType<?>> TYPES=DeferredRegister.create(Registries.STRUCTURE_TYPE,"riftstrata");
    private static final RegistryObject<StructureType<CoastalLighthouseStructure>> TYPE=TYPES.register("coastal_lighthouse",()->()->CODEC);
    private final Holder<StructureTemplatePool> startPool;
    private CoastalLighthouseStructure(StructureSettings settings,Holder<StructureTemplatePool> startPool){
        super(settings);this.startPool=startPool;
    }
    public static void register(IEventBus bus){TYPES.register(bus);}
    @Override public StructureType<?> type(){return TYPE.get();}

    @Override protected Optional<GenerationStub> findGenerationPoint(GenerationContext c){
        if(!(c.chunkGenerator() instanceof NoiseBasedChunkGenerator noise)||!noise.stable(NoiseGeneratorSettings.OVERWORLD)
            ||startPool.value().size()!=1)return Optional.empty();
        // Replay only Jigsaw's first draw. Translate its start by the inner 7×7 offset:
        // both the former 11×15 envelope and this compact root retain the same native projection center.
        var preview=new WorldgenRandom(new LegacyRandomSource(0));
        preview.setLargeFeatureSeed(c.seed(),c.chunkPos().x,c.chunkPos().z);
        Rotation intended=Rotation.getRandom(preview);
        var inset=StructureTemplate.transform(new BlockPos(2,0,4),Mirror.NONE,intended,BlockPos.ZERO);
        var start=new BlockPos(c.chunkPos().getMiddleBlockX(),-1,c.chunkPos().getMiddleBlockZ()).offset(inset);
        var result=JigsawPlacement.addPieces(c,startPool,Optional.empty(),1,start,false,
            Optional.of(Heightmap.Types.WORLD_SURFACE_WG),32);
        if(result.isEmpty())return Optional.empty();
        var stub=result.get();var builder=stub.getPiecesBuilder();var pieces=builder.build().pieces();
        if(pieces.size()!=1||!(pieces.get(0) instanceof PoolElementStructurePiece root)||root.getRotation()!=intended
                ||!root.getJunctions().isEmpty())return Optional.empty();
        var box=root.getBoundingBox();
        if(box.getXSpan()!=SIDE||box.getZSpan()!=SIDE||box.getYSpan()!=TOWER_HEIGHT)return Optional.empty();
        var origin=root.getPosition();
        int sea=c.chunkGenerator().getSeaLevel();
        if(origin.getY()<sea-3||origin.getY()>sea+5)return Optional.empty();
        var cache=new HashMap<Long,NoiseColumn>();
        var biomeManager=new BiomeManager((x,y,z)->c.biomeSource().getNoiseBiome(x,y,z,c.randomState().sampler()),
            BiomeManager.obfuscateSeed(c.seed()));
        for(int lift=0;lift<=1;lift++){
            int y=origin.getY()+lift;
            var anchor=stub.position().above(lift);
            if(y<sea-3||y>sea+6||y+TOWER_HEIGHT>=c.heightAccessor().getMaxBuildHeight())continue;
            if(!c.validBiome().test(c.biomeSource().getNoiseBiome(QuartPos.fromBlock(anchor.getX()),QuartPos.fromBlock(anchor.getY()),
                     QuartPos.fromBlock(anchor.getZ()),c.randomState().sampler())))continue;
            if(!dryPlatform(c,root,y,cache))continue;
            for(Direction towardSea:Direction.Plane.HORIZONTAL){
                if(!landApproach(c,root,y,towardSea.getOpposite(),cache)||!connectedOcean(c,root,y,sea,towardSea,cache,biomeManager))continue;
                if(lift!=0)root.move(0,lift,0);
                return Optional.of(new GenerationStub(anchor,Either.right(builder)));
            }
        }
        return Optional.empty();
    }

    private static boolean dryPlatform(GenerationContext c,PoolElementStructurePiece root,int y,Map<Long,NoiseColumn> cache){
        // Full 7×7 hard support immediately below AND entirely clear dry volume above.
        // Only one natural surface layer can coincide with the sparse deck at y, not player feet.
        for(int x=0;x<SIDE;x++)for(int z=0;z<SIDE;z++){
            var p=world(root,x,z);var col=column(c,p,cache);
            if(!stableTop(col.getBlock(y-1),p.atY(y-1)))return false;
            if(!col.getBlock(y).getFluidState().isEmpty())return false;
            if(!col.getBlock(y).isAir()&&!stableTop(col.getBlock(y),p.atY(y)))return false;
            for(int k=1;k<TOWER_HEIGHT;k++)if(!col.getBlock(y+k).isAir())return false;
        }
        return true;
    }

    private static boolean landApproach(GenerationContext c,PoolElementStructurePiece root,int y,Direction side,Map<Long,NoiseColumn> cache){
        for(int lane:new int[]{2,3}){
            var states=new boolean[3]; states[1]=true; // relative feet levels y,y+1,y+2 at the door sill.
            for(int d=1;d<=3;d++){
                var now=edge(root,side,lane,d);var prev=edge(root,side,lane,d-1);
                var col=column(c,now,cache);var prior=column(c,prev,cache);var next=new boolean[3];
                for(int j=0;j<3;j++)for(int k=0;k<3;k++){
                    if(!states[k]||Math.abs(j-k)>1||!stand(col,now,y+j))continue;
                    // Swept upper headroom on the lower side of a one-block step.
                    if(k>j&&!col.getBlock(y+k+1).isAir())continue;
                    if(k<j&&d>1&&!prior.getBlock(y+j+1).isAir())continue;
                    next[j]=true;
                }
                if(!next[0]&&!next[1]&&!next[2])return false;
                states=next;
            }
        }
        return true;
    }

    private static boolean connectedOcean(GenerationContext c,PoolElementStructurePiece root,int y,int sea,Direction side,Map<Long,NoiseColumn> cache,BiomeManager biomeManager){
        // At least two parallel coastal rays: a two-deep water slot starts immediately off the
        // shore (≤5 blocks), stays connected until the actual ocean biome, and is visible from the lantern.
        int connections=0;
        for(int lane:new int[]{2,3,4}){
            int first=0, count=0;
            for(int d=1;d<=MAX_SEA_DISTANCE;d++){
                var p=edge(root,side,lane,d);var col=column(c,p,cache);
                boolean wet=twoDeepWater(col,sea);
                if(first==0&&wet)first=d;
                if(first==0&&d==MAX_FIRST_WATER)break;
                if(first!=0&&!wet)break;
                if(!wet)continue;
                // Surface freezing samples the Voronoi biome at the actual water block.
                // Reject potentially freezing water rather than modifying the generated coastline.
                if(!biomeManager.getBiome(p.atY(sea-1)).value().warmEnoughToRain(p.atY(sea-1)))break;
                if(d!=MARINE_PROBES[count]){while(count<MARINE_PROBES.length-1&&d>MARINE_PROBES[count])count++;}
                if(d!=MARINE_PROBES[count])continue;
                var marine=c.biomeSource().getNoiseBiome(QuartPos.fromBlock(p.getX()),QuartPos.fromBlock(sea),
                    QuartPos.fromBlock(p.getZ()),c.randomState().sampler());
                if(marine.is(BiomeTags.IS_OCEAN)&&sightline(c,root,y,sea,side,lane,d,cache)){connections++;break;}
            }
        }
        return connections>=2;
    }
    private static boolean sightline(GenerationContext c,PoolElementStructurePiece root,int y,int sea,Direction dir,int lane,int reach,Map<Long,NoiseColumn> cache){
        for(int d=1;d<=reach;d++){
            int at=y+LAMP_Y-Math.floorDiv((y+LAMP_Y-(sea+1))*d,reach);
            if(!column(c,edge(root,dir,lane,d),cache).getBlock(at).isAir())return false;
        }
        return true;
    }
    private static boolean twoDeepWater(NoiseColumn col,int sea){
        return col.getBlock(sea-1).getFluidState().is(FluidTags.WATER)&&col.getBlock(sea-2).getFluidState().is(FluidTags.WATER);
    }
    private static boolean stand(NoiseColumn col,BlockPos p,int y){
        return stableTop(col.getBlock(y-1),p.atY(y-1))&&col.getBlock(y).isAir()&&col.getBlock(y+1).isAir();
    }
    private static boolean stableTop(net.minecraft.world.level.block.state.BlockState s,BlockPos p){
        return !(s.getBlock() instanceof FallingBlock)&&s.getFluidState().isEmpty()&&
               s.isFaceSturdy(EmptyBlockGetter.INSTANCE,p,Direction.UP)&&s.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE,p);
    }
    private static NoiseColumn column(GenerationContext c,BlockPos p,Map<Long,NoiseColumn> cache){
        long key=((long)p.getX()<<32)|Integer.toUnsignedLong(p.getZ());
        return cache.computeIfAbsent(key,k->c.chunkGenerator().getBaseColumn(p.getX(),p.getZ(),c.heightAccessor(),c.randomState()));
    }
    private static BlockPos world(PoolElementStructurePiece root,int x,int z){
        return root.getPosition().offset(StructureTemplate.transform(new BlockPos(x,0,z),Mirror.NONE,root.getRotation(),BlockPos.ZERO));
    }
    private static BlockPos edge(PoolElementStructurePiece root,Direction side,int lane,int distance){
        return switch(side){
            case NORTH->world(root,lane,-distance);
            case SOUTH->world(root,lane,SIDE-1+distance);
            case WEST->world(root,-distance,lane);
            case EAST->world(root,SIDE-1+distance,lane);
            default->throw new IllegalArgumentException("horizontal shoreline");
        };
    }
}
