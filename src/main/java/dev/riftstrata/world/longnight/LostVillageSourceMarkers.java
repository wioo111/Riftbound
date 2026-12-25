package dev.riftstrata.world.longnight;

import java.util.Map;
import net.minecraft.core.BlockPos;

/** Original marker keys stay stable for already placed compact villages.
 * Their counterparts are authored physical cells in the new 144-block village, not scaled coordinates. */
final class LostVillageSourceMarkers {
    static final BlockPos ANVIL=new BlockPos(15,6,14),BELL=new BlockPos(4,6,12);
    private static final Map<BlockPos,BlockPos> FULL=Map.ofEntries(
        row(0,1,1,72,25,142),row(1,6,3,65,24,128),row(32,6,3,78,24,136),
        row(2,6,4,61,30,92),row(22,6,14,55,28,89),row(18,7,15,58,29,87),
        row(19,6,12,58,28,89),row(7,2,17,86,15,39),
        row(15,6,14,115,30,65),row(4,6,12,70,45,39),
        row(13,6,15,108,30,66),row(10,6,11,105,30,63),row(15,6,16,110,30,68),
        row(4,15,11,72,36,43),row(9,7,10,108,30,60));
    private static Map.Entry<BlockPos,BlockPos> row(int a,int b,int c,int x,int y,int z){
        return Map.entry(new BlockPos(a,b,c),new BlockPos(x,y,z));
    }
    @javax.annotation.Nullable static BlockPos current(BlockPos original){return FULL.get(original);}
    private LostVillageSourceMarkers(){}
}
