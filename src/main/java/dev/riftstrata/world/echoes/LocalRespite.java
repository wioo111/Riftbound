package dev.riftstrata.world.echoes;

import dev.riftstrata.Riftstrata;
import dev.riftstrata.brain.BrainContent;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Local, temporary relief after a real underground victory; no permanent difficulty changes. */
@Mod.EventBusSubscriber(modid = Riftstrata.ID)
public final class LocalRespite {
    private static final int MAX_ECHO_Y = 48, MAX_PENDING = 8;
    private static final WeakHashMap<ServerLevel, LinkedHashMap<UUID, Death>> PENDING = new WeakHashMap<>();
    private record Death(UUID killer, BlockPos position, long at) {}
    private LocalRespite() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void defeated(LivingDeathEvent event) {
        var victim = event.getEntity();
        if (!rootThreat(victim) || !(victim.level() instanceof ServerLevel level)
                || !Level.OVERWORLD.equals(level.dimension())
                || !(event.getSource().getEntity() instanceof ServerPlayer player)
                || !realKiller(level, player)) return;
        var pos = victim.blockPosition();
        if (!underground(level, pos)) return;
        var pending = PENDING.computeIfAbsent(level, k -> new LinkedHashMap<>());
        if (pending.size() < MAX_PENDING)
            pending.putIfAbsent(victim.getUUID(), new Death(player.getUUID(), pos.immutable(), level.getGameTime()+1));
    }

    @SubscribeEvent public static void committed(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) return;
        var pending = PENDING.get(level);
        if (pending == null) return;
        long now = level.getGameTime();
        for (var it = pending.entrySet().iterator(); it.hasNext();) {
            var item = it.next();
            var death = item.getValue();
            if (now < death.at()) continue;
            it.remove();
            if (now != death.at() || !(level.getEntity(item.getKey()) instanceof LivingEntity victim)
                    || !rootThreat(victim) || victim.getPose() != Pose.DYING
                    || !(level.getPlayerByUUID(death.killer()) instanceof ServerPlayer player)
                    || !realKiller(level, player) || !underground(level, death.position())) continue;
            var pos = death.position();
            var data = Data.get(level);
            if (data.windows.offer(victim.getUUID(), pos.getX(), pos.getY(), pos.getZ(), now)) {
                data.setDirty();
                player.displayClientMessage(Component.translatable("riftstrata.world_echo.underground_respite"), true);
            }
        }
        if (pending.isEmpty()) PENDING.remove(level);
    }

    private static boolean rootThreat(LivingEntity entity) {
        return entity.getType() == Riftstrata.EATER.get() || entity.getType() == BrainContent.BRAIN.get();
    }

    private static boolean realKiller(ServerLevel level, ServerPlayer player) {
        return player.level() == level && !(player instanceof FakePlayer)
            && player.gameMode.getGameModeForPlayer() == GameType.SURVIVAL;
    }

    private static boolean underground(ServerLevel level, BlockPos pos) {
        return pos.getY() <= MAX_ECHO_Y
            && level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) != null && !level.canSeeSky(pos);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void naturalSpawn(MobSpawnEvent.PositionCheck event) {
        if (event.getResult() != Event.Result.DEFAULT || event.getSpawnType() != MobSpawnType.NATURAL
                || !(event.getEntity() instanceof Monster mob)
                || !"minecraft".equals(EntityType.getKey(mob.getType()).getNamespace())
                || !(event.getLevel() instanceof ServerLevel level) || !Level.OVERWORLD.equals(level.dimension())) return;
        var pos = BlockPos.containing(event.getX(), event.getY(), event.getZ());
        if (pos.getY() > MAX_ECHO_Y
                || !Data.get(level).windows.covers(pos.getX(), pos.getY(), pos.getZ(), level.getGameTime())
                || level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null
                || level.canSeeSky(pos)) return;
        if (RespiteWindow.suppressCandidate(mob.getUUID())) event.setResult(Event.Result.DENY);
    }

    private static final class Data extends SavedData {
        private final RespiteWindow windows = new RespiteWindow();

        static Data get(ServerLevel level) {
            return level.getDataStorage().computeIfAbsent(Data::load, Data::new, "riftstrata_underground_respite");
        }

        static Data load(CompoundTag tag) {
            var data = new Data();
            var saved = tag.getList("Zones", Tag.TAG_COMPOUND);
            var zones = new ArrayList<RespiteWindow.Zone>();
            for (int i = 0; i < saved.size() && i < RespiteWindow.MAX; i++) {
                var z = saved.getCompound(i);
                if (z.hasUUID("Source") && z.contains("X", Tag.TAG_INT) && z.contains("Y", Tag.TAG_INT)
                        && z.contains("Z", Tag.TAG_INT) && z.contains("Expiry", Tag.TAG_LONG))
                    zones.add(new RespiteWindow.Zone(z.getUUID("Source"), z.getInt("X"), z.getInt("Y"),
                        z.getInt("Z"), z.getLong("Expiry")));
            }
            data.windows.restore(zones);
            return data;
        }

        @Override public CompoundTag save(CompoundTag tag) {
            var list = new ListTag();
            for (var zone : windows.snapshot()) {
                var z = new CompoundTag();
                z.putUUID("Source", zone.source());
                z.putInt("X", zone.x());
                z.putInt("Y", zone.y());
                z.putInt("Z", zone.z());
                z.putLong("Expiry", zone.expiry());
                list.add(z);
            }
            tag.put("Zones", list);
            return tag;
        }
    }
}
