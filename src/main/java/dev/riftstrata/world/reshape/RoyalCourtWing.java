package dev.riftstrata.world.reshape;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/** Exact source wings of the royal court, retaining all native-selected
 * historical waystation children and the original root source. */
public record RoyalCourtWing(String asset,BlockPos offset,Vec3i size){
    public RoyalCourtWing{offset=offset.immutable();}
    private static final List<RoyalCourtWing> WINGS=List.of(
        new RoyalCourtWing("riftstrata:reshape/royal_court/processional_rotunda",new BlockPos(-18,29,-52),new Vec3i(61,16,34)),
        new RoyalCourtWing("riftstrata:reshape/royal_court/western_guard_quarters",new BlockPos(-72,29,-57),new Vec3i(44,11,51)),
        new RoyalCourtWing("riftstrata:reshape/royal_court/eastern_archivum",new BlockPos(53,28,-58),new Vec3i(40,16,54)),
        new RoyalCourtWing("riftstrata:reshape/royal_court/western_foundry_aqueduct",new BlockPos(-72,14,5),new Vec3i(43,18,38)),
        new RoyalCourtWing("riftstrata:reshape/royal_court/eastern_tribunal",new BlockPos(53,14,4),new Vec3i(40,19,43)),
        new RoyalCourtWing("riftstrata:reshape/royal_court/southern_crowned_sanctum",new BlockPos(-18,14,45),new Vec3i(54,25,47)),
        new RoyalCourtWing("riftstrata:reshape/royal_court/western_memorial_catacombs",new BlockPos(-72,-8,52),new Vec3i(43,35,40)),
        new RoyalCourtWing("riftstrata:reshape/royal_court/eastern_royal_crypt",new BlockPos(44,-8,55),new Vec3i(49,35,37)),
        new RoyalCourtWing("riftstrata:reshape/royal_court/old_north_procession",new BlockPos(11,30,-18),new Vec3i(3,6,18)),
        new RoyalCourtWing("riftstrata:reshape/royal_court/old_south_court",new BlockPos(11,25,15),new Vec3i(3,6,30)),
        new RoyalCourtWing("riftstrata:reshape/royal_court/rotunda_barracks",new BlockPos(-28,30,-38),new Vec3i(10,7,7)),
        new RoyalCourtWing("riftstrata:reshape/royal_court/rotunda_archive",new BlockPos(43,30,-38),new Vec3i(10,7,7)),
        new RoyalCourtWing("riftstrata:reshape/royal_court/barracks_foundry",new BlockPos(-53,23,-6),new Vec3i(7,14,11)),
        new RoyalCourtWing("riftstrata:reshape/royal_court/archive_tribunal",new BlockPos(69,23,-4),new Vec3i(7,14,8)),
        new RoyalCourtWing("riftstrata:reshape/royal_court/foundry_memorial",new BlockPos(-53,15,43),new Vec3i(7,7,9)),
        new RoyalCourtWing("riftstrata:reshape/royal_court/tribunal_royal_crypt",new BlockPos(69,15,47),new Vec3i(7,7,8)),
        new RoyalCourtWing("riftstrata:reshape/royal_court/memorial_sanctum",new BlockPos(-29,15,67),new Vec3i(11,7,7)),
        new RoyalCourtWing("riftstrata:reshape/royal_court/sanctum_royal_crypt",new BlockPos(36,15,67),new Vec3i(8,7,7)));
    private static final Map<BlockPos,String> RESIDENTS=Map.ofEntries(
        Map.entry(new BlockPos(12,32,-35),"riftstrata:court_guard"),
        Map.entry(new BlockPos(3,32,-29),"riftstrata:lost_sentinel"),
        Map.entry(new BlockPos(-50,32,-31),"riftstrata:court_guard"),
        Map.entry(new BlockPos(-61,32,-24),"riftstrata:iron_mask_prisoner"),
        Map.entry(new BlockPos(72,32,-30),"riftstrata:lost_sentinel"),
        Map.entry(new BlockPos(76,32,-13),"riftstrata:lampless_watchman"),
        Map.entry(new BlockPos(-57,17,35),"riftstrata:iron_mask_prisoner"),
        Map.entry(new BlockPos(-46,17,32),"riftstrata:court_guard"),
        Map.entry(new BlockPos(72,17,28),"riftstrata:court_guard"),
        Map.entry(new BlockPos(67,17,34),"riftstrata:lost_sentinel"),
        Map.entry(new BlockPos(12,17,75),"riftstrata:court_guard"),
        Map.entry(new BlockPos(1,17,81),"riftstrata:court_guard"),
        Map.entry(new BlockPos(-43,1,79),"riftstrata:court_guard"),
        Map.entry(new BlockPos(-51,1,72),"riftstrata:lost_sentinel"),
        Map.entry(new BlockPos(76,1,79),"riftstrata:court_guard"),
        Map.entry(new BlockPos(68,1,75),"riftstrata:lost_sentinel"));
    public static List<RoyalCourtWing> canonical(){return WINGS;}
    public static boolean exact(List<RoyalCourtWing> wings){return WINGS.equals(wings);}
    public static int residentCount(){return RESIDENTS.size();}
    public static String residentId(BlockPos feet){return RESIDENTS.get(feet);}
    public BoundingBox bounds(BlockPos root,Rotation turn){var a=root.offset(StructureTemplate.transform(offset,Mirror.NONE,turn,BlockPos.ZERO));var b=root.offset(StructureTemplate.transform(offset.offset(size.getX()-1,size.getY()-1,size.getZ()-1),Mirror.NONE,turn,BlockPos.ZERO));return BoundingBox.fromCorners(a,b);}
    static ListTag save(List<RoyalCourtWing> wings){var out=new ListTag();for(var wing:wings)out.add(StringTag.valueOf(wing.asset));return out;}
    static Optional<List<RoyalCourtWing>> load(CompoundTag tag){if(!tag.contains("SurfaceRoyalWings",Tag.TAG_LIST))return Optional.empty();var rows=tag.getList("SurfaceRoyalWings",Tag.TAG_STRING);if(rows.size()!=WINGS.size())return Optional.empty();for(int i=0;i<rows.size();i++)if(!rows.getString(i).equals(WINGS.get(i).asset))return Optional.empty();return Optional.of(WINGS);}
}
