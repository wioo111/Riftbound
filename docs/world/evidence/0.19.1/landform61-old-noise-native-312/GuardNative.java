package privateqa.oldnoise61;

import java.util.List;
import java.util.Optional;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.levelgen.BelowZeroRetrogen;
import net.minecraft.world.level.levelgen.blending.BlendingData;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

@Mod("privateoldnoise61")
public final class GuardNative {
    public GuardNative() { MinecraftForge.EVENT_BUS.addListener(this::started); }

    private static final class TerrainRead extends RuntimeException {
        final String read;
        TerrainRead(String read) { super(read, null, false, false); this.read=read; }
    }
    // Intentionally not given a live save chunk. Runtime uses the actual Forge/MC WorldGenRegion constructor,
    // centre lookup, true ProtoChunk and actual production Feature.place. Trap first post-guard world read.
    private static final class NoWriteRegion extends WorldGenRegion {
        NoWriteRegion(ServerLevel level, ProtoChunk chunk) {
            super(level, List.<ChunkAccess>of(chunk), ChunkStatus.FEATURES, 0);
        }
        @Override public BlockState getBlockState(BlockPos pos) { throw new TerrainRead("first_block"); }
        @Override public Holder<Biome> getBiome(BlockPos pos) { throw new TerrainRead("first_biome"); }
        @Override public boolean setBlock(BlockPos p, BlockState s, int flags, int depth) {
            throw new AssertionError("QA in-memory region may not write");
        }
    }
    private void started(ServerStartedEvent event) {
        String arm=System.getProperty("privateoldnoise61.arm","");
        if (!List.of("A","B").contains(arm)) return;
        try {
            ServerLevel level=event.getServer().overworld();
            var biomes=level.registryAccess().registryOrThrow(Registries.BIOME);
            // Vanilla classes/codecs, two independent saved-generation metadata fields.
            var old=BlendingData.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"min_section\":0,\"max_section\":16}")).result().orElseThrow();
            var ret=BelowZeroRetrogen.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"target_status\":\"minecraft:features\"}")).result().orElseThrow();
            ChunkPos center=new ChunkPos(-6,9);
            BlockPos origin=new BlockPos(center.getMinBlockX()+8,0,center.getMinBlockZ()+8);
            String[] ids={"crystal_cavern","underground_lake","cave_cascade","glacier_cave"};
            String[] classes={"CaveLandform","UndergroundLake","CaveCascade","GlacierCave"};
            String[] states={"fresh","blend_only","retrogen_only","both"};
            int passed=0;
            for (int i=0; i<ids.length; ++i) {
                var registryId=new ResourceLocation("riftstrata",ids[i]);
                Feature<?> raw=ForgeRegistries.FEATURES.getValue(registryId);
                if (raw==null || !raw.getClass().getSimpleName().equals(classes[i])) throw new AssertionError("Wrong registered class "+registryId);
                @SuppressWarnings("unchecked")
                Feature<NoneFeatureConfiguration> feature=(Feature<NoneFeatureConfiguration>)raw;
                for(int test=0;test<states.length;++test) {
                    boolean blend=(test&1)!=0, upgrade=(test&2)!=0;
                    var chunk=new ProtoChunk(center, UpgradeData.EMPTY, level, biomes, blend?old:null);
                    if (upgrade) chunk.setBelowZeroRetrogen(ret);
                    if (chunk.isOldNoiseGeneration()!=blend || chunk.isUpgrading()!=upgrade)
                        throw new AssertionError("Invalid native metadata");
                    boolean advanced=false;
                    String first="none";
                    var region=new NoWriteRegion(level,chunk);
                    if (!region.getCenter().equals(center) || region.getChunk(center.x,center.z)!=chunk)
                        throw new AssertionError("Invalid actual generation center");
                    var ctx=new FeaturePlaceContext<>(Optional.empty(),region,level.getChunkSource().getGenerator(),
                            RandomSource.create(1823L),origin,NoneFeatureConfiguration.INSTANCE);
                    try {
                        if(feature.place(ctx)) throw new AssertionError("Feature returned placed in no-write world");
                    } catch(TerrainRead reached) {
                        advanced=true; first=reached.read;
                    }
                    boolean expected = test==0 || (test==1 && arm.equals("A"));
                    System.out.printf("OLDNOISE61 CHECK arm=%s feature=%s state=%s old=%s upgrade=%s advanced=%s first=%s expect=%s%n",arm,ids[i],states[test],blend,upgrade,advanced,first,expected);
                    if (advanced!=expected) throw new AssertionError("Unexpected gate outcome "+registryId+" "+states[test]);
                    ++passed;
                }
            }
            System.out.printf("OLDNOISE61 PASS arm=%s cases=%d actual_registry=true fixture_in_memory=true writes=0%n",arm,passed);
        } catch (Throwable e) {
            System.out.println("OLDNOISE61 FAIL "+e);
            e.printStackTrace(System.out);
        }
    }
}
