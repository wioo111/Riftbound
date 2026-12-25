package dev.riftstrata.world.reshape;

import java.util.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.*;
import net.minecraftforge.event.level.ChunkDataEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Successful local fresh native source proof; immutable metadata only,
 * never claims that later player-modified blocks remain intact. */
public final class AdaptiveSurfaceWitness {
    private static final String KEY="RiftstrataAdaptiveSurface";
    private record Proof(String dimension,ChunkPos chunk,ChunkPos root,String structure,String signature){}
    private static final Map<LevelChunkSection,Set<Proof>> LOCAL=Collections.synchronizedMap(new WeakHashMap<>());
    private AdaptiveSurfaceWitness(){}
    private static LevelChunkSection section(ChunkAccess c){var rows=c.getSections();return rows.length==0?null:rows[0];}
    private static Proof proof(ServerLevel l,ChunkAccess c,AdaptiveSurfacePiece p){return new Proof(l.dimension().location().toString(),c.getPos(),p.rootChunk(),p.structureId(),p.signature());}
    private static boolean reference(ServerLevel l,ChunkAccess c,Proof p){
        if(!c.getPos().equals(p.chunk())||!p.dimension().equals(l.dimension().location().toString())||Math.max(Math.abs(p.root().x-p.chunk().x),Math.abs(p.root().z-p.chunk().z))>8)return false;
        var id=ResourceLocation.tryParse(p.structure());if(id==null)return false;var structure=l.registryAccess().registryOrThrow(Registries.STRUCTURE).get(id);
        if(structure==null)return false;var refs=c.getReferencesForStructure(structure);return refs.size()==1&&refs.contains(p.root().toLong());
    }
    static boolean already(ServerLevel l,ChunkAccess c,AdaptiveSurfacePiece p){
        if(c==null||!p.validSurface())return false;var s=section(c);var proof=proof(l,c,p);
        return s!=null&&reference(l,c,proof)&&LOCAL.getOrDefault(s,Set.of()).contains(proof);
    }
    public static boolean loaded(ServerLevel l,LevelChunk c,AdaptiveSurfacePiece p){return c!=null&&c.getLevel()==l&&already(l,c,p);}
    static void verified(ServerLevel l,ChunkAccess c,AdaptiveSurfacePiece p){
        if(!p.validSurface()||!(c instanceof ProtoChunk)||c instanceof ImposterProtoChunk||c.isUpgrading()||c.isOldNoiseGeneration()||c.getStatus().isOrAfter(ChunkStatus.FULL))return;
        var s=section(c);var proof=proof(l,c,p);if(s==null||!reference(l,c,proof))return;
        synchronized(LOCAL){var set=new HashSet<>(LOCAL.getOrDefault(s,Set.of()));if(set.size()>=16&&!set.contains(proof))return;set.add(proof);LOCAL.put(s,Set.copyOf(set));}
    }
    @SubscribeEvent public static void save(ChunkDataEvent.Save e){
        if(!(e.getLevel() instanceof ServerLevel l))return;var c=e.getChunk();var s=section(c);if(s==null)return;var list=new ListTag();
        for(var p:LOCAL.getOrDefault(s,Set.of()))if(reference(l,c,p)){var row=new CompoundTag();row.putString("Dimension",p.dimension());row.putLong("Chunk",p.chunk().toLong());row.putLong("Root",p.root().toLong());row.putString("Structure",p.structure());row.putString("Signature",p.signature());list.add(row);}
        if(!list.isEmpty())e.getData().put(KEY,list);
    }
    @SubscribeEvent public static void load(ChunkDataEvent.Load e){
        if(!(e.getLevel() instanceof ServerLevel l))return;var c=e.getChunk();var s=section(c);if(s==null)return;LOCAL.remove(s);
        var list=e.getData().getList(KEY,Tag.TAG_COMPOUND);if(list.isEmpty()||list.size()>16)return;var out=new HashSet<Proof>();
        for(var raw:list){var row=(CompoundTag)raw;if(!row.contains("Dimension",Tag.TAG_STRING)||!row.contains("Chunk",Tag.TAG_LONG)||!row.contains("Root",Tag.TAG_LONG)||!row.contains("Structure",Tag.TAG_STRING)||!row.contains("Signature",Tag.TAG_STRING))return;
            var p=new Proof(row.getString("Dimension"),new ChunkPos(row.getLong("Chunk")),new ChunkPos(row.getLong("Root")),row.getString("Structure"),row.getString("Signature"));
            if(!p.signature().matches("[0-9a-f]{64}")||!reference(l,c,p)||!out.add(p))return;
        }LOCAL.put(s,Set.copyOf(out));
    }
}
