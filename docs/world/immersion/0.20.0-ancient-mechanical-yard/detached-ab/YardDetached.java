
import java.util.*;
import java.nio.file.Path;
import com.mojang.serialization.*;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.placement.*;
import net.minecraft.world.level.levelgen.structure.pools.*;
import net.minecraft.world.level.levelgen.structure.templatesystem.*;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.SharedConstants;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.*;
import net.minecraft.server.*;
import net.minecraft.server.packs.*;
import net.minecraft.server.packs.repository.*;
import net.minecraft.server.packs.resources.*;
import net.minecraft.tags.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.material.Fluid;


public final class YardDetached {
public static void main(String[] a) throws Exception {
 long[] seeds=Arrays.stream(a[2].split(",")).mapToLong(Long::parseLong).toArray();int radius=Integer.parseInt(a[3]);
 if(seeds.length<1||seeds.length>3)throw new IllegalArgumentException("at most three bounded seeds");
 if(radius<1||radius>12)throw new IllegalArgumentException();
 SharedConstants.tryDetectVersion();Bootstrap.bootStrap();
 var ty=(MappedRegistry<StructureType<?>>)BuiltInRegistries.STRUCTURE_TYPE;
 ty.unfreeze();
 for (String[] e : new String[][]{
    {"ancient_watchtower","dev.riftstrata.world.ancient.AncientWatchtowerStructure"},
    {"ancient_waystation","dev.riftstrata.world.ancient.AncientWaystationStructure"},
    {"abandoned_farm","dev.riftstrata.world.facilities.AbandonedFarmStructure"},
    {"shallow_supply","dev.riftstrata.world.facilities.ShallowSupplyStructure"},
    {"shallow_library","dev.riftstrata.world.dungeon.ShallowLibraryStructure"}}) {
    var fld=Class.forName(e[1]).getDeclaredField("CODEC");fld.setAccessible(true);
    @SuppressWarnings("unchecked") Codec<Structure> codec=(Codec<Structure>)fld.get(null);
    Registry.register(ty,new ResourceLocation("riftstrata",e[0]),(StructureType<Structure>)()->codec);
 }
 ty.freeze();
 var pr=(MappedRegistry<StructureProcessorType<?>>)BuiltInRegistries.STRUCTURE_PROCESSOR;pr.unfreeze();
 var pf=Class.forName("dev.riftstrata.world.longnight.VillageFrameAnchor").getDeclaredField("CODEC");pf.setAccessible(true);
 @SuppressWarnings("unchecked") Codec<StructureProcessor> pc=(Codec<StructureProcessor>)pf.get(null);
 Registry.register(pr,new ResourceLocation("riftstrata","long_night_frame_anchor"),(StructureProcessorType<StructureProcessor>)()->pc);pr.freeze();
 try(var rm=new MultiPackResourceManager(PackType.SERVER_DATA,List.of(ServerPacksSource.createVanillaPackSource(),
                  new PathPackResources("palace-probe",Path.of(a[0]),false)))) {
            var flu=BuiltInRegistries.FLUID;
            var tl=new TagLoader<Holder<Fluid>>(id->flu.getHolder(ResourceKey.create(Registries.FLUID,id)),TagManager.getTagDir(Registries.FLUID));
            Map<TagKey<Fluid>,List<Holder<Fluid>>> ft=new HashMap<>();
            tl.loadAndBuild(rm).forEach((k,l)->ft.put(TagKey.create(Registries.FLUID,k),List.copyOf(l)));
            flu.bindTags(ft);
            int stock=0;
            for(var block:BuiltInRegistries.BLOCK)for(var state:block.getStateDefinition().getPossibleStates()) {
                state.initCache();stock++;
            }
            if(stock!=24135||ft.getOrDefault(FluidTags.WATER,List.of()).size()!=2
                    ||ft.getOrDefault(FluidTags.LAVA,List.of()).size()!=2
                    ||!net.minecraft.world.level.material.Fluids.WATER.defaultFluidState().is(FluidTags.WATER)
                    ||!net.minecraft.world.level.material.Fluids.FLOWING_WATER.defaultFluidState().is(FluidTags.WATER)
                    ||!Blocks.LAVA.defaultBlockState().getFluidState().is(FluidTags.LAVA))
                throw new IllegalStateException("invalid actual static registry tags/cache: "+stock);
            System.out.printf("GLACIER_NATIVE_STATE_CACHE count=%d source=%s lava=%s stone=%s%n",stock,
                    Blocks.WATER.defaultBlockState().getFluidState(),
                    Blocks.LAVA.defaultBlockState().getFluidState(),
                    Blocks.STONE.defaultBlockState().getFluidState());
            if(!Blocks.WATER.defaultBlockState().getFluidState().is(FluidTags.WATER)
              ||Blocks.LAVA.defaultBlockState().getFluidState().is(FluidTags.WATER)
              ||!Blocks.STONE.defaultBlockState().getFluidState().isEmpty())throw new IllegalStateException("invalid native fluid cache");
            var layer=RegistryLayer.createRegistryAccess();
            var w=RegistryDataLoader.load(rm,layer.getAccessForLoading(RegistryLayer.WORLDGEN),RegistryDataLoader.WORLDGEN_REGISTRIES);
            var access=layer.replaceFrom(RegistryLayer.WORLDGEN,w).compositeAccess();
            var br=access.registryOrThrow(Registries.BIOME);
            var bl=new TagLoader<Holder<Biome>>(id->br.getHolder(ResourceKey.create(Registries.BIOME,id)),TagManager.getTagDir(Registries.BIOME));
            var bt=new HashMap<TagKey<Biome>,List<Holder<Biome>>>();
            bl.loadAndBuild(rm).forEach((id,b)->bt.put(TagKey.create(Registries.BIOME,id),List.copyOf(b)));
            br.bindTags(bt);
            for(long seed:seeds){
            var preset=WorldPresets.getNormalOverworld(access);
            var g=(NoiseBasedChunkGenerator)preset.generator();
            var noise=RandomState.create(access.registryOrThrow(Registries.NOISE_SETTINGS).getHolderOrThrow(NoiseGeneratorSettings.OVERWORLD).value(),
                access.lookupOrThrow(Registries.NOISE),seed);
            var terrain=LevelHeightAccessor.create(preset.type().value().minY(),preset.type().value().height());
            var sr=access.registryOrThrow(Registries.STRUCTURE);
            var sets=access.registryOrThrow(Registries.STRUCTURE_SET);
            var palace=Objects.requireNonNull(sr.get(new ResourceLocation("riftstrata:ancient_waystation")));
            var placement=(RandomSpreadStructurePlacement)Objects.requireNonNull(sets.get(new ResourceLocation("riftstrata:ancient_waystations"))).placement();
            var state=ChunkGeneratorStructureState.createForNormal(noise,seed,g.getBiomeSource(),access.lookupOrThrow(Registries.STRUCTURE_SET));
            var ops=RegistryOps.create(JsonOps.INSTANCE,access);
            if(palace.biomes().size()!=6||placement.spacing()!=38||placement.separation()!=14)throw new AssertionError("Wrong loaded data");
            for(String k:List.of("ancient_waystations","ancient_watchtowers","abandoned_farm","shallow_supply","far_rift_gate","long_night_villages","shallow_library"))Objects.requireNonNull(sets.get(new ResourceLocation("riftstrata",k)),k);
            try(var storage=LevelStorageSource.createDefault(Path.of(a[1])).createAccess("probe-template-manager-"+seed)) {
                var tm=new StructureTemplateManager(rm,storage,DataFixers.getDataFixer(),BuiltInRegistries.BLOCK.asLookup());
                for(int rx=-radius;rx<=radius;rx++)for(int rz=-radius;rz<=radius;rz++) {
                    var q=placement.getPotentialStructureChunk(seed,rx*placement.spacing(),rz*placement.spacing());
                    if(!placement.isStructureChunk(state,q.x,q.z))continue;
                    var res=palace.generate(access,g,g.getBiomeSource(),noise,tm,seed,q,0,terrain,palace.biomes()::contains);
                    if(!res.isValid()){System.out.printf("YARD seed=%d chunk=%d,%d REJECT%n",seed,q.x,q.z);continue;}
                    var old=new ArrayList<String>();String yard=null;
                    for(var pp:res.getPieces()){
                        if(!(pp instanceof PoolElementStructurePiece el)||!(el.getElement() instanceof SinglePoolElement pe))throw new AssertionError(pp);
                        var js=SinglePoolElement.CODEC.encodeStart(ops,pe).getOrThrow(false,x->{throw new AssertionError(x);}).getAsJsonObject();
                        var id=js.get("location").getAsString();String sig=js.toString()+"@"+el.getPosition()+"@"+el.getRotation()+"@"+el.getGroundLevelDelta()+"@"+el.getBoundingBox();
                        if(id.equals("riftstrata:ancient/mechanical_yard")){if(yard!=null||old.size()<4)throw new AssertionError("bad optional order");yard=sig;}else{if(yard!=null)throw new AssertionError("optional piece not last");old.add(sig);}
                    }
                    if(old.size()<4)throw new AssertionError("original station count "+old.size());
                    System.out.printf("YARD seed=%d chunk=%d,%d PASS old=%s | appended=%s%n",seed,q.x,q.z,old,yard);
                }
            }
            }
        }
    }
}
