package privateqa.adaptivecache;

import com.mojang.serialization.JsonOps;
import dev.riftstrata.world.reshape.*;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Method;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pools.*;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;

/** Actual native source-manager object assay; never place a structure, change
 * a block, spawn an actor, request a ticket, or claim a natural site. */
@Mod("privateqa_adaptivecache")
public final class AdaptiveCacheParity {
    static final long SEED=7105814753089342048L;
    static final ChunkPos ROOT=new ChunkPos(-558,436);
    static final String[] WORKS={"rail_station","mechanical_forge","cells","facility_warehouse_works"};
    static final String[] CITY={"library","tomb","lower_court_cache","library_reading_nook"};
    static final String[] FIXED={"living_power","living_storage","living_quarters","mechanical_yard"};
    static void need(boolean b,String why){if(!b)throw new IllegalStateException(why);}
    static void log(String line){System.out.println("ADAPTIVE_CACHE_PARITY "+line);}
    public AdaptiveCacheParity(){MinecraftForge.EVENT_BUS.addListener(this::start);}
    private static Set<Object> identities(){return Collections.newSetFromMap(new IdentityHashMap<>());}
    private static Method getter(Class<?> type,String name)throws ReflectiveOperationException{
        var m=type.getDeclaredMethod(name);m.setAccessible(true);return m;
    }
    private static long collections(){return ManagementFactory.getGarbageCollectorMXBeans().stream().mapToLong(m->Math.max(0,m.getCollectionCount())).sum();}
    private static long proc(String field)throws Exception{
        for(String line:Files.readAllLines(Path.of("/proc/self/status")))if(line.startsWith(field+":"))
            return Long.parseLong(line.substring(field.length()+1).trim().split("\\s+")[0])*1024L;
        throw new IllegalStateException("missing owned PID memory field "+field);
    }
    private record Memory(long heap,long rss,long hwm,long collections){}
    private static Memory memory(String phase)throws Exception{
        long before=collections();long[] heap=new long[3],rss=new long[3];
        for(int i=0;i<3;i++){
            long prior=collections();System.gc();long deadline=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(10);
            while(collections()<=prior&&System.nanoTime()<deadline)Thread.sleep(25);
            need(collections()>prior,"controlled per-sample GC not observed");Thread.sleep(150);
            heap[i]=ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();rss[i]=proc("VmRSS");
            log("MEMORY_SAMPLE phase="+phase+" sample="+i+" heap="+heap[i]+" RSS="+rss[i]+" HWM="+proc("VmHWM")+" gc="+collections());
        }
        long after=collections();need(after>before,"controlled GC not observed");Arrays.sort(heap);Arrays.sort(rss);
        return new Memory(heap[1],rss[1],proc("VmHWM"),after);
    }
    private static void noTargetChunks(ServerLevel level,String phase){
        for(var dimension:level.getServer().getAllLevels()){int forced=dimension.getForcedChunks().size();need(forced==0,"unexpected force");log("FORCE phase="+phase+" dimension="+dimension.dimension().location()+" count="+forced);}
        need(level.players().isEmpty(),"unexpected player");
        for(int x=-8;x<=8;x++)for(int z=-8;z<=8;z++)
            need(level.getChunkSource().getChunkNow(ROOT.x+x,ROOT.z+z)==null,"controlled source query loaded target "+x+"/"+z);
    }
    private static WaystationChild child(String name){return WaystationChild.of("riftstrata:ancient/"+name).orElseThrow();}
    private static void preload(StructureTemplateManager manager,String asset,Vec3i size){
        var t=manager.get(new ResourceLocation(asset)).orElseThrow();need(t.getSize().equals(size),"native template dimension "+asset);
    }
    private static void noWarmCourtCache(StructureTemplateManager manager,String arm)throws Exception{
        var template=manager.get(new ResourceLocation("riftstrata","ancient/waystation_living_railway")).orElseThrow();
        var field=AdaptiveSurfacePiece.class.getDeclaredField("COMPOSITES");field.setAccessible(true);var entries=(List<?>)field.get(null);
        synchronized(entries){for(var entry:entries){
            var root=(java.lang.ref.Reference<?>)getter(entry.getClass(),"root").invoke(entry);
            var value=(java.lang.ref.Reference<?>)getter(entry.getClass(),"geometry").invoke(entry);
            need(root.get()!=template||value.get()==null,"already-live native court aggregate; matched source assay requires cold parsed cohort");
        }}
        if(arm.equals("B")){
            var pf=AdaptiveSurfacePiece.class.getDeclaredField("PARTS");pf.setAccessible(true);var parts=(List<?>)pf.get(null);
            synchronized(parts){for(var entry:parts){
                var family=getter(entry.getClass(),"family").invoke(entry);
                var value=(java.lang.ref.Reference<?>)getter(entry.getClass(),"geometry").invoke(entry);
                need(family!=AdaptiveSurfacePiece.Family.WAYSTATION_COURT||value.get()==null,"already-live native court part");
            }}
        }
        log("COLD_PARSED_COURT arm="+arm+" admitted=true");
    }
    private static List<SurfaceRoute> controlledRoutes(BlockPos origin,int sea){
        // Fixed same-height owned landing descriptors for this detached object
        // test only; not presented as real terrain, entrance or world placement.
        var out=new ArrayList<SurfaceRoute>();
        for(var p:List.of(new BlockPos(12,31,-53),new BlockPos(-50,31,-58),new BlockPos(72,31,-59),new BlockPos(12,16,92))){
            var at=origin.offset(p);out.add(new SurfaceRoute(at,p.getZ()>0?Direction.SOUTH:Direction.NORTH,at.getY(),16,sea,SurfaceRoute.Mode.OWNED_LANDING));
        }return List.copyOf(out);
    }
    private record Observed(long rows,long lists,long refs,long residents,int geometries,int aggregates){}
    @SuppressWarnings("unchecked")
    private static Observed count(List<AdaptiveSurfacePiece> pieces,String arm)throws Exception{
        Method geometry=getter(AdaptiveSurfacePiece.class,"geometry");var all=new ArrayList<Object>();var visited=identities();var queue=new ArrayDeque<Object>();
        for(var p:pieces)queue.add(((Optional<?>)geometry.invoke(p)).orElseThrow());
        var rootSet=identities();rootSet.addAll(queue);need(rootSet.size()==16,"exact distinct aggregate geometries");
        Method columns=null,residents=null,parts=null,local=null,residentLocal=null;boolean initialized=false;
        while(!queue.isEmpty()){
            var g=queue.removeFirst();if(!visited.add(g))continue;all.add(g);
            if(!initialized){
                columns=getter(g.getClass(),"columns");residents=getter(g.getClass(),"residents");
                try{parts=getter(g.getClass(),"parts");}catch(NoSuchMethodException absent){parts=null;}
                need((parts!=null)==arm.equals("B"),"actual before/after geometry ABI does not match arm");initialized=true;
            }
            if(parts!=null)for(var p:(List<?>)parts.invoke(g))queue.add(p);
        }
        var maps=new ArrayList<Map<Long,List<?>>>();var keys=new TreeSet<Long>();var residentIdentities=new HashMap<BlockPos,Set<Object>>();
        for(var g:all){
            var map=(Map<Long,List<?>>)columns.invoke(g);maps.add(map);keys.addAll(map.keySet());
            for(var resident:(List<?>)residents.invoke(g)){
                if(residentLocal==null)residentLocal=getter(resident.getClass(),"local");var at=(BlockPos)residentLocal.invoke(resident);
                residentIdentities.computeIfAbsent(at,k->identities()).add(resident);
            }
        }
        long rowCount=0,listCount=0,referenceCount=0;
        for(long key:keys){
            // Exact identity is counted in per-column bounded working sets.
            // A Source has immutable local XZ/Y so it cannot be shared at a
            // different key. No five-million-row auxiliary identity map.
            var lists=identities();var byY=new HashMap<Integer,Set<Object>>();
            for(var map:maps){
                var list=map.get(key);if(list==null||!lists.add(list))continue;
                for(var row:list){
                    if(local==null)local=getter(row.getClass(),"local");var at=(BlockPos)local.invoke(row);
                    need(BlockPos.asLong(at.getX(),0,at.getZ())==key,"actual source XZ mismatch");
                    byY.computeIfAbsent(at.getY(),k->identities()).add(row);referenceCount++;
                }
            }
            listCount+=lists.size();for(var rows:byY.values())rowCount+=rows.size();
        }
        long actorCount=residentIdentities.values().stream().mapToLong(Set::size).sum();
        return new Observed(rowCount,listCount,referenceCount,actorCount,all.size(),rootSet.size());
    }
    private void start(ServerStartedEvent event){
        var server=event.getServer();try{
            var level=server.overworld();String arm=System.getProperty("adaptive.cache.arm","");
            need(Set.of("A","B").contains(arm)&&level.getSeed()==SEED,"fixed seed and explicit A/B arm");
            var path=server.getWorldPath(LevelResource.ROOT).toRealPath();var sentinel=path.resolveSibling("private-adaptive-cache-sentinel");
            need(path.getFileName().toString().equals("AdaptiveCacheParityQA")&&!Files.isSymbolicLink(sentinel)&&Files.isRegularFile(sentinel)
                &&Files.readString(sentinel).strip().equals("private exact adaptive cache source parity"),"private sentinel");
            noTargetChunks(level,"BEFORE");var manager=server.getStructureManager();var registry=level.registryAccess().registryOrThrow(Registries.TEMPLATE_POOL);
            var pool=registry.get(new ResourceLocation("riftstrata","ancient/start"));need(pool!=null&&pool.size()==1,"actual singleton root pool");
            var actual=pool.getRandomTemplate(RandomSource.create(0));need(actual instanceof SinglePoolElement,"actual native single source");
            var root=(SinglePoolElement)actual;
            var encoded=SinglePoolElement.CODEC.encodeStart(RegistryOps.create(JsonOps.INSTANCE,level.registryAccess()),root).result().orElseThrow().getAsJsonObject();
            need(encoded.get("location").getAsString().equals("riftstrata:ancient/waystation_living_railway")&&encoded.get("processors").getAsString().equals("minecraft:empty")&&encoded.get("projection").getAsString().equals("rigid"),"exact actual native root");
            preload(manager,"riftstrata:ancient/waystation_living_railway",new Vec3i(25,35,15));
            for(String n:FIXED){var c=child(n);preload(manager,c.asset(),c.size());}
            for(String n:WORKS){var c=child(n);preload(manager,c.asset(),c.size());}
            for(String n:CITY){var c=child(n);preload(manager,c.asset(),c.size());}
            for(var wing:RoyalCourtWing.canonical())preload(manager,wing.asset(),wing.size());
            need(RoyalCourtWing.canonical().size()==18,"actual18 source wings");noTargetChunks(level,"PRELOADED");
            var before=memory("PRELOADED");noWarmCourtCache(manager,arm);var origin=new BlockPos(ROOT.getMinBlockX(),72,ROOT.getMinBlockZ());var routes=controlledRoutes(origin,level.getChunkSource().getGenerator().getSeaLevel());
            var keep=new ArrayList<AdaptiveSurfacePiece>();var names=new HashSet<String>();long started=System.nanoTime();
            for(String w:WORKS)for(String c:CITY){
                var original=new PoolElementStructurePiece(manager,root,origin,root.getGroundLevelDelta(),Rotation.NONE,root.getBoundingBox(manager,origin,Rotation.NONE));
                var children=new ArrayList<WaystationChild>();for(String fixed:FIXED)children.add(child(fixed));children.add(child(w));children.add(child(c));
                need(WaystationChild.exact(children),"original canonical 6-child combination");
                var piece=new AdaptiveSurfacePiece(manager,original,ROOT,AdaptiveSurfacePiece.Family.WAYSTATION_COURT,routes,children,List.of(),List.of(),RoyalCourtWing.canonical());
                need(piece.validSurface()&&piece.rootChunk().equals(ROOT)&&piece.waystationChildren().size()==6&&piece.royalWings().size()==18&&names.add(w+"/"+c),"exact native composite identity");
                keep.add(piece);log("COMBINATION works="+w+" city="+c+" cardinality="+keep.size());
            }
            long buildNs=System.nanoTime()-started;need(keep.size()==16,"all original weights represented");noTargetChunks(level,"BUILT");
            var after=memory("RETAINED"); // before identity inspection overhead
            var actualCounts=count(keep,arm);long expectedRows=arm.equals("A")?4983936:315654,expectedLists=arm.equals("A")?254112:17853,expectedRefs=arm.equals("A")?4983936:330774,expectedResidents=arm.equals("A")?288:18;
            log("IDENTITY arm="+arm+" rows="+actualCounts.rows()+" lists="+actualCounts.lists()+" references="+actualCounts.refs()+" residents="+actualCounts.residents()+" geometries="+actualCounts.geometries()+" aggregates="+actualCounts.aggregates());
            need(actualCounts.rows()==expectedRows&&actualCounts.lists()==expectedLists&&actualCounts.refs()==expectedRefs&&actualCounts.residents()==expectedResidents&&actualCounts.aggregates()==16,"true actual native retained identities");
            need(actualCounts.geometries()==(arm.equals("A")?16:47),"actual complete/part graph cardinality");noTargetChunks(level,"AFTER");
            log("DONE arm="+arm+" combos=16 preHeap="+before.heap()+" retainedHeap="+after.heap()+" deltaHeap="+(after.heap()-before.heap())+" preRSS="+before.rss()+" retainedRSS="+after.rss()+" deltaRSS="+(after.rss()-before.rss())+" retainedHWM="+after.hwm()+" buildNs="+buildNs+" targetLoaded=0");
            java.lang.ref.Reference.reachabilityFence(keep); // live through all actual measurements
        }catch(Throwable bad){bad.printStackTrace();log("HOLD "+bad);}finally{server.halt(false);}
    }
}
