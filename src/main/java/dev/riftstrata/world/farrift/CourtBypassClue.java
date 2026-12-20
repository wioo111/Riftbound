package dev.riftstrata.world.farrift;

import dev.riftstrata.Riftstrata;
import java.util.HashMap;
import java.util.LinkedHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** An already-present route can be revealed after Court victory; sandbox access never depends on it. */
@Mod.EventBusSubscriber(modid=Riftstrata.ID)
public final class CourtBypassClue {
    private static final ResourceLocation REALM=new ResourceLocation(Riftstrata.ID,"far_rift");
    private static final ResourceLocation PALACE=new ResourceLocation(Riftstrata.ID,"far_rift/sites/collapsed_palace");
    private static final ResourceLocation VICTORY=new ResourceLocation(Riftstrata.ID,"court_lord_defeated");
    private static final BlockPos LAMP=new BlockPos(6,1,8);

    private CourtBypassClue() {}
    @SubscribeEvent public static void inspect(PlayerInteractEvent.RightClickBlock event){
        if(!(event.getEntity() instanceof ServerPlayer player)||player instanceof FakePlayer
            ||!(player.level() instanceof ServerLevel level)||!level.dimension().location().equals(REALM)
            ||!player.isAlive()||player.isSpectator()||!player.isShiftKeyDown()||event.getHand()!=InteractionHand.MAIN_HAND
            ||!event.getItemStack().isEmpty()||player.distanceToSqr(Vec3.atCenterOf(event.getPos()))>25)return;
        var part=anchored(level,event.getPos());
        if(part==null)return;
        var complete=level.getServer().getAdvancements().getAdvancement(VICTORY);
        if(complete==null||!player.getAdvancements().getOrStartProgress(complete).isDone())return;

        var found=new HashMap<Long,LevelChunk>();
        var states=new HashMap<BlockPos,CourtBypassPath.Cell>();
        var path=CourtBypassPath.find((x,y,z)->{
            var p=CollapsedPalaceStructure.world(part.getPosition(),part.getRotation(),x,y,z);
            return states.computeIfAbsent(p,k->sample(level,k,found));
        });
        if(path.isEmpty())return;
        int shown=Math.min(8,path.size());
        for(int i=0;i<shown;i++){
            int atIndex=shown==1?0:i*(path.size()-1)/(shown-1);
            var s=path.get(atIndex);
            var at=CollapsedPalaceStructure.world(part.getPosition(),part.getRotation(),s.x(),s.y(),s.z());
            level.sendParticles(player,ParticleTypes.END_ROD,false,at.getX()+.5,at.getY()+.65,at.getZ()+.5,
                2,.07,.08,.07,.005);
        }
        player.displayClientMessage(Component.translatable("riftstrata.court_bypass.revealed"),true);
        event.setCancellationResult(InteractionResult.CONSUME);
        event.setCanceled(true);
    }

    private static CourtBypassPath.Cell sample(ServerLevel level,BlockPos pos,HashMap<Long,LevelChunk> found){
        var blocked=CourtBypassPath.Cell.BLOCKED;
        if(level.isOutsideBuildHeight(pos)||!level.getWorldBorder().isWithinBounds(pos))return blocked;
        int cx=pos.getX()>>4,cz=pos.getZ()>>4;long key=ChunkPos.asLong(cx,cz);
        if(!found.containsKey(key))found.put(key,level.getChunkSource().getChunkNow(cx,cz));
        var chunk=found.get(key);
        if(chunk==null)return blocked;
        var s=chunk.getBlockState(pos);
        if(!s.getFluidState().isEmpty())return blocked;
        if(s.isAir())return CourtBypassPath.Cell.AIR;
        if(s.is(Blocks.END_STONE)||s.is(Blocks.SMOOTH_BASALT))return CourtBypassPath.Cell.FLOOR;
        return blocked;
    }

    private static PoolElementStructurePiece anchored(ServerLevel level,BlockPos pos){
        if(level.isOutsideBuildHeight(pos)||!level.getWorldBorder().isWithinBounds(pos))return null;
        var chunkSource=level.getChunkSource();
        var at=chunkSource.getChunkNow(pos.getX()>>4,pos.getZ()>>4);
        if(at==null||!at.getBlockState(pos).is(Blocks.SEA_LANTERN)||!at.getBlockState(pos.below()).is(Blocks.SMOOTH_BASALT))return null;
        var structure=level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(PALACE);
        if(!(structure instanceof CollapsedPalaceStructure))return null;
        var refs=at.getReferencesForStructure(structure);
        if(refs.size()>4)return null;
        var candidates=new LinkedHashSet<Long>();candidates.add(at.getPos().toLong());
        for(var iter=refs.iterator();iter.hasNext();)candidates.add(iter.nextLong());
        PoolElementStructurePiece match=null;
        for(long key:candidates){
            var owner=chunkSource.getChunkNow(ChunkPos.getX(key),ChunkPos.getZ(key));
            if(owner==null)continue;
            var start=owner.getStartForStructure(structure);
            if(start==null||!start.isValid()||start.getStructure()!=structure||start.getChunkPos().toLong()!=key
                ||start.getPieces().size()!=1||!(start.getPieces().get(0) instanceof PoolElementStructurePiece part)
                ||!part.getBoundingBox().isInside(pos)||part.getElement().getClass()!=SinglePoolElement.class
                ||!CollapsedPalaceStructure.matches(part.getBoundingBox(),part.getPosition(),part.getRotation())
                ||!CollapsedPalaceStructure.world(part.getPosition(),part.getRotation(),LAMP.getX(),LAMP.getY(),LAMP.getZ()).equals(pos))
                continue;
            var coded=SinglePoolElement.CODEC.encodeStart(RegistryOps.create(NbtOps.INSTANCE,level.registryAccess()),
                (SinglePoolElement)part.getElement()).result();
            if(coded.isEmpty()||!(coded.get() instanceof CompoundTag tag)
                ||!tag.getString("location").equals(PALACE.toString())
                ||!tag.getString("processors").equals("minecraft:empty")
                ||!tag.getString("projection").equals("rigid"))continue;
            if(match!=null)return null;
            match=part;
        }
        return match;
    }
}
