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
        var plan=nativePlan(c,null);
        if(plan.verdict()!=dev.riftstrata.world.reshape.NativeStructureProtection.Verdict.CLEAR||plan.pieces().isEmpty())return Optional.empty();
        return Optional.of(new GenerationStub(plan.point(),builder->plan.pieces().forEach(builder::addPiece)));
    }
    public dev.riftstrata.world.abyss.MarineAdaptivePiece.Plan nativePlan(GenerationContext c,net.minecraft.world.level.chunk.ChunkGeneratorStructureState confined){
        var unknown=dev.riftstrata.world.reshape.NativeStructureProtection.Verdict.UNKNOWN;
        var conflict=dev.riftstrata.world.reshape.NativeStructureProtection.Verdict.CONFLICT;
        var clear=dev.riftstrata.world.reshape.NativeStructureProtection.Verdict.CLEAR;
        try{
            int sea=c.chunkGenerator().getSeaLevel(),lo=c.heightAccessor().getMinBuildHeight()+1,hi=c.heightAccessor().getMaxBuildHeight()-1;
            if(hi-lo<15)return dev.riftstrata.world.abyss.MarineAdaptivePiece.Plan.failure(conflict);
            var start=new BlockPos(c.chunkPos().getMiddleBlockX(),-1,c.chunkPos().getMiddleBlockZ());
            // Preserve the actual stock weighted pool draw, native rotation and original biome point.
            var result=JigsawPlacement.addPieces(c,startPool,Optional.empty(),1,start,false,Optional.of(Heightmap.Types.OCEAN_FLOOR_WG),28);
            if(result.isEmpty())return dev.riftstrata.world.abyss.MarineAdaptivePiece.Plan.failure(unknown);
            var stub=result.get();var parts=stub.getPiecesBuilder().build().pieces();
            if(parts.size()!=1||!(parts.get(0) instanceof PoolElementStructurePiece root))return dev.riftstrata.world.abyss.MarineAdaptivePiece.Plan.failure(unknown);
            var point=stub.position();if(!c.validBiome().test(c.biomeSource().getNoiseBiome(point.getX()>>2,point.getY()>>2,point.getZ()>>2,c.randomState().sampler())))return dev.riftstrata.world.abyss.MarineAdaptivePiece.Plan.failure(conflict);
            int front=verifiedFront(c,root);if(front==0)return dev.riftstrata.world.abyss.MarineAdaptivePiece.Plan.failure(unknown);
            var id=new net.minecraft.resources.ResourceLocation("riftstrata",front==PalaceOceanReservations.FRONT_A?"ancient/expansion_sunken_palace_0":"ancient/expansion_sunken_palace_1");
            int floor=Math.max(lo,Math.min(Math.min(hi-12,sea-16),root.getPosition().getY()));
            var original=new BlockPos(root.getPosition().getX(),floor,root.getPosition().getZ());var rotation=root.getRotation();
            if(original.getX()!=c.chunkPos().getMiddleBlockX()||original.getZ()!=c.chunkPos().getMiddleBlockZ())return dev.riftstrata.world.abyss.MarineAdaptivePiece.Plan.failure(unknown);
            var survey=confined==null?dev.riftstrata.world.reshape.NativeStructureProtection.begin(c):dev.riftstrata.world.reshape.NativeStructureProtection.begin(c,confined);
            var offsets=new java.util.ArrayList<BlockPos>();offsets.add(BlockPos.ZERO);
            // Nearest bounded deterministic local translation, never a different native root or weighted asset.
            for(int radius:new int[]{16,32,48,64,80,96})for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1},{1,1},{-1,1},{1,-1},{-1,-1}})offsets.add(new BlockPos(radius*d[0],0,radius*d[1]));
            boolean unresolved=false;
            for(var offset:offsets){
                var p=original.offset(offset);var returns=p.offset(StructureTemplate.transform(new BlockPos(front-2,2,-9),Mirror.NONE,rotation,BlockPos.ZERO));
                var ascent=returns.offset(StructureTemplate.transform(new BlockPos(2,0,1),Mirror.NONE,rotation,BlockPos.ZERO));
                int surface=c.chunkGenerator().getBaseHeight(ascent.getX(),ascent.getZ(),Heightmap.Types.WORLD_SURFACE_WG,c.heightAccessor(),c.randomState());
                int upper=Math.min(hi,Math.max(floor+6,Math.max(sea-1,surface)));
                var a=dev.riftstrata.world.abyss.MarineAdaptivePiece.create(c,dev.riftstrata.world.abyss.MarineAdaptivePiece.Role.PALACE,id,p,rotation,0);
                var b=dev.riftstrata.world.abyss.MarineAdaptivePiece.create(c,dev.riftstrata.world.abyss.MarineAdaptivePiece.Role.RETURN,new net.minecraft.resources.ResourceLocation("riftstrata","abyss/district/palace_return"),returns,rotation,upper);
                if(a.isEmpty()||b.isEmpty()){unresolved=true;continue;}
                var plan=java.util.List.of(a.get(),b.get());var v=dev.riftstrata.world.abyss.MarineAdaptivePiece.stock(c,survey,plan);
                if(v==clear)v=dev.riftstrata.world.abyss.MarineAdaptivePiece.higher(c,survey,plan,"riftstrata:expansion_dungeons_ocean","riftstrata:wild_badlands_settlement",8);
                if(v==clear)v=dev.riftstrata.world.abyss.MarineAdaptivePiece.higher(c,survey,plan,"riftstrata:expansion_dungeons_ocean","riftstrata:abyss_trench",8);
                if(v==clear)v=dev.riftstrata.world.abyss.MarineAdaptivePiece.higher(c,survey,plan,"riftstrata:expansion_dungeons_ocean","riftstrata:ancient_waystations",8);
                if(v==clear)return new dev.riftstrata.world.abyss.MarineAdaptivePiece.Plan(clear,plan,point);
                if(v==unknown)unresolved=true;
            }
            return dev.riftstrata.world.abyss.MarineAdaptivePiece.Plan.failure(unresolved?unknown:conflict);
        }catch(RuntimeException unavailable){return dev.riftstrata.world.abyss.MarineAdaptivePiece.Plan.failure(unknown);}
    }
    static boolean acceptsFront(boolean wetA, boolean wetB, int provenFront) {
        return wetA && wetB || wetA && provenFront == PalaceOceanReservations.FRONT_A || wetB && provenFront == PalaceOceanReservations.FRONT_B;
    }
    private static int verifiedFront(GenerationContext c, PoolElementStructurePiece root) {
        if (!(root.getElement() instanceof net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement el)) return 0;
        var encoded = net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement.CODEC.encodeStart(
                net.minecraft.resources.RegistryOps.create(com.mojang.serialization.JsonOps.INSTANCE,c.registryAccess()),el).result();
        if (encoded.isEmpty() || !encoded.get().isJsonObject()) return 0;
        var j=encoded.get().getAsJsonObject();
        String id=text(j,"location");
        if (!"rigid".equals(text(j,"projection")) || !"minecraft:empty".equals(text(j,"processors")) || stockIdFront(id)==0) return 0;
        var idKey=new net.minecraft.resources.ResourceLocation(id);
        return c.structureTemplateManager().get(idKey).map(t->stockFront(id,t.save(new net.minecraft.nbt.CompoundTag()))).orElse(0);
    }
    private static String text(com.google.gson.JsonObject obj, String key) {
        var value=obj.get(key);
        return value!=null&&value.isJsonPrimitive()&&value.getAsJsonPrimitive().isString()?value.getAsString():"";
    }
    private static int stockIdFront(String id) {
        return switch(id) {
            case "riftstrata:ancient/expansion_sunken_palace_0" -> PalaceOceanReservations.FRONT_A;
            case "riftstrata:ancient/expansion_sunken_palace_1" -> PalaceOceanReservations.FRONT_B;
            default -> 0;
        };
    }
    static int stockFront(String id, net.minecraft.nbt.CompoundTag t) {
        int front=stockIdFront(id);
        if(front==0||t.contains("palettes")||!t.contains("palette",9))return 0;
        var size=t.getList("size",3);
        if(size.size()!=3||size.getInt(0)!=19||size.getInt(1)!=12||size.getInt(2)!=23)return 0;
        var palette=t.getList("palette",10);
        var blocks=t.getList("blocks",10);
        if(blocks.size()>19*12*23)return 0;
        int seen=0;
        for(int i=0;i<blocks.size();i++){
            var b=blocks.getCompound(i);
            var q=b.getList("pos",3);
            if(q.size()!=3)return 0;
            int x=q.getInt(0),y=q.getInt(1),z=q.getInt(2);
            if(z!=0||y<3||y>5)continue;
            int center=x>=4&&x<=6?5:x>=12&&x<=14?13:0;
            if(center==0)continue;
            int bit=1<<((center==5?0:9)+(y-3)*3+x-center+1), v=b.getInt("state");
            if((seen&bit)!=0||b.contains("nbt")||v<0||v>=palette.size())return 0;
            var state=palette.getCompound(v);
            if(!state.getString("Name").equals(center==front?"minecraft:water":"minecraft:prismarine_bricks"))return 0;
            var level=state.getCompound("Properties").getString("level");
            if(center==front&&!level.isEmpty()&&!"0".equals(level))return 0;
            seen|=bit;
        }
        return seen==(1<<18)-1?front:0;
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
