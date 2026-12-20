package dev.riftstrata.world.farrift;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.riftstrata.Riftstrata;
import java.util.Optional;
import java.util.HashSet;
import java.util.LinkedHashSet;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FaceAttachedHorizontalDirectionalBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pools.JigsawPlacement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/** An optional return socket on the one ordinary Jigsaw root, with no running scheduler. */
public final class FarRiftRelay extends Structure {
    static final ResourceLocation ID = new ResourceLocation(Riftstrata.ID,"far_rift_relay");
    private static final ResourceLocation TEMPLATE = new ResourceLocation(Riftstrata.ID,"far_rift/relay");
    private static final ResourceKey<StructureTemplatePool> POOL=ResourceKey.create(Registries.TEMPLATE_POOL,TEMPLATE);
    private static final ResourceKey<NoiseGeneratorSettings> STOCK=ResourceKey.create(Registries.NOISE_SETTINGS,
        new ResourceLocation(Riftstrata.ID,"far_rift"));
    private static final int WIDTH = 7, HEIGHT = 4, ARRIVAL_CLEAR_RADIUS = 24;
    private static final Codec<FarRiftRelay> CODEC = RecordCodecBuilder.create(i -> i.group(
        settingsCodec(i), StructureTemplatePool.CODEC.fieldOf("start_pool").forGetter(s -> s.pool)
    ).apply(i, FarRiftRelay::new));
    private static final DeferredRegister<StructureType<?>> TYPES = DeferredRegister.create(Registries.STRUCTURE_TYPE, Riftstrata.ID);
    private static final RegistryObject<StructureType<FarRiftRelay>> TYPE = TYPES.register(ID.getPath(), () -> () -> CODEC);
    private final Holder<StructureTemplatePool> pool;

    private FarRiftRelay(StructureSettings settings, Holder<StructureTemplatePool> pool) {
        super(settings); this.pool = pool;
    }
    public static void register(IEventBus bus) { TYPES.register(bus); }
    @Override public StructureType<?> type() { return TYPE.get(); }

    @Override protected Optional<GenerationStub> findGenerationPoint(GenerationContext c) {
        if (!(c.chunkGenerator() instanceof NoiseBasedChunkGenerator noise) || !noise.stable(STOCK) || !pool.is(POOL))
            return Optional.empty();
        var template=c.structureTemplateManager().get(TEMPLATE);
        if (template.isEmpty() || !Footprint.verified(template.get().save(new CompoundTag()))) return Optional.empty();
        var axisOrigin = new BlockPos(c.chunkPos().getMiddleBlockX(), 0, c.chunkPos().getMiddleBlockZ());
        // No connectors in the only pool element. Positive depth actually emits the root on Forge 1.20.1.
        var start = JigsawPlacement.addPieces(c,pool,Optional.empty(),1,axisOrigin,false,
            Optional.of(Heightmap.Types.WORLD_SURFACE_WG),16);
        if (start.isEmpty()) return Optional.empty();
        var stub = start.get();
        var builder = stub.getPiecesBuilder();
        var pieces = builder.build().pieces();
        if (pieces.size()!=1 || !(pieces.get(0) instanceof PoolElementStructurePiece root)) return Optional.empty();
        var box = root.getBoundingBox();
        if (box.getXSpan()!=WIDTH || box.getZSpan()!=WIDTH || box.getYSpan()!=HEIGHT
                || !properElement(root,c.registryAccess())) return Optional.empty();
        // Leave the original zero-centered arrival island and its safety search unmodified.
        if (box.maxX()>=-ARRIVAL_CLEAR_RADIUS && box.minX()<=ARRIVAL_CLEAR_RADIUS
                && box.maxZ()>=-ARRIVAL_CLEAR_RADIUS && box.minZ()<=ARRIVAL_CLEAR_RADIUS) return Optional.empty();
        int y=box.minY(), mx=box.minX()+3, mz=box.minZ()+3;
        if (y< c.heightAccessor().getMinBuildHeight()+8 || y+HEIGHT+1>=c.heightAccessor().getMaxBuildHeight())
            return Optional.empty();
        // Fixed 49 floor columns. Need truly supported solid footing, not a template that bridges the void.
        for (int x=box.minX();x<=box.maxX();x++) for (int z=box.minZ();z<=box.maxZ();z++) {
            var column=column(c,x,z);
            if (!solid(column,y-1) || !column.getBlock(y).getFluidState().isEmpty()) return Optional.empty();
            for(int k=1;k<HEIGHT;k++) if(!column.getBlock(y+k).isAir()) return Optional.empty();
        }
        // At least one opposing pair of dry, two-block approaches; no bridge or cliff-side mandatory jump.
        boolean eastWest=approach(c,mx,mz,y,1,0)&&approach(c,mx,mz,y,-1,0);
        boolean northSouth=approach(c,mx,mz,y,0,1)&&approach(c,mx,mz,y,0,-1);
        if (!eastWest && !northSouth) return Optional.empty();
        return Optional.of(new GenerationStub(stub.position(),Either.right(builder)));
    }

    private static NoiseColumn column(GenerationContext c,int x,int z) {
        return c.chunkGenerator().getBaseColumn(x,z,c.heightAccessor(),c.randomState());
    }
    private static boolean solid(NoiseColumn column,int y) {
        var state=column.getBlock(y);
        return state.getFluidState().isEmpty() && state.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE,BlockPos.ZERO);
    }
    private static boolean approach(GenerationContext c,int x,int z,int y,int dx,int dz) {
        for(int step=4;step<=5;step++) {
            var col=column(c,x+dx*step,z+dz*step);
            if (!col.getBlock(y+1).isAir() || !col.getBlock(y+2).isAir()) return false;
            // One ordinary step/jump up onto the deck is allowed, with an extra open block above the lower feet.
            if (!solid(col,y) && !(solid(col,y-1) && col.getBlock(y).isAir())) return false;
        }
        return true;
    }

    static boolean isNaturalSocket(ServerLevel level, BlockPos pos) {
        var structures=level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        var type=structures.get(ID);
        var provider=level.getChunkSource();
        var chunk=provider.getChunkNow(pos.getX()>>4,pos.getZ()>>4);
        if (!level.dimension().equals(FarRiftPortal.DIMENSION)
                || !(type instanceof FarRiftRelay relay) || !relay.pool.is(POOL) || chunk==null) return false;
        var refs=chunk.getReferencesForStructure(type);
        if (refs.size()>8)return false;
        var candidates=new LinkedHashSet<Long>(); candidates.add(chunk.getPos().toLong());
        for(var i=refs.iterator();i.hasNext();) candidates.add(i.nextLong());
        int matches=0;
        for(long key:candidates) {
            var origin=provider.getChunkNow(ChunkPos.getX(key),ChunkPos.getZ(key));
            if (origin==null) continue;
            var start=origin.getStartForStructure(type);
            if (start==null||!start.isValid()||start.getStructure()!=type||start.getChunkPos().toLong()!=key
                    ||start.getPieces().size()!=1||!(start.getPieces().get(0) instanceof PoolElementStructurePiece piece)) continue;
            var box=piece.getBoundingBox();
            if (box.getXSpan()==WIDTH&&box.getZSpan()==WIDTH&&box.getYSpan()==HEIGHT
                    &&pos.getX()==box.minX()+3&&pos.getY()==box.minY()+1&&pos.getZ()==box.minZ()+3
                    &&properElement(piece,level.registryAccess())) matches++;
        }
        return matches==1;
    }

    private static boolean properElement(PoolElementStructurePiece piece, net.minecraft.core.RegistryAccess registry) {
        if (piece.getElement().getClass()!=SinglePoolElement.class) return false;
        var ops=RegistryOps.create(JsonOps.INSTANCE,registry);
        return StructurePoolElement.CODEC.encodeStart(ops,piece.getElement()).result().map(json -> {
            if (!json.isJsonObject()) return false;
            var o=json.getAsJsonObject();
            return str(o,"location",TEMPLATE.toString()) && str(o,"processors","minecraft:empty") && str(o,"projection","rigid");
        }).orElse(false);
    }

    private static boolean str(com.google.gson.JsonObject o,String k,String wanted) {
        var v=o.get(k);
        return v!=null&&v.isJsonPrimitive()&&v.getAsJsonPrimitive().isString()&&wanted.equals(v.getAsString());
    }

    static final class Footprint {
        static boolean verified(CompoundTag n) {
            var size=n.getList("size",Tag.TAG_INT);
            if (n.contains("palettes")||size.size()!=3||size.getInt(0)!=WIDTH||size.getInt(1)!=HEIGHT||size.getInt(2)!=WIDTH
                    ||!n.getList("entities",Tag.TAG_COMPOUND).isEmpty()) return false;
            var palette=n.getList("palette",Tag.TAG_COMPOUND);
            var blocks=n.getList("blocks",Tag.TAG_COMPOUND);
            if (blocks.size()!=63) return false;
            var seen=new HashSet<BlockPos>();
            for(int i=0;i<blocks.size();i++){
                var b=blocks.getCompound(i); var pos=b.getList("pos",Tag.TAG_INT);int idx=b.getInt("state");
                if (pos.size()!=3||idx<0||idx>=palette.size()||b.contains("nbt")) return false;
                int x=pos.getInt(0),y=pos.getInt(1),z=pos.getInt(2);
                if (x<0||x>=WIDTH||y<0||y>=HEIGHT||z<0||z>=WIDTH||!seen.add(new BlockPos(x,y,z))) return false;
                String id;
                if (y==0) {
                    boolean edgeX=x==0||x==6,edgeZ=z==0||z==6;
                    id=x==3&&z==3?"chiseled_deepslate":edgeX&&(z==2||z==4)||edgeZ&&(x==2||x==4)
                        ?"chiseled_polished_blackstone":"polished_blackstone_bricks";
                } else if (x==3&&z==3&&y<=2) id=y==1?"lodestone":"redstone_lamp";
                else if ((x==1||x==5)&&(z==1||z==5)) id=switch(y){case 1->"polished_basalt";case 2->"amethyst_block";default->"polished_blackstone_brick_slab";};
                else return false;
                var block=palette.getCompound(idx);
                if (!block.getString("Name").equals("minecraft:"+id)) return false;
                var props=block.getCompound("Properties");
                if (id.equals("redstone_lamp")&&props.contains("lit")&&!props.getString("lit").equals("false")) return false;
                if (id.equals("polished_basalt")&&props.contains("axis")&&!props.getString("axis").equals("y")) return false;
                if (id.endsWith("_slab")&&(props.contains("waterlogged")&&!props.getString("waterlogged").equals("false")
                        ||props.contains("type")&&!props.getString("type").equals("bottom"))) return false;
            }
            return true;
        }
    }

    static boolean restored(ServerLevel level, BlockPos pos) {
        var lamp=FarRiftPortal.existing(level,pos.above());
        var lever=FarRiftPortal.existing(level,pos.above(2));
        var foot=FarRiftPortal.existing(level,pos.below());
        return foot!=null && foot.is(Blocks.CHISELED_DEEPSLATE)
            && lamp!=null && lamp.is(Blocks.REDSTONE_LAMP) && lamp.getValue(RedstoneLampBlock.LIT)
            && lever!=null && lever.is(Blocks.LEVER) && lever.getValue(LeverBlock.POWERED)
            && lever.getValue(FaceAttachedHorizontalDirectionalBlock.FACE)==AttachFace.FLOOR;
    }
}
