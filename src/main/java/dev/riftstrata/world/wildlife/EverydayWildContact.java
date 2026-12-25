package dev.riftstrata.world.wildlife;

import dev.riftstrata.Riftstrata;
import dev.riftstrata.world.stealth.SoundMemory;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.EntityEvent;
import net.minecraftforge.event.entity.EntityTeleportEvent;
import net.minecraftforge.event.entity.player.FillBucketEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Existing loaded wildlife reacts to the ordinary player's real actions.
 * No births, no forced targets, no block changes, no fake tracks, no tick polling.
 * The native encounter scheduler and natural population cap remain authoritative.
 */
@Mod.EventBusSubscriber(modid=Riftstrata.ID)
public final class EverydayWildContact {
    private enum Action { CHOP, WATER, WALK }
    private record Gate(long next) {}
    private static final Map<UUID,Gate> NEXT = new HashMap<>();
    private static final Map<LongNightBeast,Long> LAST_ACTOR = new WeakHashMap<>();
    private static final int RADIUS=12, MAX_ACTORS=8;
    private EverydayWildContact() {}

    private static boolean allowed(ServerPlayer p) {
        var l=p.serverLevel();
        return l.dimension().equals(Level.OVERWORLD)&&p.isAlive()&&!p.isRemoved()
            &&!p.isCreative()&&!p.isSpectator()&&!(p instanceof FakePlayer)
            &&p.connection!=null&&p.connection.isAcceptingMessages()
            &&l.getDifficulty()!=Difficulty.PEACEFUL&&l.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)
            &&l.getServer().isSameThread()&&l.getServer().getPlayerList().getPlayer(p.getUUID())==p;
    }
    private static Gate reserve(ServerPlayer p) {
        long now=p.serverLevel().getGameTime();var id=p.getUUID();var old=NEXT.get(id);
        if(old!=null&&now<old.next())return null;
        // Failed local probes also consume this transient interval; no per-block search burst.
        Gate token=new Gate(now+160);NEXT.put(id,token);return token;
    }
    private static boolean current(ServerPlayer p,ServerLevel l,Gate g) {
        return allowed(p)&&p.level()==l&&NEXT.get(p.getUUID())==g;
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void chopped(BlockEvent.BreakEvent e) {
        if(!(e.getPlayer() instanceof ServerPlayer p)||!allowed(p)||e.getLevel()!=p.level()
            ||!e.getState().is(BlockTags.LOGS)||!(p.getMainHandItem().getItem() instanceof AxeItem))return;
        var l=p.serverLevel();var at=e.getPos().immutable();var original=e.getState().getBlock();
        var stat=Stats.BLOCK_MINED.get(original);int before=p.getStats().getValue(stat);
        Gate g=reserve(p);if(g==null)return;
        var server=l.getServer();long now=l.getGameTime();UUID who=p.getUUID();
        server.tell(new TickTask(server.getTickCount(),()-> {
            var actual=server.getPlayerList().getPlayer(who);
            if(actual==null||!current(actual,l,g)||e.isCanceled()||l.getGameTime()>now+10
                ||actual.distanceToSqr(Vec3.atCenterOf(at))>36||actual.getStats().getValue(stat)<=before)return;
            var c=l.getChunkSource().getChunkNow(at.getX()>>4,at.getZ()>>4);
            if(c!=null&& !c.getBlockState(at).is(original)) respond(l,actual,Vec3.atCenterOf(at),Action.CHOP);
        }));
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void filled(FillBucketEvent e) {
        if(!(e.getEntity() instanceof ServerPlayer p)||!allowed(p)||e.getLevel()!=p.level()
            ||!e.getEmptyBucket().is(Items.BUCKET)||!(e.getTarget() instanceof BlockHitResult hit))return;
        var l=p.serverLevel();var at=hit.getBlockPos().immutable();
        var c=l.getChunkSource().getChunkNow(at.getX()>>4,at.getZ()>>4);
        if(c==null||!c.getFluidState(at).is(FluidTags.WATER)||!c.getFluidState(at).isSource())return;
        // Source water is established before vanilla removes it. The real bucket-use
        // statistic establishes successful fill, including a normal full-inventory drop.
        var stat=Stats.ITEM_USED.get(Items.BUCKET);int before=p.getStats().getValue(stat);
        Gate g=reserve(p);if(g==null)return;
        var server=l.getServer();long now=l.getGameTime();UUID who=p.getUUID();
        server.tell(new TickTask(server.getTickCount(),()->{
            var actual=server.getPlayerList().getPlayer(who);
            if(actual==null||!current(actual,l,g)||e.isCanceled()||l.getGameTime()>now+10
                ||actual.distanceToSqr(Vec3.atCenterOf(at))>36||actual.getStats().getValue(stat)<=before)return;
            respond(l,actual,Vec3.atCenterOf(at),Action.WATER);
        }));
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void walked(EntityEvent.EnteringSection e) {
        if(!(e.getEntity() instanceof ServerPlayer p)||!allowed(p)||!e.didChunkChange()
            ||!p.serverLevel().isNight()||p.isCrouching()||p.isSleeping()||p.isPassenger()
            ||p.isFallFlying()||p.getAbilities().flying||p.isInWater()||!p.onGround())return;
        var a=e.getOldPos();var b=e.getNewPos();
        int dx=Math.abs(a.x()-b.x()),dz=Math.abs(a.z()-b.z());
        if(dx+dz==0||dx>1||dz>1)return;
        Vec3 pos=p.position(),prior=new Vec3(p.xo,p.yo,p.zo);
        double motion=pos.subtract(prior).horizontalDistanceSqr();
        if(motion<.0025||motion>2.25||Math.abs(pos.y-prior.y)>1.25)return;
        Gate g=reserve(p);if(g==null)return;
        var l=p.serverLevel();var server=l.getServer();long now=l.getGameTime();UUID who=p.getUUID();
        server.tell(new TickTask(server.getTickCount(),()->{
            var actual=server.getPlayerList().getPlayer(who);
            if(actual==null||!current(actual,l,g)||l.getGameTime()>now+10||!l.isNight()
                ||actual.isCrouching()||actual.isPassenger()||!actual.onGround()||actual.position().distanceToSqr(pos)>9)return;
            respond(l,actual,pos,Action.WALK);
        }));
    }
    @SubscribeEvent public static void teleport(EntityTeleportEvent e) {
        if(e.getEntity() instanceof ServerPlayer p&&allowed(p))
            NEXT.put(p.getUUID(),new Gate(p.serverLevel().getGameTime()+160));
    }
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        if(e.getEntity() instanceof ServerPlayer p&&!(p instanceof FakePlayer))
            NEXT.put(p.getUUID(),new Gate(p.serverLevel().getGameTime()+160));
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){NEXT.remove(e.getEntity().getUUID());}
    @SubscribeEvent public static void clone(PlayerEvent.Clone e){
        if(e.getEntity() instanceof ServerPlayer p&&!(p instanceof FakePlayer))
            NEXT.put(p.getUUID(),new Gate(p.serverLevel().getGameTime()+160));
    }
    @SubscribeEvent public static void stop(net.minecraftforge.event.server.ServerStoppedEvent e){NEXT.clear();LAST_ACTOR.clear();}

    private static boolean eligible(LongNightBeast mob,Action action,Vec3 origin,long now){
        if(!mob.isAlive()||mob.isNoAi()||mob.getTarget()!=null||mob.preparing()||mob.recovering()
            ||mob.hurtTime>0||mob.isPassenger()||mob.position().distanceToSqr(origin)>RADIUS*RADIUS
            ||LAST_ACTOR.getOrDefault(mob,Long.MIN_VALUE)>now-240)return false;
        return switch(action){
            case CHOP -> mob instanceof LongNightBeast.Wendigo||mob instanceof LongNightBeast.Werewolf;
            case WATER -> mob instanceof LongNightBeast.Drowner;
            // The existing Mimic already reacts to real STEP GameEvents. Do not
            // manufacture duplicate footsteps or start a parallel pursuit.
            case WALK -> mob instanceof LongNightBeast.Wendigo||mob instanceof LongNightBeast.Werewolf
                    ||mob instanceof LongNightBeast.Hag;
        };
    }
    private static void respond(ServerLevel l,ServerPlayer p,Vec3 origin,Action action){
        long now=l.getGameTime();var candidates=new ArrayList<LongNightBeast>(MAX_ACTORS);
        l.getEntities(EntityTypeTest.forClass(LongNightBeast.class),new AABB(origin,origin).inflate(RADIUS,5,RADIUS),
            m->eligible(m,action,origin,now),candidates,MAX_ACTORS);
        candidates.sort(Comparator.comparingDouble(m->m.position().distanceToSqr(origin)));
        for(var mob:candidates){
            // Inspect only the finite preloaded ray envelope before the existing wool
            // occlusion test; never ask vanilla DDA for an absent chunk.
            if(!loadedRay(l,origin,mob.getEyePosition())||SoundMemory.occludedByWool(l,origin,mob.getEyePosition()))continue;
            if(action==Action.WATER&&!actualWaterRipple(l,mob))continue;
            String cue=mob instanceof LongNightBeast.Wendigo?"breath":mob instanceof LongNightBeast.Werewolf?"growl":
                mob instanceof LongNightBeast.Hag?"hum":"reverse";
            mob.getLookControl().setLookAt(origin.x,origin.y,origin.z,25,25);
            mob.cue(cue,.47f);
            LAST_ACTOR.put(mob,now);
            return;
        }
    }
    private static boolean actualWaterRipple(ServerLevel l,LongNightBeast mob){
        // A real Drowner has to be wet or standing by its current shallow-water
        // habitat. The particles originate on actual water, never an arbitrary shore.
        BlockPos at=mob.blockPosition();BlockPos water=mob.isInWater()?at:LongNightHabitat.nearbyShallowWater(l,at);
        if(water==null)return false;
        for(int dy=0;dy<=2;dy++){
            BlockPos cell=water.above(dy);if(l.isOutsideBuildHeight(cell.above()))return false;
            var c=l.getChunkSource().getChunkNow(cell.getX()>>4,cell.getZ()>>4);
            if(c==null)return false;
            var fluid=c.getFluidState(cell);
            if(!fluid.is(FluidTags.WATER))return false;
            if(c.getFluidState(cell.above()).is(FluidTags.WATER))continue;
            double y=cell.getY()+fluid.getHeight(l,cell)+.015;
            var center=Vec3.atCenterOf(cell);
            l.sendParticles(ParticleTypes.BUBBLE_POP,center.x,y,center.z,3,.2,.008,.2,.02);
            return true;
        }
        return false;
    }
    private static boolean loadedRay(ServerLevel l,Vec3 a,Vec3 b){
        BlockPos x=BlockPos.containing(a),z=BlockPos.containing(b);
        for(int cx=(Math.min(x.getX(),z.getX())-1)>>4;cx<=((Math.max(x.getX(),z.getX())+1)>>4);cx++)
            for(int cz=(Math.min(x.getZ(),z.getZ())-1)>>4;cz<=((Math.max(x.getZ(),z.getZ())+1)>>4);cz++)
                if(l.getChunkSource().getChunkNow(cx,cz)==null)return false;
        return true;
    }
}
