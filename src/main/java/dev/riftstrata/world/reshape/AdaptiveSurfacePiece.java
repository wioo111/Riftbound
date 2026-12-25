package dev.riftstrata.world.reshape;

import java.util.*;
import java.lang.ref.WeakReference;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pieces.*;
import net.minecraft.world.level.levelgen.structure.templatesystem.*;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.*;

/** Original native rigid source with local authored-cell support and clearance.
 * Native start BB contains only authored geometry and actual approach cells.
 * Full legal vertical write envelope is local, not a spawn/reference volume. */
public final class AdaptiveSurfacePiece extends PoolElementStructurePiece {
    private static final int FORMAT=1;
    private static final DeferredRegister<StructurePieceType> TYPES=DeferredRegister.create(Registries.STRUCTURE_PIECE,"riftstrata");
    private static final RegistryObject<StructurePieceType> TYPE=TYPES.register("adaptive_surface_piece",()->AdaptiveSurfacePiece::new);
    private static final org.slf4j.Logger LOG=com.mojang.logging.LogUtils.getLogger();
    public static void register(IEventBus bus){TYPES.register(bus);}
    public enum Family {
        GATE("far_rift_gate","far_rift_gate","far_rift/ruined_ring",9,6,7,0,false),
        DECLINING("declining_village","long_night/declining_village","long_night/declining_village",34,18,24,6,true),
        CURSED("cursed_village","long_night/cursed_village","long_night/cursed_village",34,18,24,6,true),
        LOST("lost_village","long_night/lost_village","long_night/lost_village",34,18,24,6,true),
        FOREST_HUNTING_CAMP("forest_hunting_camp","long_night/forest_hunting_camp","long_night/forest_hunting_camp",21,10,23,1,false),
        FARM("abandoned_farm","facility/abandoned_farm","facility/abandoned_farm",17,8,19,1,false),
        WATCHTOWER("watchtower","ancient_watchtower","ancient/watchtower",7,13,7,1,false),
        PALACE("far_rift_palace","far_rift/sites/collapsed_palace","far_rift/sites/collapsed_palace",17,14,19,0,false),
        PALACE_GALLERY("far_rift_palace_gallery","far_rift/sites/collapsed_palace","far_rift/sites/collapsed_palace_gallery",17,14,19,0,false),
        YARD("far_rift_shipyard","far_rift/sites/lost_shipyard","far_rift/sites/lost_shipyard_compact",17,14,19,0,false),
        YARD_RUPTURED("far_rift_shipyard_ruptured","far_rift/sites/lost_shipyard","far_rift/sites/lost_shipyard_ruptured",17,14,19,0,false),
        YARD_FULL("far_rift_shipyard_full","far_rift/sites/lost_shipyard","far_rift/sites/lost_shipyard",17,14,19,0,false),
        OBS("far_rift_observatory","far_rift/sites/starlit_observatory","far_rift/sites/starlit_observatory_compact",17,14,19,0,false),
        OBS_SCREENED("far_rift_observatory_screened","far_rift/sites/starlit_observatory","far_rift/sites/starlit_observatory_screened",17,14,19,0,false),
        OBS_FULL("far_rift_observatory_full","far_rift/sites/starlit_observatory","far_rift/sites/starlit_observatory",17,14,19,0,false),
        WHALE("far_rift_whale","far_rift/sites/whale_skeleton","far_rift/sites/whale_skeleton_compact",17,14,19,0,false),
        WHALE_FRACTURED("far_rift_whale_fractured","far_rift/sites/whale_skeleton","far_rift/sites/whale_skeleton_fractured",17,14,19,0,false),
        WHALE_FULL("far_rift_whale_full","far_rift/sites/whale_skeleton","far_rift/sites/whale_skeleton",17,14,19,0,false),
        DECK_REALM("far_rift_village_realm","far_rift/sites/suspended_village","far_rift/sites/village_split/deck_district",65,27,65,12,false),
        DECK_REALM_COURTYARD("far_rift_village_realm_courtyard","far_rift/sites/suspended_village","far_rift/sites/village_split/deck_courtyard_district",65,27,65,12,false),
        DECK_DISTRICT("far_rift_village_district","far_rift/sites/suspended_village","far_rift/sites/village_split/deck_district",65,27,65,12,false),
        DECK_DISTRICT_COURTYARD("far_rift_village_district_courtyard","far_rift/sites/suspended_village","far_rift/sites/village_split/deck_courtyard_district",65,27,65,12,false),
        DECK("far_rift_village","far_rift/sites/suspended_village","far_rift/sites/village_split/deck",17,14,19,0,false),
        DECK_COURTYARD("far_rift_village_courtyard","far_rift/sites/suspended_village","far_rift/sites/village_split/deck_courtyard",17,14,19,0,false),
        DECK_FULL("far_rift_village_full","far_rift/sites/suspended_village","far_rift/sites/suspended_village",17,14,19,0,false),
        WAYSTATION("waystation","ancient_waystation","ancient/waystation_living_railway",25,35,15,31,false),
        WAYSTATION_COURT("waystation_court","ancient_waystation","ancient/waystation_living_railway",25,35,15,31,false),
        PURPLE_COMPLEX_W("purple_complex_w","corruption_rift","world/corruption/rift_complex_0",121,45,121,33,false),
        PURPLE_COMPLEX_E("purple_complex_e","corruption_rift","world/corruption/rift_complex_1",121,45,121,33,false),
        PURPLE_W("purple_w","corruption_rift","world/corruption/rift_0",31,28,25,25,false),
        PURPLE_E("purple_e","corruption_rift","world/corruption/rift_1",31,28,25,25,false),
        CRIMSON_COMPLEX_W("crimson_complex_w","crimson_nest","world/corruption/nest_complex_0",117,113,117,110,false),
        CRIMSON_COMPLEX_E("crimson_complex_e","crimson_nest","world/corruption/nest_complex_1",117,113,117,110,false),
        CRIMSON_W("crimson_w","crimson_nest","world/corruption/nest_deep_0",31,113,31,110,false),
        CRIMSON_E("crimson_e","crimson_nest","world/corruption/nest_deep_1",31,113,31,110,false),
        MICRO_W("micro_ice_w","shallow_ice_temple","ancient/micro_ice_temple_0",11,6,6,5,false),
        MICRO_E("micro_ice_e","shallow_ice_temple","ancient/micro_ice_temple_1",11,6,6,5,false),
        ICE_W("ice_w","expansion_ice_temple","ancient/expansion_ice_temple_0",19,12,23,0,false),
        ICE_E("ice_e","expansion_ice_temple","ancient/expansion_ice_temple_1",19,12,23,0,false),
        MINE_COMPLEX_W("mine_complex_w","expansion_mine","ancient/expansion_mine_0",19,12,23,0,false),
        MINE_COMPLEX_E("mine_complex_e","expansion_mine","ancient/expansion_mine_1",19,12,23,0,false),
        MINE_W("mine_w","expansion_mine","ancient/expansion_mine_0",19,12,23,0,false),
        MINE_E("mine_e","expansion_mine","ancient/expansion_mine_1",19,12,23,0,false),
        LIBRARY_W("library_w","shallow_library","ancient/library_courtyard_0",19,8,23,7,false),
        LIBRARY_E("library_e","shallow_library","ancient/library_courtyard_1",19,8,23,7,false),
        PRISON_W("prison_w","expansion_prison","ancient/expansion_prison_extended_0",33,10,23,7,false),
        PRISON_E("prison_e","expansion_prison","ancient/expansion_prison_extended_1",33,10,23,7,false),
        ALTAR_W("altar_w","expansion_corrupt_altar","ancient/expansion_corrupt_altar_0",19,17,23,13,false),
        ALTAR_E("altar_e","expansion_corrupt_altar","ancient/expansion_corrupt_altar_1",19,17,23,13,false),
        RELAY("far_rift_relay","far_rift_relay","far_rift/relay",7,4,7,0,false);
        public final String name,id,asset;final Vec3i size;final int deck;final boolean village;
        Family(String n,String id,String asset,int w,int h,int d,int deck,boolean village){this.name=n;this.id=id;this.asset=asset;this.size=new Vec3i(w,h,d);this.deck=deck;this.village=village;}
        static Family parse(String name){for(var f:values())if(f.name.equals(name))return f;throw new IllegalArgumentException("surface family");}
        public String processor(){return village?"riftstrata:long_night/frame_anchor":ice()?"riftstrata:full_ice_seam_guard":corruption()?"riftstrata:world/corruption/preserve":"minecraft:empty";}
        public String templateId(){return "riftstrata:"+asset;}
        public boolean floating(){return id.startsWith("far_rift/")||id.equals("far_rift_relay");}
        public static Optional<Family> floatingAsset(String structure,String asset){return Arrays.stream(values()).filter(f->f.floating()&&!f.realm()&&("riftstrata:"+f.id).equals(structure)&&f.templateId().equals(asset)).findFirst();}
        /** Only the originally certified natural-floor apron of floorless
         * shipyard/fossil needs newly supplied walking deck. */
        boolean buried(){return waystation()||corruption()||micro()||mine()||library()||this==PRISON_W||this==PRISON_E||this==ALTAR_W||this==ALTAR_E;}
        public boolean district(){return this==DECK_DISTRICT||this==DECK_DISTRICT_COURTYARD;}
        public boolean realm(){return this==DECK_REALM||this==DECK_REALM_COURTYARD;}
        Family realmVariant(){return this==DECK_DISTRICT?DECK_REALM:this==DECK_DISTRICT_COURTYARD?DECK_REALM_COURTYARD:this;}
        boolean composite(){return waystation()||realm()||mineComplex();}
        boolean waystation(){return this==WAYSTATION||royalCourt();}
        public boolean royalCourt(){return this==WAYSTATION_COURT;}
        boolean complexPurple(){return this==PURPLE_COMPLEX_W||this==PURPLE_COMPLEX_E;}
        boolean purple(){return this==PURPLE_W||this==PURPLE_E||complexPurple();}
        boolean complexCrimson(){return this==CRIMSON_COMPLEX_W||this==CRIMSON_COMPLEX_E;}
        boolean corruption(){return purple()||this==CRIMSON_W||this==CRIMSON_E||complexCrimson();}
        boolean micro(){return this==MICRO_W||this==MICRO_E;}
        int shaft(){return this==MICRO_W?2:9;}
        boolean ice(){return this==ICE_W||this==ICE_E;}
        boolean mine(){return this==MINE_W||this==MINE_E||mineComplex();}
        public boolean mineComplex(){return this==MINE_COMPLEX_W||this==MINE_COMPLEX_E;}
        int mineArm(){return this==MINE_W||this==MINE_COMPLEX_W?0:1;}
        Family expandedMine(){return this==MINE_W?MINE_COMPLEX_W:this==MINE_E?MINE_COMPLEX_E:this;}
        boolean library(){return this==LIBRARY_W||this==LIBRARY_E;}
        int front(){return switch(this){case LIBRARY_W,PRISON_W->9;case LIBRARY_E,PRISON_E->14;case ALTAR_W->5;case ALTAR_E->13;default->throw new IllegalStateException();};}
        BlockPos rootOrigin(ChunkPos r,Rotation turn){if(district()||realm())return new BlockPos(r.getMiddleBlockX(),0,r.getMiddleBlockZ()).subtract(StructureTemplate.transform(new BlockPos(23,0,23),Mirror.NONE,turn,BlockPos.ZERO));if(micro())return new BlockPos(r.getMinBlockX()-1,0,r.getMinBlockZ()+2).offset(StructureTemplate.transform(new BlockPos(6,0,0),Mirror.NONE,turn,BlockPos.ZERO));if(ice())return new BlockPos(r.getMinBlockX()+16,0,r.getMinBlockZ()+16).subtract(StructureTemplate.transform(new BlockPos(9,0,11),Mirror.NONE,turn,BlockPos.ZERO));if(complexPurple())return new BlockPos(r.getMinBlockX(),0,r.getMinBlockZ()).subtract(StructureTemplate.transform(new BlockPos(45,0,48),Mirror.NONE,turn,BlockPos.ZERO));if(complexCrimson())return new BlockPos(r.getMinBlockX(),0,r.getMinBlockZ()).subtract(StructureTemplate.transform(new BlockPos(43,0,43),Mirror.NONE,turn,BlockPos.ZERO));if(mine()||corruption()||waystation())return new BlockPos(r.getMinBlockX(),0,r.getMinBlockZ());if(library())return new BlockPos(r.getMinBlockX()-1,0,r.getMinBlockZ()+2);if(buried())return new BlockPos(r.getMiddleBlockX(),0,r.getMiddleBlockZ()).subtract(StructureTemplate.transform(new BlockPos(front(),0,-1),Mirror.NONE,turn,BlockPos.ZERO));return new BlockPos(village||this==GATE?r.getMinBlockX():r.getMiddleBlockX(),0,village||this==GATE?r.getMinBlockZ():r.getMiddleBlockZ());}
        boolean floorless(){return this==YARD||this==YARD_RUPTURED||this==WHALE||this==WHALE_FRACTURED;}
        boolean wideDeck(){return this==DECK||this==DECK_COURTYARD||this==DECK_FULL||this==YARD_FULL||this==WHALE_FULL||this==OBS_FULL;}

        List<Port> ports(){return switch(this){
            case GATE->List.of(new Port(new BlockPos(4,0,0),Direction.NORTH));
            case DECLINING,CURSED,LOST->List.of(new Port(new BlockPos(-1,0,1),Direction.WEST),new Port(new BlockPos(34,0,1),Direction.EAST));
            case FOREST_HUNTING_CAMP->List.of(new Port(new BlockPos(10,1,-1),Direction.NORTH),new Port(new BlockPos(10,1,23),Direction.SOUTH));
            case FARM->List.of(new Port(new BlockPos(8,1,-1),Direction.NORTH),new Port(new BlockPos(8,1,19),Direction.SOUTH));
            case WATCHTOWER->List.of(new Port(new BlockPos(3,1,-1),Direction.NORTH),new Port(new BlockPos(3,1,7),Direction.SOUTH));
            case PALACE,PALACE_GALLERY,OBS,OBS_SCREENED->List.of(new Port(new BlockPos(8,0,13),Direction.SOUTH));
            case YARD,YARD_RUPTURED,WHALE,WHALE_FRACTURED->List.of(new Port(new BlockPos(8,0,5),Direction.NORTH),new Port(new BlockPos(8,0,13),Direction.SOUTH));
            case YARD_FULL,OBS_FULL,WHALE_FULL,DECK,DECK_COURTYARD,DECK_FULL->List.of(new Port(new BlockPos(8,0,-1),Direction.NORTH),new Port(new BlockPos(8,0,19),Direction.SOUTH));
            case DECK_REALM,DECK_REALM_COURTYARD->List.of(new Port(new BlockPos(31,12,-61),Direction.NORTH),new Port(new BlockPos(31,12,125),Direction.SOUTH));
            case DECK_DISTRICT,DECK_DISTRICT_COURTYARD->List.of(new Port(new BlockPos(31,12,-1),Direction.NORTH),new Port(new BlockPos(31,12,65),Direction.SOUTH));
            case WAYSTATION_COURT->List.of(new Port(new BlockPos(12,31,-53),Direction.NORTH),new Port(new BlockPos(-50,31,-58),Direction.NORTH),new Port(new BlockPos(72,31,-59),Direction.NORTH),new Port(new BlockPos(12,16,92),Direction.SOUTH));
            case WAYSTATION->List.of(new Port(new BlockPos(12,31,-1),Direction.NORTH),new Port(new BlockPos(12,26,15),Direction.SOUTH));
            case PURPLE_COMPLEX_W,PURPLE_COMPLEX_E->List.of(new Port(new BlockPos(60,33,-1),Direction.NORTH),new Port(new BlockPos(-1,33,42),Direction.WEST),new Port(new BlockPos(121,33,42),Direction.EAST));
            case PURPLE_W,PURPLE_E->List.of(new Port(new BlockPos(31,25,7),Direction.EAST),new Port(new BlockPos(-1,25,16),Direction.WEST));
            case CRIMSON_COMPLEX_W,CRIMSON_COMPLEX_E->List.of(new Port(new BlockPos(57,110,74),Direction.SOUTH),new Port(new BlockPos(63,110,42),Direction.NORTH));
            case CRIMSON_W,CRIMSON_E->List.of(new Port(new BlockPos(14,110,31),Direction.SOUTH),new Port(new BlockPos(20,110,-1),Direction.NORTH));
            case MICRO_W,MICRO_E->List.of(new Port(new BlockPos(shaft(),5,-1),Direction.NORTH));
            case ICE_W->List.of(new Port(new BlockPos(5,0,-1),Direction.NORTH),new Port(new BlockPos(9,0,23),Direction.SOUTH));
            case ICE_E->List.of(new Port(new BlockPos(13,0,-1),Direction.NORTH),new Port(new BlockPos(9,0,23),Direction.SOUTH));
            case MINE_COMPLEX_W,MINE_COMPLEX_E->List.of(new Port(new BlockPos(-35,8,-57),Direction.NORTH),new Port(new BlockPos(50,16,-57),Direction.NORTH));
            case MINE_W->List.of(new Port(new BlockPos(8,0,-1),Direction.NORTH),new Port(new BlockPos(8,0,23),Direction.SOUTH),new Port(new BlockPos(19,0,15),Direction.EAST));
            case MINE_E->List.of(new Port(new BlockPos(12,0,-1),Direction.NORTH),new Port(new BlockPos(8,0,23),Direction.SOUTH));
            case LIBRARY_W,LIBRARY_E,PRISON_W,PRISON_E,ALTAR_W,ALTAR_E->List.of(new Port(new BlockPos(front(),deck,-1),Direction.NORTH));
            case RELAY->List.of(new Port(new BlockPos(3,0,-1),Direction.NORTH),new Port(new BlockPos(3,0,7),Direction.SOUTH));
        };}
    }
    record Port(BlockPos local,Direction direction){}
    private record Source(BlockPos local,BlockState state,CompoundTag tag){}
    private record Resident(BlockPos local,Vec3 pos,CompoundTag tag){}
    // Per-part lists are immutable; a live composite retains its exact part
    // values so other live weighted combinations can share source rows.
    // Private CompoundTags are copied on parse and thereafter read only.
    private record Geometry(Map<Long,List<Source>> columns,List<Resident> residents,Set<BlockPos> voids,List<Geometry> parts){}
    private static final Map<StructureTemplate,Geometry> CACHE=Collections.synchronizedMap(new WeakHashMap<>());
    // Exact native source object identity + immutable canonical child roster.
    // No world/chunk/context references; at most the 16 actual weighted
    // combinations across current template instances, weak on every asset
    // and value. A piece keeps its own shared immutable geometry only.
    private static final int COMPOSITE_LIMIT=16;
    private static final List<CompositeEntry> COMPOSITES=new ArrayList<>();
    private record GeometryPart(String asset,BlockPos offset,Vec3i size){}
    private record CompositeEntry(WeakReference<StructureTemplate> root,List<GeometryPart> roster,
            List<WeakReference<StructureTemplate>> sources,Family family,WeakReference<Geometry> geometry){
        boolean expired(){return root.get()==null||geometry.get()==null||sources.stream().anyMatch(r->r.get()==null);}
        boolean matches(StructureTemplate nativeRoot,List<GeometryPart> exact,List<StructureTemplate> nativeChildren,Family sourceFamily){
            if(root.get()!=nativeRoot||family!=sourceFamily||!roster.equals(exact)||sources.size()!=nativeChildren.size())return false;
            for(int i=0;i<sources.size();i++)if(sources.get(i).get()!=nativeChildren.get(i))return false;return true;
        }
    }
    private static Geometry compositeLookup(StructureTemplate root,List<GeometryPart> roster,List<StructureTemplate> children,Family family){
        synchronized(COMPOSITES){
            COMPOSITES.removeIf(CompositeEntry::expired);
            for(var entry:COMPOSITES)if(entry.matches(root,roster,children,family)){var hit=entry.geometry().get();if(hit!=null)return hit;}
            return null;
        }
    }
    private static Geometry compositeShare(StructureTemplate root,List<GeometryPart> roster,List<StructureTemplate> children,Family family,Geometry made){
        synchronized(COMPOSITES){
            var existing=compositeLookup(root,roster,children,family);if(existing!=null)return existing;
            while(COMPOSITES.size()>=COMPOSITE_LIMIT)COMPOSITES.remove(0);
            COMPOSITES.add(compositeIdentity(root,roster,children,family,made));
            return made;
        }
    }
    private static CompositeEntry compositeIdentity(StructureTemplate root,List<GeometryPart> roster,List<StructureTemplate> children,Family family,Geometry geometry){
        var refs=new ArrayList<WeakReference<StructureTemplate>>();for(var t:children)refs.add(new WeakReference<>(t));
        return new CompositeEntry(new WeakReference<>(root),List.copyOf(roster),List.copyOf(refs),family,new WeakReference<>(geometry));
    }
    private record LocalComposite(CompositeEntry identity,Geometry geometry){}
    // Bounded, weak on native template identity AND parsed value. Neither
    // the entry nor the immutable value carries a Level, chunk, context,
    // generator, or manager. Offset/size/family are part of the exact key:
    // identical asset names in another source/manager cannot reuse data.
    private static final int PART_LIMIT=128;
    private static final List<PartEntry> PARTS=new ArrayList<>();
    private record PartEntry(WeakReference<StructureTemplate> template,BlockPos offset,Vec3i size,Family family,WeakReference<Geometry> geometry){
        boolean expired(){return template.get()==null||geometry.get()==null;}
        boolean matches(StructureTemplate nativeTemplate,BlockPos origin,Vec3i dimensions,Family sourceFamily){
            return template.get()==nativeTemplate&&offset.equals(origin)&&size.equals(dimensions)&&family==sourceFamily;
        }
    }
    private static Geometry partLookup(StructureTemplate source,BlockPos offset,Vec3i size,Family family){
        synchronized(PARTS){
            PARTS.removeIf(PartEntry::expired);
            for(var entry:PARTS)if(entry.matches(source,offset,size,family)){var hit=entry.geometry().get();if(hit!=null)return hit;}
            return null;
        }
    }
    private static Geometry partShare(StructureTemplate source,BlockPos offset,Vec3i size,Family family,Geometry parsed){
        synchronized(PARTS){
            var hit=partLookup(source,offset,size,family);if(hit!=null)return hit;
            while(PARTS.size()>=PART_LIMIT)PARTS.remove(0);
            PARTS.add(new PartEntry(new WeakReference<>(source),offset.immutable(),size,family,new WeakReference<>(parsed)));
            return parsed;
        }
    }
    private Geometry decodePart(StructureTemplate source,Vec3i size,BlockPos offset){
        var cols=new HashMap<Long,List<Source>>();var seen=new HashSet<BlockPos>();var voids=new HashSet<BlockPos>();
        var residents=new ArrayList<Resident>();var anchors=new HashSet<BlockPos>();
        if(!appendGeometry(source,size,offset,cols,seen,voids,residents,anchors))return null;
        cols.replaceAll((k,v)->{v.sort(Comparator.comparingInt(q->q.local().getY()));return List.copyOf(v);});
        return new Geometry(Map.copyOf(cols),List.copyOf(residents),Set.copyOf(voids),List.of());
    }
    private Geometry sharedPart(StructureTemplate source,Vec3i size,BlockPos offset){
        var cached=partLookup(source,offset,size,family);if(cached!=null)return cached;
        // Decode outside the registry lock. A simultaneous exact parse may
        // transiently duplicate work, then both callers use the same winner;
        // never cache malformed source, never block unrelated native workers.
        var parsed=decodePart(source,size,offset);return parsed==null?null:partShare(source,offset,size,family,parsed);
    }
    private static boolean containsY(List<Source> column,int y){
        if(column==null)return false;
        for(int low=0,high=column.size()-1;low<=high;){
            int middle=(low+high)>>>1,at=column.get(middle).local().getY();
            if(at==y)return true;if(at<y)low=middle+1;else high=middle-1;
        }
        return false;
    }
    private static List<Source> mergeSorted(List<Source> a,List<Source> b){
        var out=new ArrayList<Source>(a.size()+b.size());int i=0,j=0;
        while(i<a.size()&&j<b.size()){
            var x=a.get(i);var y=b.get(j);int u=x.local().getY(),v=y.local().getY();
            if(u==v)return null; // previous global source-position guard, exact duplicate
            if(u<v){out.add(x);i++;}else{out.add(y);j++;}
        }
        while(i<a.size())out.add(a.get(i++));while(j<b.size())out.add(b.get(j++));
        return List.copyOf(out);
    }
    private static Geometry mergeParts(List<Geometry> parts){
        var columns=new HashMap<Long,List<Source>>();var voids=new HashSet<BlockPos>();
        var residents=new ArrayList<Resident>();var anchors=new HashSet<BlockPos>();
        for(var part:parts){
            for(var p:part.voids())if(!voids.add(p)||containsY(columns.get(key(p.getX(),p.getZ())),p.getY()))return null;
            for(var entry:part.columns().entrySet()){
                for(var row:entry.getValue())if(voids.contains(row.local()))return null;
                var prior=columns.get(entry.getKey());
                if(prior==null)columns.put(entry.getKey(),entry.getValue()); // reuse already immutable single-part column
                else{var merged=mergeSorted(prior,entry.getValue());if(merged==null)return null;columns.put(entry.getKey(),merged);}
            }
            for(var resident:part.residents()){
                if(!anchors.add(resident.local()))return null;residents.add(resident);
            }
        }
        return new Geometry(Map.copyOf(columns),List.copyOf(residents),Set.copyOf(voids),List.copyOf(parts));
    }
    private final StructureTemplateManager manager;
    private final ChunkPos root;private final Family family;private final List<SurfaceRoute> routes;private final boolean valid;
    private final BoundingBox authored;private final List<WaystationChild> children;private final List<FloatingDistrictWing> wings;private final List<MineNetworkWing> mineWings;private final List<RoyalCourtWing> royalWings;private volatile LocalComposite composite;
    private record SignatureMemo(long origin,Rotation rotation,String digest){}
    private volatile SignatureMemo signatureMemo;
    private record RouteIndex(List<SurfaceRoute.Cell> ordered,Map<Long,List<SurfaceRoute.Cell>> byTile){}
    private volatile WeakReference<RouteIndex> routeIndexMemo;
    public AdaptiveSurfacePiece(StructureTemplateManager manager,PoolElementStructurePiece source,ChunkPos root,Family family,List<SurfaceRoute> routes){
        this(manager,source,root,family,routes,List.of(),List.of(),List.of());
    }
    public AdaptiveSurfacePiece(StructureTemplateManager manager,PoolElementStructurePiece source,ChunkPos root,Family family,List<SurfaceRoute> routes,List<WaystationChild> children){
        this(manager,source,root,family,routes,children,List.of(),List.of());
    }
    public AdaptiveSurfacePiece(StructureTemplateManager manager,PoolElementStructurePiece source,ChunkPos root,Family family,List<SurfaceRoute> routes,List<WaystationChild> children,List<FloatingDistrictWing> wings){
        this(manager,source,root,family,routes,children,wings,List.of());
    }
    public AdaptiveSurfacePiece(StructureTemplateManager manager,PoolElementStructurePiece source,ChunkPos root,Family family,List<SurfaceRoute> routes,List<WaystationChild> children,List<FloatingDistrictWing> wings,List<MineNetworkWing> mineWings){
        this(manager,source,root,family,routes,children,wings,mineWings,List.of());
    }
    public AdaptiveSurfacePiece(StructureTemplateManager manager,PoolElementStructurePiece source,ChunkPos root,Family family,List<SurfaceRoute> routes,List<WaystationChild> children,List<FloatingDistrictWing> wings,List<MineNetworkWing> mineWings,List<RoyalCourtWing> royalWings){
        super(manager,source.getElement(),source.getPosition(),source.getGroundLevelDelta(),source.getRotation(),whole(source.getBoundingBox(),routes,family,source.getPosition(),source.getRotation(),children,wings,mineWings,royalWings));
        this.manager=manager;this.root=root;this.family=family;this.routes=List.copyOf(routes);this.authored=source.getBoundingBox();this.children=List.copyOf(children);this.wings=List.copyOf(wings);this.mineWings=List.copyOf(mineWings);this.royalWings=List.copyOf(royalWings);
        valid=identity()&&geometry().isPresent();if(!valid)throw new IllegalArgumentException("surface source contract");
    }
    public record StoredIdentity(ChunkPos root,Family family,BlockPos origin,Rotation rotation,List<SurfaceRoute> approaches,BoundingBox authoredBox,BoundingBox bounds,List<WaystationChild> children,List<FloatingDistrictWing> wings,List<MineNetworkWing> mineWings,List<RoyalCourtWing> royalWings){
        public StoredIdentity{origin=origin.immutable();approaches=List.copyOf(approaches);children=List.copyOf(children);wings=List.copyOf(wings);mineWings=List.copyOf(mineWings);royalWings=List.copyOf(royalWings);}
        public String nativeFamily(){return family.name;}public String templateId(){return family.templateId();}
        public BlockPos world(BlockPos local){return origin.offset(StructureTemplate.transform(local,Mirror.NONE,rotation,BlockPos.ZERO));}
    }
    /** Same exact persisted identity consumed by live writer and map reader.
     * The authored source box is distinct from the full route envelope. */
    public static Optional<StoredIdentity> storedIdentity(CompoundTag tag){
        try{
            if(!tag.getString("id").equals("riftstrata:adaptive_surface_piece")||!tag.contains("SurfaceFormat",Tag.TAG_INT)||tag.getInt("SurfaceFormat")!=FORMAT
                    ||!tag.contains("SurfaceRoot",Tag.TAG_LONG)||!tag.contains("SurfaceFamily",Tag.TAG_STRING)||!tag.contains("SurfaceRoutes",Tag.TAG_LIST)
                    ||!tag.contains("PosX",Tag.TAG_INT)||!tag.contains("PosY",Tag.TAG_INT)||!tag.contains("PosZ",Tag.TAG_INT)||!tag.contains("rotation",Tag.TAG_STRING)
                    ||!tag.contains("BB",Tag.TAG_INT_ARRAY)||!tag.contains("pool_element",Tag.TAG_COMPOUND))return Optional.empty();
            var r=new ChunkPos(tag.getLong("SurfaceRoot"));var f=Family.parse(tag.getString("SurfaceFamily"));var origin=new BlockPos(tag.getInt("PosX"),tag.getInt("PosY"),tag.getInt("PosZ"));
            var turn=Rotation.valueOf(tag.getString("rotation"));var list=tag.getList("SurfaceRoutes",Tag.TAG_COMPOUND);
            if(list.size()!=f.ports().size()||origin.getY()<-63||origin.getY()+f.size.getY()>319)return Optional.empty();
            if(!origin.atY(0).equals(f.rootOrigin(r,turn)))return Optional.empty();
            var e=tag.getCompound("pool_element");if(!e.getString("element_type").equals("minecraft:single_pool_element")||!e.getString("location").equals(f.templateId())||!e.getString("processors").equals(f.processor())||!e.getString("projection").equals("rigid"))return Optional.empty();
            var routes=new ArrayList<SurfaceRoute>();
            for(int i=0;i<list.size();i++){var route=SurfaceRoute.load(list.getCompound(i));var port=f.ports().get(i);
                var p=origin.offset(StructureTemplate.transform(port.local(),Mirror.NONE,turn,BlockPos.ZERO));
                if(!route.start().equals(p)||route.forward()!=turn.rotate(port.direction()))return Optional.empty();routes.add(route);}
            var far=origin.offset(StructureTemplate.transform(new BlockPos(f.size.getX()-1,f.size.getY()-1,f.size.getZ()-1),Mirror.NONE,turn,BlockPos.ZERO));
            var children=f.waystation()?WaystationChild.load(tag).orElseThrow():List.<WaystationChild>of();if(!f.waystation()&&tag.contains("SurfaceChildren"))return Optional.empty();
            var wings=f.realm()?FloatingDistrictWing.load(tag).orElseThrow():List.<FloatingDistrictWing>of();if(!f.realm()&&tag.contains("SurfaceWings"))return Optional.empty();
            var mineWings=f.mineComplex()?MineNetworkWing.load(tag,f.mineArm()).orElseThrow():List.<MineNetworkWing>of();if(!f.mineComplex()&&tag.contains("SurfaceMineWings"))return Optional.empty();
            var royalWings=f.royalCourt()?RoyalCourtWing.load(tag).orElseThrow():List.<RoyalCourtWing>of();if(!f.royalCourt()&&tag.contains("SurfaceRoyalWings"))return Optional.empty();
            var authored=BoundingBox.fromCorners(origin,far);var box=whole(authored,routes,f,origin,turn,children,wings,mineWings,royalWings);
            if(box.minY()<-64||box.maxY()>319||!Arrays.equals(tag.getIntArray("BB"),array(box))||Math.max(Math.max(Math.abs((box.minX()>>4)-r.x),Math.abs((box.maxX()>>4)-r.x)),
                Math.max(Math.abs((box.minZ()>>4)-r.z),Math.abs((box.maxZ()>>4)-r.z)))>8)return Optional.empty();
            return Optional.of(new StoredIdentity(r,f,origin,turn,routes,authored,box,children,wings,mineWings,royalWings));
        }catch(RuntimeException invalid){return Optional.empty();}
    }
    private AdaptiveSurfacePiece(StructurePieceSerializationContext ctx,CompoundTag tag){
        super(ctx,tag);manager=ctx.structureTemplateManager();var decoded=storedIdentity(tag).orElse(null);
        root=decoded==null?new ChunkPos(0,0):decoded.root();family=decoded==null?null:decoded.family();routes=decoded==null?List.of():decoded.approaches();children=decoded==null?List.of():decoded.children();wings=decoded==null?List.of():decoded.wings();mineWings=decoded==null?List.of():decoded.mineWings();royalWings=decoded==null?List.of():decoded.royalWings();
        authored=getElement().getBoundingBox(manager,getPosition(),getRotation());
        boolean good=decoded!=null&&Arrays.equals(array(authored),array(decoded.authoredBox()))&&identity()&&geometry().isPresent();
        if(good)this.boundingBox=decoded.bounds();valid=good;
    }
    public static Optional<AdaptiveSurfacePiece> readStored(StructurePieceSerializationContext context,ChunkPos expectedRoot,String expectedFamily,CompoundTag body){
        var id=storedIdentity(body).orElse(null);
        if(id==null||!id.root().equals(expectedRoot)||!id.nativeFamily().equals(expectedFamily))return Optional.empty();
        try{var piece=new AdaptiveSurfacePiece(context,body);return piece.validSurface()?Optional.of(piece):Optional.empty();}
        catch(RuntimeException malformed){return Optional.empty();}
    }
    @Override public StructurePieceType getType(){return TYPE.get();}
    @Override protected void addAdditionalSaveData(StructurePieceSerializationContext c,CompoundTag tag){
        super.addAdditionalSaveData(c,tag);if(!valid)return;
        tag.putInt("SurfaceFormat",FORMAT);tag.putLong("SurfaceRoot",root.toLong());tag.putString("SurfaceFamily",family.name);
        var rows=new ListTag();for(var r:routes)rows.add(r.save());tag.put("SurfaceRoutes",rows);if(family.waystation())tag.put("SurfaceChildren",WaystationChild.save(children));if(family.realm())tag.put("SurfaceWings",FloatingDistrictWing.save(wings));if(family.mineComplex())tag.put("SurfaceMineWings",MineNetworkWing.save(mineWings));if(family.royalCourt())tag.put("SurfaceRoyalWings",RoyalCourtWing.save(royalWings));
    }
    public boolean validSurface(){return valid;}public ChunkPos rootChunk(){return root;}
    public String nativeFamily(){return family==null?"":family.name;}public String templateId(){return family==null?"":family.templateId();}
    public List<WaystationChild> waystationChildren(){return family!=null&&family.waystation()?children:List.of();}
    public List<FloatingDistrictWing> floatingWings(){return family!=null&&family.realm()?wings:List.of();}
    public List<MineNetworkWing> mineWings(){return family!=null&&family.mineComplex()?mineWings:List.of();}
    public List<RoyalCourtWing> royalWings(){return family!=null&&family.royalCourt()?royalWings:List.of();}
    public BoundingBox authoredBox(){return authored;}
    public List<SurfaceRoute> approaches(){return valid?routes:List.of();}
    public BlockPos world(BlockPos local){return getPosition().offset(StructureTemplate.transform(local,Mirror.NONE,getRotation(),BlockPos.ZERO));}
    public boolean ownsTemplateCell(BlockPos pos){return valid&&geometry().map(g->g.columns().getOrDefault(key(pos.getX(),pos.getZ()),List.of()).stream().anyMatch(c->c.local().equals(pos))).orElse(false);}
    public boolean loadedWitness(ServerLevel level,LevelChunk chunk){return valid&&AdaptiveSurfaceWitness.loaded(level,chunk,this);}
    String signature(){
        long origin=getPosition().asLong();Rotation turn=getRotation();var hit=signatureMemo;
        if(hit!=null&&hit.origin()==origin&&hit.rotation()==turn)return hit.digest();
        // The persisted signature format does not change. Origin/turn are
        // compared each call so a native move cannot reuse the former digest.
        var text=new StringBuilder(family.name).append('|').append(root.toLong()).append('|').append(origin).append('|').append(turn.name());
        for(var child:children)text.append("|child:").append(child.asset());
        for(var wing:wings)text.append("|wing:").append(wing.asset());
        for(var wing:mineWings)text.append("|mine:").append(wing.asset());
        for(var wing:royalWings)text.append("|royal:").append(wing.asset());
        for(var r:routes)text.append('|').append(r.start().asLong()).append(':').append(r.forward().getName()).append(':').append(r.endGrade()).append(':').append(r.length()).append(':').append(r.sea()).append(':').append(r.mode().name());
        try{
            String digest=HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(text.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8)));
            if(getPosition().asLong()==origin&&getRotation()==turn)signatureMemo=new SignatureMemo(origin,turn,digest);
            return digest;
        }catch(java.security.NoSuchAlgorithmException ex){throw new IllegalStateException(ex);}
    }
    public String structureId(){return family==null?"":"riftstrata:"+family.id;}
    static int[] array(BoundingBox b){return new int[]{b.minX(),b.minY(),b.minZ(),b.maxX(),b.maxY(),b.maxZ()};}
    private static List<SurfaceRoute.Cell> routeCells(SurfaceRoute route,Family f){
        var base=route.cells();if(!f.mine()||route.endGrade()-route.start().getY()<=route.length()-2)return base;
        var result=new LinkedHashMap<BlockPos,SurfaceRoute.Cell>();for(var row:base)result.put(row.pos(),row);
        var stone=Blocks.COBBLESTONE.defaultBlockState();int low=route.start().getY(),high=route.endGrade();
        java.util.function.Consumer<BlockPos> shell=p->result.putIfAbsent(p,new SurfaceRoute.Cell(p,stone,false));
        for(int n=0;n<=3;n++){for(int side:new int[]{-2,2})for(int y=low+1;y<=low+4;y++)shell.accept(route.at(n,side,y));
            for(int side=-1;side<=1;side++)shell.accept(route.at(n,side,low+4));}
        for(int side=-1;side<=1;side++){
            for(int y=low+4;y<high;y++)shell.accept(route.at(3,side,y));
            for(int y=low+1;y<high;y++)shell.accept(route.at(6,side,y));
        }
        return List.copyOf(result.values());
    }
    private RouteIndex routeIndex(){
        var memo=routeIndexMemo;var hit=memo==null?null:memo.get();if(hit!=null)return hit;
        // Exactly this piece's finite, immutable native route descriptors.
        // Keep the pre-existing ordered rows, including duplicate positions
        // across routes (the tile writer must still reject those). A weak
        // instance-only value can be collected under memory pressure and
        // contains no world/chunk reference.
        var ordered=new ArrayList<SurfaceRoute.Cell>();var byTile=new HashMap<Long,List<SurfaceRoute.Cell>>();
        for(var route:routes)for(var row:routeCells(route,family)){
            ordered.add(row);long tile=new ChunkPos(row.pos()).toLong();
            byTile.computeIfAbsent(tile,k->new ArrayList<>()).add(row);
        }
        byTile.replaceAll((k,v)->List.copyOf(v));
        var made=new RouteIndex(List.copyOf(ordered),Map.copyOf(byTile));routeIndexMemo=new WeakReference<>(made);return made;
    }
    private Map<BlockPos,BlockState> corruptionPad(){
        if(!family.corruption()||family.complexPurple())return Map.of();var out=new LinkedHashMap<BlockPos,BlockState>();
        int[][] heads=family.purple()?new int[][]{{10,7,1,0},{20,16,-1,0}}:new int[][]{{14,4,0,1},{20,25,0,-1}};
        var floor=(family.purple()?Blocks.COBBLED_DEEPSLATE:Blocks.MUD_BRICKS).defaultBlockState();
        // The expanded crimson shell retains precisely the former 31×31
        // source top-pad calculation, then translates it into its embedded core.
        int sideX=family.complexCrimson()?31:family.size.getX(),sideZ=family.complexCrimson()?31:family.size.getZ();
        int offset=family.complexCrimson()?43:0;
        // Both crimson ladder heads have no authored rows immediately above
        // them in either original NBT. Reserve two real head-clearance cells
        // in the same protected local pad; existing loaded old chunks are not rewritten.
        if(!family.purple())for(var h:heads)for(int y=family.deck+1;y<=family.deck+2;y++)
            out.put(world(new BlockPos(h[0]+offset,y,h[1]+offset)),Blocks.AIR.defaultBlockState());
        for(var h:heads)for(int n=1;n<=31;n++){
            int x=h[0]+n*h[2],z=h[1]+n*h[3];if(x<0||z<0||x>=sideX||z>=sideZ)break;
            for(int side=-1;side<=1;side++){int u=x-h[3]*side+offset,v=z+h[2]*side+offset;
                out.put(world(new BlockPos(u,family.deck,v)),floor);
                for(int y=family.deck+1;y<=family.deck+3;y++)out.put(world(new BlockPos(u,y,v)),Blocks.AIR.defaultBlockState());}
        }
        return out;
    }
    private Map<BlockPos,BlockState> microPad(){
        if(!family.micro())return Map.of();var out=new LinkedHashMap<BlockPos,BlockState>();int x=family.shaft();var stone=Blocks.PACKED_ICE.defaultBlockState();
        for(int z=0;z<=4;z++)for(int u=x-1;u<=x+1;u++){
            if(u!=x||z!=3){out.put(world(new BlockPos(u,5,z)),stone);}
            for(int y=6;y<=8;y++)out.put(world(new BlockPos(u,y,z)),Blocks.AIR.defaultBlockState());
        }
        var back=family==Family.MICRO_W?new BlockPos(x-1,4,3):new BlockPos(x,4,2);
        out.put(world(back),stone);
        if(family==Family.MICRO_E){out.put(world(new BlockPos(x,1,2)),stone);out.put(world(new BlockPos(x,2,2)),stone);}
        return out;
    }
    private boolean mouthColumn(BlockPos local){return !family.waystation()&&!family.mine()&&!family.micro()&&!family.corruption()&&Math.abs(local.getX()-family.front())<=1&&local.getZ()>=0&&local.getZ()<=4;}
    private static BoundingBox whole(BoundingBox b,List<SurfaceRoute> routes,Family family,BlockPos origin,Rotation turn,List<WaystationChild> children,List<FloatingDistrictWing> wings,List<MineNetworkWing> mineWings,List<RoyalCourtWing> royalWings){
        int x0=b.minX(),y0=b.minY(),z0=b.minZ(),x1=b.maxX(),y1=b.maxY(),z1=b.maxZ();
        for(var r:routes)for(var c:routeCells(r,family)){var p=c.pos();x0=Math.min(x0,p.getX());x1=Math.max(x1,p.getX());y0=Math.min(y0,p.getY());y1=Math.max(y1,p.getY());z0=Math.min(z0,p.getZ());z1=Math.max(z1,p.getZ());}
        for(var child:children){var q=child.bounds(origin,turn);x0=Math.min(x0,q.minX());x1=Math.max(x1,q.maxX());y0=Math.min(y0,q.minY());y1=Math.max(y1,q.maxY());z0=Math.min(z0,q.minZ());z1=Math.max(z1,q.maxZ());}
        for(var wing:wings){var q=wing.bounds(origin,turn);x0=Math.min(x0,q.minX());x1=Math.max(x1,q.maxX());y0=Math.min(y0,q.minY());y1=Math.max(y1,q.maxY());z0=Math.min(z0,q.minZ());z1=Math.max(z1,q.maxZ());}
        for(var wing:mineWings){var q=wing.bounds(origin,turn);x0=Math.min(x0,q.minX());x1=Math.max(x1,q.maxX());y0=Math.min(y0,q.minY());y1=Math.max(y1,q.maxY());z0=Math.min(z0,q.minZ());z1=Math.max(z1,q.maxZ());}
        for(var wing:royalWings){var q=wing.bounds(origin,turn);x0=Math.min(x0,q.minX());x1=Math.max(x1,q.maxX());y0=Math.min(y0,q.minY());y1=Math.max(y1,q.maxY());z0=Math.min(z0,q.minZ());z1=Math.max(z1,q.maxZ());}
        return new BoundingBox(x0,y0-(family.floating()?4:0),z0,x1,Math.max(y1+(family.floating()?2:0),family.buried()?b.minY()+family.deck+3:y1),z1);
    }
    private boolean identity(){
        if(family==null||routes.size()!=family.ports().size()||!getJunctions().isEmpty()||(family.waystation()?!WaystationChild.exact(children):!children.isEmpty())||(family.realm()?!FloatingDistrictWing.exact(wings):!wings.isEmpty())||(family.mineComplex()?!MineNetworkWing.exact(mineWings,family.mineArm()):!mineWings.isEmpty())||(family.royalCourt()?!RoyalCourtWing.exact(royalWings):!royalWings.isEmpty()))return false;
        if(!getPosition().atY(0).equals(family.rootOrigin(root,getRotation())))return false;
        var a=world(BlockPos.ZERO);var b=world(new BlockPos(family.size.getX()-1,family.size.getY()-1,family.size.getZ()-1));
        var expected=BoundingBox.fromCorners(a,b);if(!Arrays.equals(array(expected),array(authored)))return false;
        for(int i=0;i<routes.size();i++){var p=family.ports().get(i);var route=routes.get(i);
            if(!route.start().equals(world(p.local()))||route.forward()!=getRotation().rotate(p.direction()))return false;}
        var bound=whole(authored,routes,family,getPosition(),getRotation(),children,wings,mineWings,royalWings);
        return Math.max(Math.max(Math.abs((bound.minX()>>4)-root.x),Math.abs((bound.maxX()>>4)-root.x)),
                Math.max(Math.abs((bound.minZ()>>4)-root.z),Math.abs((bound.maxZ()>>4)-root.z)))<=8;
    }
    /** Per-detached-attempt exact native column write profile. Store only
     * vertical marked bits, not NoiseColumn arrays or any world state. */
    public final class Protection {
        private final Structure.GenerationContext context;
        private final Map<Long,BitSet> columns=new HashMap<>();
        private final Map<Long,List<SurfaceRoute.Cell>> routeColumns=new HashMap<>();
        private final Geometry source;
        private final Map<Long,List<BlockPos>> microColumns=new HashMap<>();
        private final Map<Long,BlockPos> floatingFloors=new HashMap<>();
        private final int min,max;private boolean unavailable;
        Protection(Structure.GenerationContext context){
            this.context=context;min=context.heightAccessor().getMinBuildHeight();max=context.heightAccessor().getMaxBuildHeight()-1;
            source=geometry().orElse(null);if(source==null){unavailable=true;return;}
            for(var row:routeIndex().ordered()){var p=row.pos();routeColumns.computeIfAbsent(key(p.getX(),p.getZ()),k->new ArrayList<>()).add(row);}
            if(family.micro()||family.corruption())for(var p:(family.micro()?microPad():corruptionPad()).keySet())microColumns.computeIfAbsent(key(p.getX(),p.getZ()),k->new ArrayList<>()).add(p);
            if(family.floating())for(var p:floatingPad())floatingFloors.put(key(p.getX(),p.getZ()),p);
        }
        public BoundingBox searchBounds(){var b=getBoundingBox();return new BoundingBox(b.minX(),min,b.minZ(),b.maxX(),max,b.maxZ());}
        private void put(BitSet bits,int y){if(y>=min&&y<=max)bits.set(y-min);}
        private void footing(BitSet bits,net.minecraft.world.level.NoiseColumn col,BlockPos p,int floor){
            for(int y=floor-1;y>=min;y--){
                var old=col.getBlock(y);
                // The actual support writer rejects foreign protection before even
                // accepting a bearing. Include this guarded contact, not a write.
                put(bits,y);if(bearing(old,EmptyBlockGetter.INSTANCE,p.atY(y)))return;
                if(y==min||!nativeTerrain(old)){unavailable=true;return;}
            }
        }
        private BitSet profile(long key,int x,int z,List<Source> rows,List<SurfaceRoute.Cell> specials){
            var cached=columns.get(key);if(cached!=null)return cached;var bits=new BitSet(max-min+1);
            if(rows==null&&specials==null&&!floatingFloors.containsKey(key)&&!microColumns.containsKey(key))return bits;
            if(microColumns.containsKey(key))for(var p:microColumns.get(key))put(bits,p.getY());
            if(family.floating()){
                var pad=floatingFloors.get(key);
                if(pad!=null)for(int y=pad.getY()-3;y<=pad.getY()+(family.floorless()?6:4);y++)put(bits,y);
                if(rows!=null){int lo=world(rows.get(0).local()).getY(),hi=world(rows.get(rows.size()-1).local()).getY();
                    for(int y=lo;y<=hi+2;y++)put(bits,y);}
                if(specials!=null)for(var row:specials){put(bits,row.pos().getY());if(row.foundation())for(int y=row.pos().getY()-2;y<row.pos().getY();y++)put(bits,y);}
                columns.put(key,bits);return bits;
            }
            // A buried authored interior has no surface-headroom query.
            // Preserve exactly the old source/route bits and footing predicate,
            // obtaining native terrain only when an unchanged consumer needs it.
            boolean sourceFoot=rows!=null&&(family.mineComplex()||family.royalCourt()||rows.get(0).local().getY()<=family.deck)
                &&full(rows.get(0).state(),EmptyBlockGetter.INSTANCE,rows.get(0).local());
            boolean sourceClear=rows!=null&&!family.buried(),routeFoot=false;
            SurfaceRoute.Cell highest=null;
            if(specials!=null)for(var row:specials){
                if(row.foundation())routeFoot=true;
                if(highest==null||highest.pos().getY()<row.pos().getY())highest=row;
            }
            boolean routeClear=!family.mine()&&highest!=null&&highest.state().isAir();
            var p=new BlockPos(x,0,z);var gen=context.chunkGenerator();
            var col=sourceFoot||sourceClear||routeFoot?gen.getBaseColumn(x,z,context.heightAccessor(),context.randomState()):null;
            int top=sourceClear||routeClear?gen.getBaseHeight(x,z,Heightmap.Types.WORLD_SURFACE_WG,context.heightAccessor(),context.randomState())-1:min-1;
            if(rows!=null){
                int lo=world(rows.get(0).local()).getY(),hi=world(rows.get(rows.size()-1).local()).getY();
                int cut=Math.min(hi,Math.max(lo,getPosition().getY()+family.deck+1));
                for(var row:rows)put(bits,world(row.local()).getY());
                if(family.buried()&&mouthColumn(rows.get(0).local()))for(int y=getPosition().getY()+family.deck+1;y<=getPosition().getY()+family.deck+3;y++)put(bits,y);
                if(sourceClear)for(int y=cut;y<=Math.min(max,Math.max(hi,top));y++)if(!col.getBlock(y).isAir())put(bits,y);
                if(sourceFoot)footing(bits,col,p,lo);
            }
            if(specials!=null){
                for(var row:specials){put(bits,row.pos().getY());if(row.foundation())footing(bits,col,p,row.pos().getY());}
                if(routeClear)for(int y=highest.pos().getY()+1;y<=Math.min(max,top);y++)put(bits,y);
            }
            columns.put(key,bits);return bits;
        }
        public NativeStructureProtection.Verdict relation(BoundingBox foreign){
            if(unavailable)return NativeStructureProtection.Verdict.UNKNOWN;
            var b=getBoundingBox();if(foreign.maxX()<b.minX()||foreign.minX()>b.maxX()||foreign.maxZ()<b.minZ()||foreign.minZ()>b.maxZ()||foreign.maxY()<min||foreign.minY()>max)return NativeStructureProtection.Verdict.CLEAR;
            int low=Math.max(min,foreign.minY())-min,high=Math.min(max,foreign.maxY())-min;
            for(int x=Math.max(b.minX(),foreign.minX());x<=Math.min(b.maxX(),foreign.maxX());x++)for(int z=Math.max(b.minZ(),foreign.minZ());z<=Math.min(b.maxZ(),foreign.maxZ());z++){
                long key=key(x,z);var rows=sourceColumn(source,x,z);var specials=routeColumns.get(key);
                if(rows==null&&specials==null&&!floatingFloors.containsKey(key)&&!microColumns.containsKey(key))continue;
                var bits=profile(key,x,z,rows,specials);if(unavailable)return NativeStructureProtection.Verdict.UNKNOWN;int hit=bits.nextSetBit(low);
                if(hit>=0&&hit<=high)return NativeStructureProtection.Verdict.CONFLICT;
            }
            return NativeStructureProtection.Verdict.CLEAR;
        }
    }
    public Protection protection(Structure.GenerationContext c){return new Protection(c);}
    private Set<BlockPos> floatingPad(){
        var g=geometry().orElse(null);return floatingPad(g==null?List.of():g.columns().values());
    }
    private Set<BlockPos> floatingPad(Collection<List<Source>> columns){
        if(family==null||!family.floating()||family.realm())return Set.of();var out=new HashSet<BlockPos>();
        if(family.floorless())for(int x=4;x<=11;x++)for(int z=6;z<=12;z++)out.add(world(new BlockPos(x,0,z)));
        for(var col:columns)for(var row:col)
            if(row.local().getY()==0&&full(row.state(),EmptyBlockGetter.INSTANCE,row.local()))out.add(world(row.local()));
        return Set.copyOf(out);
    }
    /** Exactly the owning 16x16 native tile, inverse-transformed into the
     * immutable local source column map. Never scan every unrelated island
     * or sibling source row for each FEATURES clip. */
    private List<Source> sourceColumn(Geometry source,int x,int z){
        Rotation inverse=switch(getRotation()){case NONE->Rotation.NONE;case CLOCKWISE_90->Rotation.COUNTERCLOCKWISE_90;
            case CLOCKWISE_180->Rotation.CLOCKWISE_180;case COUNTERCLOCKWISE_90->Rotation.CLOCKWISE_90;};
        var origin=getPosition();var q=StructureTemplate.transform(new BlockPos(x-origin.getX(),0,z-origin.getZ()),Mirror.NONE,inverse,BlockPos.ZERO);
        return source.columns().get(key(q.getX(),q.getZ()));
    }
    private List<List<Source>> localColumns(Geometry geometry,ChunkPos tile){
        var rows=new ArrayList<List<Source>>(256);
        for(int x=tile.getMinBlockX();x<=tile.getMaxBlockX();x++)for(int z=tile.getMinBlockZ();z<=tile.getMaxBlockZ();z++){
            var column=sourceColumn(geometry,x,z);if(column!=null)rows.add(column);
        }
        return rows;
    }
    private static long key(int x,int z){return BlockPos.asLong(x,0,z);}
    private boolean currentSourceSnapshot(StructureTemplate root,List<GeometryPart> roster,List<StructureTemplate> nativeParts){
        var rootId=new ResourceLocation(family.templateId());
        if(manager.get(rootId).orElse(null)!=root||roster.size()!=nativeParts.size())return false;
        for(int i=0;i<roster.size();i++)if(manager.get(new ResourceLocation(roster.get(i).asset())).orElse(null)!=nativeParts.get(i))return false;
        // A native reload during the recheck must not leave an aggregate
        // containing sources from different resource generations.
        return manager.get(rootId).orElse(null)==root;
    }
    private Optional<Geometry> geometry(){
        if(family==null)return Optional.empty();var source=manager.get(new ResourceLocation(family.templateId()));
        if(source.isEmpty()||!source.get().getSize().equals(family.size)){composite=null;return Optional.empty();}
        var cached=family.composite()?null:CACHE.get(source.get());if(cached!=null)return Optional.of(cached);
        var parts=new ArrayList<GeometryPart>();for(var child:children)parts.add(new GeometryPart(child.asset(),child.offset(),child.size()));
        for(var wing:wings)parts.add(new GeometryPart(wing.asset(),wing.offset(),wing.size()));
        for(var wing:mineWings)parts.add(new GeometryPart(wing.asset(),wing.offset(),wing.size()));
        for(var wing:royalWings)parts.add(new GeometryPart(wing.asset(),wing.offset(),wing.size()));
        var canonical=parts.stream().sorted(Comparator.comparing(GeometryPart::asset)).toList();
        var templates=new ArrayList<StructureTemplate>();
        for(var child:canonical){var template=manager.get(new ResourceLocation(child.asset()));
            if(template.isEmpty()||!template.get().getSize().equals(child.size())){composite=null;return Optional.empty();}templates.add(template.get());}
        if(family.composite()){
            // A live saved piece may outlast a template-manager reload. Never
            // assume the name or current root object alone certifies its
            // children; identity-compare every actual current native source.
            var local=composite;
            if(local!=null&&local.identity().matches(source.get(),canonical,templates,family))return Optional.of(local.geometry());
            composite=null; // stale current-root/child identity no longer owns this value
            var shared=compositeLookup(source.get(),canonical,templates,family);if(shared!=null){
                composite=new LocalComposite(compositeIdentity(source.get(),canonical,templates,family,shared),shared);return Optional.of(shared);
            }
        }
        Geometry g;
        if(family.composite()){
            var exactParts=new ArrayList<Geometry>();
            var rootPart=sharedPart(source.get(),family.size,BlockPos.ZERO);if(rootPart==null)return Optional.empty();exactParts.add(rootPart);
            for(int i=0;i<canonical.size();i++){
                var child=canonical.get(i);var part=sharedPart(templates.get(i),child.size(),child.offset());
                if(part==null)return Optional.empty();exactParts.add(part);
            }
            g=mergeParts(exactParts);
        }else g=decodePart(source.get(),family.size,BlockPos.ZERO);
        if(g==null)return Optional.empty();var residents=g.residents();
        if(family.complexCrimson()&&residents.size()!=10||family.mineComplex()&&residents.size()!=1+MineNetworkWing.residentCount()||family.floating()&&!family.district()&&!family.realm()&&!residents.isEmpty()||family.district()&&residents.size()!=4||family.realm()&&residents.size()!=4+FloatingDistrictWing.residentCount()||family==Family.DECLINING&&residents.size()!=3||family==Family.CURSED&&residents.size()!=4||family==Family.LOST&&residents.size()!=1||(family==Family.GATE||family==Family.FOREST_HUNTING_CAMP)&&!residents.isEmpty()||family.waystation()&&residents.size()!=(family.royalCourt()?2+RoyalCourtWing.residentCount():2))return Optional.empty();
        if(family.composite()){
            if(!currentSourceSnapshot(source.get(),canonical,templates))return Optional.empty();
            var shared=compositeShare(source.get(),canonical,templates,family,g);
            composite=new LocalComposite(compositeIdentity(source.get(),canonical,templates,family,shared),shared);return Optional.of(shared);
        }
        CACHE.put(source.get(),g);return Optional.of(g);
    }
    private boolean appendGeometry(StructureTemplate template,Vec3i size,BlockPos offset,Map<Long,List<Source>> cols,Set<BlockPos> seen,Set<BlockPos> voids,List<Resident> residents,Set<BlockPos> anchors){
        var n=template.save(new CompoundTag());if(n.contains("palettes"))return false;var palette=n.getList("palette",Tag.TAG_COMPOUND);
        var states=new ArrayList<BlockState>();for(var row:palette)states.add(NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(),(CompoundTag)row));
        for(var raw:n.getList("blocks",Tag.TAG_COMPOUND)){
            var row=(CompoundTag)raw;var q=row.getList("pos",Tag.TAG_INT);int i=row.getInt("state");
            if(q.size()!=3||i<0||i>=states.size())return false;var local=new BlockPos(q.getInt(0),q.getInt(1),q.getInt(2));
            if(local.getX()<0||local.getX()>=size.getX()||local.getY()<0||local.getY()>=size.getY()||local.getZ()<0||local.getZ()>=size.getZ())return false;
            var p=local.offset(offset);if(!seen.add(p))return false;
            var state=states.get(i);var data=row.contains("nbt",Tag.TAG_COMPOUND)?row.getCompound("nbt").copy():null;
            if(state.is(Blocks.STRUCTURE_VOID)){voids.add(p);continue;}
            if(state.is(Blocks.STRUCTURE_BLOCK))return false;
            if(state.is(Blocks.JIGSAW)){if(!family.waystation()||data==null||!data.getString("id").equals("minecraft:jigsaw")||!data.getString("final_state").equals("minecraft:air"))return false;state=Blocks.AIR.defaultBlockState();data=null;}
            cols.computeIfAbsent(key(p.getX(),p.getZ()),k->new ArrayList<>()).add(new Source(p,state,data));
        }
        for(var raw:n.getList("entities",Tag.TAG_COMPOUND)){
            var row=(CompoundTag)raw;var q=row.getList("blockPos",Tag.TAG_INT);var p=row.getList("pos",Tag.TAG_DOUBLE);var data=row.getCompound("nbt");
            if(q.size()!=3||p.size()!=3||!data.contains("id",Tag.TAG_STRING))return false;
            var at=new BlockPos(q.getInt(0),q.getInt(1),q.getInt(2)).offset(offset);var vec=new Vec3(p.getDouble(0)+offset.getX(),p.getDouble(1)+offset.getY(),p.getDouble(2)+offset.getZ());
            if(!anchors.add(at)||!residentSource(family,at,vec,data))return false;
            residents.add(new Resident(at,vec,data.copy()));
        }
        return true;
    }
    private static boolean neutralFrame(CompoundTag tag){
        for(String q:List.of("Fixed","Invisible","Invulnerable"))if(tag.contains(q)&&(!tag.contains(q,Tag.TAG_BYTE)||tag.getByte(q)!=0))return false;
        return !tag.contains("Item")&&(!tag.contains("ItemRotation")||tag.contains("ItemRotation",Tag.TAG_BYTE)&&tag.getByte("ItemRotation")==0)
            &&(!tag.contains("ItemDropChance")||tag.contains("ItemDropChance",Tag.TAG_FLOAT)&&tag.getFloat("ItemDropChance")==1F);
    }
    // Both reviewed expanded crimson source arms use the same ten one-time
    // local residents. Legacy crimson source retains only its stock spawners.
    private static final Map<BlockPos,String> CRIMSON_RESIDENTS=Map.ofEntries(
            Map.entry(new BlockPos(23,85,18),"riftstrata:crimson_hunter"),Map.entry(new BlockPos(84,85,26),"riftstrata:corpse_dog"),
            Map.entry(new BlockPos(18,69,87),"riftstrata:crimson_hunter"),Map.entry(new BlockPos(86,69,79),"riftstrata:corpse_dog"),
            Map.entry(new BlockPos(49,53,27),"riftstrata:crimson_hunter"),Map.entry(new BlockPos(79,53,53),"riftstrata:corpse_dog"),
            Map.entry(new BlockPos(29,37,76),"riftstrata:crimson_hunter"),Map.entry(new BlockPos(78,37,86),"riftstrata:corpse_dog"),
            Map.entry(new BlockPos(19,21,55),"riftstrata:crimson_hunter"),Map.entry(new BlockPos(57,21,86),"riftstrata:corpse_dog"));
    private static boolean residentSource(Family f,BlockPos p,Vec3 pos,CompoundTag data){
        String id=data.getString("id");
        if(f.complexCrimson()){
            String expected=CRIMSON_RESIDENTS.get(p);
            return expected!=null&&expected.equals(id)&&data.getAllKeys().equals(Set.of("id","PersistenceRequired"))
                &&data.contains("PersistenceRequired",Tag.TAG_BYTE)&&data.getByte("PersistenceRequired")==1&&pos.equals(Vec3.atBottomCenterOf(p));
        }
        if(f.royalCourt()){
            String expected=p.equals(new BlockPos(3,2,-5))?"riftstrata:copper_sentinel":p.equals(new BlockPos(19,2,-4))?"riftstrata:ruin_scavenger":RoyalCourtWing.residentId(p);
            return expected!=null&&expected.equals(id)&&data.getBoolean("PersistenceRequired")&&pos.equals(Vec3.atBottomCenterOf(p));
        }
        if(f.mineComplex()){
            String expected=f.mineArm()==0&&p.equals(new BlockPos(7,1,9))?"riftstrata:silent_miner":
                    f.mineArm()==1&&p.equals(new BlockPos(13,1,10))?"riftstrata:acid_beetle":MineNetworkWing.residentId(p);
            return expected!=null&&expected.equals(id)&&data.getBoolean("PersistenceRequired")&&pos.equals(Vec3.atBottomCenterOf(p));
        }
        if(f.district()||f.realm()){
            String expected=p.equals(new BlockPos(25,13,20))||p.equals(new BlockPos(57,17,39))?"riftstrata:lost_sentinel":
                p.equals(new BlockPos(8,9,39))||p.equals(new BlockPos(56,17,36))?"riftstrata:rift_hound":null;
            if(expected==null&&f.realm())expected=FloatingDistrictWing.residentId(p);
            return expected!=null&&expected.equals(id)&&data.getBoolean("PersistenceRequired")&&pos.equals(Vec3.atBottomCenterOf(p));
        }
        if(f.village&&id.equals("minecraft:item_frame"))return p.equals(new BlockPos(18,7,15))&&pos.equals(new Vec3(18.02,7.5,15.5))&&data.getInt("TileX")==18&&data.getInt("TileY")==7&&data.getInt("TileZ")==15&&data.contains("Facing",Tag.TAG_BYTE)&&data.getByte("Facing")==5&&neutralFrame(data);
        if(f.village&&id.equals("minecraft:villager")){
            String role=p.equals(new BlockPos(20,6,14))?"cartographer":p.equals(new BlockPos(14,6,14))?"toolsmith":f==Family.CURSED&&p.equals(new BlockPos(23,6,8))?"none":null;
            var traits=data.getCompound("VillagerData");return role!=null&&pos.equals(Vec3.atBottomCenterOf(p))&&data.getBoolean("PersistenceRequired")&&traits.getString("type").equals(f==Family.CURSED?"minecraft:swamp":"minecraft:plains")&&traits.getString("profession").equals("minecraft:"+role)&&traits.getInt("level")==1;
        }
        return id.startsWith("riftstrata:");
    }
    /** Only known stock natural geology/vegetation, no arbitrary mod or
     * vanilla constructed blocks. Used only after exact fresh ownership. */
    public static boolean nativeTerrain(BlockState s){
        if(s.isAir()||s.is(Blocks.WATER)||s.is(Blocks.LAVA)||s.is(BlockTags.BASE_STONE_OVERWORLD)||s.is(BlockTags.DIRT)||s.is(BlockTags.SAND)||s.is(BlockTags.TERRACOTTA)||s.is(BlockTags.LOGS)||s.is(BlockTags.LEAVES))return true;
        var id=BuiltInRegistries.BLOCK.getKey(s.getBlock());if(id.toString().equals("riftstrata:life_crystal_block"))return true;
        if(!id.getNamespace().equals("minecraft"))return false;
        return id.getPath().matches("(?:deepslate_)?(?:coal|iron|copper|gold|redstone|emerald|lapis|diamond)_ore")
            ||Set.of("gravel","sandstone","red_sandstone","calcite","tuff","clay","mud","rooted_dirt","snow","snow_block","powder_snow","ice","packed_ice","blue_ice","grass","tall_grass","fern","large_fern","dead_bush","cactus","sugar_cane","vine","glow_lichen","seagrass","tall_seagrass","kelp","kelp_plant","sea_pickle","bubble_column","moss_block","moss_carpet","azalea","flowering_azalea","hanging_roots","big_dripleaf","big_dripleaf_stem","small_dripleaf","lily_pad","brown_mushroom","red_mushroom","brown_mushroom_block","red_mushroom_block","mushroom_stem","mangrove_roots","muddy_mangrove_roots","shroomlight","pointed_dripstone","dripstone_block","amethyst_block","budding_amethyst","small_amethyst_bud","medium_amethyst_bud","large_amethyst_bud","amethyst_cluster","dandelion","poppy","blue_orchid","allium","azure_bluet","red_tulip","orange_tulip","white_tulip","pink_tulip","oxeye_daisy","cornflower","lily_of_the_valley","sunflower","lilac","rose_bush","peony","spore_blossom").contains(id.getPath());
    }
    private boolean replaceable(BlockState s){
        if(nativeTerrain(s))return true;
        return family.floating()&&(s.is(Blocks.END_STONE)||s.is(Blocks.SMOOTH_BASALT)||s.is(Blocks.BASALT)||s.is(Blocks.BLACKSTONE)
            ||s.is(Blocks.OBSIDIAN)||s.is(Blocks.CHORUS_PLANT)||s.is(Blocks.CHORUS_FLOWER));
    }
    private static boolean full(BlockState s,BlockGetter l,BlockPos p){return !s.isAir()&&!s.hasBlockEntity()&&s.getFluidState().isEmpty()&&!(s.getBlock() instanceof FallingBlock)&&s.isCollisionShapeFullBlock(l,p);}
    private static boolean bearing(BlockState s,BlockGetter l,BlockPos p){return (nativeTerrain(s)||s.is(Blocks.BEDROCK))&&full(s,l,p)&&!s.is(BlockTags.LOGS)&&!s.is(BlockTags.LEAVES)&&!s.is(Blocks.SNOW_BLOCK)&&!s.is(Blocks.ICE)&&!s.is(Blocks.CACTUS)&&!s.is(Blocks.MUSHROOM_STEM)&&!s.is(Blocks.BROWN_MUSHROOM_BLOCK)&&!s.is(Blocks.RED_MUSHROOM_BLOCK);}
    private void hold(ChunkPos chunk,String why,BlockPos p){LOG.warn("RIFTSTRATA_ADAPTIVE_SURFACE_HOLD family={} root={} chunk={} reason={} at={}",nativeFamily(),root,chunk,why,p);}
    private static boolean intersectsXZ(BoundingBox b,ChunkPos chunk){return b.minX()<=chunk.getMaxBlockX()&&b.maxX()>=chunk.getMinBlockX()&&b.minZ()<=chunk.getMaxBlockZ()&&b.maxZ()>=chunk.getMinBlockZ();}
    private static boolean add(Map<BlockPos,BlockState> map,BlockPos at,BlockState s){var p=map.putIfAbsent(at,s);return p==null||p.equals(s);}
    @Override public void postProcess(WorldGenLevel level,StructureManager structures,ChunkGenerator generator,RandomSource random,BoundingBox writable,ChunkPos chunk,BlockPos start){
        if(!valid||!(level instanceof WorldGenRegion region)||!region.getCenter().equals(chunk))return;
        var supplied=region.getChunk(chunk.x,chunk.z,ChunkStatus.CARVERS,false);
        if(!(supplied instanceof ProtoChunk proto)||supplied instanceof ImposterProtoChunk||supplied.isUpgrading()||supplied.isOldNoiseGeneration()||supplied.getStatus().isOrAfter(ChunkStatus.FULL))return;
        if(AdaptiveSurfaceWitness.already(region.getLevel(),supplied,this))return;
        var registry=region.registryAccess().registryOrThrow(Registries.STRUCTURE);boolean own=false;int refs=0;var foreign=new ArrayList<BoundingBox>();
        for(var entry:supplied.getAllReferences().entrySet()){
            if(entry.getValue().isEmpty())continue;var id=registry.getKey(entry.getKey());
            if(id!=null&&id.toString().equals(structureId())&&entry.getValue().contains(root.toLong())){
                if(own||entry.getValue().size()!=1){hold(chunk,"ambiguous owner",getPosition());return;}own=true;continue;
            }
            for(long packed:entry.getValue()){
                var q=new ChunkPos(packed);
                if(++refs>32||Math.max(Math.abs(q.x-chunk.x),Math.abs(q.z-chunk.z))>8||!region.hasChunk(q.x,q.z)){hold(chunk,"foreign metadata unavailable",getPosition());return;}
                var other=region.getChunk(q.x,q.z,ChunkStatus.STRUCTURE_STARTS,false);var foreignStart=other==null?null:other.getStartForStructure(entry.getKey());
                if(foreignStart==null||!foreignStart.isValid()||!foreignStart.getChunkPos().equals(q)||foreignStart.getStructure()!=entry.getKey()||foreignStart.getPieces().size()>512){hold(chunk,"foreign root invalid",getPosition());return;}
                for(var piece:foreignStart.getPieces()){var box=piece.getBoundingBox();if(box.minX()<=chunk.getMaxBlockX()&&box.maxX()>=chunk.getMinBlockX()&&box.minZ()<=chunk.getMaxBlockZ()&&box.maxZ()>=chunk.getMinBlockZ())foreign.add(box);}
            }
        }
        if(!own){hold(chunk,"no exact native reference",getPosition());return;}
        int min=region.getMinBuildHeight()+1,max=region.getMaxBuildHeight()-2;
        var shape=getBoundingBox();var geom=geometry().orElse(null);if(geom==null){hold(chunk,"source absent",getPosition());return;}
        var tileColumns=localColumns(geom,chunk);
        java.util.function.Predicate<BlockPos> inside=p->new ChunkPos(p).equals(chunk)&&p.getY()>=min&&p.getY()<=max&&writable.isInside(p)
            &&p.getX()>=shape.minX()&&p.getX()<=shape.maxX()&&p.getZ()>=shape.minZ()&&p.getZ()<=shape.maxZ()&&region.getBlockEntity(p)==null&&foreign.stream().noneMatch(b->b.isInside(p));
        int sourceRows=0;for(var col:tileColumns)sourceRows+=col.size();
        var expected=new LinkedHashMap<BlockPos,Source>(Math.max(16,(int)(sourceRows/.75F)+1));var terrain=new LinkedHashMap<BlockPos,BlockState>();var contacts=new HashSet<BlockPos>();var forbidden=new HashSet<BlockPos>();
        for(var p:geom.voids())forbidden.add(world(p));
        for(var col:tileColumns)for(var cell:col){var q=world(cell.local());if(!new ChunkPos(q).equals(chunk)){hold(chunk,"inverse source clip mismatch",q);return;}var rotated=cell.state().rotate(getRotation());expected.put(q,rotated==cell.state()?cell:new Source(cell.local(),rotated,cell.tag()));}
        var allowed=(java.util.function.Predicate<BlockPos>)(p->inside.test(p)&&!forbidden.contains(p)&&replaceable(region.getBlockState(p)));
        var stone=Blocks.COBBLESTONE.defaultBlockState();
        for(var row:expected.entrySet()){
            var q=row.getKey();if(!allowed.test(q)){hold(chunk,"protected source",q);return;}
            if(!region.getBlockState(q).getFluidState().isEmpty()&&full(row.getValue().state(),region,q)&&!add(terrain,q,row.getValue().state())){hold(chunk,"wet shell conflict",q);return;}
        }
        var sourceLanding=new LinkedHashMap<BlockPos,BlockState>();
        if(family.corruption())for(var row:corruptionPad().entrySet())if(new ChunkPos(row.getKey()).equals(chunk)){
            var q=row.getKey();var original=expected.get(q);
            if(original!=null){if(original.tag()!=null||!original.state().isAir()){hold(chunk,"corruption mouth source blocked",q);return;}sourceLanding.put(q,row.getValue());}
            else if(!allowed.test(q)||!add(terrain,q,row.getValue())){hold(chunk,"corruption mouth landing protected",q);return;}
        }
        if(family.micro())for(var row:microPad().entrySet())if(new ChunkPos(row.getKey()).equals(chunk)){
            var q=row.getKey();var original=expected.get(q);
            if(original!=null){if(original.tag()!=null||!original.state().isAir()){hold(chunk,"micro ice source backing unexpectedly occupied",q);return;}sourceLanding.put(q,row.getValue());}
            else if(!allowed.test(q)||!add(terrain,q,row.getValue())){hold(chunk,"micro ice shaft landing",q);return;}
        }
        if(family.floating())for(var p:floatingPad(tileColumns))if(new ChunkPos(p).equals(chunk)){
            if(!expected.containsKey(p)&&(!allowed.test(p)||!add(terrain,p,Blocks.END_STONE.defaultBlockState()))){hold(chunk,"floating pad protected",p);return;}
            for(int h=1;h<=(family.floorless()?6:4);h++){var q=p.above(h);if(expected.containsKey(q)||region.getBlockState(q).isAir())continue;
                if(!allowed.test(q)||!add(terrain,q,Blocks.AIR.defaultBlockState())){hold(chunk,"floating deck headroom",q);return;}}
            if(!keel(p,3,allowed,terrain,expected)){hold(chunk,"floating finite keel protected",p);return;}
        }
        for(var col:tileColumns){
            var first=col.get(0);var p=world(first.local());if(!new ChunkPos(p).equals(chunk)){hold(chunk,"inverse source clip mismatch",p);return;}
            int lo=p.getY(),hi=world(col.get(col.size()-1).local()).getY(),deck=getPosition().getY()+family.deck;
            if(family.buried()&&mouthColumn(first.local()))for(int y=deck+1;y<=deck+3;y++){var q=p.atY(y);if(expected.containsKey(q)||region.getBlockState(q).isAir())continue;if(!allowed.test(q)||!add(terrain,q,Blocks.AIR.defaultBlockState())){hold(chunk,"buried stair mouth headroom",q);return;}}
            if(!family.buried()){
                int bottom=Math.min(hi,Math.max(lo,deck+1));int top=family.floating()?Math.min(max,hi+2):Math.min(max,Math.max(hi,supplied.getHeight(Heightmap.Types.WORLD_SURFACE_WG,p.getX()&15,p.getZ()&15)));
                for(int y=bottom;y<=top;y++){var q=p.atY(y);if(expected.containsKey(q)||forbidden.contains(q)||region.getBlockState(q).isAir())continue;
                    if(!allowed.test(q)||!add(terrain,q,Blocks.AIR.defaultBlockState())){hold(chunk,"protected source headroom",q);return;}}
            }
            if(!family.floating()&&(family.mineComplex()||family.royalCourt()||first.local().getY()<=family.deck)&&full(first.state(),EmptyBlockGetter.INSTANCE,first.local())&&!support(region,p.below(),min,allowed,foreign,terrain,expected,stone,contacts)){
                hold(chunk,"no native source footing",p);return;}
        }
        var special=new LinkedHashMap<BlockPos,SurfaceRoute.Cell>();for(var row:routeIndex().byTile().getOrDefault(chunk.toLong(),List.of())){
            if(special.putIfAbsent(row.pos(),row)!=null||expected.containsKey(row.pos())||!allowed.test(row.pos())||!add(terrain,row.pos(),row.state())){hold(chunk,"typed route protected or overlap",row.pos());return;}
        }
        for(var row:special.values())if(row.foundation()){
            boolean supported=family.floating()?keel(row.pos(),2,allowed,terrain,expected):support(region,row.pos().below(),min,allowed,foreign,terrain,expected,stone,contacts);
            if(!supported){hold(chunk,"no route footing",row.pos());return;}
        }
        var tops=new HashMap<Long,SurfaceRoute.Cell>();for(var row:special.values())tops.merge(key(row.pos().getX(),row.pos().getZ()),row,(a,b)->a.pos().getY()>=b.pos().getY()?a:b);
        for(var row:tops.values())if(!family.floating()&&!family.mine()&&row.state().isAir()){
            var p=row.pos();int top=Math.min(max,supplied.getHeight(Heightmap.Types.WORLD_SURFACE_WG,p.getX()&15,p.getZ()&15));
            for(int y=p.getY()+1;y<=top;y++){var q=p.atY(y);if(expected.containsKey(q)||!allowed.test(q)||!add(terrain,q,Blocks.AIR.defaultBlockState())){hold(chunk,"typed route overhead protected",q);return;}}
        }
        // Only the newly authored finite Crimson residents honour the
        // current hostile-spawn policy here; all legacy structure-spawner
        // blocks and untouched source residents keep prior native behaviour.
        boolean residentAdmission=!family.complexCrimson()||region.getLevel().getDifficulty()!=net.minecraft.world.Difficulty.PEACEFUL
            &&region.getLevel().getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING);
        // Exact authored entities are never replayed into a pre-existing native position.
        var residents=new ArrayList<Resident>();if(residentAdmission)for(var r:geom.residents()){
            var q=world(r.local());if(!new ChunkPos(q).equals(chunk))continue;
            if(!inside.test(q)||residentCount(proto,r,false)!=0){hold(chunk,"authored entity anchor occupied",q);return;}residents.add(r);
        }
        // Pair native double plants only inside the exact owned source/route
        // footprint, never disturb a plant beyond our write ownership.
        var touched=new LinkedHashSet<BlockPos>(terrain.keySet());touched.addAll(expected.keySet());
        for(var q:List.copyOf(touched)){
            var old=region.getBlockState(q);if(!(old.getBlock() instanceof DoublePlantBlock))continue;
            var half=old.getValue(DoublePlantBlock.HALF);var pair=q.relative(half==net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER?Direction.UP:Direction.DOWN);
            if(touched.contains(pair))continue;
            var other=region.getBlockState(pair);if(other.getBlock()!=old.getBlock()||other.getValue(DoublePlantBlock.HALF)==half
                    ||(sourceColumn(geom,pair.getX(),pair.getZ())==null&&!tops.containsKey(key(pair.getX(),pair.getZ())))
                    ||!allowed.test(pair)||!add(terrain,pair,Blocks.AIR.defaultBlockState())){hold(chunk,"native paired plant outside owned footprint",q);return;}
        }
        var ordered=new ArrayList<>(terrain.entrySet());ordered.sort(Comparator.<Map.Entry<BlockPos,BlockState>>comparingInt(e->full(e.getValue(),region,e.getKey())?0:1).thenComparingInt(e->e.getKey().getY()));
        for(var row:ordered)if(!region.setBlock(row.getKey(),row.getValue(),2)&&!region.getBlockState(row.getKey()).equals(row.getValue())){hold(chunk,"terrain write rejected",row.getKey());return;}
        if(!expected.isEmpty()){
            var source=manager.get(new ResourceLocation(family.templateId())).orElseThrow();var clip=new BoundingBox(chunk.getMinBlockX(),writable.minY(),chunk.getMinBlockZ(),chunk.getMaxBlockX(),writable.maxY(),chunk.getMaxBlockZ());
            var settings=new StructurePlaceSettings().setRotation(getRotation()).setRotationPivot(BlockPos.ZERO).setBoundingBox(clip)
                    .setIgnoreEntities(!residentAdmission).setFinalizeEntities(true).setKeepLiquids(false).setKnownShape(true);
            if(family.village)settings.addProcessor(dev.riftstrata.world.longnight.VillageFrameAnchor.stockProcessor());
            if(family.waystation())settings.addProcessor(JigsawReplacementProcessor.INSTANCE);
            if(intersectsXZ(authored,chunk)&&!source.placeInWorld(region,getPosition(),getPosition(),settings,random,2)){hold(chunk,"source placement refused",getPosition());return;}
            for(var child:children)if(intersectsXZ(child.bounds(getPosition(),getRotation()),chunk)){
                var template=manager.get(new ResourceLocation(child.asset())).orElseThrow();var origin=world(child.offset());
                if(!template.placeInWorld(region,origin,origin,settings,random,2)){hold(chunk,"waystation source child refused",origin);return;}
            }
            for(var wing:wings)if(intersectsXZ(wing.bounds(getPosition(),getRotation()),chunk)){
                var template=manager.get(new ResourceLocation(wing.asset())).orElseThrow();var origin=world(wing.offset());
                if(!template.placeInWorld(region,origin,origin,settings,random,2)){hold(chunk,"floating realm source wing refused",origin);return;}
            }
            for(var wing:mineWings)if(intersectsXZ(wing.bounds(getPosition(),getRotation()),chunk)){
                var template=manager.get(new ResourceLocation(wing.asset())).orElseThrow();var origin=world(wing.offset());
                if(!template.placeInWorld(region,origin,origin,settings,random,2)){hold(chunk,"mine network source wing refused",origin);return;}
            }
            for(var wing:royalWings)if(intersectsXZ(wing.bounds(getPosition(),getRotation()),chunk)){
                var template=manager.get(new ResourceLocation(wing.asset())).orElseThrow();var origin=world(wing.offset());
                if(!template.placeInWorld(region,origin,origin,settings,random,2)){hold(chunk,"royal court source wing refused",origin);return;}
            }
        }
        for(var row:terrain.entrySet())if(!expected.containsKey(row.getKey())&&!equivalent(region.getBlockState(row.getKey()),row.getValue())){hold(chunk,"terrain readback",row.getKey());return;}
        for(var row:expected.entrySet()){
            var p=row.getKey();var cell=row.getValue();if(!equivalent(region.getBlockState(p),cell.state())){hold(chunk,"source readback",p);return;}
            if(cell.tag()!=null){var be=region.getBlockEntity(p);if(be==null||!cell.tag().getString("id").equals(be.saveWithFullMetadata().getString("id"))){hold(chunk,"source block entity missing",p);return;}
                var n=be.saveWithoutMetadata();if(cell.tag().contains("LootTable",Tag.TAG_STRING)&&!cell.tag().getString("LootTable").equals(n.getString("LootTable"))
                    ||cell.tag().contains("Items",Tag.TAG_LIST)&&!cell.tag().getList("Items",Tag.TAG_COMPOUND).equals(n.getList("Items",Tag.TAG_COMPOUND))
                    ||cell.state().getBlock() instanceof SignBlock&&!sign(cell.tag(),n)
                    ||cell.state().is(Blocks.SPAWNER)&&!spawner(cell.tag(),n)){hold(chunk,"source block entity data mismatch",p);return;}}
        }
        for(var row:sourceLanding.entrySet()){
            if(!region.getBlockState(row.getKey()).isAir()||!region.setBlock(row.getKey(),row.getValue(),2)&&!region.getBlockState(row.getKey()).equals(row.getValue())){
                hold(chunk,"exact authored-air landing readback",row.getKey());return;}
        }
        if(family==Family.MINE_W||family==Family.MINE_COMPLEX_W){
            for(int z=14;z<=15;z++)for(int y=1;y<=2;y++){
                var q=world(new BlockPos(18,y,z));if(!new ChunkPos(q).equals(chunk))continue;
                var original=expected.get(q);if(original==null||original.tag()!=null||!original.state().is(Blocks.DEEPSLATE_BRICKS)
                        ||!region.getBlockState(q).is(Blocks.DEEPSLATE_BRICKS)
                        ||!region.setBlock(q,Blocks.AIR.defaultBlockState(),2)&&!region.getBlockState(q).isAir()){
                    hold(chunk,"exact former mine side opening",q);return;}
            }
        }
        for(var r:residents)if(residentCount(proto,r,false)!=1||residentCount(proto,r,true)!=1){hold(chunk,"native entity readback",world(r.local()));return;}
        for(var p:contacts)if(!bearing(region.getBlockState(p),region,p)){hold(chunk,"foundation contact lost",p);return;}
        for(var p:touched)if(region.getBlockState(p).getBlock() instanceof StairBlock||region.getBlockState(p).getBlock() instanceof FenceBlock||region.getBlockState(p).getBlock() instanceof WallBlock||region.getBlockState(p).getBlock() instanceof LadderBlock||!region.getBlockState(p).getFluidState().isEmpty())supplied.markPosForPostprocessing(p);
        if(!expected.isEmpty()||!terrain.isEmpty())AdaptiveSurfaceWitness.verified(region.getLevel(),supplied,this);
        LOG.info("RIFTSTRATA_ADAPTIVE_SURFACE_NATIVE family={} root={} chunk={} source={} terrain={} contacts={} residents={}",nativeFamily(),root,chunk,expected.size(),terrain.size(),contacts.size(),residents.size());
    }
    /** A Far Rift site is intentionally floating: finite attached keel,
     * no soil column to the world bottom and no terrain-fit admission. */
    private static boolean keel(BlockPos floor,int depth,java.util.function.Predicate<BlockPos> allowed,Map<BlockPos,BlockState> terrain,Map<BlockPos,Source> expected){
        for(int k=1;k<=depth;k++){var p=floor.below(k);
            if(expected.containsKey(p)||terrain.containsKey(p)){var prior=expected.containsKey(p)?expected.get(p).state():terrain.get(p);if(!full(prior,EmptyBlockGetter.INSTANCE,p))return false;continue;}
            if(!allowed.test(p)||!add(terrain,p,Blocks.END_STONE.defaultBlockState()))return false;}
        return true;
    }
    private static boolean support(WorldGenRegion region,BlockPos start,int min,java.util.function.Predicate<BlockPos> allowed,List<BoundingBox> foreign,Map<BlockPos,BlockState> terrain,Map<BlockPos,Source> source,BlockState stone,Set<BlockPos> contacts){
        var work=new ArrayList<BlockPos>();for(int y=start.getY();y>=min-1;y--){
            var q=start.atY(y);if(foreign.stream().anyMatch(b->b.isInside(q))||region.getBlockEntity(q)!=null)return false;
            var planned=source.containsKey(q)?source.get(q).state():terrain.get(q);if(planned!=null){if(full(planned,region,q)){for(var p:work)if(!add(terrain,p,stone))return false;return true;}return false;}
            var old=region.getBlockState(q);if(bearing(old,region,q)){for(var p:work)if(!add(terrain,p,stone))return false;contacts.add(q);return true;}
            if(y<min||!allowed.test(q))return false;work.add(q);
        }return false;
    }
    private int residentCount(ProtoChunk chunk,Resident r,boolean exact){
        String id=r.tag().getString("id");var q=world(r.local());var p=StructureTemplate.transform(r.pos(),Mirror.NONE,getRotation(),BlockPos.ZERO).add(getPosition().getX(),getPosition().getY(),getPosition().getZ());int count=0;
        for(var tag:chunk.getEntities()){
            if(!id.equals(tag.getString("id")))continue;
            if(id.equals("minecraft:item_frame")){
                if(tag.getInt("TileX")!=q.getX()||tag.getInt("TileY")!=q.getY()||tag.getInt("TileZ")!=q.getZ())continue;
                if(exact&&(!tag.contains("Facing",Tag.TAG_BYTE)||tag.getByte("Facing")!=getRotation().rotate(Direction.EAST).get3DDataValue()||!neutralFrame(tag)))continue;
            }else{
                var pos=tag.getList("Pos",Tag.TAG_DOUBLE);if(pos.size()!=3||new Vec3(pos.getDouble(0),pos.getDouble(1),pos.getDouble(2)).distanceToSqr(p)>1e-6)continue;
                if(exact&&(!tag.getBoolean("PersistenceRequired")&&r.tag().getBoolean("PersistenceRequired")||id.equals("minecraft:villager")&&!r.tag().getCompound("VillagerData").equals(tag.getCompound("VillagerData"))))continue;
            }
            if(exact&&!tag.hasUUID("UUID"))continue;count++;
        }return count;
    }
    private static boolean spawner(CompoundTag source,CompoundTag actual){
        for(String key:List.of("Delay","MinSpawnDelay","MaxSpawnDelay","SpawnCount","MaxNearbyEntities","RequiredPlayerRange","SpawnRange"))
            if(source.contains(key)&&source.getInt(key)!=actual.getInt(key))return false;
        return source.getCompound("SpawnData").getCompound("entity").getString("id").equals(actual.getCompound("SpawnData").getCompound("entity").getString("id"))
            &&source.getCompound("ForgeData").getBoolean("RiftstrataLostForgeCage")==actual.getCompound("ForgeData").getBoolean("RiftstrataLostForgeCage");
    }
    private static boolean sign(CompoundTag a,CompoundTag b){
        if(a.getBoolean("is_waxed")!=b.getBoolean("is_waxed"))return false;
        try{for(String face:List.of("front_text","back_text")){
            var x=a.getCompound(face);var y=b.getCompound(face);
            if(!(x.contains("color",Tag.TAG_STRING)?x.getString("color"):"black").equals(y.getString("color"))||x.getBoolean("has_glowing_text")!=y.getBoolean("has_glowing_text"))return false;
            var l=x.getList("messages",Tag.TAG_STRING);var r=y.getList("messages",Tag.TAG_STRING);if(l.size()!=4||r.size()!=4)return false;
            for(int i=0;i<4;i++){var s=net.minecraft.network.chat.Component.Serializer.fromJson(l.getString(i));var t=net.minecraft.network.chat.Component.Serializer.fromJson(r.getString(i));if(s==null||!s.equals(t))return false;}
        }}catch(RuntimeException invalid){return false;}return true;
    }
    private static boolean equivalent(BlockState observed,BlockState expected){
        if(observed.getBlock()!=expected.getBlock())return false;
        for(var q:expected.getValues().entrySet()){String n=q.getKey().getName();
            if(expected.getBlock() instanceof StairBlock&&n.equals("shape"))continue;
            if((expected.getBlock() instanceof FenceBlock||expected.getBlock() instanceof WallBlock||expected.getBlock() instanceof IronBarsBlock)&&Set.of("north","south","east","west","up").contains(n))continue;
            if(!Objects.equals(observed.getValues().get(q.getKey()),q.getValue()))return false;
        }return true;
    }
}
