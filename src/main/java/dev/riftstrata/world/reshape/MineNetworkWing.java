package dev.riftstrata.world.reshape;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/** Exact modular underground network retaining the original native mine source,
 * arm, two historical mouths and the west approved optional side aperture. */
public record MineNetworkWing(String asset,BlockPos offset,Vec3i size){
    public MineNetworkWing{offset=offset.immutable();}
    private static final MineNetworkWing FRONT_0=new MineNetworkWing("riftstrata:reshape/mine/front_0",new BlockPos(6,-1,-12),new Vec3i(7,6,12));
    private static final MineNetworkWing FRONT_1=new MineNetworkWing("riftstrata:reshape/mine/front_1",new BlockPos(8,-1,-12),new Vec3i(7,6,12));
    private static final MineNetworkWing SIDE=new MineNetworkWing("riftstrata:reshape/mine/old_side",new BlockPos(19,-1,13),new Vec3i(11,6,5));
    private static final List<MineNetworkWing> COMMON=List.of(
        new MineNetworkWing("riftstrata:reshape/mine/north_lift_head",new BlockPos(0,0,-38),new Vec3i(21,21,26)),
        new MineNetworkWing("riftstrata:reshape/mine/western_sorting_hall",new BlockPos(-56,6,-56),new Vec3i(45,10,37)),
        new MineNetworkWing("riftstrata:reshape/mine/northeast_rail_platform",new BlockPos(30,14,-56),new Vec3i(43,11,37)),
        new MineNetworkWing("riftstrata:reshape/mine/eastern_switchback_gallery",new BlockPos(30,-9,-8),new Vec3i(43,30,44)),
        new MineNetworkWing("riftstrata:reshape/mine/south_deep_shaft",new BlockPos(0,-25,35),new Vec3i(23,30,20)),
        new MineNetworkWing("riftstrata:reshape/mine/southwest_ore_galleries",new BlockPos(-56,-12,35),new Vec3i(47,8,38)),
        new MineNetworkWing("riftstrata:reshape/mine/southeast_deep_chamber",new BlockPos(30,-25,42),new Vec3i(43,22,31)),
        new MineNetworkWing("riftstrata:reshape/mine/west_crosscut",new BlockPos(-48,-5,-8),new Vec3i(25,11,32)),
        new MineNetworkWing("riftstrata:reshape/mine/lift_sorting",new BlockPos(-11,7,-28),new Vec3i(11,6,5)),
        new MineNetworkWing("riftstrata:reshape/mine/lift_rail",new BlockPos(21,15,-29),new Vec3i(9,6,5)),
        new MineNetworkWing("riftstrata:reshape/mine/rail_gallery",new BlockPos(48,15,-19),new Vec3i(5,6,11)),
        new MineNetworkWing("riftstrata:reshape/mine/old_rear",new BlockPos(6,-1,23),new Vec3i(5,6,12)),
        new MineNetworkWing("riftstrata:reshape/mine/shaft_ore",new BlockPos(-9,-13,42),new Vec3i(9,6,5)),
        new MineNetworkWing("riftstrata:reshape/mine/shaft_deep",new BlockPos(23,-25,42),new Vec3i(7,6,5)),
        new MineNetworkWing("riftstrata:reshape/mine/gallery_deep",new BlockPos(48,-9,36),new Vec3i(5,6,6)),
        new MineNetworkWing("riftstrata:reshape/mine/sorting_crosscut",new BlockPos(-37,-1,-19),new Vec3i(5,14,11)),
        new MineNetworkWing("riftstrata:reshape/mine/crosscut_ore",new BlockPos(-37,-13,24),new Vec3i(5,14,11)));
    private static final Map<BlockPos,String> RESIDENTS=Map.ofEntries(
        Map.entry(new BlockPos(7,1,-19),"riftstrata:silent_miner"),
        Map.entry(new BlockPos(-22,9,-34),"riftstrata:iron_mask_prisoner"),
        Map.entry(new BlockPos(43,17,-44),"riftstrata:lampless_watchman"),
        Map.entry(new BlockPos(57,1,20),"riftstrata:acid_beetle"),
        Map.entry(new BlockPos(58,-7,29),"riftstrata:corrosion_wing"),
        Map.entry(new BlockPos(8,-23,47),"riftstrata:crag_burrower"),
        Map.entry(new BlockPos(-43,-11,51),"riftstrata:silent_miner"),
        Map.entry(new BlockPos(-22,-11,48),"riftstrata:crag_burrower"),
        Map.entry(new BlockPos(55,-23,56),"riftstrata:shriek_wraith"),
        Map.entry(new BlockPos(48,-23,65),"riftstrata:crag_burrower"),
        Map.entry(new BlockPos(-28,-3,18),"riftstrata:bone_stitcher"));
    private static final List<MineNetworkWing> WEST=assemble(0),EAST=assemble(1);
    private static List<MineNetworkWing> assemble(int arm){var out=new ArrayList<MineNetworkWing>();out.add(arm==0?FRONT_0:FRONT_1);out.addAll(COMMON);if(arm==0)out.add(SIDE);return List.copyOf(out);}
    public static List<MineNetworkWing> canonical(int arm){if(arm==0)return WEST;if(arm==1)return EAST;throw new IllegalArgumentException("mine arm");}
    public static boolean exact(List<MineNetworkWing> wings,int arm){return canonical(arm).equals(wings);}
    public static int residentCount(){return RESIDENTS.size();}
    public static String residentId(BlockPos feet){return RESIDENTS.get(feet);}
    public BoundingBox bounds(BlockPos root,Rotation turn){var a=root.offset(StructureTemplate.transform(offset,Mirror.NONE,turn,BlockPos.ZERO));var b=root.offset(StructureTemplate.transform(offset.offset(size.getX()-1,size.getY()-1,size.getZ()-1),Mirror.NONE,turn,BlockPos.ZERO));return BoundingBox.fromCorners(a,b);}
    static ListTag save(List<MineNetworkWing> wings){var out=new ListTag();for(var child:wings)out.add(StringTag.valueOf(child.asset));return out;}
    static Optional<List<MineNetworkWing>> load(CompoundTag tag,int arm){if(!tag.contains("SurfaceMineWings",Tag.TAG_LIST))return Optional.empty();var rows=tag.getList("SurfaceMineWings",Tag.TAG_STRING);var expected=canonical(arm);if(rows.size()!=expected.size())return Optional.empty();for(int i=0;i<rows.size();i++)if(!rows.getString(i).equals(expected.get(i).asset))return Optional.empty();return Optional.of(expected);}
}
