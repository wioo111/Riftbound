package privateqa.structurecohort;

import java.util.*;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;

/** Detached host selection only. A separate normal-ticket fixture must
 * generate the exact frozen root, including a native-invalid root. */
@Mod("privateqa_structurecohort")
public final class NativeFixedHostObserver {
    public NativeFixedHostObserver(){MinecraftForge.EVENT_BUS.addListener(this::start);}
    private static void log(String row){System.out.println("STRUCTURE_COHORT "+row);}
    private static void need(boolean flag,String msg){if(!flag)throw new IllegalStateException(msg);}
    private static String canonical(Tag t){
        if(t instanceof CompoundTag c){var b=new StringBuilder("{");for(String k:new TreeSet<>(c.getAllKeys()))b.append(k.length()).append(':').append(k).append('=').append(canonical(c.get(k))).append(';');return b.append('}').toString();}
        if(t instanceof ListTag l){var b=new StringBuilder("[");for(Tag v:l)b.append(canonical(v)).append(';');return b.append(']').toString();}
        return t.toString();
    }
    private static void describe(ServerLevel w,StructureStart start)throws Exception{
        var root=start.getChunkPos();var ctx=StructurePieceSerializationContext.fromLevel(w);var b=new StringBuilder();
        var tiles=new TreeSet<ChunkPos>(Comparator.comparingInt((ChunkPos q)->q.x).thenComparingInt(q->q.z));tiles.add(root);
        need(!start.getPieces().isEmpty()&&start.getPieces().size()<=512,"bounded native pieces");
        for(var p:start.getPieces()){
            var box=p.getBoundingBox();b.append(canonical(p.createTag(ctx))).append('\n');
            for(int x=box.minX()>>4;x<=box.maxX()>>4;x++)for(int z=box.minZ()>>4;z<=box.maxZ()>>4;z++){
                need(Math.max(Math.abs(x-root.x),Math.abs(z-root.z))<=8,"native reference reach");tiles.add(new ChunkPos(x,z));
            }
        }
        for(ChunkPos q:tiles){need(w.getChunkSource().getChunkNow(q.x,q.z)==null,"detached native footprint unloaded");log("FOOTPRINT chunk="+q.x+","+q.z);}
        String digest=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(b.toString().getBytes(StandardCharsets.UTF_8)));
        log("DETACHED_NATIVE root="+root.x+","+root.z+" pieces="+start.getPieces().size()+" digest="+digest);
    }
    private void start(ServerStartedEvent event){
        var s=event.getServer();
        try{
            var family=FirstHostCohort.Family.valueOf(System.getProperty("cohort.family",""));
            int index=Integer.getInteger("cohort.index",-1);
            String dim=family==FirstHostCohort.Family.FAR_RIFT?"riftstrata:far_rift":"minecraft:overworld";
            ServerLevel level=null;
            for(var w:s.getAllLevels()){
                need(w.getForcedChunks().isEmpty()&&w.players().isEmpty(),"no observer ticket/player/force during detached probe");
                if(w.dimension().location().toString().equals(dim))level=w;
                log("NOFORCE dimension="+w.dimension().location());
            }
            need(level!=null,"real dimension registered");log("START family="+family+" index="+index+" seed="+level.getSeed()+" dimension="+dim);
            var selection=FirstHostCohort.select(level,family,index,NativeFixedHostObserver::log);
            if(selection.start()!=null)describe(level,selection.start());
            if(selection.root()!=null)log("FIXED_ROOT root="+selection.root().x+","+selection.root().z);
            for(var w:s.getAllLevels())need(w.getForcedChunks().isEmpty()&&w.players().isEmpty(),"no observer ticket/player/force after detached probe");
            log("RESULT outcome="+selection.outcome()+" examined="+selection.examined()+" noReplacement=true");
        }catch(Throwable t){t.printStackTrace(System.out);log("HOLD "+t);}
        log("STOP_NOW");
    }
}
