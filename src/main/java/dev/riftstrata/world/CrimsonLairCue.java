package dev.riftstrata.world;

import dev.riftstrata.Riftstrata;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.level.BlockEvent;
import org.joml.Vector3f;

/** The original Crimson pressure lanes warn locally; no ticking, geometric movement, or chunk starts. */
public final class CrimsonLairCue {
    private static final ResourceLocation NEST = new ResourceLocation(Riftstrata.ID,"crimson_nest");
    private static final DustParticleOptions DUST = new DustParticleOptions(new Vector3f(.67F,.078F,.12F),1.1F);
    private static final int[][] PLATES={{11,94,13},{19,94,17},{15,94,20}};
    private static final WeakHashMap<ServerPlayer,Long> LAST=new WeakHashMap<>();
    private CrimsonLairCue() {}
    public static void register(){MinecraftForge.EVENT_BUS.addListener(CrimsonLairCue::pulse);}

    private static void pulse(BlockEvent.NeighborNotifyEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)||level.dimension()!=Level.OVERWORLD||event.isCanceled())return;
        var q=event.getPos();
        // Use the live state: queued neighbour notifications for a released plate are not warnings.
        var reference=level.getChunkSource().getChunkNow(q.getX()>>4,q.getZ()>>4);
        if(reference==null)return;
        var state=reference.getBlockState(q);
        if(!state.is(Blocks.STONE_PRESSURE_PLATE)||!state.getValue(BlockStateProperties.POWERED))return;
        long now=level.getGameTime();boolean listener=false;
        for(var player:level.players())if(!player.isSpectator()&&player.distanceToSqr(q.getX()+.5,q.getY()+.5,q.getZ()+.5)<=12*12
              &&now-LAST.getOrDefault(player,Long.MIN_VALUE/2)>=80){listener=true;break;}
        if(!listener||!canonical(level,reference,q))return;
        for(var player:level.players()){
            if(player.isSpectator()||player.distanceToSqr(q.getX()+.5,q.getY()+.5,q.getZ()+.5)>12*12
                ||now-LAST.getOrDefault(player,Long.MIN_VALUE/2)<80)continue;
            LAST.put(player,now);
            player.connection.send(new ClientboundSoundPacket(Holder.direct(SoundEvents.WARDEN_HEARTBEAT),
               SoundSource.HOSTILE,q.getX()+.5,q.getY()+.6,q.getZ()+.5,.55F,.72F,now^q.asLong()));
            for(int n=0;n<6;n++){
                double a=n*Math.PI/3,dx=Math.cos(a),dz=Math.sin(a);
                level.sendParticles(player,DUST,false,q.getX()+.5+dx*1.16,q.getY()+.6,q.getZ()+.5+dz*1.16,
                   0,-dx*.16,-.02,-dz*.16,1);
            }
        }
    }
    private static boolean canonical(ServerLevel level,net.minecraft.world.level.chunk.LevelChunk reference,BlockPos q){
        var key=level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(NEST);
        if(key==null)return false;
        var refs=reference.getAllReferences().get(key);
        if(refs==null||refs.isEmpty()||refs.size()>4)return false;
        for(long pair:refs){
            var pos=new ChunkPos(pair);
            var owner=level.getChunkSource().getChunkNow(pos.x,pos.z);
            if(owner==null)continue;
            var start=owner.getAllStarts().get(key);
            // B1 is one shell with optional bounded entry collars. Scope only the authored main piece.
            if(start==null||!start.isValid()||start.getPieces().isEmpty()||start.getPieces().size()>3
                ||!(start.getPieces().get(0) instanceof PoolElementStructurePiece p)||!p.getBoundingBox().isInside(q)
                ||!(p.getElement() instanceof SinglePoolElement el))continue;
            var encoded=SinglePoolElement.CODEC.encodeStart(RegistryOps.create(NbtOps.INSTANCE,level.registryAccess()),el).result();
            if(encoded.isEmpty()||!(encoded.get() instanceof CompoundTag typed))continue;
            var id=typed.getString("location");
            if(!id.equals("riftstrata:world/corruption/nest_deep_0")&&!id.equals("riftstrata:world/corruption/nest_deep_1"))continue;
            for(var plate:PLATES)
                if(p.getPosition().offset(new BlockPos(plate[0],plate[1],plate[2]).rotate(p.getRotation())).equals(q))return true;
        }
        return false;
    }
}
