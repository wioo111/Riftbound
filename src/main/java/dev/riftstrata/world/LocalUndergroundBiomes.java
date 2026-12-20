package dev.riftstrata.world;

import java.lang.ref.WeakReference;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReferenceArray;

import com.mojang.logging.LogUtils;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterLists;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Bounded selection for this server's unmodified Overworld source, with no region reads or registry mutation. */
@Mod.EventBusSubscriber(modid="riftstrata")
public final class LocalUndergroundBiomes {
    private static final String MOD = "riftstrata";
    private static final int MIN_QY = -13, MAX_QY = 13;
    private static final int CORRUPTION_RADIUS = 31, CRIMSON_RADIUS = 34;
    private static volatile Scope ACTIVE;
    private LocalUndergroundBiomes() {}

    private record Site(Holder<Biome> biome, TagKey<Biome> parent, RandomSpreadStructurePlacement placement,
                        int radius, int verticalRadius, int jitterSalt) {}

    /** Constructed off the hot path; no LEVEL_STEM or BiomeSource codec is replaced. */
    private static final class Scope {
        private final Object server;
        private final MultiNoiseBiomeSource source;
        private final long seed;
        private final Site corruption, crimson;
        private final AtomicReferenceArray<Anchor> first = new AtomicReferenceArray<>(64);
        private final AtomicReferenceArray<Anchor> second = new AtomicReferenceArray<>(64);
        private final AtomicReferenceArray<ParentMatch> parents = new AtomicReferenceArray<>(256);
        private record CandidateSets(Set<Holder<Biome>> vanilla, Set<Holder<Biome>> extended) {}
        private volatile CandidateSets possible;

        Scope(Object server, MultiNoiseBiomeSource source, long seed, Site corruption, Site crimson) {
            this.server = server;
            this.source = source;
            this.seed = seed;
            this.corruption = corruption;
            this.crimson = crimson;
        }

        Set<Holder<Biome>> include(Set<Holder<Biome>> vanilla) {
            CandidateSets current = possible;
            if (current != null && vanilla == current.vanilla) return current.extended;
            var copy = new LinkedHashSet<>(vanilla);
            copy.add(corruption.biome);
            copy.add(crimson.biome);
            // FeatureSorter consumes this iteration order when indexing decoration features.
            current = new CandidateSets(vanilla, Collections.unmodifiableSet(copy));
            possible = current;
            return current.extended;
        }

        Anchor anchor(Site site, int gx,int gz,int width) {
            var slots=site==corruption ? first : second;
            long key=((long)gx<<32)|(gz&0xFFFFFFFFL);
            int index=(int)((gx * 0x9E3779B9L ^ gz * 0x85EBCA6BL)&63);
            Anchor value=slots.get(index);
            if (value!=null && value.key==key) return value;
            var chunk=site.placement.getPotentialStructureChunk(seed,gx*width,gz*width);
            value=new Anchor(key,chunk.getMiddleBlockX(),chunk.getMiddleBlockZ());
            slots.set(index,value);
            return value;
        }
    }

    private record ParentMatch(WeakReference<Climate.Sampler> sampler, long anchor, boolean corruption, boolean matches) {}

    private static boolean parentMatches(Scope scope,Site site,Anchor anchor,Climate.Sampler sampler) {
        boolean corruption=site==scope.corruption;
        int h=System.identityHashCode(sampler);
        h ^= h >>> 16;
        long identity=anchor.key;
        int index=(h ^ (int)identity * 0x9E3779B9 ^ (int)(identity>>>32) * 0x85EBCA6B ^
                (corruption ? 0x7FEB352D : 0))&255;
        ParentMatch cached=scope.parents.get(index);
        if (cached!=null && cached.anchor==identity && cached.corruption==corruption && cached.sampler.get()==sampler)
            return cached.matches;
        boolean matches=vanillaParent(scope,site,sampler,anchor.x,anchor.z);
        if (!matches && corruption) {
            // A forest riverbank can cross the 31×25 template even when the chunk
            // center is plains. Sample only the four rotations of its interior.
            int minX=anchor.x-8, minZ=anchor.z-8;
            matches=vanillaParent(scope,site,sampler,minX+15,minZ+12)
                 || vanillaParent(scope,site,sampler,minX-12,minZ+15)
                 || vanillaParent(scope,site,sampler,minX-15,minZ-12)
                 || vanillaParent(scope,site,sampler,minX+12,minZ-15);
        }
        scope.parents.set(index,new ParentMatch(new WeakReference<>(sampler),identity,corruption,matches));
        return matches;
    }

    private static boolean vanillaParent(Scope scope,Site site,Climate.Sampler sampler,int x,int z) {
        var target=sampler.sample(x>>2,16,z>>2);
        // Zero depth asks for the surface family; absolute y=64 alone would not do so in mountains.
        var surface=new Climate.TargetPoint(target.temperature(),target.humidity(),target.continentalness(),
                target.erosion(),0L,target.weirdness());
        return scope.source.getNoiseBiome(surface).is(site.parent);
    }

    private record Anchor(long key,int x,int z) {}

    private static Site site(net.minecraft.core.RegistryAccess registries, String id, String structure,
                             int radius, int verticalRadius, int salt) {
        var key = ResourceKey.create(Registries.BIOME, new ResourceLocation(MOD, id));
        var set = ResourceKey.create(Registries.STRUCTURE_SET, new ResourceLocation(MOD, structure));
        var biome = registries.registryOrThrow(Registries.BIOME).getHolder(key).orElse(null);
        StructureSet resolved = registries.registryOrThrow(Registries.STRUCTURE_SET).get(set);
        if (biome == null || resolved == null
                || !(resolved.placement() instanceof RandomSpreadStructurePlacement placement)
                || placement.spacing() < 10 || placement.spacing() > 128) return null;
        return new Site(biome, TagKey.create(Registries.BIOME,new ResourceLocation(MOD,"has_structure/"+structure)),
                placement, radius, verticalRadius,salt);
    }

    @SubscribeEvent
    public static void beforeLevels(ServerAboutToStartEvent event) {
        var server=event.getServer();
        var registries=server.registryAccess();
        var dimensions=registries.registryOrThrow(Registries.LEVEL_STEM);
        var overworld=dimensions.get(LevelStem.OVERWORLD);
        if (overworld == null || overworld.generator().getClass()!=NoiseBasedChunkGenerator.class
                || !(overworld.generator() instanceof NoiseBasedChunkGenerator noise)
                || !noise.stable(NoiseGeneratorSettings.OVERWORLD)
                || !(noise.getBiomeSource() instanceof MultiNoiseBiomeSource source)
                || source.getClass()!=MultiNoiseBiomeSource.class
                || !source.stable(MultiNoiseBiomeSourceParameterLists.OVERWORLD)) return;
        // Do not change a custom dimension reusing the same instance.
        if (dimensions.entrySet().stream().anyMatch(e -> !e.getKey().equals(LevelStem.OVERWORLD)
                && e.getValue().generator().getBiomeSource()==source)) return;
        var corruption=site(registries,"corruption","corruption_rift",CORRUPTION_RADIUS,48,23841041);
        var crimson=site(registries,"crimson","crimson_nest",CRIMSON_RADIUS,45,23841043);
        if (corruption == null || crimson == null) return;
        ACTIVE = new Scope(server,source,server.getWorldData().worldGenOptions().seed(),corruption,crimson);
        LogUtils.getLogger().info("Riftstrata local underground biome scope attached to vanilla Overworld");
    }

    @SubscribeEvent
    public static void afterStop(ServerStoppedEvent event) {
        var scope=ACTIVE;
        if (scope != null && scope.server==event.getServer()) ACTIVE=null;
    }

    /** Coremod post-return; even an already memoized vanilla possible-biome set is retained and augmented. */
    public static Set<Holder<Biome>> possible(Set<Holder<Biome>> vanilla, BiomeSource source) {
        var scope=ACTIVE;
        return scope != null && scope.source==source ? scope.include(vanilla) : vanilla;
    }

    /** Coremod post-return; accepts the original biome result without recursively invoking the patched overload. */
    public static Holder<Biome> select(Holder<Biome> vanilla, MultiNoiseBiomeSource source,
                                      int quartX,int quartY,int quartZ,Climate.Sampler sampler) {
        if (quartY<MIN_QY || quartY>MAX_QY) return vanilla;
        var scope=ACTIVE;
        if (scope==null || scope.source!=source) return vanilla;
        int x=quartX<<2, y=quartY<<2, z=quartZ<<2;
        var a=match(scope,scope.corruption,sampler,x,y,z);
        var b=match(scope,scope.crimson,sampler,x,y,z);
        return a <= b && a != Long.MAX_VALUE ? scope.corruption.biome
                : b != Long.MAX_VALUE ? scope.crimson.biome : vanilla;
    }

    private static long match(Scope scope, Site site, Climate.Sampler sampler, int x, int y, int z) {
        int r=site.radius, width=site.placement.spacing(), blockWidth=width<<4;
        int fromX=Math.floorDiv(x-r,blockWidth), toX=Math.floorDiv(x+r,blockWidth);
        int fromZ=Math.floorDiv(z-r,blockWidth), toZ=Math.floorDiv(z+r,blockWidth);
        long best=Long.MAX_VALUE;
        for(int gx=fromX;gx<=toX;gx++) for(int gz=fromZ;gz<=toZ;gz++) {
            var anchor=scope.anchor(site,gx,gz,width);
            // Crimson Jigsaw starts at chunk minimum. Keep the old chunk center for the parent climate.
            int originOffset=site==scope.crimson ? 8 : 0;
            int dx=x-anchor.x+originOffset, dz=z-anchor.z+originOffset;
            // Distinguish a narrow N–S cleft from broad chambers. Preserve a F3-readable contiguous core.
            long h=site.biome==scope.corruption.biome ? 2L*dx*dx+dz*(long)dz : dx*(long)dx+dz*(long)dz;
            // Small deterministic top/bottom edge changes per 16 × 16 patch, with a full-thickness core.
            int bias=(int)((scope.seed ^ (long)(x>>4)*341873128712L ^ (long)(z>>4)*132897987541L
                            ^ site.jitterSalt) & 7)-3;
            int dy=y+(site==scope.crimson ? 16 : 4)+bias;
            if (h*site.verticalRadius*site.verticalRadius+(long)dy*dy*r*r
                    >= (long)r*r*site.verticalRadius*site.verticalRadius || h>=best) continue;
            if (parentMatches(scope,site,anchor,sampler)) best=h;
        }
        return best;
    }
}
