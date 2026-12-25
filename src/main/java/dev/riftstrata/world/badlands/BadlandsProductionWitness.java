package dev.riftstrata.world.badlands;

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
public final class BadlandsProductionWitness {
    private static final String KEY="RiftstrataBadlandsProduction";
    private static final ResourceLocation STRUCTURE=new ResourceLocation("riftstrata","wild_badlands_settlement");
    private record Witness(BadlandsProductionTown.Instance instance,ChunkPos chunk,String dimension){}
    private static final Map<LevelChunkSection,Witness> local=Collections.synchronizedMap(new WeakHashMap<>());
    private static LevelChunkSection key(ChunkAccess c){var s=c.getSections();return s.length==0?null:s[0];}
    private static boolean inFootprint(BadlandsProductionTown.Instance i,ChunkPos q){
        var p=i.local(new BlockPos(q.getMiddleBlockX(),i.origin().getY(),q.getMiddleBlockZ()));
        if(p.getX()>=0&&p.getX()<224&&p.getZ()>=0&&p.getZ()<224)return true;
        return p.getX()>=64&&p.getX()<80&&p.getZ()>=224&&p.getZ()<(i.adaptiveApproachMode()==3?256:240);
    }
    static void note(ServerLevel level,ChunkAccess supplied,BadlandsProductionTown.Instance i){
        var key=key(supplied);if(key!=null&&inFootprint(i,supplied.getPos()))
            local.put(key,new Witness(i,supplied.getPos(),level.dimension().location().toString()));
    }
    @SubscribeEvent public static void save(ChunkDataEvent.Save e){
        var c=e.getChunk();var k=key(c);var row=k==null?null:local.get(k);
        if(row==null||!row.chunk().equals(c.getPos())||!inFootprint(row.instance(),row.chunk()))return;
        var tag=row.instance().save();tag.putInt("LocalChunkX",row.chunk().x);tag.putInt("LocalChunkZ",row.chunk().z);
        tag.putString("Dimension",row.dimension());e.getData().put(KEY,tag);
    }
    @SubscribeEvent public static void load(ChunkDataEvent.Load e){
        var c=e.getChunk();var k=key(c);if(k==null)return;
        var d=e.getData();if(!d.contains(KEY,Tag.TAG_COMPOUND))return;
        var tag=d.getCompound(KEY);var i=BadlandsProductionTown.Instance.read(tag);
        if(i.isEmpty()||!tag.contains("LocalChunkX",Tag.TAG_INT)||!tag.contains("LocalChunkZ",Tag.TAG_INT)
            ||!tag.contains("Dimension",Tag.TAG_STRING))return;
        ChunkPos q=new ChunkPos(tag.getInt("LocalChunkX"),tag.getInt("LocalChunkZ"));
        if(!q.equals(c.getPos())||!inFootprint(i.get(),q))return;
        local.put(k,new Witness(i.get(),q,tag.getString("Dimension")));
    }
    public static Optional<BadlandsProductionTown.Instance> loadedInstance(ServerLevel level,LevelChunk chunk){
        var k=key(chunk);var row=k==null?null:local.get(k);
        if(row==null||!row.chunk().equals(chunk.getPos())||!row.dimension().equals(level.dimension().location().toString())
            ||!inFootprint(row.instance(),row.chunk()))return Optional.empty();
        var key=level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(STRUCTURE);
        if(key==null)return Optional.empty();
        var refs=chunk.getAllReferences().get(key);if(refs==null||!refs.contains(row.instance().root().toLong()))return Optional.empty();
        var root=row.instance().root();var resident=level.getChunkSource().getChunkNow(root.x,root.z);
        if(resident!=null&&!BadlandsProductionTown.fromStart(resident.getStartForStructure(key)).filter(row.instance()::equals).isPresent())return Optional.empty();
        return Optional.of(row.instance());
    }
}
