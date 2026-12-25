package dev.riftstrata.world.wildlife;

import dev.riftstrata.Riftstrata;
import dev.riftstrata.encounter.BloodNight;
import dev.riftstrata.world.longnight.LongNightVillages;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Add the existing rare coffin revenant only to an intact natural lost village missing it. */
@Mod.EventBusSubscriber(modid=Riftstrata.ID)
public final class LostVillageCoffin {
    private LostVillageCoffin() {}

    private static final class NativeRow {
        // Registry access is deferred until a real server spawn query. NativeSpawner
        // checks membership against a second list, so this row must retain identity.
        static final MobSpawnSettings.SpawnerData ROW=
            new MobSpawnSettings.SpawnerData(LongNightCreatures.type("coffin_revenant"),4,1,1);
    }

    private static boolean enabled(ServerLevel level) {
        return level.getServer().isSameThread() && level.dimension().equals(Level.OVERWORLD)
            && level.getDifficulty()!=Difficulty.PEACEFUL && level.isNight()
            && level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING);
    }

    private static LongNightVillages.Site actualSite(ServerLevel level,BlockPos pos) {
        var site=LongNightVillages.lostSiteAt(level,pos).orElse(null);
        return site!=null&&site.intactForge(level)?site:null;
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void candidates(LevelEvent.PotentialSpawns event) {
        if (event.getMobCategory()!=MobCategory.MONSTER
                || !(event.getLevel() instanceof ServerLevel level) || !enabled(level)) return;
        var coffin=LongNightCreatures.type("coffin_revenant");
        if (coffin==null) return;
        for (var row:event.getSpawnerDataList()) if (row.type==coffin) return;
        if (actualSite(level,event.getPos())!=null) event.addSpawnerData(NativeRow.ROW);
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void localCap(MobSpawnEvent.PositionCheck event) {
        if (event.getResult()!=Event.Result.DEFAULT || event.getSpawnType()!=MobSpawnType.NATURAL
                || !(event.getEntity() instanceof LongNightBeast.Coffin)
                || !(event.getLevel() instanceof ServerLevel level) || !enabled(level)) return;
        var pos=BlockPos.containing(event.getX(),event.getY(),event.getZ());
        var coffin=LongNightCreatures.type("coffin_revenant");
        if (level.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4)==null) return;
        // Preserve all previously eligible ordinary biome paths.
        for (var row:level.getBiome(pos).value().getMobSettings().getMobs(MobCategory.MONSTER).unwrap())
            if (row.type==coffin) return;
        var site=actualSite(level,pos);
        if (site==null) return;
        var b=site.bounds();
        var area=new AABB(b.minX(),b.minY(),b.minZ(),b.maxX()+1,b.maxY()+1,b.maxZ()+1);
        // Only the new local ordinary candidate is capped. The existing event scheduler
        // neither receives this NATURAL callback nor contributes its tagged mobs.
        if (level.getEntitiesOfClass(LongNightBeast.Coffin.class,area,
                m -> m.isAlive() && !BloodNight.hasSpawnMarker(m)).size()>=2)
            event.setResult(Event.Result.DENY);
    }
}
