package dev.riftstrata.world.badlands;

import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.world.level.block.Rotation;

/** Native mapped test; run only in the official Forge test slot. */
public final class LegacyBadlandsPieceMigrationTest {
    static void need(boolean q){if(!q)throw new AssertionError();}
    static CompoundTag piece(String suffix,Rotation r,boolean big){
        var n=new CompoundTag();n.putString("id","minecraft:jigsaw");n.putInt("PosX",-112);n.putInt("PosY",70);n.putInt("PosZ",208);
        n.putString("rotation",r.name());n.putInt("ground_level_delta",1);n.put("junctions",new ListTag());n.putInt("GD",0);
        var p=new BlockPos(-112,70,208);var far=new BlockPos(big?58:42,big?20:17,big?50:34).rotate(r).offset(p);
        n.putIntArray("BB",new int[]{Math.min(p.getX(),far.getX()),p.getY(),Math.min(p.getZ(),far.getZ()),Math.max(p.getX(),far.getX()),far.getY(),Math.max(p.getZ(),far.getZ())});
        var e=new CompoundTag();e.putString("element_type","minecraft:single_pool_element");e.putString("projection","rigid");
        e.putString("location","riftstrata:wild_badlands/settlement"+suffix);
        e.putString("processors",suffix.equals("_a")?"riftstrata:long_night/frame_anchor":"minecraft:empty");n.put("pool_element",e);return n;
    }
    public static void main(String[] args){
        int cases=0;
        for(var r:Rotation.values())for(var suffix:Arrays.asList("","_a","_b")){
            var official=piece(suffix,r,false);need(LegacyBadlandsPieceMigration.normalize(official)==official);
            var paused=piece(suffix,r,true);var original=paused.copy();var migrated=LegacyBadlandsPieceMigration.normalize(paused);
            need(paused.equals(original)&&migrated!=paused&&migrated.getCompound("pool_element").getString("location").equals("riftstrata:wild_badlands/settlement_compact"+suffix));
            var expected=original.copy();expected.getCompound("pool_element").putString("location","riftstrata:wild_badlands/settlement_compact"+suffix);
            need(migrated.equals(expected)&&LegacyBadlandsPieceMigration.normalize(migrated)==migrated);
            for(String field:Arrays.asList("id","rotation","PosX","PosY","PosZ","BB","ground_level_delta","junctions")){
                var malformed=paused.copy();malformed.remove(field);need(LegacyBadlandsPieceMigration.normalize(malformed)==malformed);cases++;
            }
            var malformed=paused.copy();var box=malformed.getIntArray("BB");box[5]++;malformed.putIntArray("BB",box);
            need(LegacyBadlandsPieceMigration.normalize(malformed)==malformed);
            malformed=paused.copy();malformed.getCompound("pool_element").putString("processors","minecraft:arbitrary");
            need(LegacyBadlandsPieceMigration.normalize(malformed)==malformed);
            malformed=paused.copy();var corruptJunctions=new ListTag();corruptJunctions.add(IntTag.valueOf(1));malformed.put("junctions",corruptJunctions);
            need(LegacyBadlandsPieceMigration.normalize(malformed)==malformed);cases+=6;
        }
        System.out.println("LEGACY_BADLANDS_NATIVE_NBT "+cases+" exact positive/negative cases");
    }
}
