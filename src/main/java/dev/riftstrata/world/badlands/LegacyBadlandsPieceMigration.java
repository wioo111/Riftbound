package dev.riftstrata.world.badlands;

import java.util.Arrays;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.level.block.Rotation;

/** Native old jigsaw loader compatibility. Official 43x18x35 IDs retain their
 * original asset bytes. The paused 59x21x51 geometry is isolated under aliases.
 * Only a complete exact old serialized 59-piece identity can select an alias.
 * No old block/chunk writes, no relocation and no alteration of other NBT. */
public final class LegacyBadlandsPieceMigration {
    private static final String BASE="riftstrata:wild_badlands/settlement";
    private static final String EMPTY="minecraft:empty",FRAME="riftstrata:long_night/frame_anchor";
    private LegacyBadlandsPieceMigration(){}
    public static CompoundTag normalize(CompoundTag tag){
        if(tag==null||!tag.getString("id").equals("minecraft:jigsaw")
            ||!tag.contains("PosX",Tag.TAG_INT)||!tag.contains("PosY",Tag.TAG_INT)||!tag.contains("PosZ",Tag.TAG_INT)
            ||!tag.contains("BB",Tag.TAG_INT_ARRAY)||!tag.contains("rotation",Tag.TAG_STRING)
            ||!tag.contains("ground_level_delta",Tag.TAG_INT)||tag.getInt("ground_level_delta")!=1
            ||!(tag.get("junctions") instanceof ListTag junctions)||!junctions.isEmpty()
            ||!tag.contains("pool_element",Tag.TAG_COMPOUND))return tag;
        var element=tag.getCompound("pool_element");String loc=element.getString("location"),processor=element.getString("processors");
        if(!element.getString("element_type").equals("minecraft:single_pool_element")||!element.getString("projection").equals("rigid"))return tag;
        String suffix;
        if(loc.equals(BASE+"_a")&&processor.equals(FRAME))suffix="_a";
        else if(loc.equals(BASE+"_b")&&processor.equals(EMPTY))suffix="_b";
        else if(loc.equals(BASE)&&Set.of(EMPTY,FRAME).contains(processor))suffix="";
        else return tag;
        var origin=new BlockPos(tag.getInt("PosX"),tag.getInt("PosY"),tag.getInt("PosZ"));
        if((origin.getX()&15)!=0||(origin.getZ()&15)!=0)return tag;
        Rotation rotation;
        try{rotation=Rotation.valueOf(tag.getString("rotation"));}catch(IllegalArgumentException invalid){return tag;}
        var far=new BlockPos(58,20,50).rotate(rotation).offset(origin);
        int[] exact={Math.min(origin.getX(),far.getX()),origin.getY(),Math.min(origin.getZ(),far.getZ()),
            Math.max(origin.getX(),far.getX()),far.getY(),Math.max(origin.getZ(),far.getZ())};
        if(!Arrays.equals(tag.getIntArray("BB"),exact))return tag;
        CompoundTag copy=tag.copy();
        copy.getCompound("pool_element").putString("location",BASE+"_compact"+suffix);
        return copy;
    }
}
