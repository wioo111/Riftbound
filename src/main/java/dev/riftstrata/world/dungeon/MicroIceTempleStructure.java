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
public final class MicroIceTempleStructure extends Structure {
    private static final Codec<MicroIceTempleStructure> CODEC=RecordCodecBuilder.create(i->i.group(
        settingsCodec(i), StructureTemplatePool.CODEC.fieldOf("start_pool").forGetter(v->v.pool)
    ).apply(i,MicroIceTempleStructure::new));
    private static final DeferredRegister<StructureType<?>> TYPES=DeferredRegister.create(Registries.STRUCTURE_TYPE,"riftstrata");
    private static final RegistryObject<StructureType<MicroIceTempleStructure>> TYPE=TYPES.register("micro_ice_temple",()->()->CODEC);
    private static final ResourceLocation POOL=new ResourceLocation("riftstrata","ancient/micro_ice_temple");
    private static final String START="riftstrata:ancient/micro_ice_temple_";
    // Vanilla dry replacement inside the authored shell only; never replace liquids,
    // vegetation, bedrock or any unidentified blocks. No clearing outside the template.
    private static final Set<String> ENVELOPE=Set.of("stone","deepslate","andesite","diorite","granite","tuff","dirt","grass_block","coarse_dirt","calcite","snow_block","packed_ice","blue_ice");
    private static final String[] NEAR={"villages","pillager_outposts","ancient_cities","buried_treasures","strongholds","woodland_mansions","trail_ruins"};
    private static final Optional<StructurePlacement> STOCK_MINES=StructurePlacement.CODEC.parse(JsonOps.INSTANCE,JsonParser.parseString(
        "{\"type\":\"minecraft:random_spread\",\"frequency\":0.004,\"frequency_reduction_method\":\"legacy_type_3\",\"salt\":0,\"separation\":0,\"spacing\":1}")).result();
    static boolean nativeReferenceRadius(int targetX,int targetZ,int startX,int startZ) {
        return Math.abs(startX-targetX)<=8 && Math.abs(startZ-targetZ)<=8;
    }
    private final Holder<StructureTemplatePool> pool;
    private MicroIceTempleStructure(StructureSettings s,Holder<StructureTemplatePool> p){super(s);pool=p;}
    public static void register(IEventBus bus){TYPES.register(bus);}
    @Override public StructureType<?> type(){return TYPE.get();}

    @Override protected Optional<GenerationStub> findGenerationPoint(GenerationContext c){
        if(!pool.unwrapKey().map(k->k.location().equals(POOL)).orElse(false))return Optional.empty();
        int ox=c.chunkPos().getMinBlockX()-1,oz=c.chunkPos().getMinBlockZ()+2;
        var preview=placementRandom(c);
        var turn=Rotation.getRandom(preview);
        int arm=preview.nextInt(2); // originally EMPTY is 0; existing v1 retains 1 and the same turn
        int shaftX=arm==0?8:15;
        int deck=approachDeck(c,ox,oz,turn,arm==0?10:13), y=deck-9;
        if(deck<64||y-1<c.heightAccessor().getMinBuildHeight()||deck+32>=c.heightAccessor().getMaxBuildHeight())return Optional.empty();
        if(!centerAllows(c,ox,y,oz,turn))return Optional.empty();
        // Only the new arm seats the unchanged template below its own native shaft lip.
        // Require the original cold center above, and the shifted one: the existing
        // eight-pose sibling reservation veto still conservatively covers both arms.
        if(arm==0){
            int nativeLip=surface(c,point(ox,0,oz,shaftX,3,turn));
            int lift=nativeLip-(y+6);
            if(lift<0||lift>4)return Optional.empty();
            y+=lift;
            if(!centerAllows(c,ox,y,oz,turn))return Optional.empty();
        }

        // Short approach bends naturally across the contour. No ownership of blocks there.
        int[][] route=arm==0?new int[][]{{10,-4},{10,-3},{10,-2},{10,-1},{10,0},{10,1},{10,2},{9,2},{8,2},{8,3}}:new int[][]{{13,-4},{13,-3},{13,-2},{13,-1},{13,0},{13,1},{13,2},{14,2},{15,2},{15,3}};
        NoiseColumn earlier=null;int earlierY=0;
        for(var u:route){
            var p=point(ox,0,oz,u[0],u[1],turn);
            int landing=surface(c,p);var col=column(c,p);
            if(arm==0&&!frozenPeaksSurface(c,p.atY(landing)))return Optional.empty();
            if(Math.abs(landing-deck)>4||!foot(col,landing-1,p)||!dryAir(col,landing)||!dryAir(col,landing+1))return Optional.empty();
            if(earlier!=null){
                if(Math.abs(earlierY-landing)>1)return Optional.empty();
                if(earlierY<landing&&!dryAir(earlier,earlierY+2)||landing<earlierY&&!dryAir(col,landing+2))return Optional.empty();
            }
            earlier=col;earlierY=landing;
        }
        if(earlierY!=y+6)return Optional.empty();
        try{if(!protectedSets(c,ox,y,oz,turn))return Optional.empty();}
        catch(RuntimeException unknownProtection){return Optional.empty();}

        for(int x=6;x<=16;x++)for(int z=0;z<=5;z++){
            var p=point(ox,0,oz,x,z,turn);var col=column(c,p);
            if(!foot(col,y-1,p))return Optional.empty();
            boolean shaft=x==shaftX&&z==3;
            for(int q=y;q<y+(shaft?6:4);q++)if(!safeRock(col.getBlock(q),p.atY(q)))return Optional.empty();
            int cap=surface(c,p),roof=y+(shaft?5:3);
            if(cap<=roof||cap-roof-1>32)return Optional.empty();
            for(int q=roof+1;q<cap;q++)if(!safeRock(col.getBlock(q),p.atY(q)))return Optional.empty();
        }
        // Check every retained side of the 5-block shaft before touching its core.
        for(var off:new int[][]{{-1,0},{1,0},{0,-1},{0,1}}){
            var p=point(ox,0,oz,shaftX+off[0],3+off[1],turn);var col=column(c,p);
            for(int q=y+1;q<=y+5;q++)if(!safeRock(col.getBlock(q),p.atY(q)))return Optional.empty();
        }
        var template=c.structureTemplateManager().get(new ResourceLocation(START+arm));
        if(template.isEmpty()||!exactSparseMask(template.get(),shaftX-6))return Optional.empty();
        var origin=point(ox,y,oz,6,0,turn);
        var result=JigsawPlacement.addPieces(c,pool,Optional.empty(),1,origin.above(),false,Optional.empty(),24);
        if(result.isEmpty())return Optional.empty();
        var stub=result.get();var builder=stub.getPiecesBuilder();var pieces=builder.build().pieces();
        if(pieces.size()!=1||!(pieces.get(0) instanceof PoolElementStructurePiece root)||
                !(root.getElement() instanceof SinglePoolElement element)||!root.getJunctions().isEmpty()||
                !root.getPosition().equals(origin)||root.getRotation()!=turn)return Optional.empty();
        var bounds=root.getBoundingBox();
        if(bounds.getYSpan()!=6||!(bounds.getXSpan()==6&&bounds.getZSpan()==11||bounds.getXSpan()==11&&bounds.getZSpan()==6))return Optional.empty();
        var codec=SinglePoolElement.CODEC.encodeStart(RegistryOps.create(JsonOps.INSTANCE,c.registryAccess()),element).result();
        if(codec.isEmpty()||!codec.get().isJsonObject())return Optional.empty();
        var json=codec.get().getAsJsonObject();
        if(!str(json.get("location")).equals(START+arm)||!str(json.get("processors")).equals("minecraft:empty")||!str(json.get("projection")).equals("rigid"))return Optional.empty();
        return Optional.of(new GenerationStub(stub.position(),Either.right(builder)));
    }
    // Stock overworld terrain has no powder-snow surface branch for Frozen Peaks.
    // Test the real BiomeManager zoom plus all quart corners it could consider.
    // This is intentionally v0-only; keep the prior cold-center rule as well.
    private static boolean frozenPeaksSurface(GenerationContext c,BlockPos p){
        if(c.chunkGenerator().getClass()!=NoiseBasedChunkGenerator.class||
            !((NoiseBasedChunkGenerator)c.chunkGenerator()).stable(NoiseGeneratorSettings.OVERWORLD)||
            c.biomeSource().getClass()!=net.minecraft.world.level.biome.MultiNoiseBiomeSource.class)return false;
        var bm=new net.minecraft.world.level.biome.BiomeManager(
            (x,y,z)->c.biomeSource().getNoiseBiome(x,y,z,c.randomState().sampler()),
            net.minecraft.world.level.biome.BiomeManager.obfuscateSeed(c.seed()));
        for(int dy=-1;dy<=2;dy++){
            var cell=p.offset(0,dy,0);
            if(!bm.getBiome(cell).is(net.minecraft.world.level.biome.Biomes.FROZEN_PEAKS))return false;
            int x=(cell.getX()-2)>>2,y=(cell.getY()-2)>>2,z=(cell.getZ()-2)>>2;
            for(int a=0;a<2;a++)for(int b=0;b<2;b++)for(int e=0;e<2;e++)
                if(!c.biomeSource().getNoiseBiome(x+a,y+b,z+e,c.randomState().sampler())
                    .is(net.minecraft.world.level.biome.Biomes.FROZEN_PEAKS))return false;
        }
        return true;
    }
    private static WorldgenRandom placementRandom(GenerationContext c){
        var r=new WorldgenRandom(new LegacyRandomSource(0));
        r.setLargeFeatureSeed(c.seed(),c.chunkPos().x,c.chunkPos().z);
        return r;
    }
    private static int approachDeck(GenerationContext c,int ox,int oz,Rotation turn,int entranceX){
        return surface(c,point(ox,0,oz,entranceX,-1,turn));
    }
    private static boolean centerAllows(GenerationContext c,int ox,int y,int oz,Rotation turn){
        var center=point(ox,y+1,oz,11,2,turn);
        return c.validBiome().test(c.biomeSource().getNoiseBiome(center.getX()>>2,center.getY()>>2,center.getZ()>>2,c.randomState().sampler()));
    }

    /** True only for a known stock cold-host gate which rejects every known entry layout. */
    static boolean provablyOutsideColdHost(GenerationContext from,Holder<StructureSet> holder,ChunkPos target){
        try{
            if(!holder.unwrapKey().map(k->k.location().equals(new ResourceLocation("riftstrata","shallow_ice_temple"))).orElse(false)
                ||from.chunkGenerator().getClass()!=NoiseBasedChunkGenerator.class
                ||!((NoiseBasedChunkGenerator)from.chunkGenerator()).generatorSettings().is(NoiseGeneratorSettings.OVERWORLD)
                ||from.biomeSource().getClass()!=net.minecraft.world.level.biome.MultiNoiseBiomeSource.class
                ||from.heightAccessor().getMinBuildHeight()!=-64||from.heightAccessor().getMaxBuildHeight()!=320)return false;
            var entries=holder.value().structures();
            if(entries.size()!=1||entries.get(0).weight()!=1)return false;
            var entry=entries.get(0).structure();
            if(!entry.unwrapKey().map(k->k.location().equals(new ResourceLocation("riftstrata","shallow_ice_temple"))).orElse(false)
                ||!(entry.value() instanceof MicroIceTempleStructure ice)
                ||!ice.pool.unwrapKey().map(k->k.location().equals(POOL)).orElse(false))return false;
            var poolJson=StructureTemplatePool.DIRECT_CODEC.encodeStart(RegistryOps.create(JsonOps.INSTANCE,from.registryAccess()),ice.pool.value()).result();
            if(poolJson.isEmpty()||!poolJson.get().isJsonObject())return false;
            var poolData=poolJson.get().getAsJsonObject();
            if(!poolData.has("elements")||!poolData.get("elements").isJsonArray()
                ||!str(poolData.get("fallback")).equals("minecraft:empty"))return false;
            var slots=poolData.getAsJsonArray("elements");
            if(slots.size()!=2)return false;
            for(int i=0;i<2;i++){
                var slot=slots.get(i).getAsJsonObject();
                if(slot.get("weight").getAsInt()!=1)return false;
                var element=slot.getAsJsonObject("element");
                if(!str(element.get("element_type")).equals("minecraft:single_pool_element")||
                    !str(element.get("location")).equals(START+i)||!str(element.get("processors")).equals("minecraft:empty")||
                    !str(element.get("projection")).equals("rigid"))return false;
            }
            var host=ice.biomes();
            var expected=net.minecraft.tags.TagKey.create(Registries.BIOME,new ResourceLocation("riftstrata","has_structure/micro_ice_temple"));
            if(!host.unwrapKey().map(expected::equals).orElse(false)||host.size()!=2
                ||host.stream().noneMatch(h->h.is(net.minecraft.world.level.biome.Biomes.FROZEN_PEAKS))
                ||host.stream().noneMatch(h->h.is(net.minecraft.world.level.biome.Biomes.SNOWY_SLOPES)))return false;
            for(int arm=0;arm<2;arm++){
                var template=from.structureTemplateManager().get(new ResourceLocation(START+arm));
                if(template.isEmpty()||!exactSparseMask(template.get(),arm==0?2:9))return false;
            }
            var c=new GenerationContext(from.registryAccess(),from.chunkGenerator(),from.biomeSource(),from.randomState(),
                from.structureTemplateManager(),from.seed(),target,from.heightAccessor(),host::contains);
            int ox=target.getMinBlockX()-1,oz=target.getMinBlockZ()+2;
            // Keep potential ice in reserve even if a future layout may use another turn.
            // Neither a pool roll nor a warm preferred turn is evidence for release.
            for(var turn:Rotation.values())
                if(centerAllows(c,ox,approachDeck(c,ox,oz,turn,13)-9,oz,turn)
                    ||centerAllows(c,ox,approachDeck(c,ox,oz,turn,10)-9,oz,turn))return false;
            return true;
        }catch(RuntimeException unknown){
            return false; // keep the reservation for any unrecognized configuration
        }
    }
    private static boolean safeRock(net.minecraft.world.level.block.state.BlockState b,BlockPos p){
        var id=net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(b.getBlock());
        return !(b.getBlock() instanceof FallingBlock)&&b.getFluidState().isEmpty()
            &&id.getNamespace().equals("minecraft")&&ENVELOPE.contains(id.getPath())&&b.isCollisionShapeFullBlock(net.minecraft.world.level.EmptyBlockGetter.INSTANCE,p);
    }
    private static boolean exactSparseMask(StructureTemplate t,int shaftLocalX){
        var n=t.save(new net.minecraft.nbt.CompoundTag());
        var records=n.getList("blocks",10);if(records.size()!=266)return false;
        var positions=new java.util.HashSet<BlockPos>();
        for(var rec:records){
            var p=((net.minecraft.nbt.CompoundTag)rec).getList("pos",3);
            if(p.size()!=3)return false;
            int x=p.getInt(0),y=p.getInt(1),z=p.getInt(2);
            if(x<0||x>=11||z<0||z>=6||y<0||y>=6||y>=4&&(x!=shaftLocalX||z!=3)||!positions.add(new BlockPos(x,y,z)))return false;
        }
        return true;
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
        for (String key : new String[]{"expansion_prison","expansion_corrupt_altar","water_lift_station","shallow_library"})
            reg.getHolder(ResourceKey.create(Registries.STRUCTURE_SET,new ResourceLocation("riftstrata",key))).ifPresent(selected::add);
        var state=ChunkGeneratorStructureState.createForNormal(c.randomState(),c.seed(),c.biomeSource(),reg.asLookup());
        var opposite=point(ox,y,oz,16,5,rotation);
        var corner=point(ox,y,oz,6,0,rotation);
        int loX=Math.min(corner.getX(),opposite.getX()), hiX=Math.max(corner.getX(),opposite.getX());
        int loZ=Math.min(corner.getZ(),opposite.getZ()), hiZ=Math.max(corner.getZ(),opposite.getZ());
        for(var holder:selected){
            boolean mine=holder==mines.get();
            boolean sibling=holder.unwrapKey().map(k->k.location().getNamespace().equals("riftstrata") &&
                    switch(k.location().getPath()){
                        case "expansion_prison","expansion_corrupt_altar","water_lift_station","shallow_library" -> true;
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
                    if(x>=(loX>>4)-6 && x<=(hiX>>4)+6 && z>=(loZ>>4)-6 && z<=(hiZ>>4)+6)return false;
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

