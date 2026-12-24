package privateqa.full133;
import java.util.*;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import java.lang.reflect.Method;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;

/** Private observer on real Forge registries; no remote candidate chunks are created. */
@Mod("full133qa") public final class FullIceDetachedProbe {
    static final long[] SEEDS={12001,948123,-50119};
    static final int REGION_RADIUS=24,HOST_CAP=24;
    String stage="registration";
    public FullIceDetachedProbe(){if(Boolean.getBoolean("full133qa"))MinecraftForge.EVENT_BUS.addListener(this::start);}
    static void say(String s){System.out.println("NATIVE_FULL133 "+s);}
    static void ck(boolean x,String s){if(!x)throw new IllegalStateException(s);}
    static boolean climate(NoiseBasedChunkGenerator gen,RandomState noise,int x,int z){
        for(int h:new int[]{64,80,96,120,144,176,208})
            if(coldHost(gen.getBiomeSource().getNoiseBiome(x>>2,h>>2,z>>2,noise.sampler())))return true;
        return false;
    }
    static boolean coldHost(Holder<Biome> h){return h.is(Biomes.FROZEN_PEAKS)||h.is(Biomes.SNOWY_SLOPES);}
    static String blockers(Registry<StructureSet> sets,ChunkGeneratorStructureState state,ChunkPos q){
        var possible=new HashSet<ResourceLocation>();
        for(var h:state.possibleStructureSets())h.unwrapKey().ifPresent(k->possible.add(k.location()));
        var active=new ArrayList<String>();var impossible=new ArrayList<String>();
        for(var h:sets.holders().limit(129).toList()){
            var id=h.unwrapKey().orElseThrow().location();if(id.toString().equals("riftstrata:full_ice_temple"))continue;
            if(id.getNamespace().equals("riftstrata")&&id.getPath().startsWith("far_rift_")&&!id.getPath().equals("far_rift_gate"))continue;
            if(!(h.value().placement() instanceof RandomSpreadStructurePlacement))continue;
            int radius=id.getNamespace().equals("minecraft")?switch(id.getPath()){
                case "mineshafts"->10;
                case "ancient_cities","woodland_mansions","villages","pillager_outposts","trail_ruins","trial_chambers"->8;
                default->4;
            }:8;
            if(state.hasStructureChunkInRange(h,q.x,q.z,radius)){
                (possible.contains(id)?active:impossible).add(id.toString());
            }
        }
        return " actualPossibleBlockers="+active+" impossibleBiomeBlockers="+impossible+" (random-spread only)";
    }
    // Exact read-only replay of the production guard, not a new acceptance policy.
    static void geometry(Structure full,Structure.GenerationContext ctx,NoiseBasedChunkGenerator gen,RandomState noise,ServerLevel w,int x,int y,int z,long seed,ChunkPos q)throws Exception{
        var ext=full.getClass().getDeclaredMethod("exterior",Structure.GenerationContext.class,NoiseBasedChunkGenerator.class,Map.class,BlockPos.class,Rotation.class,int.class,int.class);ext.setAccessible(true);
        var rock=full.getClass().getDeclaredMethod("rock",BlockState.class,BlockPos.class);rock.setAccessible(true);
        var mask=full.getClass().getDeclaredMethod("exactMask",StructureTemplate.class,int.class);mask.setAccessible(true);
        var rng=new WorldgenRandom(new LegacyRandomSource(0));rng.setLargeFeatureWithSalt(seed,q.x,q.z,0x35E89C67);
        int arm=rng.nextInt(2),front=arm==0?5:13;var original=Rotation.getRandom(rng);
        for(Rotation rotation:new Rotation[]{original,original.getRotated(Rotation.CLOCKWISE_90),original.getRotated(Rotation.CLOCKWISE_180),original.getRotated(Rotation.COUNTERCLOCKWISE_90)}){
            BlockPos origin=new BlockPos(x,y,z).subtract(StructureTemplate.transform(new BlockPos(9,0,11),Mirror.NONE,rotation,BlockPos.ZERO));
            var cache=new HashMap<BlockPos,NoiseColumn>();String first=null;int failures=0;var profiles=new ArrayList<String>();
            for(int u=-1;u<=1;u++)for(int v=1;v<=4;v++)for(int side=0;side<2;side++){
                int a=side==0?front+u:9+u,b=side==0?-v:22+v;
                var pos=origin.offset(StructureTemplate.transform(new BlockPos(a,0,b),Mirror.NONE,rotation,BlockPos.ZERO));
                boolean pass=(Boolean)ext.invoke(null,ctx,gen,cache,origin,rotation,a,b);
                if(!pass){
                    failures++;
                    if(first==null){
                        int grade=gen.getBaseHeight(pos.getX(),pos.getZ(),Heightmap.Types.WORLD_SURFACE_WG,w,noise)-1;
                        var col=gen.getBaseColumn(pos.getX(),pos.getZ(),w,noise);
                        first="EXTERIOR local="+a+","+b+" pos="+pos+" grade="+grade+" floor="+col.getBlock(y)+" head="+col.getBlock(y+1)+" upper="+col.getBlock(y+2);
                    }
                }
                if(u==0){int grade=gen.getBaseHeight(pos.getX(),pos.getZ(),Heightmap.Types.WORLD_SURFACE_WG,w,noise)-1;profiles.add(side+":"+v+":"+grade);}
            }
            int supportChecked=0;String remainder="-";
            if(first==null){
                outer:for(int u=0;u<19;u++)for(int v=0;v<23;v++){
                    var p=origin.offset(StructureTemplate.transform(new BlockPos(u,0,v),Mirror.NONE,rotation,BlockPos.ZERO));
                    var col=gen.getBaseColumn(p.getX(),p.getZ(),w,noise);supportChecked++;
                    var bearing=col.getBlock(y-1);
                    if(!(Boolean)rock.invoke(null,bearing,p.below())){first="FOUNDATION "+p.below()+" "+bearing;break outer;}
                    for(int h=0;h<12;h++){var st=col.getBlock(y+h);if(!st.isAir()&&!(Boolean)rock.invoke(null,st,p.above(h))){first="FOOTPRINT "+p.above(h)+" "+st;break outer;}}
                }
                if(first==null){var template=ctx.structureTemplateManager().get(new ResourceLocation("riftstrata","ancient/expansion_ice_temple_"+arm));
                    remainder="denseMask="+(template.isPresent()&&(Boolean)mask.invoke(null,template.get(),arm));}
            }
            say("GEOMETRY seed="+seed+" root="+q.x+","+q.z+" arm="+arm+" chosen="+(rotation==original)+" rotation="+rotation+" first="+(first==null?"none":first)+" exteriorFailures="+failures+"/24 supportColumns="+supportChecked+"/437 "+remainder+" centerlineGrades="+profiles);
        }
    }
    void start(ServerStartedEvent e){
        try{
            var s=e.getServer();ServerLevel w=s.overworld();
            ck(s.getWorldPath(LevelResource.ROOT).normalize().getFileName().toString().equals("Full133Synthetic")&&w.getSeed()==12001
                &&w.getForcedChunks().isEmpty()&&w.players().isEmpty(),"exclusive private default seed/no player or force");
            say("START private real Forge detached worldgen; three fixed seeds; no candidate load/place/force");
            var gen=(NoiseBasedChunkGenerator)w.getChunkSource().getGenerator();
            ck(gen.stable(NoiseGeneratorSettings.OVERWORLD),"normal overworld noise");
            var access=s.registryAccess();var structs=access.registryOrThrow(Registries.STRUCTURE);var sets=access.registryOrThrow(Registries.STRUCTURE_SET);
            var full=Objects.requireNonNull(structs.get(new ResourceLocation("riftstrata","expansion_ice_temple")));
            var compact=Objects.requireNonNull(structs.get(new ResourceLocation("riftstrata","shallow_ice_temple")));
            ck(full.getClass().getName().equals("dev.riftstrata.world.dungeon.FullIceTempleStructure")&&full.biomes().size()==2&&compact.biomes().size()==2,"true loaded full and compact distinct registry");
            ck(BuiltInRegistries.STRUCTURE_PROCESSOR.get(new ResourceLocation("riftstrata","full_ice_seam_guard"))!=null,"real seam processor registration");
            var holder=Objects.requireNonNull(sets.get(new ResourceLocation("riftstrata","full_ice_temple")));
            var placement=(RandomSpreadStructurePlacement)holder.placement();
            stage="placement native scalar and registry codec";
            ck(placement.spacing()==42&&placement.separation()==22&&holder.structures().size()==1&&holder.structures().get(0).structure().value()==full,"correct set and native placement");
            say("STAGE pre registry-aware placement codec");
            var encodedPlacement=RandomSpreadStructurePlacement.CODEC.encodeStart(RegistryOps.create(JsonOps.INSTANCE,access),placement).result().orElseThrow().getAsJsonObject();
            ck(encodedPlacement.get("salt").getAsInt()==1044695602,"correct unique native salt");
            say("STAGE registered placement codec ok salt="+encodedPlacement.get("salt")+" exclusion="+encodedPlacement.get("exclusion_zone"));
            var cold=full.getClass().getDeclaredMethod("cold",Structure.GenerationContext.class,BlockPos.class);cold.setAccessible(true);
            var reserve=full.getClass().getDeclaredMethod("separate",Structure.GenerationContext.class);reserve.setAccessible(true);
            long begin=System.nanoTime();Set<Integer> armPass=new TreeSet<>();int totalNativeCalcs=0;
            var regions=new ArrayList<int[]>();
            for(int rx=-REGION_RADIUS;rx<=REGION_RADIUS;rx++)for(int rz=-REGION_RADIUS;rz<=REGION_RADIUS;rz++)regions.add(new int[]{rx,rz});
            regions.sort(Comparator.<int[]>comparingInt(q->Math.max(Math.abs(q[0]),Math.abs(q[1]))).thenComparingInt(q->q[0]).thenComparingInt(q->q[1]));
            for(long seed:SEEDS){
                stage="seed "+seed+" randomstate";say("SEED_BEGIN "+seed);
                var noise=RandomState.create(access.registryOrThrow(Registries.NOISE_SETTINGS).getHolderOrThrow(NoiseGeneratorSettings.OVERWORLD).value(),access.lookupOrThrow(Registries.NOISE),seed);
                stage="seed "+seed+" native structure state";var state=ChunkGeneratorStructureState.createForNormal(noise,seed,gen.getBiomeSource(),access.lookupOrThrow(Registries.STRUCTURE_SET));
                stage="seed "+seed+" historical diagnostic";if(seed==-50119)say("R2_ACTUAL_REJECT_DIAGNOSTIC seed="+seed+" oldRoot=4,-256"+blockers(sets,state,new ChunkPos(4,-256)));
                int candidates=0,climateCount=0,host=0,accepted=0,reserveChecked=0,reserveTrue=0;
                for(var pair:regions){
                    ck((System.nanoTime()-begin)<200_000_000_000L,"bounded 200s detached probe");
                    if(host>=HOST_CAP)break;
                    stage="seed "+seed+" region "+pair[0]+","+pair[1]+" native placement";var q=placement.getPotentialStructureChunk(seed,pair[0]*placement.spacing(),pair[1]*placement.spacing());
                    if(!placement.isStructureChunk(state,q.x,q.z))continue;
                    candidates++;
                    int x=q.getMinBlockX()+16,z=q.getMinBlockZ()+16;
                    stage="seed "+seed+" root "+q+" climate";if(!climate(gen,noise,x,z))continue;
                    climateCount++;
                    stage="seed "+seed+" root "+q+" native height";int y=gen.getBaseHeight(x,z,Heightmap.Types.WORLD_SURFACE_WG,w,noise)-1;
                    if(y<64||y+11>=w.getMaxBuildHeight())continue;
                    var ctx=new Structure.GenerationContext(access,gen,gen.getBiomeSource(),noise,s.getStructureManager(),seed,q,w,full.biomes()::contains);
                    stage="seed "+seed+" root "+q+" exact cold";if(!(Boolean)cold.invoke(null,ctx,new BlockPos(x,y+1,z)))continue;
                    host++;totalNativeCalcs++;
                    var before=new ArrayList<Boolean>();if(seed==w.getSeed())for(int dx=0;dx<2;dx++)for(int dz=0;dz<2;dz++)before.add(w.getChunkSource().getChunkNow(q.x+dx,q.z+dz)!=null);
                    stage="seed "+seed+" root "+q+" production guard";var r=full.generate(access,gen,gen.getBiomeSource(),noise,s.getStructureManager(),seed,q,0,w,full.biomes()::contains);
                    if(seed==w.getSeed())for(int dx=0;dx<2;dx++)for(int dz=0;dz<2;dz++)ck((w.getChunkSource().getChunkNow(q.x+dx,q.z+dz)!=null)==before.get(dx*2+dz),"no candidate chunk created by detached generation");
                    if(r.isValid()){
                        ck(r.getPieces().size()==1&&r.getPieces().get(0) instanceof PoolElementStructurePiece,"single actual native root");
                        var piece=(PoolElementStructurePiece)r.getPieces().get(0);
                        ck(piece.getElement() instanceof SinglePoolElement,"actual singleton pool");
                        var encoded=SinglePoolElement.CODEC.encodeStart(RegistryOps.create(JsonOps.INSTANCE,access),(SinglePoolElement)piece.getElement()).result().orElseThrow().getAsJsonObject();
                        ck(encoded.get("processors").getAsString().equals("riftstrata:full_ice_seam_guard"),"actual production pool has exact guard");
                        String elem=encoded.get("location").getAsString();int arm=elem.contains("expansion_ice_temple_0")?0:elem.contains("expansion_ice_temple_1")?1:-1;
                        var box=piece.getBoundingBox();ck(arm>=0&&box.getYSpan()==12&&asSpans(box.getXSpan(),box.getZSpan())&&(box.minX()>>4)==q.x&&(box.maxX()>>4)==q.x+1&&(box.minZ()>>4)==q.z&&(box.maxZ()>>4)==q.z+1,"full actual piece");
                        accepted++;armPass.add(arm);
                        say("PASS seed="+seed+" root="+q.x+","+q.z+" y="+y+" arm="+arm+" rot="+piece.getRotation()+" origin="+piece.getPosition()+" bounds="+box+" liveTargetBefore="+before);
                    }else{
                        stage="seed "+seed+" root "+q+" exact geometry replay";
                        geometry(full,ctx,gen,noise,w,x,y,z,seed,q);
                        // Diagnostic separate native predicate only on the first four fail samples per seed.
                        // It does not assert which earlier guard actually rejected the root.
                        String note="not sampled";
                        if(reserveChecked<4){stage="seed "+seed+" root "+q+" native reservation diagnostic";boolean reservation=(Boolean)reserve.invoke(null,ctx);reserveChecked++;if(reservation)reserveTrue++;note=String.valueOf(reservation)+blockers(sets,state,q);}
                        say("REJECT seed="+seed+" root="+q.x+","+q.z+" y="+y+" reserveDiagnostic="+note+" liveTargetBefore="+before);
                    }
                }
                say("SEED seed="+seed+" actualPlacement="+candidates+" climatePrefilter="+climateCount+" exactCold="+host+" accepted="+accepted+" reservationChecks="+reserveChecked+" reservationsPass="+reserveTrue+" radius="+REGION_RADIUS+" cap="+HOST_CAP);
            }
            ck(w.getForcedChunks().isEmpty()&&w.players().isEmpty(),"no live player/force created");
            say("COMPLETE arms="+armPass+" actualGuardCalls="+totalNativeCalcs+" noWorldgenPlacement=true");
            if(armPass.size()!=2)say("HOLD full arm coverage absent; do not enable prototype");
            else say("DETACHED_PASS both arms; no actual placement or gameplay yet");
        }catch(Throwable t){say("HOLD stage="+stage+" "+t);t.printStackTrace(System.out);}
        finally{say("STOP_NOW");}
    }
    static boolean asSpans(int x,int z){return x==19&&z==23||x==23&&z==19;}
}
