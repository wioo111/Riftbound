package dev.riftbound.qa.riftlife;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** QA-only read-only native event observer. Do not package with Riftbound releases. */
@Mod(FarRiftSpawnObserver.ID)
@Mod.EventBusSubscriber(modid=FarRiftSpawnObserver.ID,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class FarRiftSpawnObserver {
    static final String ID="farriftspawnqa";
    private static final Logger LOG=LoggerFactory.getLogger(ID);
    private static final ResourceLocation FAR=new ResourceLocation("riftbound","far_rift");
    private static final Set<String> WATCHED=Set.of("star_deer","crystal_butterfly","floating_whale","rock_shell",
            "rift_hound","void_eel","lost_sentinel","court_guard");
    private static final Map<ServerLevel,SpawnTraceLedger> WORLD=new IdentityHashMap<>();
    private static final Set<ServerLevel> CLOSED=java.util.Collections.newSetFromMap(new WeakHashMap<>());
    private static final int MAX_DETAIL_LINES=160, VERIFY_PER_END=24;
    private static final RunTally TALLY=new RunTally(MAX_DETAIL_LINES);

    public FarRiftSpawnObserver() {
        LOG.info("FRLIFE_QA read-only observer installed allowlisted={} detail_limit={}",WATCHED.size(),MAX_DETAIL_LINES);
    }

    private static boolean far(ServerLevel level) { return FAR.equals(level.dimension().location()); }

    private static String watched(Entity entity) {
        var id=ForgeRegistries.ENTITY_TYPES.getKey(entity.getType());
        return id!=null && id.getNamespace().equals("riftbound") && WATCHED.contains(id.getPath())?id.toString():null;
    }

    private static synchronized SpawnTraceLedger ledger(ServerLevel level,boolean create) {
        if (CLOSED.contains(level)) return null;
        return create?WORLD.computeIfAbsent(level,key->new SpawnTraceLedger()):WORLD.get(level);
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void finalizeSpawn(MobSpawnEvent.FinalizeSpawn event) {
        if (TALLY.full() || event.isSpawnCancelled()) return;
        ServerLevel level=event.getLevel().getLevel();
        if (!far(level)) return;
        String id=watched(event.getEntity());
        if (id==null) return;
        var tracker=ledger(level,true);
        if (tracker!=null) tracker.finalized(event.getEntity().getUUID(),id,event.getSpawnType().name(),event.getEntity(),System.nanoTime());
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void joining(EntityJoinLevelEvent event) {
        if (TALLY.full() || !(event.getLevel() instanceof ServerLevel level) || !far(level)) return;
        String id=watched(event.getEntity());
        if (id==null) return;
        var tracker=ledger(level,true);
        if (tracker!=null) tracker.joining(event.getEntity().getUUID(),id,event.loadedFromDisk(),event.getEntity(),System.nanoTime());
    }

    @SubscribeEvent
    public static void end(TickEvent.LevelTickEvent event) {
        if (event.phase!=TickEvent.Phase.END || !(event.level instanceof ServerLevel level) || !far(level)) return;
        SpawnTraceLedger tracker=ledger(level,false);
        if (tracker==null) return;
        for (var j:tracker.drain(VERIFY_PER_END,System.nanoTime())) {
            Entity found=level.getEntity(j.id()); // Entity manager UUID lookup only. No structure, block or chunk query.
            if (found!=j.identity() || found.isRemoved() || found.level()!=level) {
                tracker.retry(j);
                continue;
            }
            String attribution=j.attribution();
            if (TALLY.add(j.id(),attribution.equals("DISK_RELOAD"))!=RunTally.Result.ACCEPT) continue;
            LOG.info("FRLIFE_QA confirmed entity={} uuid={} attribution={} finalize_type={} joined_from_disk={} tick={}",
                    j.species(),j.id(),attribution,j.type()==null?"NONE":j.type(),j.fromDisk(),level.getGameTime());
            if (TALLY.full()) LOG.info("FRLIFE_QA detail limit reached; absence after this point is unobservable");
        }
    }

    @SubscribeEvent
    public static void unloading(LevelEvent.Unload event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !far(level)) return;
        SpawnTraceLedger old;
        synchronized(FarRiftSpawnObserver.class) {
            CLOSED.add(level);
            old=WORLD.remove(level);
        }
        if (old!=null) LOG.info("FRLIFE_QA unload {}",old.clear());
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) {
        synchronized(FarRiftSpawnObserver.class) {
            for (SpawnTraceLedger tracker:WORLD.values()) LOG.info("FRLIFE_QA stop {}",tracker.clear());
            WORLD.clear();
            CLOSED.clear();
        }
        LOG.info("FRLIFE_QA run_tally {}",TALLY.clear());
    }
}
