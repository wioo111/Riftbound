package privateqa.reshapeecology;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Private controlled native ecology measurement. No production code, spawn
 * overrides, forced tickets, entity creation, or terrain modification. */
@Mod("privateqa_reshapeecology")
public final class SpawnDensity {
    private final String context=System.getProperty("density.context","");
    private final String variant=System.getProperty("density.variant","");
    private final long seed=Long.getLong("density.seed",7105814753089342048L);
    private final int x=Integer.getInteger("density.x",0),z=Integer.getInteger("density.z",0);
    private final int duration=Integer.getInteger("density.ticks",2400);
    private static final UUID ACTOR=UUID.fromString("20261225-2220-4000-8000-000000000329");
    private static final Set<String> FOUR=Set.of("minecraft:zombie","minecraft:skeleton","minecraft:spider","minecraft:creeper");
    record Birth(String type,String layer,boolean sky,long at,boolean inWindow){}
    private final Map<UUID,Birth> pending=new HashMap<>(),joined=new HashMap<>(),confirmedNatural=new HashMap<>();
    private final Map<String,Long> attempts=new TreeMap<>(),placementAllowed=new TreeMap<>(),skyExposureBirths=new TreeMap<>(),successful=new TreeMap<>(),visible=new TreeMap<>(),stock=new TreeMap<>(),engaged=new TreeMap<>();
    // Separate sampled stock of all origins from UUIDs whose native NATURAL
    // finalization and actual live join were observed since the anchor warmup.
    private final Map<String,Long> naturalStock=new TreeMap<>(),naturalVisible=new TreeMap<>(),naturalEngaged=new TreeMap<>();
    private final Map<String,Set<UUID>> seenVisible=new TreeMap<>(),seenEngaged=new TreeMap<>(),seenNaturalVisible=new TreeMap<>(),seenNaturalEngaged=new TreeMap<>();
    private ServerLevel w;private ServerPlayer actor;private EmbeddedChannel wire;private Connection connection;private BlockPos anchor;
    private int age,measure,drifts,samples,quiet,longestQuiet,unmatched,stable,readiness,pendingExpired,quietMod,longestQuietMod,warmupNatural,warmupUnmatched;private boolean running,measuring,anchored;
    private long beginTick;
    public SpawnDensity(){MinecraftForge.EVENT_BUS.register(this);}
    static void need(boolean b,String why){if(!b)throw new IllegalStateException(why);}
    static void log(String line){System.out.println("RESHAPE_ECOLOGY "+line);}
    static void count(Map<String,Long> m,String key){m.merge(key,1L,Long::sum);}
    static String id(EntityType<?> t){return BuiltInRegistries.ENTITY_TYPE.getKey(t).toString();}
    private static void witness(Map<String,Set<UUID>> registry,String key,UUID who){registry.computeIfAbsent(key,k->new HashSet<>()).add(who);}
    private static Map<String,Integer> distinct(Map<String,Set<UUID>> set){var out=new TreeMap<String,Integer>();set.forEach((k,v)->out.put(k,v.size()));return out;}
    private boolean loaded(BlockPos p){return w.getChunkSource().getChunkNow(p.getX()>>4,p.getZ()>>4)!=null;}
    private String layer(BlockPos p){
        if(!loaded(p))return "unknown";
        // The native non-leaf surface height deliberately counts shaded
        // forest floor as surface, rather than equating no sky with caves.
        int top=w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,p.getX(),p.getZ());
        return p.getY()>=top-2?"surface":"underground";
    }
    private boolean nearby(BlockPos p){return anchor!=null&&p.distSqr(anchor)<=128d*128d;}
    private boolean clear(BlockPos p,boolean cave){
        if(!loaded(p)||w.isOutsideBuildHeight(p)||w.isOutsideBuildHeight(p.above())||w.isOutsideBuildHeight(p.below()))return false;
        return (cave?layer(p).equals("underground")&&!w.canSeeSky(p):layer(p).equals("surface"))&&w.getBlockState(p).isAir()&&w.getBlockState(p.above()).isAir()&&w.getFluidState(p).isEmpty()
                &&w.getBlockState(p.below()).isFaceSturdy(w,p.below(),Direction.UP)&&(!cave||w.getMaxLocalRawBrightness(p)==0);
    }
    /** Predeclared x,z, then fixed lexicographic offsets. No seed changes or
     * density-based selection. A missing natural cave is a recorded HOLD. */
    private BlockPos select(){
        boolean cave=!context.equals("surface_night");
        for(int radius=0;radius<=8;radius++)for(int dx=-radius;dx<=radius;dx++)for(int dz=-radius;dz<=radius;dz++){
            if(Math.max(Math.abs(dx),Math.abs(dz))!=radius)continue;
            int xx=x+dx,zz=z+dz;
            if(!loaded(new BlockPos(xx,0,zz)))continue;
            if(!cave){
                var p=w.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,new BlockPos(xx,0,zz));
                if(clear(p,false))return p;
            }else for(int y=-32;y>=w.getMinBuildHeight()+4;y--){
                var p=new BlockPos(xx,y,zz);if(clear(p,true))return p;
            }
            if(cave)for(int y=-31;y<40;y++){var p=new BlockPos(xx,y,zz);if(clear(p,true))return p;}
        }
        return null;
    }
    @SubscribeEvent public void start(ServerStartedEvent e){
        try{
            need(Set.of("surface_night","underground_day","underground_night").contains(context),"context");
            need(Set.of("control","modified").contains(variant)&&duration>=1200&&duration<=24000,"variant/duration");
            var s=e.getServer();w=s.overworld();var dir=s.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
            need(dir.getFileName().toString().equals("ReshapeEcologySynthetic")&&dir.toRealPath().equals(dir),"private exact world path");
            var sentinel=dir.resolveSibling("reshape-ecology-private");
            need(Files.isRegularFile(sentinel)&&!Files.isSymbolicLink(sentinel)&&Files.readString(sentinel).strip().equals("private natural density QA"),"private sentinel");
            need(w.getSeed()==seed&&w.players().isEmpty()&&w.getDifficulty()==Difficulty.NORMAL&&w.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING),"matched actual seed/difficulty/settings");
            for(var l:s.getAllLevels())need(l.getForcedChunks().isEmpty(),"no forced chunks");
            var biome=w.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BIOME).get(net.minecraft.world.level.biome.Biomes.PLAINS);
            int old=biome.modifiableBiomeInfo().getOriginalBiomeInfo().mobSpawnSettings().getMobs(MobCategory.MONSTER).unwrap().stream().filter(a->a.type==EntityType.ZOMBIE).findFirst().orElseThrow().getWeight().asInt();
            int actual=biome.getMobSettings().getMobs(MobCategory.MONSTER).unwrap().stream().filter(a->a.type==EntityType.ZOMBIE).findFirst().orElseThrow().getWeight().asInt();
            need(actual==(variant.equals("control")?old:Math.max(1,(3*old+5)/10)),"real control/candidate mob table");
            log("START seed="+seed+" variant="+variant+" context="+context+" x="+x+" z="+z+" ticks="+duration+" plainsZ="+old+"->"+actual);
            w.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,s);w.setDayTime(context.equals("underground_day")?6000L:18000L);
            actor=new ServerPlayer(s,w,new GameProfile(ACTOR,"ReshapeEcologyQA"));connection=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(connection);
            connection.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();s.getPlayerList().placeNewPlayer(connection,actor);s.getConnection().getConnections().add(connection);
            need(actor.getInventory().isEmpty(),"no preprovided goods");actor.setGameMode(GameType.SPECTATOR);
            actor.teleportTo(w,x+.5,Math.min(w.getMaxBuildHeight()-5,180),z+.5,Set.of(),0,0);w.getChunkSource().move(actor);running=true;
        }catch(Throwable t){hold(t);}
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public void attempt(MobSpawnEvent.SpawnPlacementCheck e){
        if(!measuring||e.getLevel()!=w||e.getSpawnType()!=MobSpawnType.NATURAL||e.getEntityType().getCategory()!=MobCategory.MONSTER||!nearby(e.getPos()))return;
        var key=layer(e.getPos())+"/"+id(e.getEntityType());count(attempts,key);
        if(e.getResult()==net.minecraftforge.eventbus.api.Event.Result.ALLOW||
                e.getResult()==net.minecraftforge.eventbus.api.Event.Result.DEFAULT&&e.getDefaultResult())count(placementAllowed,key);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public void finalizeMob(MobSpawnEvent.FinalizeSpawn e){
        Mob m=e.getEntity();
        // The actual player has entered the fixed anchor before this starts;
        // include the real warmup natural UUIDs in future stock provenance,
        // but never add warmup births to the measured time-window count.
        if(!running||!anchored||e.getLevel()!=w||e.getSpawnType()!=MobSpawnType.NATURAL||e.isSpawnCancelled()
                ||m.getType().getCategory()!=MobCategory.MONSTER||!nearby(m.blockPosition()))return;
        if(pending.size()>=2048){hold(new IllegalStateException("observer pending overflow"));return;}
        pending.put(m.getUUID(),new Birth(id(m.getType()),layer(m.blockPosition()),loaded(m.blockPosition())&&w.canSeeSky(m.blockPosition()),w.getGameTime(),measuring));
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public void joined(EntityJoinLevelEvent e){
        if(!running||!anchored||e.getLevel()!=w||e.loadedFromDisk())return;
        var b=pending.remove(e.getEntity().getUUID());if(b!=null)joined.put(e.getEntity().getUUID(),b);
    }
    private void pump(){
        wire.runPendingTasks();wire.runScheduledPendingTasks();Object n;
        for(int i=0;i<4096&&(n=wire.readOutbound())!=null;i++)try{
            if(n instanceof ClientboundKeepAlivePacket a)actor.connection.handleKeepAlive(new ServerboundKeepAlivePacket(a.getId()));
            if(n instanceof ClientboundPlayerPositionPacket a)actor.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(a.getId()));
        }finally{ReferenceCountUtil.release(n);}
    }
    private void finishNaturalJoins(){
        Iterator<Map.Entry<UUID,Birth>> it=joined.entrySet().iterator();
        while(it.hasNext()){
            var row=it.next();var b=row.getValue();var live=w.getEntity(row.getKey());
            if(live!=null&&!live.isRemoved()&&id(live.getType()).equals(b.type())){
                // Actual UUID joined AND survived native addition. Transforms
                // with another ID cannot masquerade as this natural species.
                if(confirmedNatural.size()>=32768&&!confirmedNatural.containsKey(row.getKey()))
                    throw new IllegalStateException("observer natural identity cap");
                if(confirmedNatural.putIfAbsent(row.getKey(),b)==null){
                    if(b.inWindow()){
                        count(successful,b.layer()+"/"+b.type());
                        count(skyExposureBirths,b.layer()+"/"+(b.sky()?"openSky":"covered")+"/"+b.type());
                    }else warmupNatural++;
                }
                it.remove();
            }else if(w.getGameTime()-b.at()>10){if(b.inWindow())unmatched++;else warmupUnmatched++;it.remove();}
        }
        var noJoin=pending.entrySet().iterator();while(noJoin.hasNext()){
            var b=noJoin.next().getValue();if(w.getGameTime()-b.at()<=10)continue;
            if(b.inWindow())pendingExpired++;noJoin.remove();
        }
    }
    private void sample(){
        int present=0,presentMod=0;
        for(var m:w.getEntitiesOfClass(Mob.class,new AABB(anchor).inflate(128),m->m.isAlive()&&m.getType().getCategory()==MobCategory.MONSTER&&nearby(m.blockPosition()))){
            var name=id(m.getType());String k=layer(m.blockPosition())+"/"+name;UUID who=m.getUUID();count(stock,k);
            var birth=confirmedNatural.get(who);boolean natural=birth!=null&&birth.type().equals(name);
            if(natural)count(naturalStock,k);
            // LOS at fixed observer and <=32 blocks is an actual potential
            // sightline, not an on-screen or genuine player discovery claim.
            if(m.distanceToSqr(actor)<=32*32&&actor.hasLineOfSight(m)){
                count(visible,k);witness(seenVisible,k,who);present++;if(name.startsWith("riftstrata:"))presentMod++;
                if(natural){count(naturalVisible,k);witness(seenNaturalVisible,k,who);}
            }
            if(m.getTarget()==actor){count(engaged,k);witness(seenEngaged,k,who);if(natural){count(naturalEngaged,k);witness(seenNaturalEngaged,k,who);}}
        }
        for(var seen:List.of(seenVisible,seenEngaged,seenNaturalVisible,seenNaturalEngaged))
            if(seen.values().stream().mapToInt(Set::size).sum()>32768)throw new IllegalStateException("observer distinct count cap");
        samples++;quiet=present==0?quiet+100:0;longestQuiet=Math.max(longestQuiet,quiet);
        quietMod=presentMod==0?quietMod+100:0;longestQuietMod=Math.max(longestQuietMod,quietMod);
    }
    @SubscribeEvent public void tick(TickEvent.ServerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!running)return;
        try{
            pump();age++;
            if(anchored)finishNaturalJoins();
            if(age%20==0){
                actor.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(actor.getX(),actor.getY(),actor.getZ(),actor.onGround()));
                w.getChunkSource().move(actor);
            }
            if(!measuring){
                if(age>3600)throw new IllegalStateException("cold chunk/player readiness timed out");
                if(!anchored){
                    boolean ready=true;for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)
                        if(w.getChunkSource().getChunkNow((x>>4)+dx,(z>>4)+dz)==null)ready=false;
                    if(!ready){stable=0;return;}if(++stable<80)return;
                    anchor=select();need(anchor!=null,"NO_NATURAL_MATCH at predeclared column (no substitute seed)");
                    actor.teleportTo(w,anchor.getX()+.5,anchor.getY(),anchor.getZ()+.5,Set.of(),0,0);actor.setInvulnerable(true);actor.setGameMode(GameType.SURVIVAL);w.getChunkSource().move(actor);
                    anchored=true;log("ANCHOR pos="+anchor+" biome="+w.getBiome(anchor).unwrapKey()+" layer="+layer(anchor)+" time="+w.getDayTime());return;
                }
                var spawn=w.getChunkSource().getLastSpawnState();
                boolean ready=w.isPositionEntityTicking(anchor)&&spawn!=null&&spawn.getSpawnableChunkCount()>0
                        &&w.players().contains(actor)&&actor.blockPosition().distSqr(anchor)<=16&&!actor.isSpectator()&&!actor.isCreative();
                if(!ready){readiness=0;return;}if(++readiness<100)return;
                beginTick=w.getGameTime();measuring=true;
                log("NATIVE_READY actualSpawnableChunks="+spawn.getSpawnableChunkCount()+" warmup=100");return;
            }
            measure++;
            if(actor.blockPosition().distSqr(anchor)>16){
                drifts++;actor.teleportTo(w,anchor.getX()+.5,anchor.getY(),anchor.getZ()+.5,Set.of(),0,0);
            }
            if(measure%100==0)sample();
            if(measure>=duration){
                long elapsed=w.getGameTime()-beginTick;need(elapsed>=duration-1&&samples>0,"actual tick window");
                for(var l:w.getServer().getAllLevels())need(l.getForcedChunks().isEmpty(),"no forced chunks");
                // Preserve the final observer boundary. Nothing still pending
                // may be quietly labelled a real live measured birth.
                for(var b:joined.values())if(b.inWindow())unmatched++;else warmupUnmatched++;
                for(var b:pending.values())if(b.inWindow())pendingExpired++;
                log("WINDOW actualTicks="+elapsed+" samples="+samples+" driftResets="+drifts+" unmatchedJoin="+unmatched+" finalizedWithoutJoin="+pendingExpired+" longestNoVisibleSampleTicks="+longestQuiet
                    +" longestNoVisibleModSampleTicks="+longestQuietMod+" warmupNativeNatural="+warmupNatural+" unresolvedWarmupJoin="+warmupUnmatched+" confirmedNaturalIdentityCount="+confirmedNatural.size());
                log("PLACEMENT_ATTEMPTS "+attempts);log("PLACEMENT_ALLOWED "+placementAllowed);log("LIVE_NATURAL_BIRTHS "+successful);log("BIRTH_SKY_EXPOSURE "+skyExposureBirths);log("STOCK_SAMPLE_SUM "+stock);log("VISIBLE_32_SAMPLE_SUM "+visible);log("TARGETING_ACTOR_SAMPLE_SUM "+engaged);
                log("NATIVE_NATURAL_STOCK_SAMPLE_SUM "+naturalStock);log("NATIVE_NATURAL_VISIBLE_32_SAMPLE_SUM "+naturalVisible);log("NATIVE_NATURAL_TARGETING_ACTOR_SAMPLE_SUM "+naturalEngaged);
                log("DISTINCT_VISIBLE_LOS "+distinct(seenVisible));log("DISTINCT_TARGETING_ACTOR "+distinct(seenEngaged));
                log("DISTINCT_NATURAL_VISIBLE_LOS "+distinct(seenNaturalVisible));log("DISTINCT_NATURAL_TARGETING_ACTOR "+distinct(seenNaturalEngaged));
                log("DONE controlled stationary survival observer; no real human route; compare matched windows, not weights");
                running=false;measuring=false;w.getServer().halt(false);
            }
        }catch(Throwable t){hold(t);}
    }
    private void hold(Throwable t){log("HOLD "+t);t.printStackTrace();running=false;measuring=false;if(w!=null)w.getServer().halt(false);}
}
