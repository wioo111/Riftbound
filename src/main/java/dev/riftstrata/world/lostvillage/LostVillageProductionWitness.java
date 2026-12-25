package dev.riftstrata.world.lostvillage;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraftforge.event.level.ChunkDataEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Local source completion witness persists with the actual native fresh chunk.
 * Section identity spans ProtoChunk -> LevelChunk without a permanent coordinate cache.
 * Edge cues do not acquire the remote root; if it is already resident, exact native identity must agree. */
@Mod.EventBusSubscriber(modid="riftstrata")
public final class LostVillageProductionWitness {
    private static final String KEY="RiftstrataLostVillageProduction";
    private static final ResourceLocation STRUCTURE=new ResourceLocation("riftstrata","long_night/lost_village");
    record Witness(LostVillageProductionStructure.Instance instance,ChunkPos chunk,String dimension,Map<BlockPos,Integer> footings,boolean fresh,boolean lateVerified){
        Witness {footings=Map.copyOf(footings);}
    }
    private static final Map<LevelChunkSection,Witness> local=Collections.synchronizedMap(new WeakHashMap<>());
    static LevelChunkSection key(ChunkAccess c){var s=c.getSections();return s.length==0?null:s[0];}
    private static boolean inFootprint(LostVillageProductionStructure.Instance i,ChunkPos q){
        var p=i.local(new BlockPos(q.getMiddleBlockX(),i.origin().getY(),q.getMiddleBlockZ()));
        if(p.getX()>=0&&p.getX()<144&&p.getZ()>=0&&p.getZ()<144)return true;
        return p.getX()>=48&&p.getX()<80&&p.getZ()>=144&&p.getZ()<(i.adaptiveApproachMode()==3?176:160);
    }
    static void note(ServerLevel level,ChunkAccess supplied,LostVillageProductionStructure.Instance i,Map<BlockPos,Integer> footings){
        var key=key(supplied);if(key!=null&&inFootprint(i,supplied.getPos()))
            local.put(key,new Witness(i,supplied.getPos(),level.dimension().location().toString(),footings,true,false));
    }
    @SubscribeEvent public static void save(ChunkDataEvent.Save e){
        var c=e.getChunk();var k=key(c);var row=k==null?null:local.get(k);
        if(row==null||!row.chunk().equals(c.getPos())||!inFootprint(row.instance(),row.chunk()))return;
        var tag=row.instance().save();tag.putInt("LocalChunkX",row.chunk().x);tag.putInt("LocalChunkZ",row.chunk().z);
        tag.putString("Dimension",row.dimension());tag.putBoolean("LateVerified",row.lateVerified());e.getData().put(KEY,tag);
    }
    @SubscribeEvent public static void load(ChunkDataEvent.Load e){
        var c=e.getChunk();var k=key(c);if(k==null)return;
        var d=e.getData();if(!d.contains(KEY,Tag.TAG_COMPOUND))return;
        var tag=d.getCompound(KEY);var i=LostVillageProductionStructure.Instance.read(tag);
        if(i.isEmpty()||!tag.contains("LocalChunkX",Tag.TAG_INT)||!tag.contains("LocalChunkZ",Tag.TAG_INT)
            ||!tag.contains("Dimension",Tag.TAG_STRING))return;
        ChunkPos q=new ChunkPos(tag.getInt("LocalChunkX"),tag.getInt("LocalChunkZ"));
        if(!q.equals(c.getPos())||!inFootprint(i.get(),q))return;
        local.put(k,new Witness(i.get(),q,tag.getString("Dimension"),Map.of(),false,tag.getBoolean("LateVerified")));
    }
    static Optional<Witness> localWitness(ServerLevel level,ChunkAccess chunk){
        var k=key(chunk);var row=k==null?null:local.get(k);
        if(row==null||!row.chunk().equals(chunk.getPos())||!row.dimension().equals(level.dimension().location().toString())
            ||!inFootprint(row.instance(),row.chunk()))return Optional.empty();
        var key=level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(STRUCTURE);
        if(key==null)return Optional.empty();
        var refs=chunk.getAllReferences().get(key);return refs!=null&&refs.contains(row.instance().root().toLong())?Optional.of(row):Optional.empty();
    }
    static void noteLate(ChunkAccess chunk,Witness before){
        var k=key(chunk);if(k!=null)local.computeIfPresent(k,(ignored,current)->current.equals(before)?
            new Witness(current.instance(),current.chunk(),current.dimension(),Map.of(),current.fresh(),true):current);
    }
    public static Optional<LostVillageProductionStructure.Instance> loadedInstance(ServerLevel level,LevelChunk chunk){
        var w=localWitness(level,chunk);if(w.isEmpty())return Optional.empty();var row=w.get();if(!row.lateVerified())return Optional.empty();
        var key=level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(STRUCTURE);
        var root=row.instance().root();var resident=level.getChunkSource().getChunkNow(root.x,root.z);
        if(resident!=null&&!LostVillageProductionStructure.fromStart(resident.getStartForStructure(key)).filter(row.instance()::equals).isPresent())return Optional.empty();
        return Optional.of(row.instance());
    }
}
