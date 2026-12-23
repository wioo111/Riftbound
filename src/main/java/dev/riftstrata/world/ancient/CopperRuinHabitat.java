package dev.riftstrata.world.ancient;

import dev.riftstrata.world.wildlife.CourtBellHabitat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;
import java.util.ArrayList;

/** Rare existing-structure resident. Never search, generate or ticket a remote chunk. */
final class CopperRuinHabitat {
    private static final ResourceLocation FAR_RIFT = new ResourceLocation("riftstrata","far_rift");
    private static final ResourceLocation[] OVERWORLD = {new ResourceLocation("riftstrata","shallow_library"),new ResourceLocation("riftstrata","expansion_prison")};
    static boolean canSpawn(EntityType<CopperSentinel> type,ServerLevelAccessor world,MobSpawnType reason,BlockPos feet,RandomSource random) {
        if(reason!=MobSpawnType.NATURAL && reason!=MobSpawnType.CHUNK_GENERATION)return true;
        if(reason==MobSpawnType.CHUNK_GENERATION)return false;
        ServerLevel level=world.getLevel();
        if(level.getDifficulty()==Difficulty.PEACEFUL || !level.getWorldBorder().isWithinBounds(feet))return false;
        var local=level.getChunkSource().getChunkNow(feet.getX()>>4,feet.getZ()>>4);
        if(local==null || level.isOutsideBuildHeight(feet.below()) || level.isOutsideBuildHeight(feet.above()))return false;
        var floor=local.getBlockState(feet.below());
        if(!(floor.is(Blocks.STONE_BRICKS)||floor.is(Blocks.CRACKED_STONE_BRICKS)||floor.is(Blocks.DEEPSLATE_BRICKS)
                ||floor.is(Blocks.DEEPSLATE_TILES)||floor.is(Blocks.POLISHED_ANDESITE)||floor.is(Blocks.SMOOTH_BASALT)
                ||floor.is(Blocks.POLISHED_BLACKSTONE_BRICKS)||floor.is(Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS)
                ||floor.is(Blocks.YELLOW_TERRACOTTA)||floor.is(Blocks.POLISHED_DEEPSLATE))
                || !floor.isFaceSturdy(EmptyBlockGetter.INSTANCE,feet.below(),Direction.UP)
                || !local.getBlockState(feet).isAir() || !local.getBlockState(feet.above()).isAir())return false;
        boolean eligible=level.dimension().location().equals(FAR_RIFT)?CourtBellHabitat.isInsidePalaceWing(level,feet)
                : Level.OVERWORLD.equals(level.dimension()) && insideLocalRuin(level,feet);
        if(!eligible)return false;
        var others=new ArrayList<CopperSentinel>(1);
        level.getEntities(EntityTypeTest.forClass(CopperSentinel.class),new AABB(feet).inflate(12),
                CopperSentinel::isAlive,others,1);
        return others.isEmpty();
    }
    static boolean canScavengerSpawn(EntityType<RuinScavenger> type,ServerLevelAccessor world,MobSpawnType reason,BlockPos feet,RandomSource random){
        if(reason!=MobSpawnType.NATURAL && reason!=MobSpawnType.CHUNK_GENERATION)return true;
        if(reason==MobSpawnType.CHUNK_GENERATION)return false;
        ServerLevel level=world.getLevel();
        if(!level.dimension().location().equals(FAR_RIFT) || !CourtBellHabitat.isInsidePalaceWing(level,feet))return false;
        // Real rubble within two blocks, no artificial debris or structure changes.
        boolean rubble=false;
        for(int dx=-2;dx<=2;dx+=2)for(int dz=-2;dz<=2;dz+=2){
            BlockPos p=feet.offset(dx,-1,dz);
            if(!level.hasChunkAt(p))continue;
            var below=level.getBlockState(p);
            if(below.is(Blocks.MOSS_BLOCK)||below.is(Blocks.GRAVEL)||below.is(Blocks.TUFF)
                    ||below.is(Blocks.CRACKED_DEEPSLATE_BRICKS)||below.is(Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS))rubble=true;
        }
        if(!rubble)return false;
        var others=new ArrayList<RuinScavenger>(1);
        level.getEntities(EntityTypeTest.forClass(RuinScavenger.class),new AABB(feet).inflate(14),
                RuinScavenger::isAlive,others,1);
        return others.isEmpty();
    }
    private static boolean insideLocalRuin(ServerLevel level,BlockPos feet){
        var chunks=level.getChunkSource();
        var local=chunks.getChunkNow(feet.getX()>>4,feet.getZ()>>4);
        if(local==null)return false;
        var regs=level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        for(var id:OVERWORLD) {
            var structure=regs.get(id);
            if(structure==null)continue;
            if(contains(local.getStartForStructure(structure),feet))return true;
            var refs=local.getReferencesForStructure(structure);
            if(refs.size()>8)continue;
            for(var it=refs.iterator();it.hasNext();){
                long ref=it.nextLong();
                if(ref==local.getPos().toLong())continue;
                var start=chunks.getChunkNow(ChunkPos.getX(ref),ChunkPos.getZ(ref));
                if(start!=null && contains(start.getStartForStructure(structure),feet))return true;
            }
        }
        return false;
    }
    private static boolean contains(StructureStart start,BlockPos feet){
        if(start==null || !start.isValid() || start.getPieces().size()>16)return false;
        for(var piece:start.getPieces())if(piece.getBoundingBox().isInside(feet))return true;
        return false;
    }
}
