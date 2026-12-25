package dev.riftstrata.world.reshape;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/** Canonical source children of the original native rigid ancient/start Jigsaw.
 * All offsets derive from its exact connector positions/facings. */
public record WaystationChild(String asset,BlockPos offset,Vec3i size){
    public WaystationChild{offset=offset.immutable();}
    private static final Set<String> WORKS=Set.of("rail_station","mechanical_forge","cells","facility_warehouse_works");
    private static final Set<String> CITY=Set.of("library","tomb","lower_court_cache","library_reading_nook");
    public static Optional<WaystationChild> of(String id){
        if(!id.startsWith("riftstrata:ancient/"))return Optional.empty();String name=id.substring("riftstrata:ancient/".length());
        if(WORKS.contains(name))return Optional.of(new WaystationChild(id,new BlockPos(-1,10,-11),new Vec3i(9,7,11)));
        if(CITY.contains(name))return Optional.of(new WaystationChild(id,new BlockPos(17,10,15),new Vec3i(9,7,11)));
        return switch(name){
            case "living_power"->Optional.of(new WaystationChild(id,new BlockPos(2,1,-9),new Vec3i(7,5,9)));
            case "living_storage"->Optional.of(new WaystationChild(id,new BlockPos(9,1,-9),new Vec3i(7,5,9)));
            case "living_quarters"->Optional.of(new WaystationChild(id,new BlockPos(16,1,-9),new Vec3i(7,5,9)));
            case "mechanical_yard"->Optional.of(new WaystationChild(id,new BlockPos(6,25,15),new Vec3i(5,3,5)));
            default->Optional.empty();
        };
    }
    public static boolean exact(List<WaystationChild> children){
        if(children.size()!=6)return false;var offsets=new HashSet<BlockPos>();
        for(var c:children)if(!of(c.asset()).filter(c::equals).isPresent()||!offsets.add(c.offset()))return false;
        return offsets.equals(Set.of(new BlockPos(-1,10,-11),new BlockPos(17,10,15),new BlockPos(2,1,-9),new BlockPos(9,1,-9),new BlockPos(16,1,-9),new BlockPos(6,25,15)));
    }
    public BoundingBox bounds(BlockPos root,Rotation turn){
        var a=root.offset(StructureTemplate.transform(offset,Mirror.NONE,turn,BlockPos.ZERO));
        var b=root.offset(StructureTemplate.transform(offset.offset(size.getX()-1,size.getY()-1,size.getZ()-1),Mirror.NONE,turn,BlockPos.ZERO));
        return BoundingBox.fromCorners(a,b);
    }
    static ListTag save(List<WaystationChild> children){var out=new ListTag();for(var c:children)out.add(StringTag.valueOf(c.asset));return out;}
    static Optional<List<WaystationChild>> load(CompoundTag tag){
        if(!tag.contains("SurfaceChildren",Tag.TAG_LIST))return Optional.empty();var rows=tag.getList("SurfaceChildren",Tag.TAG_STRING);
        var out=new ArrayList<WaystationChild>();for(int i=0;i<rows.size();i++){var c=of(rows.getString(i));if(c.isEmpty())return Optional.empty();out.add(c.get());}
        return exact(out)?Optional.of(List.copyOf(out)):Optional.empty();
    }
}
