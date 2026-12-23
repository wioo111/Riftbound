import java.nio.file.*;
import java.util.*;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import net.minecraft.SharedConstants;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.resources.*;
import net.minecraft.server.*;
import net.minecraft.server.packs.*;
import net.minecraft.server.packs.resources.*;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.tags.*;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.level.*;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.material.Fluid;

public final class VariantSites {
    record Site(String key,String implementation,String suffix){}
    static final List<Site> SITES=List.of(
        new Site("collapsed_palace","CollapsedPalaceStructure","collapsed_palace_gallery"),
        new Site("lost_shipyard","LostShipyardStructure","lost_shipyard_ruptured"),
        new Site("starlit_observatory","StarlitObservatoryStructure","starlit_observatory_screened"),
        new Site("suspended_village","SuspendedVillageStructure","deck_courtyard"),
        new Site("whale_skeleton","WhaleSkeletonStructure","whale_skeleton_fractured"));
    static ResourceLocation id(String s){return new ResourceLocation("riftstrata",s);}
    static <T> void tags(MultiPackResourceManager rm,Registry<T> reg,ResourceKey<? extends Registry<T>> key){
        var loader=new TagLoader<Holder<T>>(name->reg.getHolder(ResourceKey.create(key,name)),TagManager.getTagDir(key));
        Map<TagKey<T>,List<Holder<T>>> all=new HashMap<>();
        loader.loadAndBuild(rm).forEach((name,values)->all.put(TagKey.create(key,name),List.copyOf(values)));
        reg.bindTags(all);
    }
    @SuppressWarnings("unchecked")
    static void codec(MappedRegistry<StructureType<?>> reg,String key,String type)throws Exception{
        var field=Class.forName("dev.riftstrata.world.farrift."+type).getDeclaredField("CODEC");
        field.setAccessible(true);
        Codec<Structure> c=(Codec<Structure>)field.get(null);
        Registry.register(reg,id(key),(StructureType<Structure>)()->c);
    }
    public static void main(String[] a)throws Exception{
        // This uses exact saved generator JSON and real Structure.generate; the scratch
        // template manager is never asked to create a world or write any chunk.
        int radius=Integer.parseInt(a[2]);
        if(radius<1||radius>12||a.length<4||a.length>10)throw new IllegalArgumentException("bounded search");
        Path pack=Path.of(a[0]);
        SharedConstants.tryDetectVersion();Bootstrap.bootStrap();
        var reg=(MappedRegistry<StructureType<?>>)BuiltInRegistries.STRUCTURE_TYPE;
        reg.unfreeze();
        for(var site:SITES)codec(reg,site.key(),site.implementation());
        codec(reg,"far_rift_relay","FarRiftRelay");
        reg.freeze();
        try(var rm=new MultiPackResourceManager(PackType.SERVER_DATA,List.of(ServerPacksSource.createVanillaPackSource(),
                 new PathPackResources("far-rift-variant-probe",pack,false)))){
            tags(rm,BuiltInRegistries.FLUID,Registries.FLUID);
            int blocks=0;
            for(var b:BuiltInRegistries.BLOCK)for(var s:b.getStateDefinition().getPossibleStates()){s.initCache();blocks++;}
            if(blocks!=24135||!net.minecraft.world.level.material.Fluids.WATER.defaultFluidState().is(FluidTags.WATER))throw new AssertionError("no stock fluid cache");
            var layers=RegistryLayer.createRegistryAccess();
            var registry=RegistryDataLoader.load(rm,layers.getAccessForLoading(RegistryLayer.WORLDGEN),RegistryDataLoader.WORLDGEN_REGISTRIES);
            var access=layers.replaceFrom(RegistryLayer.WORLDGEN,registry).compositeAccess();
            var br=access.registryOrThrow(Registries.BIOME);
            tags(rm,br,Registries.BIOME);
            var ops=RegistryOps.create(JsonOps.INSTANCE,access);
            var file=pack.resolve("data/riftstrata/dimension/far_rift.json");
            var stem=LevelStem.CODEC.parse(ops,JsonParser.parseString(Files.readString(file))).getOrThrow(false,System.err::println);
            var g=(NoiseBasedChunkGenerator)stem.generator();
            var ns=ResourceKey.create(Registries.NOISE_SETTINGS,id("far_rift"));
            if(!g.stable(ns)||g.getBiomeSource().possibleBiomes().size()!=4)throw new AssertionError("wrong saved Far Rift generator");
            var h=LevelHeightAccessor.create(stem.type().value().minY(),stem.type().value().height());
            var structs=access.registryOrThrow(Registries.STRUCTURE);
            var sets=access.registryOrThrow(Registries.STRUCTURE_SET);
            var pools=access.registryOrThrow(Registries.TEMPLATE_POOL);
            var settings=access.registryOrThrow(Registries.NOISE_SETTINGS).getHolderOrThrow(ns).value();
            try(var scratch=LevelStorageSource.createDefault(Path.of(a[1])).createAccess("template-manager")){
                var tm=new StructureTemplateManager(rm,scratch,DataFixers.getDataFixer(),BuiltInRegistries.BLOCK.asLookup());
                for(int i=3;i<a.length;i++){
                    long seed=Long.parseLong(a[i]);
                    var noise=RandomState.create(settings,access.lookupOrThrow(Registries.NOISE),seed);
                    var state=ChunkGeneratorStructureState.createForNormal(noise,seed,g.getBiomeSource(),access.lookupOrThrow(Registries.STRUCTURE_SET));
                    for(var site:SITES){
                        var id=id("far_rift/sites/"+site.key());
                        var target=Objects.requireNonNull(structs.get(id));
                        var pool=Objects.requireNonNull(pools.get(id));
                        if(pool.size()!=3)throw new AssertionError("unexpected weight total "+id);
                        var placement=(RandomSpreadStructurePlacement)Objects.requireNonNull(sets.get(id("far_rift_"+site.key()))).placement();
                        int tested=0,stock=0,variant=0,rejected=0;
                        for(int ring=0;ring<=radius&&variant<1;ring++)for(int x=-ring;x<=ring&&variant<1;x++)for(int z=-ring;z<=ring&&variant<1;z++){
                            if(Math.max(Math.abs(x),Math.abs(z))!=ring)continue;
                            var q=placement.getPotentialStructureChunk(seed,x*placement.spacing(),z*placement.spacing());
                            if(!placement.isStructureChunk(state,q.x,q.z))continue;
                            tested++;
                            var result=target.generate(access,g,g.getBiomeSource(),noise,tm,seed,q,0,h,target.biomes()::contains);
                            if(!result.isValid()){rejected++;continue;}
                            var p=(PoolElementStructurePiece)result.getPieces().get(0);
                            var encoded=SinglePoolElement.CODEC.encodeStart(ops,(SinglePoolElement)p.getElement()).getOrThrow(false,System.err::println);
                            var template=encoded.getAsJsonObject().get("location").getAsString();
                            var at=p.getPosition();
                            if(!template.endsWith("/"+site.suffix())){stock++;continue;}
                            variant++;
                            var bb=p.getBoundingBox();
                            System.out.printf("VAR68_HIT %d %s %d %d %d %d %d %s %s %d %d %d %d %d %d %d%n",
                                seed,site.key(),q.x,q.z,at.getX(),at.getY(),at.getZ(),p.getRotation(),template,
                                bb.minX(),bb.minY(),bb.minZ(),bb.maxX(),bb.maxY(),bb.maxZ(),result.getPieces().size());
                        }
                        System.out.printf("VAR68_SUM %d %s tested=%d rejected=%d stock=%d variant=%d%n",seed,site.key(),tested,rejected,stock,variant);
                    }
                }
            }
        }
    }
}
