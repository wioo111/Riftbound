package dev.riftstrata.world.lostvillage;

import java.io.IOException;
import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.levelgen.feature.treedecorators.TreeDecorator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** A native bee-nest candidate may not occupy an already written, explicitly
 * authored AIR cell of this exact fresh Lost Village. Called only after the
 * vanilla decorator's two air checks, before it selects a candidate or writes
 * a nest/occupants. Leave every unproven or unrelated candidate to vanilla. */
public final class LostVillageBeeDecorationGuard {
    private static final org.slf4j.Logger LOG=com.mojang.logging.LogUtils.getLogger();
    private LostVillageBeeDecorationGuard(){}

    public static boolean allowNativeBeeCandidate(TreeDecorator.Context context,BlockPos pos){
        try{
            if(context==null||pos==null||!(context.level() instanceof WorldGenRegion region)
                ||!Level.OVERWORLD.equals(region.getLevel().dimension()))return true;
            var q=new ChunkPos(pos);
            if(!region.hasChunk(q.x,q.z))return true;
            // false means the already-supplied region only. No server chunk
            // request, ticket, generation, or recursive native plan.
            var supplied=region.getChunk(q.x,q.z,ChunkStatus.CARVERS,false);
            if(supplied==null||supplied.getClass()!=ProtoChunk.class
                ||!supplied.getPos().equals(q)||supplied.isUpgrading()||supplied.isOldNoiseGeneration()
                ||supplied.getStatus()!=ChunkStatus.CARVERS&&supplied.getStatus()!=ChunkStatus.FEATURES
                ||pos.getY()<supplied.getMinBuildHeight()||pos.getY()>=supplied.getMaxBuildHeight())return true;
            var proto=(ProtoChunk)supplied;
            var witness=LostVillageProductionWitness.localWitness(region.getLevel(),proto).orElse(null);
            if(witness==null||!witness.fresh()||!witness.chunk().equals(q)||!witness.instance().valid())return true;
            var i=witness.instance();var local=i.local(pos);
            if(!LostVillageProductionSource.inSource(local))return true;
            int x=local.getX(),y=local.getY(),z=local.getZ();
            var source=LostVillageProductionSource.metadata();
            int low=source.lower(x,z),high=source.upper(x,z);
            if(low>high||high>=LostVillageProductionSource.HEIGHT||y<low||y>high+3)return true;
            var tile=LostVillageProductionSource.tile(x&~15,z&~15);
            if(tile.state(x,y,z)!=0||!proto.getBlockState(pos).isAir())return true;
            // Do not instantiate a pending block entity or inspect its payload.
            if(proto.getBlockEntityNbt(pos)!=null||proto.getBlockEntities().containsKey(pos))return true;
            // Native exact owner root and foreign piece metadata already
            // supplied to the region; unknown metadata preserves vanilla.
            var foreign=new ArrayList<BoundingBox>();
            if(!LostVillageProductionPiece.clearForeign(region,proto,i,foreign))return true;
            for(var box:foreign)if(box.isInside(pos))return true;
            // Native radius diagnostics must not run for unrelated candidates.
            if(!region.ensureCanWrite(pos))return true;
            LOG.info("RIFTSTRATA_LOST_VILLAGE_NATIVE_BEE_CANDIDATE_GUARD root={} chunk={} center={} pos={} local={} status={}",
                i.root(),q,region.getCenter(),pos,local,proto.getStatus());
            return false;
        }catch(IOException|RuntimeException|LinkageError unknown){
            // A failed proof never becomes an exclusion of vanilla decoration.
            return true;
        }
    }
}
