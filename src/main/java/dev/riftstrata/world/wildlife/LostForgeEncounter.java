package dev.riftstrata.world.wildlife;

import dev.riftstrata.Riftstrata;
import dev.riftstrata.world.longnight.LongNightVillages;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.BaseSpawner;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** One optional authored forge encounter; vanilla spawner owns all spawn attempts. */
@Mod.EventBusSubscriber(modid=Riftstrata.ID)
public final class LostForgeEncounter {
    private static final String MARK="RiftstrataLostForgeCage";
    private static final String SPENT="RiftstrataLostForgeSpent";
    private static final BlockPos CAGE=new BlockPos(13,6,15);
    private static final BlockPos SMITH_ANVIL=new BlockPos(15,6,14);
    private static final BlockPos CHURCH_BELL=new BlockPos(4,6,12);
    // Server thread only; one transient entry per deferred insertion check.
    private static final Set<BaseSpawner> PENDING=Collections.newSetFromMap(new WeakHashMap<>());
    private LostForgeEncounter() {}

    private static SpawnerBlockEntity marked(BaseSpawner spawner) {
        return spawner!=null && spawner.getSpawnerBlockEntity() instanceof SpawnerBlockEntity be
            && be.getSpawner()==spawner && be.getPersistentData().getByte(MARK)==1 ? be : null;
    }
    private static LongNightVillages.Site authored(ServerLevel level,SpawnerBlockEntity be) {
        var at=be.getBlockPos();
        if (be.getLevel()!=level || be.isRemoved() || level.isOutsideBuildHeight(at)
                || !level.getWorldBorder().isWithinBounds(at)) return null;
        var chunk=level.getChunkSource().getChunkNow(at.getX()>>4,at.getZ()>>4);
        if (chunk==null || chunk.getBlockEntity(at)!=be || !chunk.getBlockState(at).is(Blocks.SPAWNER)
                || be.getPersistentData().getByte(MARK)!=1) return null;
        var site=LongNightVillages.lostSiteAt(level,at).orElse(null);
        return site!=null && site.anchor(CAGE).equals(at) ? site : null;
    }
    private static boolean intact(ServerLevel level,LongNightVillages.Site site) {
        var anvil=site.anchor(SMITH_ANVIL);
        var bell=site.anchor(CHURCH_BELL);
        var ac=level.getChunkSource().getChunkNow(anvil.getX()>>4,anvil.getZ()>>4);
        var bc=level.getChunkSource().getChunkNow(bell.getX()>>4,bell.getZ()>>4);
        return ac!=null && bc!=null && ac.getBlockState(anvil).is(BlockTags.ANVIL)
            && bc.getBlockState(bell).is(Blocks.BELL)
            && ac.getBlockState(anvil.below()).is(Blocks.MOSSY_COBBLESTONE)
            && bc.getBlockState(bell.below()).is(Blocks.MOSSY_COBBLESTONE);
    }
    private static AABB room(LongNightVillages.Site site) {
        var a=site.anchor(new BlockPos(10,6,11));
        var b=site.anchor(new BlockPos(15,6,16));
        return new AABB(Math.min(a.getX(),b.getX()),a.getY(),Math.min(a.getZ(),b.getZ()),
            Math.max(a.getX(),b.getX())+1,a.getY()+2,Math.max(a.getZ(),b.getZ())+1);
    }
    private static boolean insideFeet(AABB room,BlockPos feet) {
        return feet.getY()==(int)room.minY && room.contains(Vec3.atCenterOf(feet));
    }
    private static boolean legalFeet(ServerLevel level,BlockPos feet) {
        var chunk=level.getChunkSource().getChunkNow(feet.getX()>>4,feet.getZ()>>4);
        return chunk!=null && !level.isOutsideBuildHeight(feet.above())
            && level.getWorldBorder().isWithinBounds(feet)
            && chunk.getBlockState(feet).isAir() && chunk.getBlockState(feet.above()).isAir()
            && chunk.getBlockState(feet.below()).is(Blocks.MOSSY_COBBLESTONE)
            && chunk.getFluidState(feet).isEmpty() && chunk.getFluidState(feet.above()).isEmpty();
    }
    private static boolean legalSpawn(ServerLevel level,AABB room,LongNightBeast.Coffin mob) {
        // Native BaseSpawner chooses y-1, y or y+1. Admit only the original floor
        // or one unobstructed gravity step directly above that same supported floor.
        double drop=mob.getY()-room.minY;
        if (drop<0 || drop>1) return false;
        var landing=BlockPos.containing(mob.getX(),room.minY,mob.getZ());
        if (!insideFeet(room,landing) || !legalFeet(level,landing)) return false;
        var chunk=level.getChunkSource().getChunkNow(landing.getX()>>4,landing.getZ()>>4);
        if (drop>0 && (level.isOutsideBuildHeight(landing.above(2))
                || !chunk.getBlockState(landing.above(2)).isAir()
                || !chunk.getFluidState(landing.above(2)).isEmpty())) return false;
        var sweep=mob.getBoundingBox().expandTowards(0,-drop,0);
        if (sweep.minX<room.minX || sweep.maxX>room.maxX || sweep.minZ<room.minZ
                || sweep.maxZ>room.maxZ || !level.getWorldBorder().isWithinBounds(sweep)) return false;
        int minX=(int)Math.floor(sweep.minX)-1,maxX=(int)Math.floor(sweep.maxX)+1;
        int minZ=(int)Math.floor(sweep.minZ)-1,maxZ=(int)Math.floor(sweep.maxZ)+1;
        for (int x=minX>>4;x<=maxX>>4;x++) for (int z=minZ>>4;z<=maxZ>>4;z++)
            if (level.getChunkSource().getChunkNow(x,z)==null) return false;
        return level.noCollision(mob,sweep) && !level.containsAnyLiquid(sweep);
    }
    private static boolean visitor(ServerLevel level,AABB room,BlockPos cage) {
        return !level.getEntitiesOfClass(ServerPlayer.class,room,p -> p.isAlive() && !p.isRemoved()
            && !p.isCreative() && !p.isSpectator() && !(p instanceof FakePlayer) && p.onGround()
            && insideFeet(room,p.blockPosition()) && p.distanceToSqr(Vec3.atCenterOf(cage))<=16).isEmpty();
    }
    private static boolean clearCoffins(ServerLevel level,LongNightVillages.Site site) {
        var b=site.piece().getBoundingBox();
        var area=new AABB(b.minX(),b.minY(),b.minZ(),b.maxX()+1,b.maxY()+1,b.maxZ()+1).inflate(4);
        return level.getEntitiesOfClass(LongNightBeast.Coffin.class,area,m -> m.isAlive()&&!m.isRemoved()).isEmpty();
    }

    private static boolean validAttempt(ServerLevel level,LongNightVillages.Site site,
            SpawnerBlockEntity be,LongNightBeast.Coffin mob) {
        return site!=null && level.dimension().equals(Level.OVERWORLD)
            && level.getDifficulty()!=Difficulty.PEACEFUL
            && level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)
            && !PENDING.contains(be.getSpawner()) && !be.getPersistentData().getBoolean(SPENT)
            && intact(level,site) && legalSpawn(level,room(site),mob)
            && visitor(level,room(site),be.getBlockPos()) && clearCoffins(level,site);
    }

    @SubscribeEvent(priority=EventPriority.LOWEST,receiveCanceled=true)
    public static void finalized(MobSpawnEvent.FinalizeSpawn event) {
        if (event.getSpawnType()!=MobSpawnType.SPAWNER || !(event.getEntity() instanceof LongNightBeast.Coffin mob)
                || !(event.getLevel() instanceof ServerLevel level) || !level.getServer().isSameThread()) return;
        var spawner=event.getSpawner();
        var be=marked(spawner);
        if (be==null || event.isSpawnCancelled()) return;
        // Forge 47.3.0 native spawner PositionCheck omits its BaseSpawner.
        // This actual source-bearing FinalizeSpawn owns scene admission before insertion.
        if (!validAttempt(level,authored(level,be),be,mob) || !PENDING.add(spawner)) {
            event.setSpawnCancelled(true);
            return;
        }
        var server=level.getServer();
        var uuid=mob.getUUID();
        var at=be.getBlockPos().immutable();
        // Forge cancellation may skip finalizeSpawn without cancelling insertion.
        // Only the native, live identity after the actual add can consume this cage.
        server.tell(new TickTask(server.getTickCount(),()->{
            try {
                if (event.isSpawnCancelled() || level.getEntity(uuid)!=mob || !mob.isAlive()
                        || mob.isRemoved() || mob.level()!=level || marked(spawner)!=be
                        || authored(level,be)==null || !at.equals(be.getBlockPos())) return;
                // The confirmed live encounter is spent even if another mod declines
                // the block conversion. Store the fallback on this exact original BE only.
                be.getPersistentData().putBoolean(SPENT,true);
                be.setChanged();
                // No break operation, item loss or XP. The same author block alone collapses.
                boolean replaced=level.setBlock(at,Blocks.MOSSY_COBBLESTONE.defaultBlockState(),Block.UPDATE_ALL);
                var chunk=level.getChunkSource().getChunkNow(at.getX()>>4,at.getZ()>>4);
                if (!replaced || chunk==null || !chunk.getBlockState(at).is(Blocks.MOSSY_COBBLESTONE))
                    com.mojang.logging.LogUtils.getLogger().warn("Lost forge encounter {} spent but cage conversion was not confirmed",at);
            } finally { PENDING.remove(spawner); }
        }));
    }
}
