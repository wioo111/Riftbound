package dev.riftstrata.world.reshape;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/** Actual fixed Far Rift realm satellite and bridge source contracts.
 * Exact offsets from the preserved central district; no root/terrain search. */
public record FloatingDistrictWing(String asset,BlockPos offset,Vec3i size){
    public FloatingDistrictWing{offset=offset.immutable();}
    private static final List<FloatingDistrictWing> SOURCES=List.of(
        new FloatingDistrictWing("riftstrata:far_rift/realm/north_harbor",new BlockPos(7,3,-60),new Vec3i(49,21,40)),
        new FloatingDistrictWing("riftstrata:far_rift/realm/northeast_observatory",new BlockPos(72,5,-60),new Vec3i(53,32,51)),
        new FloatingDistrictWing("riftstrata:far_rift/realm/east_broken_court",new BlockPos(72,4,18),new Vec3i(53,24,51)),
        new FloatingDistrictWing("riftstrata:far_rift/realm/southeast_foundry",new BlockPos(71,1,83),new Vec3i(54,20,41)),
        new FloatingDistrictWing("riftstrata:far_rift/realm/south_waypoint",new BlockPos(3,3,85),new Vec3i(54,18,40)),
        new FloatingDistrictWing("riftstrata:far_rift/realm/southwest_refuge",new BlockPos(-60,1,83),new Vec3i(48,16,41)),
        new FloatingDistrictWing("riftstrata:far_rift/realm/west_crystal_garden",new BlockPos(-60,4,18),new Vec3i(48,22,48)),
        new FloatingDistrictWing("riftstrata:far_rift/realm/northwest_watch",new BlockPos(-60,5,-59),new Vec3i(48,28,48)),
        new FloatingDistrictWing("riftstrata:far_rift/realm/central_north",new BlockPos(28,11,-20),new Vec3i(7,5,20)),
        new FloatingDistrictWing("riftstrata:far_rift/realm/harbor_observatory",new BlockPos(56,11,-37),new Vec3i(16,10,5)),
        new FloatingDistrictWing("riftstrata:far_rift/realm/observatory_court",new BlockPos(93,13,-9),new Vec3i(7,8,27)),
        new FloatingDistrictWing("riftstrata:far_rift/realm/court_foundry",new BlockPos(94,7,69),new Vec3i(5,11,14)),
        new FloatingDistrictWing("riftstrata:far_rift/realm/foundry_waypoint",new BlockPos(57,7,100),new Vec3i(14,9,5)),
        new FloatingDistrictWing("riftstrata:far_rift/realm/central_south",new BlockPos(28,11,65),new Vec3i(7,5,20)),
        new FloatingDistrictWing("riftstrata:far_rift/realm/waypoint_refuge",new BlockPos(-13,7,100),new Vec3i(16,9,5)),
        new FloatingDistrictWing("riftstrata:far_rift/realm/refuge_garden",new BlockPos(-37,7,66),new Vec3i(5,13,17)),
        new FloatingDistrictWing("riftstrata:far_rift/realm/garden_watch",new BlockPos(-38,15,-11),new Vec3i(7,5,29)),
        new FloatingDistrictWing("riftstrata:far_rift/realm/watch_harbor",new BlockPos(-12,11,-42),new Vec3i(19,9,5)));
    private static final Map<BlockPos,String> RESIDENTS=Map.ofEntries(
        Map.entry(new BlockPos(27,13,-35),"riftstrata:rift_hound"),
        Map.entry(new BlockPos(38,13,-43),"riftstrata:lost_sentinel"),
        Map.entry(new BlockPos(84,18,-31),"riftstrata:lost_sentinel"),
        Map.entry(new BlockPos(113,18,-35),"riftstrata:rift_hound"),
        Map.entry(new BlockPos(98,15,34),"riftstrata:court_guard"),
        Map.entry(new BlockPos(109,15,50),"riftstrata:lost_sentinel"),
        Map.entry(new BlockPos(92,9,108),"riftstrata:rift_hound"),
        Map.entry(new BlockPos(106,9,105),"riftstrata:lost_sentinel"),
        Map.entry(new BlockPos(25,13,110),"riftstrata:rift_hound"),
        Map.entry(new BlockPos(-34,9,99),"riftstrata:rift_hound"),
        Map.entry(new BlockPos(-38,17,38),"riftstrata:lost_sentinel"),
        Map.entry(new BlockPos(-30,17,53),"riftstrata:rift_hound"),
        Map.entry(new BlockPos(-40,17,37),"riftstrata:star_deer"),
        Map.entry(new BlockPos(-33,17,34),"riftstrata:crystal_butterfly"),
        Map.entry(new BlockPos(-41,17,-32),"riftstrata:lost_sentinel"),
        Map.entry(new BlockPos(-26,17,-39),"riftstrata:rift_hound"));
    public static List<FloatingDistrictWing> canonical(){return SOURCES;}
    public static boolean exact(List<FloatingDistrictWing> wings){return SOURCES.equals(wings);}
    public static String residentId(BlockPos feet){return RESIDENTS.get(feet);}
    public static int residentCount(){return RESIDENTS.size();}
    public static int maxLocalY(){return SOURCES.stream().mapToInt(w->w.offset.getY()+w.size.getY()-1).max().orElseThrow();}
    public BoundingBox bounds(BlockPos root,Rotation turn){
        var a=root.offset(StructureTemplate.transform(offset,Mirror.NONE,turn,BlockPos.ZERO));
        var b=root.offset(StructureTemplate.transform(offset.offset(size.getX()-1,size.getY()-1,size.getZ()-1),Mirror.NONE,turn,BlockPos.ZERO));
        return BoundingBox.fromCorners(a,b);
    }
    static ListTag save(List<FloatingDistrictWing> wings){var out=new ListTag();for(var c:wings)out.add(StringTag.valueOf(c.asset));return out;}
    static Optional<List<FloatingDistrictWing>> load(CompoundTag tag){
        if(!tag.contains("SurfaceWings",Tag.TAG_LIST))return Optional.empty();var rows=tag.getList("SurfaceWings",Tag.TAG_STRING);
        if(rows.size()!=SOURCES.size())return Optional.empty();for(int i=0;i<rows.size();i++)if(!rows.getString(i).equals(SOURCES.get(i).asset))return Optional.empty();
        return Optional.of(SOURCES);
    }
}
