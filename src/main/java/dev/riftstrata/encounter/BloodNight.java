package dev.riftstrata.encounter;

import dev.riftstrata.world.wildlife.LongNightCreatures;
import dev.riftstrata.world.longnight.LongNightVillages;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

/** Full-night, world-day synchronized event. Polled only by the existing WorldEvents scheduler. */
public final class BloodNight {
    public enum Phase { NONE, OMEN, RISING, DEEP, EBB }
    private static final String KEY = "riftstrata_blood_night";
    private static final String SEEN = "RiftstrataBloodNightSeen";
    private static final String SEEN_DAY = "RiftstrataBloodNightSeenDay";
    private static final String SPAWN = "RiftstrataBloodNightSpawn";
    private static final String SPAWN_DAY = "RiftstrataBloodNightSpawnDay";
    private static final String SPAWN_ORIGIN = "RiftstrataBloodNightOrigin";
    private static final int SPAWN_PERIOD = 200;
    private BloodNight() {}

    static boolean allowed(ServerLevel level) {
        return Level.OVERWORLD.equals(level.dimension()) && level.getDifficulty() != Difficulty.PEACEFUL
            && level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)
            && level.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT);
    }

    public static Phase phase(ServerLevel level) {
        if (!allowed(level)) return Phase.NONE;
        var data=EncounterSavedData.get(level, KEY);
        long dayTime=level.getDayTime();
        long day=BloodNightClock.day(dayTime);
        // The same-phase rewind is not caught by the coarse phase watermark.
        if (clockChanged(data,dayTime,level.getGameTime(),true)) return Phase.NONE;
        // next is a monotonic day+1 watermark; rewinding to a past night cannot reroll it.
        boolean selected=data.next==day+1 && data.manual;
        Phase current=Phase.valueOf(BloodNightClock.phase(dayTime,selected,true).name());
        return current.ordinal()<data.expires ? Phase.NONE : current;
    }

    private static boolean clockChanged(EncounterSavedData data,long dayTime,long gameTime,boolean moving) {
        if (data.bloodClockOffset==null || data.bloodClockMoving!=moving) return false;
        return data.bloodClockOffset!=(moving ? dayTime-gameTime : dayTime);
    }

    /** Runs from the existing Overworld END-tick callback before its scheduler poll. */
    static void observeClock(ServerLevel level) {
        var data=EncounterSavedData.peek(level,KEY);
        if (data==null || data.bloodClockOffset==null || !data.manual || data.expires>=5) return;
        long dayTime=level.getDayTime();
        if (data.next!=BloodNightClock.day(dayTime)+1) return; // normal sleep/dawn/new-day logic owns this
        long now=level.getGameTime();
        boolean moving=level.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT);
        if (data.bloodClockMoving!=moving) {
            long oldExpected=data.bloodClockMoving ? now+data.bloodClockOffset : data.bloodClockOffset;
            // At most one vanilla tick straddles a gamerule transition. Freezing can omit it;
            // resuming can add it. A manual jump beyond that allowance still terminates the day.
            long alternate=oldExpected+(moving ? 1 : -1);
            if (dayTime==oldExpected || dayTime==alternate) {
                data.bloodClockMoving=moving;
                data.bloodClockOffset=moving ? dayTime-now : dayTime;
                data.setDirty();
                return;
            }
        } else if (!clockChanged(data,dayTime,now,moving)) return;
        data.expires=5;
        data.setDirty();
    }

    static boolean mayWarn(ServerLevel level) { return phase(level)==Phase.OMEN; }
    /** Cheap marker read; only the established maintenance path owns event-state cleanup. */
    public static boolean hasSpawnMarker(Mob mob) {
        return mob.getPersistentData().getBoolean(SPAWN);
    }
    public static boolean isEventSpawn(Mob mob) {
        if (!mob.getPersistentData().getBoolean(SPAWN) || !(mob.level() instanceof ServerLevel level)) return false;
        Phase phase=phase(level);
        return (phase==Phase.RISING || phase==Phase.DEEP)
            && mob.getPersistentData().getLong(SPAWN_DAY)==BloodNightClock.day(level.getDayTime());
    }

    /** Called only by the eight event-capable creature classes, at low frequency. */
    public static void maintainSpawn(Mob mob) {
        var tag=mob.getPersistentData();
        if (!tag.getBoolean(SPAWN)) return;
        if (!isEventSpawn(mob) || !tag.contains(SPAWN_ORIGIN)) {
            tag.remove(SPAWN); tag.remove(SPAWN_DAY); tag.remove(SPAWN_ORIGIN);
            mob.setTarget(null); mob.getNavigation().stop(); mob.clearRestriction();
            return;
        }
        BlockPos origin=BlockPos.of(tag.getLong(SPAWN_ORIGIN));
        mob.restrictTo(origin,24);
        if (!mob.isWithinRestriction()) {
            mob.setTarget(null); mob.getNavigation().stop();
            if (mob.level() instanceof ServerLevel level && level.getChunkSource().getChunkNow(origin.getX()>>4,origin.getZ()>>4)!=null)
                mob.getNavigation().moveTo(origin.getX()+.5,origin.getY(),origin.getZ()+.5,1);
        }
    }

    static void tick(ServerLevel level) {
        long dayTime=level.getDayTime();
        long day=BloodNightClock.day(dayTime);
        long now=level.getGameTime();
        var data=EncounterSavedData.get(level,KEY);
        if (data.next==0 || day+1>data.next) {
            data.next=day+1;
            data.manual=BloodNightClock.scheduled(level.getSeed(),day);
            data.expires=0;
            data.bloodClockOffset=null;
            data.setDirty();
        }
        if (data.manual && data.next==day+1) {
            int position=BloodNightClock.phase(dayTime,true,true).ordinal();
            if (Math.floorMod(dayTime,24000L)>=23500) position=5;
            else if (data.bloodClockOffset==null && position>0 && position<5
                    && position>=data.expires && allowed(level)) {
                // Legacy snapshots backfill once in their first still-valid active phase.
                // Normal ticking preserves this offset, so there is no extra per-poll save.
                data.bloodClockOffset=dayTime-now;
                data.bloodClockMoving=true;
                data.setDirty();
            }
            if (position>data.expires) { data.expires=position; data.setDirty(); }
        }
        Phase phase=phase(level);
        for (var player : level.players()) {
            if (player.isSpectator()) continue;
            updatePlayer(level,player,phase,day,now);
        }
        if ((phase!=Phase.RISING && phase!=Phase.DEEP) || now%SPAWN_PERIOD!=0) return;
        var candidate=EncounterScheduler.naturalCandidate(level,now,SPAWN_PERIOD);
        if (!(candidate instanceof ServerPlayer player) || player.isCreative() || player.isSpectator()
                || player.isSleeping() || !player.isAlive() || !level.canSeeSky(player.blockPosition())) return;
        if (level.getRaidAt(player.blockPosition())!=null) return;
        spawn(level,player,phase,day);
    }

    private static void updatePlayer(ServerLevel level,ServerPlayer player,Phase phase,long day,long now) {
        var tag=player.getPersistentData();
        boolean sameDay=tag.contains(SEEN_DAY) && tag.getLong(SEEN_DAY)==day;
        int previous= sameDay ? tag.getInt(SEEN) : 0;
        // Reconcile state on jumps, sleep, rejoin and daylight game-rule changes; never repeat an omen.
        int current=phase.ordinal();
        boolean changed=false;
        if (phase!=Phase.NONE && current>previous) {
            changed=true;
            String suffix=switch(phase) {
                case OMEN -> "warn";
                case RISING -> "start";
                case DEEP -> "deep";
                case EBB -> "ebb";
                default -> "end";
            };
            player.displayClientMessage(Component.translatable("riftstrata.world_event.blood."+suffix),true);
            if (phase==Phase.OMEN) level.playSound(null, player.blockPosition(),SoundEvents.WOLF_HOWL,SoundSource.AMBIENT,.6f,.7f);
            tag.putLong(SEEN_DAY,day);
            tag.putInt(SEEN,current);
        } else if (phase==Phase.NONE && tag.contains(SEEN_DAY) && tag.getInt(SEEN)>0 && tag.getInt(SEEN)<5) {
            // Mark only once even when a player sleeps past dawn or skips several days.
            long time=Math.floorMod(level.getDayTime(),24000L);
            boolean dawn=!sameDay || time<11500 || time>=23500;
            player.displayClientMessage(Component.translatable(dawn?"riftstrata.world_event.blood.end":"riftstrata.world_event.blood.quiet"),true);
            tag.putInt(SEEN,5);
            changed=true;
        }
        if (now%100==0 || changed) BloodNightNetwork.send(player,phase);
    }

    static void sync(ServerLevel level,ServerPlayer player) {
        BloodNightNetwork.send(player,phase(level));
    }

    private static boolean loadedFringe(ServerLevel level,BlockPos pos) {
        // Include collision/floor queries across a chunk edge. No calls to getChunk.
        for (int x : new int[]{-2,2}) for (int z : new int[]{-2,2})
            if (level.getChunkSource().getChunkNow((pos.getX()+x)>>4,(pos.getZ()+z)>>4)==null) return false;
        return true;
    }

    private static void spawn(ServerLevel level,ServerPlayer player,Phase phase,long day) {
        var center=player.blockPosition();
        var site=LongNightVillages.siteAt(level,center);
        boolean village=level.isVillage(center) || site.isPresent();
        int cap=BloodNightClock.cap(BloodNightClock.Stage.valueOf(phase.name()));
        if (site.isPresent() && site.get().id().equals(LongNightVillages.LOST)) cap=Math.min(8,cap+2);
        // Overlapping players share the same local count, including survivors from earlier pulses.
        AABB area;
        if (site.isPresent()) {
            var box=site.get().piece().getBoundingBox();
            // Every player inside the same authored village shares its actual structure extent.
            area=new AABB(box.minX()-28,box.minY()-16,box.minZ()-28,
                    box.maxX()+29,box.maxY()+17,box.maxZ()+29);
        } else {
            // Vanilla village POI membership has no single structure owner; cover a conservative
            // neighborhood wider than the maximum player-centered spawn offset.
            int radius=village?72:40;
            area=new AABB(center).inflate(radius,16,radius);
        }
        var active=level.getEntitiesOfClass(Mob.class,area,
                mob -> mob.isAlive() && mob.getPersistentData().getBoolean(SPAWN));
        if (active.size()>=cap) return;
        var rand=level.getRandom();
        // Only loaded terrain; a failed ground/collision check simply skips the attempt.
        for (int i=0;i<8;i++) {
            int dx=rand.nextInt(49)-24, dz=rand.nextInt(49)-24;
            if (dx*dx+dz*dz<14*14) continue;
            var guess=center.offset(dx,0,dz);
            var chunk=level.getChunkSource().getChunkNow(guess.getX()>>4,guess.getZ()>>4);
            if (chunk==null || !loadedFringe(level,guess)) continue;
            var pos=new BlockPos(guess.getX(),chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,guess.getX(),guess.getZ())+1,guess.getZ());
            if (Math.abs(pos.getY()-center.getY())>10 || !level.getWorldBorder().isWithinBounds(pos)
                    || level.isOutsideBuildHeight(pos.above()) || level.getRaidAt(pos)!=null
                    || !chunk.getBlockState(pos.below()).isFaceSturdy(level,pos.below(),net.minecraft.core.Direction.UP)
                    || !chunk.getBlockState(pos).isAir() || !chunk.getBlockState(pos.above()).isAir()
                    || !chunk.getFluidState(pos).isEmpty()) continue;
            Mob mob=LongNightCreatures.createBloodNightMob(level,rand,village);
            if (mob==null) return;
            mob.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,rand.nextFloat()*360f,0);
            if (!level.noCollision(mob) || !mob.checkSpawnObstruction(level)) continue;
            mob.getPersistentData().putBoolean(SPAWN,true);
            mob.getPersistentData().putLong(SPAWN_DAY,day);
            mob.getPersistentData().putLong(SPAWN_ORIGIN,pos.asLong());
            net.minecraftforge.event.ForgeEventFactory.onFinalizeSpawn(mob,level,level.getCurrentDifficultyAt(pos),MobSpawnType.EVENT,null,null);
            if (mob.isSpawnCancelled()) continue;
            mob.restrictTo(pos,24);
            if (level.addFreshEntity(mob)) return;
        }
    }
}
