package dev.riftstrata.world.dungeon;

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

    @Override protected Optional<GenerationStub> findGenerationPoint(GenerationContext c){
        if(!pool.unwrapKey().map(k->k.location().equals(POOL)).orElse(false))return Optional.empty();
        int ox=c.chunkPos().getMinBlockX()-1, oz=c.chunkPos().getMinBlockZ()+2;
        // Replay only the data-independent part of vanilla Jigsaw's fresh context stream:
        // one rotation, then its indexed draw into two equal entries. Actual Jigsaw identity,
        // rotation and resulting world bounding box are independently checked below.
        var preview=new WorldgenRandom(new LegacyRandomSource(0));
        preview.setLargeFeatureSeed(c.seed(),c.chunkPos().x,c.chunkPos().z);
        Rotation turn=Rotation.getRandom(preview);
        int variant=preview.nextInt(2), x=variant==0?9:14;
        BlockPos outward=point(ox,0,oz,x,-1,turn);
        int deck=surface(c,outward), y=deck-8;
        if(deck<64||y-1<c.heightAccessor().getMinBuildHeight()||deck+2>=c.heightAccessor().getMaxBuildHeight())return Optional.empty();
        var center=point(ox,y+1,oz,9,11,turn);
        if(!c.validBiome().test(c.biomeSource().getNoiseBiome(center.getX()>>2,center.getY()>>2,center.getZ()>>2,c.randomState().sampler())))
            return Optional.empty();
        for(int u=x-1;u<=x+1;u++) for(int z=-4;z<=0;z++){
            var p=point(ox,y,oz,u,z,turn);var column=column(c,p);
            if(!dryAir(column,deck)||!dryAir(column,deck+1)||z<0&&!foot(column,deck-1,p))return Optional.empty();
        }
        // Exclusion structure starts read the same bounded native generation context and
        // consume their own random stream. No chunk lookup/force-load or world edits.
        try {
            if(!protectedSets(c,ox,y,oz,turn))return Optional.empty();
        } catch (RuntimeException unreadableProtection) {
            return Optional.empty();
        }
        // A single open roof cell is required above the seven-step stair run.
        // Keep that opening and its immediate surface surroundings away from natural fluid.
        for(int u=x-1;u<=x+1;u++) for(int z=3;z<=5;z++){
            var p=point(ox,y,oz,u,z,turn);
            var col=column(c,p);
            for(int yy=deck;yy<=deck+2;yy++) if(!col.getBlock(yy).getFluidState().isEmpty()) return Optional.empty();
        }
        Set<BlockPos> closedRoof=null;
        int slightDips=0, perimeterDips=0;
        for(int u=0;u<19;u++)for(int z=0;z<23;z++){
            var p=point(ox,y,oz,u,z,turn);
            // The nine-point sampler is useful for shortlist ranking, never an acceptance check.
            int height=surface(c,p)-deck;
            if(height < -1 || height > 3)return Optional.empty();
            boolean dip=height == -1;
            if(dip){
                // One-block terrain contour only under a verified solid courtyard roof;
                // never use this allowance on the throat, bespoke terrain, or a large open side.
                if(variant!=1 || !(c.chunkGenerator() instanceof NoiseBasedChunkGenerator noise)
                        || !noise.stable(NoiseGeneratorSettings.OVERWORLD)
                        || (u>=x-1&&u<=x+1&&z<=7) || ++slightDips>64
                        || ((u==0||u==18||z==0||z==22)&&++perimeterDips>4))return Optional.empty();
                if(closedRoof==null)closedRoof=closedRoof(c,variant);
                if(!closedRoof.contains(new BlockPos(u,7,z)))return Optional.empty();
            }
            var column=column(c,p);
            if(!foot(column,y-1,p))return Optional.empty();
            for(int yy=y;yy<deck;yy++){
                var b=column.getBlock(yy);var key=BuiltInRegistries.BLOCK.getKey(b.getBlock());
                if(!b.getFluidState().isEmpty() || !key.getNamespace().equals("minecraft")
                        || (!ENVELOPE.contains(key.getPath()) && !(dip&&yy==deck-1&&b.isAir())))
                    return Optional.empty();
            }
        }
        var start=new BlockPos(ox,y+1,oz);
        var result=JigsawPlacement.addPieces(c,pool,Optional.empty(),1,start,false,Optional.empty(),32);
        if(result.isEmpty())return Optional.empty();
        var stub=result.get();var builder=stub.getPiecesBuilder();var pieces=builder.build().pieces();
        if(pieces.size()!=1||!(pieces.get(0) instanceof PoolElementStructurePiece root)
            ||!(root.getElement() instanceof SinglePoolElement element)||!root.getJunctions().isEmpty()
            ||!root.getPosition().equals(new BlockPos(ox,y,oz))||root.getRotation()!=turn)return Optional.empty();
        var bounds=root.getBoundingBox();
        if(bounds.getYSpan()!=8||!((bounds.getXSpan()==19&&bounds.getZSpan()==23)||(bounds.getXSpan()==23&&bounds.getZSpan()==19)))
            return Optional.empty();
        var codec=SinglePoolElement.CODEC.encodeStart(RegistryOps.create(JsonOps.INSTANCE,c.registryAccess()),element).result();
        if(codec.isEmpty()||!codec.get().isJsonObject())return Optional.empty();
        var json=codec.get().getAsJsonObject();
        if(!str(json.get("location")).equals(START+variant)||!str(json.get("processors")).equals("minecraft:empty")
                ||!str(json.get("projection")).equals("rigid"))return Optional.empty();
        return Optional.of(new GenerationStub(stub.position(),Either.right(builder)));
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

