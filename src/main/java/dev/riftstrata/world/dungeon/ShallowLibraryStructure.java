package dev.riftstrata.world.dungeon;

import dev.riftstrata.world.reshape.AdaptiveStockSurfaceStructure;
import dev.riftstrata.world.reshape.AdaptiveBuriedSites;
import dev.riftstrata.world.reshape.AdaptiveSurfacePiece;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import java.util.HashSet;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import net.minecraft.world.level.levelgen.structure.pools.JigsawPlacement;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/** A single archived room under a measured dry courtyard, with a new recoverable roof entrance. */
public final class ShallowLibraryStructure extends Structure {
    private static final Codec<ShallowLibraryStructure> CODEC=RecordCodecBuilder.create(i->i.group(
        settingsCodec(i), StructureTemplatePool.CODEC.fieldOf("start_pool").forGetter(v->v.pool)
    ).apply(i,ShallowLibraryStructure::new));
    private static final DeferredRegister<StructureType<?>> TYPES=DeferredRegister.create(Registries.STRUCTURE_TYPE,"riftstrata");
    private static final RegistryObject<StructureType<ShallowLibraryStructure>> TYPE=TYPES.register("shallow_library",()->()->CODEC);
    private static final ResourceLocation POOL=new ResourceLocation("riftstrata","ancient/library_courtyard");
    private static final String START="riftstrata:ancient/library_courtyard_";
    // Vanilla dry replacement inside the authored shell only; never replace liquids,
    // vegetation, bedrock or any unidentified blocks. No clearing outside the template.
    private static final Set<String> ENVELOPE=Set.of("stone","deepslate","andesite","diorite","granite","tuff","dirt","grass_block","coarse_dirt","gravel","calcite");
    private static final String[] NEAR={"villages","pillager_outposts","ancient_cities","buried_treasures","strongholds","woodland_mansions","trail_ruins"};
    private static final Optional<StructurePlacement> STOCK_MINES=StructurePlacement.CODEC.parse(JsonOps.INSTANCE,JsonParser.parseString(
        "{\"type\":\"minecraft:random_spread\",\"frequency\":0.004,\"frequency_reduction_method\":\"legacy_type_3\",\"salt\":0,\"separation\":0,\"spacing\":1}")).result();
    static boolean nativeReferenceRadius(int targetX,int targetZ,int startX,int startZ) {
        return Math.abs(startX-targetX)<=8 && Math.abs(startZ-targetZ)<=8;
    }
    private final Holder<StructureTemplatePool> pool;
    private ShallowLibraryStructure(StructureSettings s,Holder<StructureTemplatePool> p){super(s);pool=p;}
    public static void register(IEventBus bus){TYPES.register(bus);}
    @Override public StructureType<?> type(){return TYPE.get();}

    @Override protected Optional<GenerationStub> findGenerationPoint(GenerationContext c){return AdaptiveStockSurfaceStructure.stub(nativePlan(c,null));}
    public AdaptiveStockSurfaceStructure.Plan nativePlan(GenerationContext c,ChunkGeneratorStructureState confined){
        if(!(c.chunkGenerator() instanceof NoiseBasedChunkGenerator generator)||!generator.stable(NoiseGeneratorSettings.OVERWORLD)
                ||!pool.unwrapKey().map(k->k.location().equals(POOL)).orElse(false)||pool.value().size()!=2)return AdaptiveStockSurfaceStructure.Plan.unknown();
        int ox=c.chunkPos().getMinBlockX()-1,oz=c.chunkPos().getMinBlockZ()+2;
        var preview=new WorldgenRandom(new LegacyRandomSource(0));preview.setLargeFeatureSeed(c.seed(),c.chunkPos().x,c.chunkPos().z);var turn=Rotation.getRandom(preview);int arm=preview.nextInt(2);
        int originalGrade=surface(c,point(ox,0,oz,arm==0?9:14,-1,turn))-1;
        var selected=JigsawPlacement.addPieces(c,pool,Optional.empty(),1,new BlockPos(ox,originalGrade-6,oz),false,Optional.empty(),32);
        if(selected.isEmpty())return AdaptiveStockSurfaceStructure.Plan.unknown();
        var stub=selected.get();var pieces=stub.getPiecesBuilder().build().pieces();
        if(pieces.size()!=1||!(pieces.get(0) instanceof PoolElementStructurePiece root)||!root.getJunctions().isEmpty()
                ||root.getRotation()!=turn||!root.getPosition().equals(new BlockPos(ox,originalGrade-7,oz)))return AdaptiveStockSurfaceStructure.Plan.unknown();
        if(!c.validBiome().test(c.biomeSource().getNoiseBiome(stub.position().getX()>>2,stub.position().getY()>>2,stub.position().getZ()>>2,c.randomState().sampler())))return AdaptiveStockSurfaceStructure.Plan.absent();
        return AdaptiveBuriedSites.plan(c,arm==0?AdaptiveSurfacePiece.Family.LIBRARY_W:AdaptiveSurfacePiece.Family.LIBRARY_E,root.getElement(),turn,originalGrade,confined);
    }
    private static Set<BlockPos> closedRoof(GenerationContext c,int variant){
        var template=c.structureTemplateManager().get(new ResourceLocation(START+variant));
        if(template.isEmpty())return Set.of();
        var raw=template.get().save(new CompoundTag());
        // Production templates have one palette. A third-party multi-palette replacement
        // cannot use the allowance based on a different possible block at runtime.
        if(raw.contains("palettes",Tag.TAG_LIST))return Set.of();
        var palette=raw.getList("palette",Tag.TAG_COMPOUND);
        var roof=new HashSet<BlockPos>();
        for(var entry:raw.getList("blocks",Tag.TAG_COMPOUND)){
            var block=(CompoundTag)entry;
            var pos=block.getList("pos",Tag.TAG_INT);
            int index=block.getInt("state");
            if(pos.getInt(1)==7&&index>=0&&index<palette.size()
                    && palette.getCompound(index).getString("Name").equals("minecraft:deepslate_bricks"))
                roof.add(new BlockPos(pos.getInt(0),7,pos.getInt(2)));
        }
        return roof;
    }
    private static boolean protectedSets(GenerationContext c,int ox,int y,int oz,Rotation rotation){
        var reg=c.registryAccess().registryOrThrow(Registries.STRUCTURE_SET);
        var selected=new java.util.ArrayList<Holder<StructureSet>>();
        var mines=reg.getHolder(ResourceKey.create(Registries.STRUCTURE_SET,new ResourceLocation("minecraft","mineshafts")));
        if(mines.isEmpty()||STOCK_MINES.isEmpty())return false;
        var ops=RegistryOps.create(JsonOps.INSTANCE,c.registryAccess());
        var actual=StructurePlacement.CODEC.encodeStart(ops,mines.get().value().placement()).result();
        var expected=StructurePlacement.CODEC.encodeStart(ops,STOCK_MINES.get()).result();
        if(actual.isEmpty()||!actual.equals(expected))return false;
        var mineMembers=mines.get().value().structures();
        if(mineMembers.size()!=2||!mineMembers.get(0).structure().unwrapKey().map(k->k.location().toString().equals("minecraft:mineshaft")).orElse(false)
                ||!mineMembers.get(1).structure().unwrapKey().map(k->k.location().toString().equals("minecraft:mineshaft_mesa")).orElse(false))return false;
        selected.add(mines.get());
        for(String name:NEAR){
            var holder=reg.getHolder(ResourceKey.create(Registries.STRUCTURE_SET,new ResourceLocation("minecraft",name)));
            if(holder.isEmpty())return false;selected.add(holder.get());
        }
        for(String name:new String[]{"abandoned_farm","ancient_waystations","corruption_rift","crimson_nest","expansion_mine","abyss_trench","expansion_dungeons_ocean","far_rift_gate","shallow_supply"}){
            var holder=reg.getHolder(ResourceKey.create(Registries.STRUCTURE_SET,new ResourceLocation("riftstrata",name)));
            if(holder.isEmpty())return false;selected.add(holder.get());
        }
        // These bounded siblings have their own gates; do not call across their generators.
        // Require separation from any qualifying root around the touched footprint.
        for (String key : new String[]{"expansion_prison","expansion_corrupt_altar","water_lift_station","shallow_ice_temple"})
            reg.getHolder(ResourceKey.create(Registries.STRUCTURE_SET,new ResourceLocation("riftstrata",key))).ifPresent(selected::add);
        var state=ChunkGeneratorStructureState.createForNormal(c.randomState(),c.seed(),c.biomeSource(),reg.asLookup());
        var opposite=point(ox,y,oz,18,22,rotation);
        int loX=Math.min(ox,opposite.getX()), hiX=Math.max(ox,opposite.getX());
        int loZ=Math.min(oz,opposite.getZ()), hiZ=Math.max(oz,opposite.getZ());
        for(var holder:selected){
            boolean mine=holder==mines.get();
            boolean sibling=holder.unwrapKey().map(k->k.location().getNamespace().equals("riftstrata") &&
                    switch(k.location().getPath()){
                        case "expansion_prison","expansion_corrupt_altar","water_lift_station","shallow_ice_temple" -> true;
                        default -> false;
                    }).orElse(false);
            // Native ChunkGenerator adds references from the eight-chunk radius of each
            // touched chunk. Evaluate prospective protected structures inside that exact
            // footprint union. Mines additionally check a full radius10 for physical overlap.
            int minX=mine?Math.min((loX>>4)-8,c.chunkPos().x-10):(loX>>4)-8;
            int maxX=mine?Math.max((hiX>>4)+8,c.chunkPos().x+10):(hiX>>4)+8;
            int minZ=mine?Math.min((loZ>>4)-8,c.chunkPos().z-10):(loZ>>4)-8;
            int maxZ=mine?Math.max((hiZ>>4)+8,c.chunkPos().z+10):(hiZ>>4)+8;
            for(int x=minX;x<=maxX;x++)for(int z=minZ;z<=maxZ;z++){
                var p=new ChunkPos(x,z);
                if(!mine&&!nativeReferenceRadius(p.x,p.z,Math.max(loX>>4,Math.min(hiX>>4,p.x)),Math.max(loZ>>4,Math.min(hiZ>>4,p.z))))continue;
                if(!holder.value().placement().isStructureChunk(state,p.x,p.z))continue;
                // Siblings never query each other's generation hooks recursively.
                if(sibling){
                    if(x>=(loX>>4)-6 && x<=(hiX>>4)+6 && z>=(loZ>>4)-6 && z<=(hiZ>>4)+6
                        &&!MicroIceTempleStructure.provablyOutsideColdHost(c,holder,p))return false;
                    continue;
                }
                for(var entry:holder.value().structures()){
                    Structure nearby=entry.structure().value();
                    var checked=new GenerationContext(c.registryAccess(),c.chunkGenerator(),c.biomeSource(),
                            c.randomState(),c.structureTemplateManager(),c.seed(),p,c.heightAccessor(),nearby.biomes()::contains);
                    var stub=nearby.findValidGenerationPoint(checked);
                    if(stub.isEmpty())continue;
                    var pieces=stub.get().getPiecesBuilder().build();
                    if(pieces.pieces().isEmpty())return false;
                    BoundingBox bounds=pieces.calculateBoundingBox();
                    if(bounds.getXSpan()>256||bounds.getZSpan()>256||bounds.getYSpan()>384)return false;
                    boolean intersectsXZ=bounds.minX()<=hiX+2&&bounds.maxX()>=loX-2&&bounds.minZ()<=hiZ+5&&bounds.maxZ()>=loZ-5;
                    if(intersectsXZ&&(mine||bounds.minY()<=y+11&&bounds.maxY()>=y-2))return false;
                }
            }
        }
        return true;
    }
    private static String str(JsonElement e){return e!=null&&e.isJsonPrimitive()&&e.getAsJsonPrimitive().isString()?e.getAsString():"";}
    private static BlockPos point(int ox,int y,int oz,int x,int z,Rotation rot){
        return StructureTemplate.transform(new BlockPos(x,0,z),Mirror.NONE,rot,BlockPos.ZERO).offset(ox,y,oz);
    }
    private static int surface(GenerationContext c,BlockPos p){
        return c.chunkGenerator().getBaseHeight(p.getX(),p.getZ(),Heightmap.Types.WORLD_SURFACE_WG,c.heightAccessor(),c.randomState());
    }
    private static NoiseColumn column(GenerationContext c,BlockPos p){
        return c.chunkGenerator().getBaseColumn(p.getX(),p.getZ(),c.heightAccessor(),c.randomState());
    }
    private static boolean dryAir(NoiseColumn c,int y){
        var b=c.getBlock(y);return b.isAir()&&b.getFluidState().isEmpty();
    }
    private static boolean foot(NoiseColumn c,int y,BlockPos p){
        var s=c.getBlock(y);
        return !(s.getBlock() instanceof FallingBlock)&&s.getFluidState().isEmpty()
            &&s.isFaceSturdy(EmptyBlockGetter.INSTANCE,p.atY(y),Direction.UP);
    }
}

