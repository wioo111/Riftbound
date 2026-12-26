package dev.riftstrata.world.abyss;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import dev.riftstrata.world.reshape.NativeStructureProtection;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.*;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pieces.*;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.templatesystem.*;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;
import org.slf4j.Logger;
import com.mojang.logging.LogUtils;

/** Exact authored template plus chunk-local native terrain adaptation. No legacy piece is re-placed. */
public final class MarineAdaptivePiece extends PoolElementStructurePiece {
    private static final Logger LOG=LogUtils.getLogger();
    private static final int FORMAT=1;
    private static final DeferredRegister<StructurePieceType> TYPES=DeferredRegister.create(Registries.STRUCTURE_PIECE,"riftstrata");
    private static final RegistryObject<StructurePieceType> TYPE=TYPES.register("marine_adaptive",()->MarineAdaptivePiece::new);
    public static void register(IEventBus bus){TYPES.register(bus);}
    @Override public StructurePieceType getType(){return TYPE.get();}
    public enum Role { ROOT,BODY,SHAFT,GALLERY,TURN,MARKER,PALACE,RETURN,SUPPLY,LIGHTHOUSE,LIFT,WRECK }
    private final Role role;
    private final ResourceLocation asset;
    private final long rootKey;
    private final int upperTop;
    private final int accessA,accessB;
    private final int[] wreckAccess;
    private final BoundingBox authored;
    private final boolean valid,extendedVent;
    private record Rows(int[] packed,BlockState[] palette,Map<Integer,CompoundTag> blockEntities){}
    private static final Map<StructureTemplate,Rows> ROWS=Collections.synchronizedMap(new WeakHashMap<>());
    private record Cell(BlockPos pos,BlockState state,CompoundTag nbt){}
    private record Foot(BlockPos floor,BlockState fill){}
    public record Plan(NativeStructureProtection.Verdict verdict,List<MarineAdaptivePiece> pieces,BlockPos point){
        public Plan { pieces=List.copyOf(pieces); }
        public static Plan failure(NativeStructureProtection.Verdict verdict){return new Plan(verdict,List.of(),BlockPos.ZERO);}
        public List<BoundingBox> logicalBoxes(){return pieces.stream().map(MarineAdaptivePiece::getBoundingBox).toList();}
        public NativeStructureProtection.DirectedStart directed(Structure.GenerationContext c){
            if(verdict==NativeStructureProtection.Verdict.UNKNOWN)return NativeStructureProtection.DirectedStart.unknown();
            if(verdict!=NativeStructureProtection.Verdict.CLEAR||pieces.isEmpty())return NativeStructureProtection.DirectedStart.absent();
            return NativeStructureProtection.DirectedStart.admitted(logicalBoxes(),box->relation(c,pieces,box));
        }
    }
    public static NativeStructureProtection.Verdict relation(Structure.GenerationContext c,List<MarineAdaptivePiece> pieces,BoundingBox box){
        try { for(var p:pieces){var v=p.relation(c,box);if(v!=NativeStructureProtection.Verdict.CLEAR)return v;}return NativeStructureProtection.Verdict.CLEAR; }
        catch(RuntimeException unavailable){return NativeStructureProtection.Verdict.UNKNOWN;}
    }
    public static NativeStructureProtection.Verdict stock(Structure.GenerationContext c,NativeStructureProtection.Survey survey,List<MarineAdaptivePiece> pieces){
        return stock(c,survey,pieces,false);
    }
    /** Only the complete city currently has the rigid co-existence profiles.
     * Other marine families retain their previous actual reservation relation
     * until independently revalidated with the mobile-stock protection. */
    public static NativeStructureProtection.Verdict stockCity(Structure.GenerationContext c,NativeStructureProtection.Survey survey,List<MarineAdaptivePiece> pieces){
        return stock(c,survey,pieces,true);
    }
    private static NativeStructureProtection.Verdict stock(Structure.GenerationContext c,NativeStructureProtection.Survey survey,List<MarineAdaptivePiece> pieces,boolean city){
        var boxes=pieces.stream().map(MarineAdaptivePiece::getBoundingBox).toList();var search=BoundingBox.encapsulatingBoxes(boxes).orElseThrow();
        // Vanilla exact first-valid generated boxes, never proximity alone.
        // A large underwater site and its adapted high return may enter genuine coastal land.
        // The stock native start and the precise writer relation decide, never biome proximity.
        for(var pair:new String[][]{{"minecraft:ocean_monuments","4"},{"minecraft:shipwrecks","4"},{"minecraft:ocean_ruins","4"},{"minecraft:ruined_portals","4"},{"minecraft:buried_treasures","1"},{"minecraft:mineshafts","8"},{"minecraft:strongholds","8"},
            {"minecraft:villages","9"},{"minecraft:pillager_outposts","8"},{"minecraft:desert_pyramids","8"},{"minecraft:jungle_temples","8"},{"minecraft:swamp_huts","8"},{"minecraft:igloos","8"},{"minecraft:trail_ruins","8"},{"minecraft:ancient_cities","8"},{"minecraft:woodland_mansions","8"}}){
            var v=city?survey.checkMarineStock(pair[0],search,Integer.parseInt(pair[1]),box->relation(c,pieces,box)):survey.checkStock(pair[0],search,Integer.parseInt(pair[1]),box->relation(c,pieces,box));if(v!=NativeStructureProtection.Verdict.CLEAR)return v;
        }
        return NativeStructureProtection.Verdict.CLEAR;
    }
    public static NativeStructureProtection.Verdict higher(Structure.GenerationContext c,NativeStructureProtection.Survey survey,List<MarineAdaptivePiece> pieces,String caller){
        var boxes=pieces.stream().map(MarineAdaptivePiece::getBoundingBox).toList();var search=BoundingBox.encapsulatingBoxes(boxes).orElseThrow();
        return survey.checkHigher(caller,search,boxes,box->relation(c,pieces,box));
    }
    public static NativeStructureProtection.Verdict higher(Structure.GenerationContext c,NativeStructureProtection.Survey survey,List<MarineAdaptivePiece> pieces,String caller,String target,int reach){
        var boxes=pieces.stream().map(MarineAdaptivePiece::getBoundingBox).toList();var search=BoundingBox.encapsulatingBoxes(boxes).orElseThrow();
        return survey.checkDirected(caller,target,search,reach,boxes,box->relation(c,pieces,box),NativeStructureProtection::knownDirected);
    }
    public record Stored(Role role,ResourceLocation asset,BlockPos pos,Rotation rotation,long root,int upper,BoundingBox authored,int accessA,int accessB,List<Integer> wreckTops,boolean extendedVent){}
    public static Optional<Stored> decodeStored(ChunkPos root,CompoundTag tag){
        try{
            if(!"riftstrata:marine_adaptive".equals(tag.getString("id"))||!tag.contains("MarineFormat",Tag.TAG_INT)||tag.getInt("MarineFormat")!=FORMAT||!tag.contains("MarineRole",Tag.TAG_STRING)||!tag.contains("MarineAsset",Tag.TAG_STRING)||!tag.contains("MarineRoot",Tag.TAG_LONG)||tag.getLong("MarineRoot")!=root.toLong()||!tag.contains("MarineUpper",Tag.TAG_INT)||!tag.contains("PosX",Tag.TAG_INT)||!tag.contains("PosY",Tag.TAG_INT)||!tag.contains("PosZ",Tag.TAG_INT)||!tag.contains("rotation",Tag.TAG_STRING)||!tag.contains("pool_element",Tag.TAG_COMPOUND))return Optional.empty();
            var role=Role.valueOf(tag.getString("MarineRole"));var asset=ResourceLocation.tryParse(tag.getString("MarineAsset"));if(!assetMatches(role,asset))return Optional.empty();
            var element=tag.getCompound("pool_element");if(!"minecraft:single_pool_element".equals(element.getString("element_type"))||!asset.toString().equals(element.getString("location"))||!"minecraft:empty".equals(element.getString("processors"))||!"rigid".equals(element.getString("projection")))return Optional.empty();
            var rotation=Rotation.valueOf(tag.getString("rotation"));var pos=new BlockPos(tag.getInt("PosX"),tag.getInt("PosY"),tag.getInt("PosZ"));var d=dimensions(role,asset);
            var end=pos.offset(StructureTemplate.transform(new BlockPos(d[0]-1,d[1]-1,d[2]-1),Mirror.NONE,rotation,BlockPos.ZERO));
            var authored=BoundingBox.fromCorners(pos,end);int top=tag.getInt("MarineUpper"),a=tag.getInt("MarineAccessA"),b=tag.getInt("MarineAccessB");
            boolean facility=FacilityAccessPlan.facility(role);if(facility?(!tag.contains("MarineAccessA",Tag.TAG_INT)||!tag.contains("MarineAccessB",Tag.TAG_INT)):(tag.contains("MarineAccessA")||tag.contains("MarineAccessB")))return Optional.empty();
            boolean vent=tag.contains("MarineVent");if(vent&&(!tag.contains("MarineVent",Tag.TAG_BYTE)||tag.getByte("MarineVent")!=1||role!=Role.ROOT||top<=authored.minY()+48))return Optional.empty();
            int[] wreck=tag.getIntArray("MarineWreckTops");
            if(role==Role.WRECK?(!tag.contains("MarineWreckTops",Tag.TAG_INT_ARRAY)||!wreckProfile(authored,top,wreck)):tag.contains("MarineWreckTops"))return Optional.empty();
            var full=facility?facilityExtent(role,pos,rotation,authored,a,b):extent(authored,top);
            if((facility?top!=full.maxY():!upperValid(role,authored,top))||!within(root,full)||!Arrays.equals(tag.getIntArray("BB"),new int[]{full.minX(),full.minY(),full.minZ(),full.maxX(),full.maxY(),full.maxZ()}))return Optional.empty();
            return Optional.of(new Stored(role,asset,pos,rotation,root.toLong(),top,authored,a,b,wreck.length==4?List.of(wreck[0],wreck[1],wreck[2],wreck[3]):List.of(),vent));
        }catch(RuntimeException malformed){return Optional.empty();}
    }
    public static boolean completeStoredAbyss(ChunkPos root,CompoundTag start){return OceanDistrictLayout.completeStored(root,start);}
    private static boolean palaceAnchor(ChunkPos root,BlockPos p){
        long dx=(long)p.getX()-root.getMiddleBlockX(),dz=(long)p.getZ()-root.getMiddleBlockZ();
        return Math.abs(dx)<=96&&Math.abs(dz)<=96&&dx%16==0&&dz%16==0&&(dx==0||dz==0||Math.abs(dx)==Math.abs(dz));
    }
    public static boolean completeStoredPalace(ChunkPos root,CompoundTag start){
        var children=start.getList("Children",Tag.TAG_COMPOUND);if(children.size()!=2||!"riftstrata:expansion_sunken_palace".equals(start.getString("id"))||!start.contains("ChunkX",Tag.TAG_INT)||!start.contains("ChunkZ",Tag.TAG_INT)||start.getInt("ChunkX")!=root.x||start.getInt("ChunkZ")!=root.z)return false;
        var x=decodeStored(root,children.getCompound(0));var y=decodeStored(root,children.getCompound(1));if(x.isEmpty()||y.isEmpty())return false;
        var a=x.get();var b=y.get();int front=a.asset().getPath().endsWith("_0")?5:13;
        return a.role()==Role.PALACE&&b.role()==Role.RETURN&&palaceAnchor(root,a.pos())&&a.rotation()==b.rotation()&&b.pos().equals(a.pos().offset(StructureTemplate.transform(new BlockPos(front-2,2,-9),Mirror.NONE,a.rotation(),BlockPos.ZERO)));
    }
    public static String facilityId(Role r){return switch(r){case SUPPLY->"riftstrata:facility/shallow_supply";case LIGHTHOUSE->"riftstrata:facility/coastal_lighthouse";case LIFT->"riftstrata:facility/water_lift_station";default->"";};}
    private static boolean facilityAnchor(Role role,ChunkPos root,BlockPos pos,Rotation rot){
        var middle=new BlockPos(root.getMiddleBlockX(),pos.getY(),root.getMiddleBlockZ());
        if(role==Role.LIGHTHOUSE)middle=middle.offset(StructureTemplate.transform(new BlockPos(2,0,4),Mirror.NONE,rot,BlockPos.ZERO));
        return pos.equals(middle);
    }
    public static boolean completeFacility(StructureStart start){
        if(start==null||!start.isValid()||start.getPieces().size()!=1||!(start.getPieces().get(0) instanceof MarineAdaptivePiece p)||!p.valid||!FacilityAccessPlan.facility(p.role)||p.rootKey!=start.getChunkPos().toLong()||!facilityAnchor(p.role,start.getChunkPos(),p.getPosition(),p.getRotation()))return false;
        return switch(p.role){case SUPPLY->start.getStructure().getClass()==dev.riftstrata.world.facilities.ShallowSupplyStructure.class;case LIGHTHOUSE->start.getStructure().getClass()==dev.riftstrata.world.facilities.CoastalLighthouseStructure.class;case LIFT->start.getStructure().getClass()==dev.riftstrata.world.facilities.WaterLiftStationStructure.class;default->false;};
    }
    public static boolean completeStoredFacility(ChunkPos root,CompoundTag start){
        if(!start.contains("ChunkX",Tag.TAG_INT)||!start.contains("ChunkZ",Tag.TAG_INT)||start.getInt("ChunkX")!=root.x||start.getInt("ChunkZ")!=root.z)return false;
        var children=start.getList("Children",Tag.TAG_COMPOUND);if(children.size()!=1)return false;
        var p=decodeStored(root,children.getCompound(0));return p.isPresent()&&FacilityAccessPlan.facility(p.get().role())&&facilityId(p.get().role()).equals(start.getString("id"))&&facilityAnchor(p.get().role(),root,p.get().pos(),p.get().rotation());
    }
    private static boolean wreckAnchor(ChunkPos root,BlockPos origin,Rotation rot){
        var center=origin.offset(StructureTemplate.transform(new BlockPos(43,0,16),Mirror.NONE,rot,BlockPos.ZERO));
        long dx=(long)center.getX()-root.getMiddleBlockX(),dz=(long)center.getZ()-root.getMiddleBlockZ();
        return Math.abs(dx)<=32&&Math.abs(dz)<=32&&dx%16==0&&dz%16==0&&(dx==0||dz==0||Math.abs(dx)==Math.abs(dz));
    }
    public static boolean completeWreck(StructureStart start){
        return start!=null&&start.isValid()&&start.getStructure().getClass()==LargeWreckStructure.class&&start.getPieces().size()==1&&start.getPieces().get(0) instanceof MarineAdaptivePiece p&&p.valid&&p.role==Role.WRECK&&p.rootKey==start.getChunkPos().toLong()&&wreckAnchor(start.getChunkPos(),p.getPosition(),p.getRotation());
    }
    public static boolean completeStoredWreck(ChunkPos root,CompoundTag start){
        if(!"riftstrata:abyss/large_wreck".equals(start.getString("id"))||!start.contains("ChunkX",Tag.TAG_INT)||!start.contains("ChunkZ",Tag.TAG_INT)||start.getInt("ChunkX")!=root.x||start.getInt("ChunkZ")!=root.z)return false;
        var children=start.getList("Children",Tag.TAG_COMPOUND);if(children.size()!=1)return false;
        var p=decodeStored(root,children.getCompound(0));return p.isPresent()&&p.get().role()==Role.WRECK&&wreckAnchor(root,p.get().pos(),p.get().rotation());
    }
    public static boolean completeAbyss(StructureStart start){return OceanDistrictLayout.complete(start);}
    public static boolean completePalace(StructureStart start){
        if(start==null||!start.isValid()||start.getStructure().getClass()!=dev.riftstrata.world.dungeon.SunkenPalaceStructure.class||start.getPieces().size()!=2||!(start.getPieces().get(0) instanceof MarineAdaptivePiece a)||!(start.getPieces().get(1) instanceof MarineAdaptivePiece b)||!a.valid||!b.valid||a.role!=Role.PALACE||b.role!=Role.RETURN||a.rootKey!=start.getChunkPos().toLong()||b.rootKey!=a.rootKey||a.getRotation()!=b.getRotation())return false;
        int front=a.asset.getPath().endsWith("_0")?5:13;
        return palaceAnchor(start.getChunkPos(),a.getPosition())&&b.getPosition().equals(a.local(front-2,2,-9));
    }
    public Role role(){return role;}
    public ResourceLocation asset(){return asset;}
    public long rootKey(){return rootKey;}
    public int upperTop(){return upperTop;}
    public boolean extendedVent(){return extendedVent;}
    public int accessA(){return accessA;}
    public int accessB(){return accessB;}
    public List<Integer> wreckTops(){return wreckAccess.length==4?List.of(wreckAccess[0],wreckAccess[1],wreckAccess[2],wreckAccess[3]):List.of();}
    public BoundingBox authoredBox(){return authored;}
    public boolean validMarine(){return valid;}

    private static boolean assetMatches(Role r,ResourceLocation a){
        if(r==null||a==null||!a.getNamespace().equals("riftstrata"))return false;
        String p=a.getPath();
        return switch(r){
            case ROOT->Set.of("abyss/trench_living_route","abyss/thermal_living_route","abyss/trench_living_wreck_pocket_route").contains(p);
            case BODY->p.matches("abyss/district/body_(archive|market|foundry|ossuary|relay)(_full)?");
            case SHAFT->p.equals("abyss/district/shaft_up")||p.equals("abyss/district/shaft_down");
            case GALLERY->p.equals("abyss/district/gallery")||p.matches("abyss/district/gallery_(18|24|26|32|35|56|58|62|64|74|80)");
            case TURN->p.matches("abyss/district/turn_(ws|wn|sw|se|es|en|ne|nw)(_full)?");
            case MARKER->p.equals("abyss/district/marker")||p.equals("abyss/district/marker_full");
            case PALACE->p.equals("ancient/expansion_sunken_palace_0")||p.equals("ancient/expansion_sunken_palace_1");
            case RETURN->p.equals("abyss/district/palace_return");
            case SUPPLY->p.equals("ancient/facility/shallow_supply");
            case LIGHTHOUSE->p.equals("facility/coastal_lighthouse_narrow");
            case LIFT->p.equals("ancient/facility/water_lift_station");
            case WRECK->p.equals("abyss/large_wreck_hull");
        };
    }
    private static int[] dimensions(Role r,ResourceLocation asset){String p=asset.getPath();return switch(r){
        case ROOT->new int[]{31,53,29};case BODY->p.endsWith("_full")?new int[]{31,27,31}:new int[]{25,27,25};case SHAFT->new int[]{5,27,5};
        case GALLERY->p.endsWith("gallery")?new int[]{5,5,25}:new int[]{7,7,Integer.parseInt(p.substring(p.lastIndexOf('_')+1))};case TURN->p.endsWith("_full")?new int[]{7,7,7}:new int[]{5,5,5};case MARKER->p.endsWith("_full")?new int[]{1,8,1}:new int[]{1,4,1};
        case PALACE->new int[]{19,12,23};case RETURN->new int[]{5,5,9};case SUPPLY->new int[]{11,9,11};case LIGHTHOUSE->new int[]{7,21,7};case LIFT->new int[]{20,13,22};case WRECK->new int[]{88,34,33};};}
    private static boolean sourceMatches(StructureTemplate t,Role r,ResourceLocation asset){var s=t.getSize();var d=dimensions(r,asset);return s.getX()==d[0]&&s.getY()==d[1]&&s.getZ()==d[2];}
    private static boolean equalsBox(BoundingBox a,BoundingBox b){return a.minX()==b.minX()&&a.minY()==b.minY()&&a.minZ()==b.minZ()&&a.maxX()==b.maxX()&&a.maxY()==b.maxY()&&a.maxZ()==b.maxZ();}
    private static BoundingBox extent(BoundingBox b,int top){return new BoundingBox(b.minX(),b.minY(),b.minZ(),b.maxX(),Math.max(b.maxY(),top),b.maxZ());}
    private static boolean within(ChunkPos root,BoundingBox b){return Math.abs((long)(b.minX()>>4)-root.x)<=8&&Math.abs((long)(b.maxX()>>4)-root.x)<=8&&Math.abs((long)(b.minZ()>>4)-root.z)<=8&&Math.abs((long)(b.maxZ()>>4)-root.z)<=8;}
    private static boolean upperValid(Role role,BoundingBox b,int top){return role==Role.ROOT?top>=b.minY()+48&&top<=b.minY()+383:role==Role.WRECK?top>=b.minY()+27&&top<=b.minY()+383:role==Role.RETURN?top>=b.maxY()&&top<=b.minY()+383:top==b.maxY();}
    private static boolean wreckProfile(BoundingBox authored,int top,int[] levels){
        if(levels.length!=4)return false;int max=Integer.MIN_VALUE;
        for(int y:levels){if(y<authored.minY()+27||y>authored.minY()+383)return false;max=Math.max(max,y);}return max==top;
    }
    private static BoundingBox facilityExtent(Role role,BlockPos pos,Rotation rotation,BoundingBox source,int a,int b){
        int minX=source.minX(),minY=source.minY(),minZ=source.minZ(),maxX=source.maxX(),maxY=source.maxY(),maxZ=source.maxZ();
        for(var local:FacilityAccessPlan.cells(role,a,b).keySet()){
            var p=pos.offset(StructureTemplate.transform(local,Mirror.NONE,rotation,BlockPos.ZERO));
            minX=Math.min(minX,p.getX());minY=Math.min(minY,p.getY());minZ=Math.min(minZ,p.getZ());maxX=Math.max(maxX,p.getX());maxY=Math.max(maxY,p.getY());maxZ=Math.max(maxZ,p.getZ());
        }
        return new BoundingBox(minX,minY,minZ,maxX,maxY,maxZ);
    }
    private static Optional<StructurePoolElement> element(Structure.GenerationContext c,ResourceLocation id){
        JsonObject j=new JsonObject();j.addProperty("element_type","minecraft:single_pool_element");j.addProperty("location",id.toString());
        j.addProperty("processors","minecraft:empty");j.addProperty("projection","rigid");
        return StructurePoolElement.CODEC.parse(RegistryOps.create(JsonOps.INSTANCE,c.registryAccess()),j).result();
    }
    public static Optional<MarineAdaptivePiece> create(Structure.GenerationContext c,Role role,ResourceLocation id,BlockPos pos,Rotation rot,int top){
        if(!assetMatches(role,id)||FacilityAccessPlan.facility(role)||role==Role.WRECK)return Optional.empty();
        var template=c.structureTemplateManager().get(id);var elem=element(c,id);
        if(template.isEmpty()||elem.isEmpty()||!sourceMatches(template.get(),role,id))return Optional.empty();
        var b=elem.get().getBoundingBox(c.structureTemplateManager(),pos,rot);
        if(role!=Role.ROOT&&role!=Role.RETURN&&role!=Role.WRECK)top=b.maxY();
        top=Math.max(top,role==Role.ROOT?b.minY()+48:role==Role.WRECK?b.minY()+27:b.maxY());var full=extent(b,top);
        if(!upperValid(role,b,top)||full.minY()<c.heightAccessor().getMinBuildHeight()+1||full.maxY()>=c.heightAccessor().getMaxBuildHeight()||!within(c.chunkPos(),full)||rows(template.get())==null)return Optional.empty();
        return Optional.of(new MarineAdaptivePiece(c.structureTemplateManager(),elem.get(),pos,rot,b,full,role,id,c.chunkPos().toLong(),top,0,0,new int[0]));
    }
    public static Optional<MarineAdaptivePiece> createFacility(Structure.GenerationContext c,Role role,ResourceLocation id,BlockPos pos,Rotation rot,int a,int b){
        if(!FacilityAccessPlan.facility(role)||!assetMatches(role,id))return Optional.empty();
        var t=c.structureTemplateManager().get(id);var e=element(c,id);if(t.isEmpty()||e.isEmpty()||!sourceMatches(t.get(),role,id)||rows(t.get())==null)return Optional.empty();
        var source=e.get().getBoundingBox(c.structureTemplateManager(),pos,rot);var full=facilityExtent(role,pos,rot,source,a,b);
        if(full.minY()<c.heightAccessor().getMinBuildHeight()+1||full.maxY()>=c.heightAccessor().getMaxBuildHeight()||!within(c.chunkPos(),full))return Optional.empty();
        return Optional.of(new MarineAdaptivePiece(c.structureTemplateManager(),e.get(),pos,rot,source,full,role,id,c.chunkPos().toLong(),full.maxY(),a,b,new int[0]));
    }
    public static Optional<MarineAdaptivePiece> createWreck(Structure.GenerationContext c,ResourceLocation id,BlockPos pos,Rotation rot,int[] levels){
        if(!assetMatches(Role.WRECK,id)||levels.length!=4)return Optional.empty();
        var t=c.structureTemplateManager().get(id);var e=element(c,id);if(t.isEmpty()||e.isEmpty()||!sourceMatches(t.get(),Role.WRECK,id)||rows(t.get())==null)return Optional.empty();
        var source=e.get().getBoundingBox(c.structureTemplateManager(),pos,rot);int top=Arrays.stream(levels).max().orElseThrow();var full=extent(source,top);
        if(!wreckProfile(source,top,levels)||full.minY()<c.heightAccessor().getMinBuildHeight()+1||full.maxY()>=c.heightAccessor().getMaxBuildHeight()||!within(c.chunkPos(),full))return Optional.empty();
        return Optional.of(new MarineAdaptivePiece(c.structureTemplateManager(),e.get(),pos,rot,source,full,Role.WRECK,id,c.chunkPos().toLong(),top,0,0,levels));
    }
    private MarineAdaptivePiece(StructureTemplateManager m,StructurePoolElement elem,BlockPos p,Rotation rot,BoundingBox b,BoundingBox full,Role r,ResourceLocation id,long root,int top,int a,int z,int[] wreck){
        super(m,elem,p,elem.getGroundLevelDelta(),rot,b);role=r;asset=id;rootKey=root;upperTop=top;accessA=a;accessB=z;wreckAccess=wreck.clone();authored=b;boundingBox=full;extendedVent=r==Role.ROOT&&top>b.minY()+48;valid=true;
    }
    private MarineAdaptivePiece(StructurePieceSerializationContext context,CompoundTag tag){
        super(context,tag);
        Role r=null;ResourceLocation id=null;try{r=Role.valueOf(tag.getString("MarineRole"));id=ResourceLocation.tryParse(tag.getString("MarineAsset"));}catch(RuntimeException ignored){}
        role=r;asset=id;rootKey=tag.getLong("MarineRoot");upperTop=tag.getInt("MarineUpper");accessA=tag.getInt("MarineAccessA");accessB=tag.getInt("MarineAccessB");wreckAccess=tag.getIntArray("MarineWreckTops");extendedVent=tag.contains("MarineVent",Tag.TAG_BYTE)&&tag.getByte("MarineVent")==1;
        authored=getElement().getBoundingBox(context.structureTemplateManager(),getPosition(),getRotation());
        BoundingBox b=extent(authored,upperTop);boolean profile=true;
        if(FacilityAccessPlan.facility(role)){profile=tag.contains("MarineAccessA",Tag.TAG_INT)&&tag.contains("MarineAccessB",Tag.TAG_INT);try{b=facilityExtent(role,getPosition(),getRotation(),authored,accessA,accessB);profile&=upperTop==b.maxY();}catch(RuntimeException malformed){profile=false;}}
        else profile=!tag.contains("MarineAccessA")&&!tag.contains("MarineAccessB");
        profile&=role==Role.WRECK?tag.contains("MarineWreckTops",Tag.TAG_INT_ARRAY)&&wreckProfile(authored,upperTop,wreckAccess):!tag.contains("MarineWreckTops");
        profile&=!tag.contains("MarineVent")||extendedVent&&role==Role.ROOT&&upperTop>authored.minY()+48;
        int[] stored=tag.getIntArray("BB");
        boolean shape=stored.length==6&&Arrays.equals(stored,new int[]{b.minX(),b.minY(),b.minZ(),b.maxX(),b.maxY(),b.maxZ()});
        boolean canonical=false;
        if(assetMatches(r,id)){
            var t=context.structureTemplateManager().get(id);
            var enc=StructurePoolElement.CODEC.encodeStart(RegistryOps.create(JsonOps.INSTANCE,context.registryAccess()),getElement()).result();
            canonical=t.isPresent()&&sourceMatches(t.get(),r,asset)&&enc.filter(v->v.isJsonObject()).map(v->{var j=v.getAsJsonObject();return text(j,"location").equals(asset.toString())&&text(j,"element_type").equals("minecraft:single_pool_element")&&text(j,"processors").equals("minecraft:empty")&&text(j,"projection").equals("rigid");}).orElse(false);
        }
        valid=tag.contains("MarineFormat",Tag.TAG_INT)&&tag.getInt("MarineFormat")==FORMAT&&tag.contains("MarineRoot",Tag.TAG_LONG)&&tag.contains("MarineUpper",Tag.TAG_INT)&&shape&&canonical&&profile&&(FacilityAccessPlan.facility(r)||upperValid(r,authored,upperTop))&&within(new ChunkPos(rootKey),b);
        if(valid)boundingBox=b;
    }
    private static String text(JsonObject j,String k){var v=j.get(k);return v!=null&&v.isJsonPrimitive()&&v.getAsJsonPrimitive().isString()?v.getAsString():"";}
    @Override protected void addAdditionalSaveData(StructurePieceSerializationContext c,CompoundTag tag){super.addAdditionalSaveData(c,tag);if(!valid)return;tag.putInt("MarineFormat",FORMAT);tag.putString("MarineRole",role.name());tag.putString("MarineAsset",asset.toString());tag.putLong("MarineRoot",rootKey);tag.putInt("MarineUpper",upperTop);if(extendedVent)tag.putByte("MarineVent",(byte)1);if(role==Role.WRECK)tag.putIntArray("MarineWreckTops",wreckAccess);if(FacilityAccessPlan.facility(role)){tag.putInt("MarineAccessA",accessA);tag.putInt("MarineAccessB",accessB);}}

    private static Rows rows(StructureTemplate t){
        synchronized(ROWS){
            var existing=ROWS.get(t);if(existing!=null)return existing;
            try{
                var n=t.save(new CompoundTag());if(n.contains("palettes")||!n.contains("palette",Tag.TAG_LIST))return null;
                var pn=n.getList("palette",Tag.TAG_COMPOUND);var bn=n.getList("blocks",Tag.TAG_COMPOUND);var size=t.getSize();
                if(pn.isEmpty()||pn.size()>4096||bn.size()>size.getX()*size.getY()*size.getZ()||size.getX()>128||size.getY()>64||size.getZ()>128)return null;
                BlockState[] palette=new BlockState[pn.size()];for(int i=0;i<pn.size();i++)palette[i]=NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(),pn.getCompound(i));
                int[] packed=new int[bn.size()];BitSet seen=new BitSet();Map<Integer,CompoundTag> be=new HashMap<>();
                for(int i=0;i<bn.size();i++){
                    var row=bn.getCompound(i);var p=row.getList("pos",Tag.TAG_INT);if(p.size()!=3||!row.contains("state",Tag.TAG_INT))return null;
                    int x=p.getInt(0),y=p.getInt(1),z=p.getInt(2),s=row.getInt("state");
                    if(x<0||x>=size.getX()||y<0||y>=size.getY()||z<0||z>=size.getZ()||s<0||s>=palette.length)return null;
                    int at=x|(z<<7)|(y<<14);if(seen.get(at))return null;seen.set(at);
                    if(row.contains("nbt",Tag.TAG_COMPOUND))be.put(i,row.getCompound("nbt"));packed[i]=at|(s<<20);
                }
                var parsed=new Rows(packed,palette,Map.copyOf(be));ROWS.put(t,parsed);return parsed;
            }catch(RuntimeException malformed){return null;}
        }
    }
    private BlockPos local(int x,int y,int z){return getPosition().offset(StructureTemplate.transform(new BlockPos(x,y,z),Mirror.NONE,getRotation(),BlockPos.ZERO));}
    private int rowX(int p){int x=p&127,z=(p>>>7)&127;return getPosition().getX()+switch(getRotation()){case NONE->x;case CLOCKWISE_90->-z;case CLOCKWISE_180->-x;case COUNTERCLOCKWISE_90->z;};}
    private int rowZ(int p){int x=p&127,z=(p>>>7)&127;return getPosition().getZ()+switch(getRotation()){case NONE->z;case CLOCKWISE_90->x;case CLOCKWISE_180->-z;case COUNTERCLOCKWISE_90->-x;};}
    private int rowY(int p){return getPosition().getY()+((p>>>14)&63);}
    private BlockPos rowPos(int p){return new BlockPos(rowX(p),rowY(p),rowZ(p));}

    private BlockState rowState(Rows r,int row){return r.palette()[r.packed()[row]>>>20].rotate(getRotation());}
    private static final int[][] ROOT_FEET={{3,28,8},{3,28,20},{7,24,8},{7,24,20},{11,20,8},{11,20,20},{15,16,8},{15,16,20},{19,12,8},{19,12,20},{23,8,8},{23,8,20},{27,4,14},{14,15,21},{16,15,21}};
    private List<Foot> feet(Rows r){
        var out=new ArrayList<Foot>();var fill=Blocks.DARK_PRISMARINE.defaultBlockState();
        if(role==Role.ROOT){fill=Blocks.COBBLED_DEEPSLATE.defaultBlockState();for(var f:ROOT_FEET)out.add(new Foot(local(f[0],f[1],f[2]),fill));return out;}
        if(role==Role.SHAFT)return out;
        if(role==Role.WRECK){fill=Blocks.COBBLED_DEEPSLATE.defaultBlockState();for(int x=8;x<=80;x+=8)out.add(new Foot(local(x,Math.max(0,Math.max(12-x,x-78)),16),fill));for(int x:new int[]{20,32,44,56,64})for(int z:new int[]{14,18})out.add(new Foot(local(x,0,z),fill));return out;}

        if(FacilityAccessPlan.facility(role)){
            fill=Blocks.DEEPSLATE_BRICKS.defaultBlockState();var lowest=new HashMap<Integer,Integer>();
            for(int i=0;i<r.packed().length;i++){int p=r.packed()[i],key=p&16383,y=(p>>>14)&63;var old=lowest.get(key);if(old==null||y<((r.packed()[old]>>>14)&63))lowest.put(key,i);}
            for(int row:lowest.values()){var state=rowState(r,row);var pos=rowPos(r.packed()[row]);if(!state.isAir()&&state.getFluidState().isEmpty()&&state.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE,pos))out.add(new Foot(pos,fill));}
            for(var p:FacilityAccessPlan.feet(role,accessA,accessB))out.add(new Foot(local(p.getX(),p.getY(),p.getZ()),fill));
            return out;
        } // authored court y10 ring and center are solid, never fill the shaft's route.
        for(int i=0;i<r.packed().length;i++)if(((r.packed()[i]>>>14)&63)==0){var s=rowState(r,i);if(!s.isAir()&&s.getFluidState().isEmpty())out.add(new Foot(rowPos(r.packed()[i]),fill));}
        return out;
    }
    private Map<BlockPos,BlockState> extra(Rows rows){
        Map<BlockPos,BlockState> out=new LinkedHashMap<>();var water=Blocks.WATER.defaultBlockState();var stone=Blocks.PRISMARINE_BRICKS.defaultBlockState();
        if(role==Role.ROOT){ // original lift reaches local y48. Additional owned ascent is only this exact wet shaft.
            for(int y=49;y<=upperTop-getPosition().getY();y++)for(int x=3;x<=5;x++)for(int z=7;z<=9;z++)out.put(local(x,y,z),water);
        }else if(role==Role.RETURN){
            for(int y=5;y<=upperTop-getPosition().getY();y++)for(int x=0;x<5;x++)for(int z=0;z<=2;z++){
                var s=x==0||x==4||(z==0||z==2)&&y<upperTop-getPosition().getY()-1?stone:water;
                if(z==1&&(x==1||x==3))s=Blocks.BUBBLE_COLUMN.defaultBlockState().setValue(BubbleColumnBlock.DRAG_DOWN,x==1);
                out.put(local(x,y,z),s);
            }
        }else if(role==Role.WRECK){
            for(int i=0;i<2;i++){
                int cx=i==0?36:69,top=wreckAccess[i]-getPosition().getY();
                for(int y=28;y<=top;y++)for(int x=cx-1;x<=cx+3;x++)for(int z=14;z<=18;z++){
                    boolean rim=x==cx-1||x==cx+3||z==14||z==18;out.put(local(x,y,z),rim&&y<top-1?Blocks.GLASS.defaultBlockState():water);
                }
            }
            for(int y=28;y<=wreckAccess[2]-getPosition().getY();y++)for(int x=37;x<=39;x++)for(int z=31;z<=32;z++)out.put(local(x,y,z),water);
            for(int y=28;y<=wreckAccess[3]-getPosition().getY();y++)for(int x=76;x<=77;x++)for(int z=3;z<=5;z++)out.put(local(x,y,z),water);
        }else if(FacilityAccessPlan.facility(role)){
            for(var e:FacilityAccessPlan.cells(role,accessA,accessB).entrySet()){
                var p=e.getKey();out.put(local(p.getX(),p.getY(),p.getZ()),e.getValue().rotate(getRotation()));
            }
            if(role==Role.LIGHTHOUSE){
                var occupied=new BitSet();for(int p:rows.packed())occupied.set(p&1048575);
                for(int y=1;y<=17;y++)for(int x=0;x<7;x++)for(int z=0;z<7;z++){
                    boolean core=y<=13&&x>=2&&x<=4&&z>=2&&z<=4||y>=15&&x>=1&&x<=5&&z>=1&&z<=5;
                    boolean door=y<=3&&((x>=2&&x<=3&&(z<=2||z>=4))||(z>=2&&z<=3&&(x<=2||x>=4)));
                    if((core||door)&&!occupied.get(x|(z<<7)|(y<<14)))out.put(local(x,y,z),Blocks.AIR.defaultBlockState());
                }
            }
        }
        return out;
    }
    private static boolean inXZ(BoundingBox b,BlockPos p){return p.getX()>=b.minX()&&p.getX()<=b.maxX()&&p.getZ()>=b.minZ()&&p.getZ()<=b.maxZ();}
    private static boolean inChunk(ChunkPos q,BlockPos p){return (p.getX()>>4)==q.x&&(p.getZ()>>4)==q.z;}
    private static boolean protectedAt(List<BoundingBox> boxes,BlockPos p){for(var b:boxes)if(b.isInside(p))return true;return false;}
    private static final Set<String> NATIVE_PATHS=Set.of("gravel","clay","sandstone","red_sandstone","calcite","smooth_basalt","basalt","magma_block","obsidian","dripstone_block","pointed_dripstone","glow_lichen","sculk","infested_stone","infested_deepslate","seagrass","tall_seagrass","kelp","kelp_plant","ice","packed_ice","blue_ice","snow","snow_block","grass","tall_grass","fern","large_fern","dead_bush","sugar_cane","moss_block","moss_carpet","mud","sand","red_sand","brown_mushroom","red_mushroom","oak_log","spruce_log","birch_log","jungle_log","acacia_log","dark_oak_log","mangrove_log","mangrove_roots","muddy_mangrove_roots","cherry_log","vine","sea_pickle","tube_coral","brain_coral","bubble_coral","fire_coral","horn_coral","tube_coral_block","brain_coral_block","bubble_coral_block","fire_coral_block","horn_coral_block","dead_tube_coral","dead_brain_coral","dead_bubble_coral","dead_fire_coral","dead_horn_coral","dead_tube_coral_block","dead_brain_coral_block","dead_bubble_coral_block","dead_fire_coral_block","dead_horn_coral_block","tube_coral_fan","brain_coral_fan","bubble_coral_fan","fire_coral_fan","horn_coral_fan","dead_tube_coral_fan","dead_brain_coral_fan","dead_bubble_coral_fan","dead_fire_coral_fan","dead_horn_coral_fan","tube_coral_wall_fan","brain_coral_wall_fan","bubble_coral_wall_fan","fire_coral_wall_fan","horn_coral_wall_fan","dead_tube_coral_wall_fan","dead_brain_coral_wall_fan","dead_bubble_coral_wall_fan","dead_fire_coral_wall_fan","dead_horn_coral_wall_fan");
    static boolean nativeTerrain(BlockState s){
        if(s.isAir()||s.is(Blocks.WATER)||s.is(Blocks.LAVA)||s.is(Blocks.BUBBLE_COLUMN))return true;
        if(s.hasBlockEntity()||s.is(Blocks.BEDROCK))return false;
        var id=BuiltInRegistries.BLOCK.getKey(s.getBlock());if(!id.getNamespace().equals("minecraft"))return false;
        return s.is(BlockTags.BASE_STONE_OVERWORLD)||s.is(BlockTags.DIRT)||s.is(BlockTags.SAND)||s.is(BlockTags.TERRACOTTA)||s.is(BlockTags.LEAVES)
            ||s.is(BlockTags.COAL_ORES)||s.is(BlockTags.IRON_ORES)||s.is(BlockTags.COPPER_ORES)||s.is(BlockTags.GOLD_ORES)||s.is(BlockTags.REDSTONE_ORES)||s.is(BlockTags.LAPIS_ORES)||s.is(BlockTags.DIAMOND_ORES)||s.is(BlockTags.EMERALD_ORES)
            ||NATIVE_PATHS.contains(id.getPath());
    }
    static boolean nativeBed(BlockState s,BlockPos p){return (nativeTerrain(s)||s.is(Blocks.BEDROCK))&&!s.isAir()&&s.getFluidState().isEmpty()&&!(s.getBlock() instanceof FallingBlock)&&s.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE,p)&&s.isFaceSturdy(EmptyBlockGetter.INSTANCE,p,Direction.UP);}
    public static boolean wetEquivalent(BlockState wanted,BlockState actual){return wanted.is(Blocks.WATER)&&actual.getFluidState().is(FluidTags.WATER)&&actual.getFluidState().isSource()&&(actual.is(Blocks.WATER)||actual.is(Blocks.BUBBLE_COLUMN)||actual.is(Blocks.SEAGRASS)||actual.is(Blocks.TALL_SEAGRASS)||actual.is(Blocks.KELP)||actual.is(Blocks.KELP_PLANT));}

    /** Actual stock relation: no noise-height terrain veto, only real conflicting authored or necessary foundation cells. */
    public NativeStructureProtection.Verdict relation(Structure.GenerationContext c,BoundingBox foreign){
        if(foreign.minY()>getBoundingBox().maxY()||!inXZOverlap(getBoundingBox(),foreign))return NativeStructureProtection.Verdict.CLEAR;
        var template=c.structureTemplateManager().get(asset);var r=template.isPresent()?rows(template.get()):null;if(r==null)return NativeStructureProtection.Verdict.UNKNOWN;
        for(int p:r.packed()){int x=rowX(p),y=rowY(p),z=rowZ(p);if(x>=foreign.minX()&&x<=foreign.maxX()&&y>=foreign.minY()&&y<=foreign.maxY()&&z>=foreign.minZ()&&z<=foreign.maxZ())return NativeStructureProtection.Verdict.CONFLICT;}
        for(var p:extra(r).keySet())if(foreign.isInside(p))return NativeStructureProtection.Verdict.CONFLICT;
        for(var f:feet(r)){
            BlockPos p=f.floor();if(!inXZ(foreign,p)||foreign.minY()>=p.getY())continue;
            var col=c.chunkGenerator().getBaseColumn(p.getX(),p.getZ(),c.heightAccessor(),c.randomState());
            for(int y=p.getY()-1;y>=c.heightAccessor().getMinBuildHeight();y--){
                var q=new BlockPos(p.getX(),y,p.getZ());var state=col.getBlock(y);
                // The actual local writer refuses a protected contact even when it is the
                // first stable native bed; detached admission must make the same decision.
                if(foreign.isInside(q))return NativeStructureProtection.Verdict.CONFLICT;
                if(nativeBed(state,q))break;
            }
        }
        return NativeStructureProtection.Verdict.CLEAR;
    }
    private static boolean inXZOverlap(BoundingBox a,BoundingBox b){return a.minX()<=b.maxX()&&a.maxX()>=b.minX()&&a.minZ()<=b.maxZ()&&a.maxZ()>=b.minZ();}
    private Structure nativeOwner(WorldGenRegion region){
        return region.registryAccess().registryOrThrow(Registries.STRUCTURE).get(new ResourceLocation(role==Role.WRECK?"riftstrata:abyss/large_wreck":FacilityAccessPlan.facility(role)?facilityId(role):role==Role.PALACE||role==Role.RETURN?"riftstrata:expansion_sunken_palace":"riftstrata:abyss_trench"));
    }
    private List<BoundingBox> foreign(WorldGenRegion region,ProtoChunk proto,ChunkPos local){
        var own=nativeOwner(region);
        if(own==null)return null;var refs=proto.getReferencesForStructure(own);if(!refs.contains(rootKey)&&local.toLong()!=rootKey)return null;
        int rootX=ChunkPos.getX(rootKey),rootZ=ChunkPos.getZ(rootKey);if(!region.hasChunk(rootX,rootZ))return null;
        var sourceRoot=region.getChunk(rootX,rootZ,ChunkStatus.STRUCTURE_STARTS,false);if(sourceRoot==null)return null;
        var ownStart=sourceRoot.getStartForStructure(own);
        if(role==Role.WRECK?!completeWreck(ownStart):FacilityAccessPlan.facility(role)?!completeFacility(ownStart):role==Role.PALACE||role==Role.RETURN?!completePalace(ownStart):!completeAbyss(ownStart))return null;
        if(ownStart.getPieces().stream().noneMatch(part->part instanceof MarineAdaptivePiece p&&p.validMarine()&&p.role()==role&&p.asset().equals(asset)&&p.getPosition().equals(getPosition())&&p.getRotation()==getRotation()&&p.upperTop()==upperTop&&p.accessA()==accessA&&p.accessB()==accessB&&p.extendedVent()==extendedVent&&Arrays.equals(p.wreckAccess,wreckAccess)))return null;
        var all=new ArrayList<BoundingBox>();int visited=0;
        for(var e:proto.getAllReferences().entrySet())for(long key:e.getValue()){
            if(e.getKey()==own&&key==rootKey)continue;if(++visited>96)return null;
            int x=ChunkPos.getX(key),z=ChunkPos.getZ(key);if(!region.hasChunk(x,z))return null;
            var supplied=region.getChunk(x,z,ChunkStatus.STRUCTURE_STARTS,false);if(supplied==null)return null;
            var st=supplied.getStartForStructure(e.getKey());if(st==null||!st.isValid()||st.getChunkPos().toLong()!=key)return null;
            for(var part:st.getPieces()){if(all.size()>=2048)return null;all.add(part.getBoundingBox());}
        }
        for(var e:proto.getAllStarts().entrySet())if(e.getValue().isValid()&&!(e.getKey()==own&&local.toLong()==rootKey))for(var part:e.getValue().getPieces()){if(all.size()>=2048)return null;all.add(part.getBoundingBox());}
        return all;
    }
    private static boolean beMatches(WorldGenRegion region,Cell cell){
        if(cell.nbt()==null)return true;
        var be=region.getBlockEntity(cell.pos());if(be==null)return false;
        var real=be.saveWithFullMetadata();var source=cell.nbt();
        if(source.contains("id",Tag.TAG_STRING)&&!source.getString("id").equals(real.getString("id")))return false;
        if(source.contains("LootTable",Tag.TAG_STRING)&&!source.getString("LootTable").equals(real.getString("LootTable")))return false;
        if(source.contains("Items",Tag.TAG_LIST)&&!source.getList("Items",Tag.TAG_COMPOUND).equals(real.getList("Items",Tag.TAG_COMPOUND)))return false;
        for(String side:List.of("front_text","back_text"))if(source.contains(side,Tag.TAG_COMPOUND)){
            var a=source.getCompound(side);var b=real.getCompound(side);
            if(!a.getString("color").equals(b.getString("color"))||a.getBoolean("has_glowing_text")!=b.getBoolean("has_glowing_text"))return false;
            var aa=a.getList("messages",Tag.TAG_STRING);var bb=b.getList("messages",Tag.TAG_STRING);if(aa.size()!=4||bb.size()!=4)return false;
            for(int i=0;i<4;i++){var x=net.minecraft.network.chat.Component.Serializer.fromJson(aa.getString(i));var y=net.minecraft.network.chat.Component.Serializer.fromJson(bb.getString(i));if(x==null||!x.equals(y))return false;}
        }
        return !source.contains("is_waxed")||source.getBoolean("is_waxed")==real.getBoolean("is_waxed");
    }
    /** New roots only: the historical water lip remains in its original template. The
     * exact extended central column needs breathing from the original soul sand to the
     * actual local surface. Validate original readback/ownership before this local transaction;
     * old tags have no MarineVent and never execute it. */
    private boolean establishExtendedVent(WorldGenRegion region,ProtoChunk proto,BoundingBox writable,List<BoundingBox> protection,Map<BlockPos,BlockState> expected){
        if(!extendedVent)return true;
        var base=local(4,36,8);if(!inChunk(proto.getPos(),base))return true;
        if(role!=Role.ROOT||upperTop<=getPosition().getY()+48||upperTop-getPosition().getY()>383)return false;
        var up=Blocks.BUBBLE_COLUMN.defaultBlockState().setValue(BubbleColumnBlock.DRAG_DOWN,false);
        var water=Blocks.WATER.defaultBlockState();var soul=Blocks.SOUL_SAND.defaultBlockState();
        if(!soul.equals(expected.get(base))||!soul.equals(proto.getBlockState(base))||!writable.isInside(base)||protectedAt(protection,base)||proto.getBlockEntity(base)!=null)return false;
        for(int y=37;y<=upperTop-getPosition().getY();y++){
            var q=local(4,y,8);var actual=proto.getBlockState(q);var wanted=expected.get(q);
            if(!writable.isInside(q)||protectedAt(protection,q)||proto.getBlockEntity(q)!=null||actual.hasBlockEntity())return false;
            if(y<48){if(!up.equals(wanted)||!up.equals(actual))return false;}
            else if(!water.equals(wanted)||!water.equals(actual)&&!up.equals(actual))return false;
        }
        var changed=new ArrayList<BlockPos>();
        try{for(int y=48;y<=upperTop-getPosition().getY();y++){
            var q=local(4,y,8);if(up.equals(proto.getBlockState(q)))continue;
            if(!water.equals(proto.getBlockState(q))){rollbackVent(region,proto,changed,up,water);return false;}
            changed.add(q); // include the attempted cell even if the native setter throws after mutation
            if(!region.setBlock(q,up,2)||!up.equals(proto.getBlockState(q))){rollbackVent(region,proto,changed,up,water);return false;}
        }}catch(RuntimeException unavailable){LOG.warn("RIFTSTRATA_MARINE_HOLD vent mutation tile={}",proto.getPos(),unavailable);rollbackVent(region,proto,changed,up,water);return false;}
        for(int y=37;y<=upperTop-getPosition().getY();y++)if(!up.equals(proto.getBlockState(local(4,y,8)))){rollbackVent(region,proto,changed,up,water);return false;}
        // Only now publish the actual continuous chain for the existing late source mask.
        for(int y=48;y<=upperTop-getPosition().getY();y++)expected.put(local(4,y,8),up);
        return true;
    }
    private static void rollbackVent(WorldGenRegion region,ProtoChunk proto,List<BlockPos> changed,BlockState up,BlockState water){
        for(int i=changed.size()-1;i>=0;i--){var q=changed.get(i);
            try{if(up.equals(proto.getBlockState(q))&&(!region.setBlock(q,water,2)||!water.equals(proto.getBlockState(q))))LOG.warn("RIFTSTRATA_MARINE_HOLD vent rollback tile={} pos={}",proto.getPos(),q);}
            catch(RuntimeException unavailable){LOG.warn("RIFTSTRATA_MARINE_HOLD vent rollback exception tile={} pos={}",proto.getPos(),q,unavailable);}
        }
    }
    private void hold(ChunkPos chunk,String why,BlockPos pos){LOG.warn("RIFTSTRATA_MARINE_HOLD root={} tile={} role={} asset={} reason={} pos={}",new ChunkPos(rootKey),chunk,role,asset,why,pos);}
    /** Failure-only local detail. Never change protection or deserialize a
     * third-party block entity; native reference chunks are already supplied. */
    private void logProtectedAuthored(WorldGenRegion region,ProtoChunk proto,BoundingBox writable,List<BoundingBox> protection,BlockPos p,BlockState old,BlockState wanted){
        try{
            var pending=proto.getBlockEntityNbt(p);var live=proto.getBlockEntities().get(p);
            var reg=region.registryAccess().registryOrThrow(Registries.STRUCTURE);
            var own=reg.get(new ResourceLocation(role==Role.WRECK?"riftstrata:abyss/large_wreck":FacilityAccessPlan.facility(role)?facilityId(role):role==Role.PALACE||role==Role.RETURN?"riftstrata:expansion_sunken_palace":"riftstrata:abyss_trench"));
            var matching=protection.stream().filter(b->b.isInside(p)).toList();
            var owners=new ArrayList<String>();int visited=0,seen=0;
            if(!matching.isEmpty())for(var e:proto.getAllReferences().entrySet()){
                for(long k:e.getValue()){
                    if(e.getKey()==own&&k==rootKey)continue;
                    if(++visited>96)break;
                    int x=ChunkPos.getX(k),z=ChunkPos.getZ(k);if(!region.hasChunk(x,z))continue;
                    var supplied=region.getChunk(x,z,ChunkStatus.STRUCTURE_STARTS,false);if(supplied==null)continue;
                    var st=supplied.getStartForStructure(e.getKey());if(st==null||!st.isValid())continue;
                    for(var piece:st.getPieces()){
                        if(++seen>2048)break;
                        var b=piece.getBoundingBox();if(b.isInside(p)&&matching.stream().anyMatch(m->sameBox(m,b))&&owners.size()<8)
                            owners.add(reg.getKey(e.getKey())+"@"+new ChunkPos(k)+" "+b);
                    }
                }
                if(visited>96||seen>2048)break;
            }
            if(!matching.isEmpty())for(var e:proto.getAllStarts().entrySet()){
                if(!e.getValue().isValid()||e.getKey()==own&&proto.getPos().toLong()==rootKey)continue;for(var piece:e.getValue().getPieces()){
                    if(++seen>2048)break;
                    var b=piece.getBoundingBox();if(b.isInside(p)&&matching.stream().anyMatch(m->sameBox(m,b))&&owners.size()<8)
                        owners.add(reg.getKey(e.getKey())+"@"+proto.getPos()+" "+b);
                }if(seen>2048)break;
            }
            LOG.warn("RIFTSTRATA_MARINE_PROTECTED_AUTHORED_DETAIL root={} tile={} role={} asset={} origin={} rotation={} pos={} expected={} actual={} writable={} oldHasBE={} pendingBE={} pendingId={} liveBE={} liveId={} nativeTerrain={} foreignCount={} foreignBoxes={} foreignOwners={} status={} upgrading={} oldNoise={}",
                new ChunkPos(rootKey),proto.getPos(),role,asset,getPosition(),getRotation(),p,wanted,old,writable.isInside(p),
                old.hasBlockEntity(),pending!=null,pending==null?"none":pending.getString("id"),live!=null,
                live==null?"none":BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(live.getType()),nativeTerrain(old),matching.size(),
                matching.stream().limit(8).toList(),owners,proto.getStatus(),proto.isUpgrading(),proto.isOldNoiseGeneration());
        }catch(RuntimeException unavailable){LOG.warn("RIFTSTRATA_MARINE_PROTECTED_AUTHORED_DETAIL_UNAVAILABLE root={} tile={} pos={} reason={}",new ChunkPos(rootKey),proto.getPos(),p,unavailable.getClass().getSimpleName());}
    }
    private static boolean sameBox(BoundingBox a,BoundingBox b){
        return a.minX()==b.minX()&&a.minY()==b.minY()&&a.minZ()==b.minZ()&&a.maxX()==b.maxX()&&a.maxY()==b.maxY()&&a.maxZ()==b.maxZ();
    }
    @Override public void postProcess(WorldGenLevel level,StructureManager structures,ChunkGenerator generator,RandomSource random,BoundingBox writable,ChunkPos chunk,BlockPos start){
        if(!valid||!(level instanceof WorldGenRegion region)||!chunk.equals(region.getCenter()))return;
        var supplied=region.getChunk(chunk.x,chunk.z,ChunkStatus.CARVERS,false);
        if(supplied==null||supplied.getClass()!=ProtoChunk.class||supplied.isUpgrading()||supplied.isOldNoiseGeneration()||supplied.getStatus().isOrAfter(ChunkStatus.FULL))return;
        var proto=(ProtoChunk)supplied;var source=region.getLevel().getStructureManager().get(asset);var r=source.isPresent()?rows(source.get()):null;
        if(r==null){hold(chunk,"asset",getPosition());return;}
        var protection=foreign(region,proto,chunk);if(protection==null){hold(chunk,"reference",getPosition());return;}
        Map<BlockPos,BlockState> prep=new LinkedHashMap<>();Map<BlockPos,BlockState> expected=new LinkedHashMap<>();List<Cell> body=new ArrayList<>();
        for(int i=0;i<r.packed().length;i++){
            int row=r.packed()[i],x=rowX(row),z=rowZ(row);if((x>>4)!=chunk.x||(z>>4)!=chunk.z)continue;
            var p=new BlockPos(x,rowY(row),z);
            var s=rowState(r,i);body.add(new Cell(p,s,r.blockEntities().get(i)));expected.put(p,s);
        }
        for(var e:extra(r).entrySet())if(inChunk(chunk,e.getKey())){if(expected.putIfAbsent(e.getKey(),e.getValue())!=null){hold(chunk,"extra overlap",e.getKey());return;}prep.put(e.getKey(),e.getValue());}
        if(expected.isEmpty()){MarinePlacementWitness.note(region,proto,this);return;}
        int copper=0,geode=0;
        for(var e:expected.entrySet()){
            var p=e.getKey();var old=proto.getBlockState(p);
            boolean owned=writable.isInside(p)&&!protectedAt(protection,p)&&!old.hasBlockEntity()&&proto.getBlockEntity(p)==null;
            boolean ordinary=old.equals(e.getValue())||nativeTerrain(old);
            // At this point prep contains only the extra routes, not raw
            // authored rows nor future foundations. Never apply the narrow
            // mineral exception to those extra/footing cells.
            boolean geology=owned&&!ordinary&&!prep.containsKey(p)&&MarineFreshGeology.initial(region,proto,generator,p,old);
            if(!owned||!ordinary&&!geology){logProtectedAuthored(region,proto,writable,protection,p,old,e.getValue());hold(chunk,"protected authored cell",p);return;}
            if(geology){if(old.is(Blocks.RAW_COPPER_BLOCK))copper++;else geode++;}
        }
        int supports=0;
        // Initial exact floor/contact provenance is scoped to the City roster.
        boolean city=role==Role.ROOT||role==Role.BODY||role==Role.GALLERY||role==Role.TURN||role==Role.MARKER||role==Role.SHAFT;
        var contacts=new ArrayList<MarineFreshFooting.Anchor>();
        for(var f:feet(r)){
            var floor=f.floor();if(!inChunk(chunk,floor))continue;
            boolean rooted=false;int contact=0;BlockState originalBed=null;var run=new ArrayList<BlockPos>();
            for(int y=floor.getY()-1;y>=region.getMinBuildHeight();y--){
                var p=new BlockPos(floor.getX(),y,floor.getZ());var old=proto.getBlockState(p);
                if(protectedAt(protection,p)||old.hasBlockEntity()||proto.getBlockEntity(p)!=null){hold(chunk,"protected foundation",p);return;}
                if(nativeBed(old,p)){rooted=true;contact=y;originalBed=old;break;}
                if(!writable.isInside(p)||!nativeTerrain(old)||expected.containsKey(p)){hold(chunk,"foundation ownership",p);return;}
                run.add(p);
            }
            if(!rooted){hold(chunk,"no native bed",floor);return;}
            if(city){var authoredFloor=expected.get(floor);if(authoredFloor==null||authoredFloor.isAir()||!authoredFloor.getFluidState().isEmpty()){hold(chunk,"unproved footing floor",floor);return;}contacts.add(new MarineFreshFooting.Anchor(floor,contact,authoredFloor,originalBed,f.fill()));}
            for(int i=run.size()-1;i>=0;i--){var p=run.get(i);prep.put(p,f.fill());expected.put(p,f.fill());supports++;}
        }
        // Complete preflight before first mutation; masonry/foundations before water/air.
        for(var e:prep.entrySet())if(e.getValue().getFluidState().isEmpty()&&!e.getValue().isAir())region.setBlock(e.getKey(),e.getValue(),2);
        for(var e:prep.entrySet())if(!e.getValue().getFluidState().isEmpty()||e.getValue().isAir())region.setBlock(e.getKey(),e.getValue(),2);
        // Native template places exact source BEs/entities only inside supplied writable area; no cross-edge shape writes.
        if(!body.isEmpty()){
            var settings=new StructurePlaceSettings().setRotation(getRotation()).setMirror(Mirror.NONE).setBoundingBox(writable).setKnownShape(true).setKeepLiquids(false).setFinalizeEntities(true);
            if(role==Role.WRECK&&(region.getLevel().getDifficulty()==net.minecraft.world.Difficulty.PEACEFUL||!region.getLevel().getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING)))settings.setIgnoreEntities(true);
            if(!source.get().placeInWorld(region,getPosition(),getPosition(),settings,random,2)){hold(chunk,"native template",getPosition());return;}
        }
        try{
            for(var e:expected.entrySet()){var s=proto.getBlockState(e.getKey());if(!s.equals(e.getValue())&&!wetEquivalent(e.getValue(),s)){hold(chunk,"initial readback",e.getKey());return;}}
            for(var f:feet(r))if(inChunk(chunk,f.floor())){boolean rooted=false;for(int y=f.floor().getY()-1;y>=region.getMinBuildHeight();y--){var p=new BlockPos(f.floor().getX(),y,f.floor().getZ());var state=proto.getBlockState(p);if(nativeBed(state,p)){rooted=true;break;}if(!state.equals(f.fill()))break;}if(!rooted){hold(chunk,"support readback",f.floor());return;}}
            for(var c:body)if(!beMatches(region,c)){hold(chunk,"block entity readback",c.pos());return;}
            if(!establishExtendedVent(region,proto,writable,protection,expected)){hold(chunk,"extended vent source readback",getPosition());return;}
        }catch(RuntimeException invalid){hold(chunk,"source readback",getPosition());return;}
        if(role==Role.BODY&&!AbyssDistrictResidents.populate(region,proto,new ChunkPos(rootKey),asset,getPosition(),getRotation())){hold(chunk,"district residents",getPosition());return;}
        if(role==Role.WRECK&&!LargeWreckResident.populate(region,proto,new ChunkPos(rootKey),asset,getPosition(),getRotation())){hold(chunk,"wreck resident",getPosition());return;}
        if(!MarineFreshSettlement.capture(region,proto,nativeOwner(region),rootKey,expected,body.stream().map(Cell::pos).toList(),city,contacts)){hold(chunk,"late source mask",getPosition());return;}
        MarinePlacementWitness.note(region,proto,this);
        if(copper>0||geode>0)LOG.info("RIFTSTRATA_MARINE_NATIVE_GEOLOGY root={} tile={} phase=initial rawCopper={} geode={}",new ChunkPos(rootKey),chunk,copper,geode);
        LOG.info("RIFTSTRATA_MARINE_NATIVE root={} tile={} role={} asset={} authored={} supports={} expected={}",new ChunkPos(rootKey),chunk,role,asset,body.size(),supports,expected.size());
    }
}
