package dev.riftbound.world.echoes;
import java.lang.reflect.Method;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

public final class CourtLedgerRollbackTest {
    static final BlockPos A=new BlockPos(-31,72,65), B=new BlockPos(102,64,-218), C=new BlockPos(135,70,175);
    static final UUID U=new UUID(1,2), V=new UUID(3,4), W=new UUID(5,6);
    static final Class<?> type;
    static final Method load, save;
    static {
        try {
            type=Class.forName("dev.riftbound.world.echoes.CourtVictoryEcho$Data");
            load=type.getDeclaredMethod("load",CompoundTag.class); load.setAccessible(true);
            save=type.getDeclaredMethod("save",CompoundTag.class); save.setAccessible(true);
        } catch(ReflectiveOperationException e) { throw new ExceptionInInitializerError(e); }
    }
    static void need(boolean b, String msg) { if (!b) throw new AssertionError(msg); }
    static CompoundTag row(BlockPos p,UUID u) {
        var row=new CompoundTag();row.putLong("Home",p.asLong());row.putUUID("Victory",u);return row;
    }
    static Object of(CompoundTag... src) throws Exception {
        var list=new ListTag();
        for (var r:src) list.add(r);
        var root=new CompoundTag();root.put("Courts",list);
        return load.invoke(null,root);
    }
    static Map<BlockPos,UUID> stored(Object data) throws Exception {
        var out=new LinkedHashMap<BlockPos,UUID>();
        var tag=(CompoundTag)save.invoke(data,new CompoundTag());
        var list=tag.getList("Courts",Tag.TAG_COMPOUND);
        for (var row:list) {
            var e=(CompoundTag)row;
            out.put(BlockPos.of(e.getLong("Home")),e.getUUID("Victory"));
        }
        return out;
    }
    public static void main(String[] args) throws Exception {
        var conflict=stored(of(row(A,U),row(B,U),row(C,W)));
        if(args.length==1 && args[0].equals("original")) {
            need(conflict.equals(Map.of(A,U,B,U,C,W)), "old regression not reproduced");
            System.out.println("ORIGINAL: same UUID authorizes two homes through actual NBT load/save");
            return;
        }
        need(conflict.equals(Map.of(C,W)),"actor duplicate must remove both");
        need(stored(of(row(B,U),row(A,U),row(C,W))).equals(Map.of(C,W)),"no list-order choice");
        need(stored(of(row(A,U),row(A,V),row(C,W))).equals(Map.of(C,W)),"home duplicate must remove both");
        need(stored(of(row(A,U),row(A,U),row(C,W))).equals(Map.of(C,W)),"duplicate identical row");
        need(stored(of(row(A,U),row(A,V),row(B,V),row(C,W))).equals(Map.of(C,W)),"transitive link through a rejected home");
        need(stored(of(row(A,U),row(B,V),row(C,W))).equals(Map.of(A,U,B,V,C,W)),"clean legacy records");
        var malformed=new CompoundTag();malformed.putInt("Home",1);malformed.putUUID("Victory",U);
        need(stored(of(malformed,row(B,U))).equals(Map.of(B,U)),"malformed noncanonical row");
        need(stored(of()).isEmpty(),"old missing data");
        CompoundTag[] rows=new CompoundTag[257];
        for(int i=0;i<rows.length;i++)rows[i]=row(new BlockPos(i,70,-20),new UUID(0,i));
        need(stored(of(java.util.Arrays.copyOf(rows,256))).size()==256,"valid capacity");
        need(stored(of(rows)).isEmpty(),"over-capacity ledger cannot hide duplicates");
        var claim=type.getDeclaredMethod("claim",BlockPos.class,UUID.class);claim.setAccessible(true);
        var ledger=of(row(A,U));
        need(!((Boolean)claim.invoke(ledger,B,U)),"runtime reused source");
        need(!((Boolean)claim.invoke(ledger,A,V)),"runtime changes existing site");
        need((Boolean)claim.invoke(ledger,B,V),"different exact source/site");
        need(stored(ledger).equals(Map.of(A,U,B,V)),"readback same clean identity");
        System.out.println("14 typed NBT SavedData and immediate claim checks PASS; no runtime world");
    }
}
