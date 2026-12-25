package privateqa.hostiles;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Test-only exact private room mutations. Never sets targets, creature movement,
 * phases, effects or health. A source condition can fail in real native AI. */
final class TerrainConditions {
    private record Cell(BlockState before,BlockState wanted) {}
    final String kind;
    final Vec3 playerStart,creatureStart;
    final Map<BlockPos,Cell> cells=new LinkedHashMap<>();
    private TerrainConditions(String kind,Vec3 playerStart,Vec3 creatureStart) {
        this.kind=kind;this.playerStart=playerStart;this.creatureStart=creatureStart;
    }
    private static void need(boolean value,String message){if(!value)throw new IllegalStateException(message);}
    static TerrainConditions prepare(ServerLevel world,String kind,Vec3 center,Vec3 player,Vec3 ordinaryCreature) {
        Vec3 creature=switch(kind){
            case "crag_soft" -> center.add(7,0,0);
            case "wing_low" -> center.add(ordinaryCreature.x-center.x,.25,ordinaryCreature.z-center.z);
            default -> ordinaryCreature;
        };
        var arena=new TerrainConditions(kind,player,creature);
        var base=BlockPos.containing(center);
        switch(kind){
            case "hound_room", "wing_room" -> { }
            case "crag_rock" -> {
                var rock=BlockPos.containing(creature).east();
                // Behind, rather than in the path of, the native target. Feet
                // remain on the ordinary stone floor, with a real base-stone side.
                arena.set(world,rock,Blocks.STONE.defaultBlockState());
                arena.set(world,rock.above(),Blocks.STONE.defaultBlockState());
                var state=world.getBlockState(rock);
                need(state.is(BlockTags.BASE_STONE_OVERWORLD)&&state.isFaceSturdy(world,rock,net.minecraft.core.Direction.WEST),"crag real rock-face tag/sturdiness");
            }
            case "crag_soft" -> {
                // Native 2-block horizontal burrow starts seven away, all
                // swept body and escape footprints from x=7 to x=5 remain
                // inside the same loaded chunk and have genuine soft support.
                for(int x=3;x<=9;x++)for(int z=-2;z<=2;z++)
                    arena.set(world,base.offset(x,-1,z),Blocks.DIRT.defaultBlockState());
                var from=BlockPos.containing(creature);
                var to=BlockPos.containing(creature.add(-2,0,0));
                need((from.getX()>>4)==(to.getX()>>4)&&(from.getZ()>>4)==(to.getZ()>>4),"native soft test exact same chunk path");
                need(world.getBlockState(from.below()).is(Blocks.DIRT)&&world.getBlockState(to.below()).is(Blocks.DIRT),"actual burrow soft floor");
            }
            case "wing_wall" -> {
                // Actual room's full solid division, touching both perimeter
                // walls and the existing solid ceiling; no side/top bypass.
                for(int y=0;y<=8;y++)for(int z=-10;z<=10;z++)
                    arena.set(world,base.offset(2,y,z),Blocks.STONE.defaultBlockState());
            }
            case "wing_low" -> {
                // Two-high passage, viable normal player, real low-roof wing
                // spawn at quarter-block height. The native .60-high hull
                // fits; the original 1.3-block downward launch gate does not.
                for(int x=-13;x<=13;x++)for(int z=-9;z<=9;z++)
                    arena.set(world,base.offset(x,2,z),Blocks.STONE.defaultBlockState());
            }
            default -> throw new IllegalArgumentException("unknown terrain case "+kind);
        }
        arena.verify(world);
        return arena;
    }
    private void set(ServerLevel world,BlockPos pos,BlockState wanted){
        need(world.hasChunkAt(pos)&&!cells.containsKey(pos),"loaded unique native condition cell "+pos);
        var before=world.getBlockState(pos);need(!before.hasBlockEntity()&&before.getFluidState().isEmpty(),"private dry arena cannot overwrite a resource "+pos);
        cells.put(pos.immutable(),new Cell(before,wanted));
        world.setBlock(pos,wanted,3);need(world.getBlockState(pos).equals(wanted),"actual arena state mismatch "+pos);
    }
    void verify(ServerLevel world){
        for(var entry:cells.entrySet())need(world.hasChunkAt(entry.getKey())&&world.getBlockState(entry.getKey()).equals(entry.getValue().wanted()),"native condition changed "+entry.getKey());
    }
    void restore(ServerLevel world){
        verify(world);
        for(var entry:cells.entrySet()){
            world.setBlock(entry.getKey(),entry.getValue().before(),3);
            need(world.getBlockState(entry.getKey()).equals(entry.getValue().before()),"cannot restore private case terrain "+entry.getKey());
        }
    }
    JsonObject witness(ServerLevel world){
        verify(world);var j=new JsonObject();j.addProperty("condition",kind);j.addProperty("verifiedCellCount",cells.size());j.add("physicalPlayerStart",xyz(playerStart));j.add("physicalCreatureStart",xyz(creatureStart));
        var a=new JsonArray();for(var e:cells.entrySet()){var cell=new JsonObject();cell.add("pos",xyz(Vec3.atLowerCornerOf(e.getKey())));cell.addProperty("before",e.getValue().before().toString());cell.addProperty("actual",world.getBlockState(e.getKey()).toString());a.add(cell);}j.add("exactNativeConditionStates",a);return j;
    }
    private static JsonArray xyz(Vec3 v){var a=new JsonArray();a.add(v.x);a.add(v.y);a.add(v.z);return a;}
}
