package dev.riftstrata.world.abyss;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraftforge.event.level.ChunkDataEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Exact, local completion of every intersecting native piece. A successful piece alone cannot certify its neighbors.
 * Never requests chunk generation; the cold row still requires the actual resident matching start and local reference. */
@Mod.EventBusSubscriber(modid="riftstrata")
public final class MarinePlacementWitness {
    private static final String KEY="RiftstrataMarineClipsV1";
    private static final int MAX=8;
    private record Id(String dimension,String structure,long root,long local,String layout){}
    private record Piece(MarineAdaptivePiece.Role role,String asset,long pos,int rot,int upper,int a,int b,int x0,int z0,int x1,int z1){
        static Piece of(MarineAdaptivePiece p){var bb=p.getBoundingBox();return new Piece(p.role(),p.asset().toString(),p.getPosition().asLong(),p.getRotation().ordinal(),p.upperTop(),p.accessA(),p.accessB(),bb.minX(),bb.minZ(),bb.maxX(),bb.maxZ());}
        boolean overlaps(ChunkPos q){return x0<=q.getMaxBlockX()&&x1>=q.getMinBlockX()&&z0<=q.getMaxBlockZ()&&z1>=q.getMinBlockZ();}
    }
    private record Layout(String structure,List<Piece> pieces,String digest){
        long need(ChunkPos q){long mask=0;for(int i=0;i<pieces.size();i++)if(pieces.get(i).overlaps(q))mask|=1L<<i;return mask;}
    }
    private record Progress(long done,long need){boolean complete(){return need!=0&&done==need;}}
    private static final Map<StructureStart,Layout> layouts=new WeakHashMap<>();
    private static final Map<LevelChunkSection,Map<Id,Progress>> rows=new WeakHashMap<>();
    private static LevelChunkSection key(ChunkAccess c){var s=c.getSections();return s.length==0?null:s[0];}
    private static String type(MarineAdaptivePiece p){return switch(p.role()){case WRECK->"riftstrata:abyss/large_wreck";case SUPPLY,LIGHTHOUSE,LIFT->MarineAdaptivePiece.facilityId(p.role());case PALACE,RETURN->"riftstrata:expansion_sunken_palace";default->"riftstrata:abyss_trench";};}
    private static synchronized Layout exact(StructureStart st,String type){
        if(st==null||!st.isValid())return null;var cached=layouts.get(st);if(cached!=null)return cached.structure().equals(type)?cached:null;
        if(st.getPieces().isEmpty()||st.getPieces().size()>63)return null;
        boolean valid=switch(type){case "riftstrata:abyss/large_wreck"->MarineAdaptivePiece.completeWreck(st);case "riftstrata:abyss_trench"->MarineAdaptivePiece.completeAbyss(st);case "riftstrata:expansion_sunken_palace"->MarineAdaptivePiece.completePalace(st);default->MarineAdaptivePiece.completeFacility(st);};if(!valid)return null;
        var ps=new ArrayList<Piece>();var distinct=new HashSet<Piece>();
        try {var md=MessageDigest.getInstance("SHA-256");for(var any:st.getPieces()){
            if(!(any instanceof MarineAdaptivePiece p)||!p.validMarine()||!type(p).equals(type)||p.rootKey()!=st.getChunkPos().toLong())return null;
            var piece=Piece.of(p);if(!distinct.add(piece))return null;ps.add(piece);md.update(piece.toString().getBytes(StandardCharsets.UTF_8));md.update((byte)0);
            // Absent on historical native starts. Do not change Piece.toString or append a byte for false:
            // cold completions of old plain-water layouts must keep the exact old digest.
            if(p.extendedVent()){
                if(p.role()!=MarineAdaptivePiece.Role.ROOT||(long)p.upperTop()<=p.authoredBox().minY()+48L)return null;
                md.update("marine:vent:up:v1".getBytes(StandardCharsets.UTF_8));md.update((byte)0);
            }
            // Other roles keep their historical byte-identical evidence payload. Same wreck upper max with a
            // different swim shaft surface still denotes different geometry; bind all four in native order.
            if(p.role()==MarineAdaptivePiece.Role.WRECK){
                var tops=p.wreckTops();if(tops.size()!=4)return null;
                for(int h:tops){md.update((byte)(h>>>24));md.update((byte)(h>>>16));md.update((byte)(h>>>8));md.update((byte)h);}
            }
        }
        var answer=new Layout(type,List.copyOf(ps),HexFormat.of().formatHex(md.digest()));layouts.put(st,answer);return answer;
        }catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}
    }
    private static int rosterIndex(StructureStart st,Layout layout,MarineAdaptivePiece p){
        int ix=layout.pieces().indexOf(Piece.of(p));
        if(ix<0)return -1;
        if(!(st.getPieces().get(ix) instanceof MarineAdaptivePiece original)||original.extendedVent()!=p.extendedVent())return -1;
        return p.role()!=MarineAdaptivePiece.Role.WRECK||original.wreckTops().equals(p.wreckTops())?ix:-1;
    }
    /** Writer calls only after foreign-overlap guard and exact local source/readback (or genuinely empty clip). */
    public static void note(WorldGenRegion region,ProtoChunk chunk,MarineAdaptivePiece p){
        if(chunk.getClass()!=ProtoChunk.class||chunk.isUpgrading()||chunk.isOldNoiseGeneration()||chunk.getStatus().isOrAfter(ChunkStatus.FULL)||!p.validMarine())return;
        var q=chunk.getPos();var k=key(chunk);if(k==null||!region.hasChunk(q.x,q.z)||region.getChunk(q.x,q.z,ChunkStatus.CARVERS,false)!=chunk)return;
        String t=type(p);var target=region.registryAccess().registryOrThrow(Registries.STRUCTURE).get(new ResourceLocation(t));
        long root=p.rootKey();int x=ChunkPos.getX(root),z=ChunkPos.getZ(root);if(target==null||!region.hasChunk(x,z))return;
        if(q.toLong()!=root&&!chunk.getReferencesForStructure(target).contains(root))return;
        var c=region.getChunk(x,z,ChunkStatus.STRUCTURE_STARTS,false);if(c==null)return;
        var st=c.getStartForStructure(target);var l=exact(st,t);if(l==null||st.getChunkPos().toLong()!=root)return;
        int ix=rosterIndex(st,l,p);long need=l.need(q);if(ix<0||(need&(1L<<ix))==0)return;
        var id=new Id(region.getLevel().dimension().location().toString(),t,root,q.toLong(),l.digest());
        synchronized(rows){if(rejected.contains(k)||stored.contains(k))return;var r=rows.computeIfAbsent(k,u->new HashMap<>());if(!r.containsKey(id)&&r.size()>=MAX)return;
            var prev=r.get(id);r.put(id,new Progress((prev!=null&&prev.need()==need?prev.done():0)|(1L<<ix),need));}
    }
    /** Late repairs that cannot complete invalidate every marine claim on precisely this native chunk.
     * A rejected late clip must never retain an initial receipt through a save or partial later notes. */
    private static final Set<LevelChunkSection> rejected=Collections.newSetFromMap(new WeakHashMap<>());
    // Loaded durable rows predate this fresh transaction. Never overwrite or
    // invalidate one merely because a stale generation callback was refused.
    private static final Set<LevelChunkSection> stored=Collections.newSetFromMap(new WeakHashMap<>());
    private static final Set<LevelChunkSection> provisional=Collections.newSetFromMap(new WeakHashMap<>());
    static boolean beginNative(ProtoChunk chunk){
        var k=key(chunk);if(k==null)return false;
        synchronized(rows){if(stored.contains(k)||rejected.contains(k))return false;provisional.add(k);return true;}
    }
    static void completeNative(ChunkAccess chunk){
        var k=key(chunk);boolean publish=false;
        if(k!=null)synchronized(rows){publish=!stored.contains(k)&&!rejected.contains(k)&&provisional.remove(k);}
        // Outside the witness lock, save only after the final native readback.
        if(publish)chunk.setUnsaved(true);
    }
    static void invalidateProvisionalSection(LevelChunkSection section){
        if(section!=null)synchronized(rows){
            if(!stored.contains(section)&&provisional.remove(section)){rows.remove(section);rejected.add(section);}
        }
    }
    public static void invalidateNative(ChunkAccess chunk){
        var k=key(chunk);boolean changed=false;
        if(k!=null)synchronized(rows){
            if(stored.contains(k))return;
            changed=provisional.remove(k);changed|=rows.remove(k)!=null;rejected.add(k);
        }
        if(changed)chunk.setUnsaved(true);
    }
    public static boolean proves(ServerLevel level,LevelChunk chunk,StructureStart st,MarineAdaptivePiece p){
        if(st==null||!p.validMarine()||st.getChunkPos().toLong()!=p.rootKey())return false;
        String t=type(p);var target=level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(new ResourceLocation(t));if(target==null)return false;
        var root=st.getChunkPos();var resident=level.getChunkSource().getChunkNow(root.x,root.z);
        if(resident==null||resident.getStartForStructure(target)!=st)return false;
        if(!root.equals(chunk.getPos())&&!chunk.getReferencesForStructure(target).contains(root.toLong()))return false;
        var l=exact(st,t);if(l==null||rosterIndex(st,l,p)<0)return false;long need=l.need(chunk.getPos());if(need==0)return false;
        var id=new Id(level.dimension().location().toString(),t,root.toLong(),chunk.getPos().toLong(),l.digest());
        synchronized(rows){var k=key(chunk);if(provisional.contains(k)||rejected.contains(k))return false;var r=rows.get(k);var pr=r==null?null:r.get(id);return pr!=null&&pr.need()==need&&pr.complete();}
    }
    @SubscribeEvent public static void save(ChunkDataEvent.Save e){
        var c=e.getChunk();var list=new ListTag();synchronized(rows){if(rejected.contains(key(c))||provisional.contains(key(c))){e.getData().remove(KEY);return;}var r=rows.get(key(c));if(r!=null)for(var entry:r.entrySet()){
            var id=entry.getKey();var v=entry.getValue();if(!v.complete()||id.local()!=c.getPos().toLong())continue;
            var row=new CompoundTag();row.putString("Dimension",id.dimension());row.putString("Structure",id.structure());row.putLong("Root",id.root());row.putLong("Local",id.local());row.putString("Layout",id.layout());row.putLong("Mask",v.need());list.add(row);
        }}
        if(!list.isEmpty())e.getData().put(KEY,list);
    }
    @SubscribeEvent public static void load(ChunkDataEvent.Load e){
        var c=e.getChunk();var k=key(c);if(k==null)return;var list=e.getData().getList(KEY,Tag.TAG_COMPOUND);if(list.isEmpty()||list.size()>MAX)return;
        var map=new HashMap<Id,Progress>();for(int i=0;i<list.size();i++){var r=list.getCompound(i);if(!r.contains("Dimension",Tag.TAG_STRING)||!r.contains("Structure",Tag.TAG_STRING)||!r.contains("Root",Tag.TAG_LONG)||!r.contains("Local",Tag.TAG_LONG)||!r.contains("Layout",Tag.TAG_STRING)||!r.contains("Mask",Tag.TAG_LONG))return;
            long m=r.getLong("Mask"),local=r.getLong("Local");String h=r.getString("Layout");if(local!=c.getPos().toLong()||m<=0||h.length()!=64)return;
            var id=new Id(r.getString("Dimension"),r.getString("Structure"),r.getLong("Root"),local,h);if(map.put(id,new Progress(m,m))!=null)return;
        }
        synchronized(rows){if(!rejected.contains(k)&&!provisional.contains(k)){rows.put(k,map);stored.add(k);}}
    }
    private MarinePlacementWitness(){}
}
