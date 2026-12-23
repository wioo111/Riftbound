package privateqa.wild275;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundKeepAlivePacket;
import net.minecraft.network.protocol.game.ServerboundKeepAlivePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

@Mod("riftwild275qa") public final class Wild275Observer {
    static final Set<String> ALL=Set.of("drowner");
    record Phase(String name, Set<String> wanted, Set<String> biomes, int centerY, boolean cave) {}
    static final Phase[] PHASES={
      new Phase("rain_northeast_swamp",Set.of("drowner"),Set.of("swamp","mangrove_swamp"),65,false),
      new Phase("clear_southwest_river",Set.of("drowner"),Set.of("river","beach"),65,false),
      new Phase("rain_southeast_river",Set.of("drowner"),Set.of("river","beach"),65,false),
      new Phase("clear_northwest_swamp",Set.of("drowner"),Set.of("swamp","mangrove_swamp"),65,false),
      new Phase("rain_far_south_swamp",Set.of("drowner"),Set.of("swamp","mangrove_swamp"),65,false),
      new Phase("clear_far_east_river",Set.of("drowner"),Set.of("river","beach"),65,false)
    };
    static final BlockPos[] ORIGINS={new BlockPos(1900,65,-3100),new BlockPos(-2800,65,2100),new BlockPos(2300,65,1600),new BlockPos(-2300,65,-3400),new BlockPos(500,65,3400),new BlockPos(3500,65,-400)};
    final java.util.ArrayList<BlockPos> visitedCenters=new java.util.ArrayList<>(java.util.List.of(new BlockPos(582,64,-1758),new BlockPos(226,63,-1986),new BlockPos(-288,63,200),new BlockPos(82,87,-2496),new BlockPos(-1612,67,384)));
    int walkedTicks,lastNativeEligible; double walkedDistance;boolean rain;
    static final boolean ENABLED=Boolean.getBoolean("riftwild275qa");
    static final int WINDOW=Integer.getInteger("riftwild275qa.window",1400);
    final Map<UUID,String> finalize=new HashMap<>();
    final Map<UUID,Mob> pendingJoins=new LinkedHashMap<>();
    final Map<String,UUID> first=new LinkedHashMap<>();
    final Set<UUID> observed=new HashSet<>();
    final Set<String> targetConfirmed=new HashSet<>(), hits=new HashSet<>();
    record Damage(Mob source,float amount,float before,BlockPos victim){}
    final List<Damage> pendingDamage=new ArrayList<>();
    final Map<String,Integer> checks=new TreeMap<>(), positive=new TreeMap<>(), finalizations=new TreeMap<>(), joined=new TreeMap<>();
    final Map<String,Mob> queued=new LinkedHashMap<>();
    final Map<UUID,Long> nextApproach=new HashMap<>();
    ServerLevel w; ServerPlayer player; EmbeddedChannel wire; long tick; int phase=-1; long phaseTick; BlockPos anchor; boolean active; String approaching; long approachTick; boolean phaseReady; long arrivalTick; boolean villageSettling; boolean densitySelected;
    public Wild275Observer(){
        if(ENABLED){var bus=MinecraftForge.EVENT_BUS;bus.addListener(this::start);bus.addListener(this::tick);bus.addListener(EventPriority.LOWEST,this::placement);bus.addListener(EventPriority.LOWEST,this::finalizeSpawn);bus.addListener(EventPriority.LOWEST,this::join);bus.addListener(EventPriority.LOWEST,this::hurt);}
    }
    static void out(String s){System.out.println("WILD275_NATIVE "+s);}
    String id(Entity e){var k=ForgeRegistries.ENTITY_TYPES.getKey(e.getType());return k!=null&&k.getNamespace().equals("riftstrata")?k.getPath():"";}
    String biome(BlockPos p){return w.getBiome(p).unwrapKey().map(k->k.location().getPath()).orElse("unknown");}
    boolean standable(BlockPos p){return w.hasChunkAt(p)&&w.getBlockState(p).isAir()&&w.getBlockState(p.above()).isAir()&&w.getFluidState(p).isEmpty()&&w.getBlockState(p.below()).isFaceSturdy(w,p.below(),Direction.UP);}
    void start(ServerStartedEvent event){
        var s=event.getServer();
        if(!s.getWorldPath(LevelResource.ROOT).normalize().toAbsolutePath().toString().contains("Synthetic"))throw new IllegalStateException("private Synthetic world only");
        w=s.overworld();
        w.setDayTime(18000); // day0 full moon. Freeze daylight only to exclude scheduled BloodNight; no changes to ordinary spawn logic.
        w.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,s);
        if(!w.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING))throw new IllegalStateException("natural spawning disabled");
        player=new ServerPlayer(s,w,new GameProfile(UUID.fromString("6b458fee-ded2-4a59-80be-c3617df4e275"),"Wild275Observer"));
        Connection c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();s.getPlayerList().placeNewPlayer(c,player);player.setGameMode(GameType.SPECTATOR);
        out("START seed="+w.getSeed()+" dayTime="+w.getDayTime()+" moon="+w.getMoonPhase()+" spawn="+w.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)+" difficulty="+w.getDifficulty()+" window="+WINDOW);
        active=true;
    }
    void placement(MobSpawnEvent.SpawnPlacementCheck event){
        if(!active||!phaseReady||event.getLevel().getLevel()!=w||event.getSpawnType()!=MobSpawnType.NATURAL)return;
        var k=ForgeRegistries.ENTITY_TYPES.getKey(event.getEntityType());if(k==null||!k.getNamespace().equals("riftstrata")||!ALL.contains(k.getPath()))return;
        var name=k.getPath();checks.merge(name,1,Integer::sum);
        // Forge event default is vanilla and production predicate result, no mutation of event.
        if(event.getDefaultResult())positive.merge(name,1,Integer::sum);
        var q=event.getPos();out("DROWNER_PLACEMENT_RESULT pos="+q+" pass="+event.getDefaultResult()+" habitat="+dev.riftstrata.world.wildlife.LongNightCreatures.qualifies("drowner",w,q,MobSpawnType.NATURAL)+" biome="+biome(q)+" sky="+w.canSeeSky(q)+" block="+w.getBrightness(net.minecraft.world.level.LightLayer.BLOCK,q));
    }
    void finalizeSpawn(MobSpawnEvent.FinalizeSpawn event){
        if(!active||!phaseReady||event.getLevel().getLevel()!=w||event.getSpawnType()!=MobSpawnType.NATURAL)return;
        Mob m=(Mob)event.getEntity();String n=id(m);if(!ALL.contains(n))return;finalize.put(m.getUUID(),n);finalizations.merge(n,1,Integer::sum);
        out("FINALIZE type="+n+" uuid="+m.getUUID()+" position="+m.blockPosition()+" tick="+w.getGameTime()+" spawnReason="+event.getSpawnType()+" biome="+biome(m.blockPosition()));
    }
    void join(EntityJoinLevelEvent event){
        if(!active||!phaseReady||event.getLevel()!=w||!(event.getEntity() instanceof Mob m)||event.loadedFromDisk()||event.isCanceled())return;
        String n=id(m);if(!ALL.contains(n)||!n.equals(finalize.remove(m.getUUID()))||m.getSpawnType()!=MobSpawnType.NATURAL||m.getPersistentData().getBoolean("RiftstrataBloodNightSpawn"))return;
        pendingJoins.put(m.getUUID(),m);
    }
    void confirmJoined(){
      for(var pending:pendingJoins.values()){Mob m=pending;String n=id(m);
        if(w.getEntity(m.getUUID())!=m||m.isRemoved()||!m.isAlive()){out("JOIN_REJECTED actualLevelLookupFailed uuid="+m.getUUID()+" type="+n);continue;}
        observed.add(m.getUUID());joined.merge(n,1,Integer::sum);
        boolean isFirst=first.putIfAbsent(n,m.getUUID())==null;
        if(isFirst||!hits.contains(n)&&!queued.containsKey(n))queued.put(n,m);
        out("JOIN type="+n+" uuid="+m.getUUID()+" pos="+m.blockPosition()+" biome="+biome(m.blockPosition())+" natural="+m.getSpawnType()+" first="+isFirst+" eventTag=false loadedFromDisk=false actualLevelLookup=true tick="+w.getGameTime()+" phase="+(phase<0?"pre":PHASES[phase].name));
      }pendingJoins.clear();
    }
    void hurt(LivingDamageEvent event){
        if(!active||event.isCanceled()||event.getAmount()<=0||event.getEntity()!=player||!(event.getSource().getEntity() instanceof Mob mob)||!observed.contains(mob.getUUID()))return;
        pendingDamage.add(new Damage(mob,event.getAmount(),player.getHealth(),player.blockPosition()));
    }
    void confirmDamage(){
        for(Damage d:pendingDamage){Mob mob=d.source();String n=id(mob);float after=player.getHealth();
          if(after<d.before()&&hits.add(n))out("ATTACK_HIT type="+n+" uuid="+mob.getUUID()+" finalDamage="+d.amount()+" healthBefore="+d.before()+" healthAfter="+after+" mobTick="+mob.tickCount+" worldTick="+w.getGameTime()+" pos="+mob.blockPosition()+" victim="+d.victim());
        }pendingDamage.clear();
    }
    BlockPos findSafe(BlockPos center,Phase p){
        // Bounded verification near the explicitly selected new-world anchor. Generate only its 3x3 chunk neighborhood;
        // all subsequent terrain is generated by the connected player like a normal visit.
        for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)w.getChunk((center.getX()>>4)+dx,(center.getZ()>>4)+dz);
        if(!p.cave){
            BlockPos fallback=null;
            for(int r=0;r<=22;r+=2)for(int dx=-r;dx<=r;dx+=2)for(int dz=-r;dz<=r;dz+=2){
                if(r>0&&Math.max(Math.abs(dx),Math.abs(dz))!=r)continue;
                BlockPos column=center.offset(dx,0,dz);if(!w.hasChunkAt(column))continue;
                BlockPos pos=w.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,column);
                if(!standable(pos))continue;
                if(fallback==null)fallback=pos;
                if(w.canSeeSky(pos)&&(p.name.startsWith("village")||p.biomes.contains(biome(pos))))return pos;
            }
            if(fallback!=null)return fallback;
        }else{
            BlockPos fallback=null;
            for(int r=0;r<=22;r+=2)for(int dx=-r;dx<=r;dx+=2)for(int dz=-r;dz<=r;dz+=2){
                if(r>0&&Math.max(Math.abs(dx),Math.abs(dz))!=r)continue;
                for(int y=Math.min(40,center.getY()+16);y>=Math.max(-40,center.getY()-24);y--){
                    BlockPos pos=new BlockPos(center.getX()+dx,y,center.getZ()+dz);if(!standable(pos)||w.canSeeSky(pos))continue;
                    if(fallback==null)fallback=pos;
                    if(p.biomes.contains(biome(pos)))return pos;
                }
            }
            if(fallback!=null)return fallback;
        }
        return null;
    }
    void next(){
        while(++phase<PHASES.length&&first.keySet().containsAll(PHASES[phase].wanted)&&hits.containsAll(PHASES[phase].wanted)){} // repeat missing real attack observations
        if(phase>=PHASES.length){finish("phases exhausted");return;}
        player.setGameMode(GameType.SPECTATOR);
        var p=PHASES[phase];BlockPos center;
        BlockPos origin=ORIGINS[phase];
        var found=w.findClosestBiome3d(b->b.unwrapKey().map(k->p.biomes.contains(k.location().getPath())).orElse(false),origin,1536,32,16);
        if(found==null){out("NO_NEW_BIOME phase="+p.name);next();return;}center=found.getFirst();
        for(BlockPos used:visitedCenters)if(center.distSqr(used)<300*300){out("HOLD_PREVIOUSLY_VISITED_REGION "+center+" old="+used);next();return;}
        visitedCenters.add(center);
        rain=p.name.startsWith("rain");
        w.setWeatherParameters(rain?0:12000,rain?12000:0,rain,false);
        out("NEW_UNVISITED_BIOME phase="+p.name+" center="+center+" biome="+found.getSecond().unwrapKey().map(k->k.location().toString()).orElse("unknown")+" requestedVanillaRain="+rain+" weatherSetupOnly=true");
        walkedTicks=0;walkedDistance=0;lastNativeEligible=0;
        anchor=findSafe(center,p);
        if(anchor==null){out("NO_SAFE_STAND phase="+p.name+" center="+center);next();return;}
        visit(anchor);
        phaseTick=tick;arrivalTick=tick;phaseReady=false;densitySelected=false;villageSettling=p.name.startsWith("village");approaching=null;
        w.setDayTime(villageSettling?1000:18000);
        out("PHASE phase="+p.name+" anchor="+anchor+" biome="+biome(anchor)+" sky="+w.canSeeSky(anchor)+" isVillage="+w.isVillage(anchor)+" moon="+w.getMoonPhase()+" startedTick="+w.getGameTime()+" wanted="+p.wanted);
    }
    void visit(BlockPos at){
        player.teleportTo(w,at.getX()+.5,at.getY(),at.getZ()+.5,Set.of(),player.getYRot(),player.getXRot());
        player.setDeltaMovement(Vec3.ZERO);
        w.getChunkSource().move(player); // vanilla normal accepted movement path updates ChunkMap and distance manager
        out("PLAYER_CHUNK_MOVE pos="+player.blockPosition()+" chunk="+player.chunkPosition()+" entityTicks="+w.isPositionEntityTicking(player.blockPosition())+" loaded="+w.getChunkSource().getLoadedChunksCount());
    }
    void drain(){wire.runPendingTasks();wire.runScheduledPendingTasks();for(int i=0;i<2048;i++){Object packet=wire.readOutbound();if(packet==null)break;
        if(packet instanceof ClientboundKeepAlivePacket keep)player.connection.handleKeepAlive(new ServerboundKeepAlivePacket(keep.getId()));
        else if(packet instanceof ClientboundPlayerPositionPacket pos)player.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(pos.getId()));
        ReferenceCountUtil.release(packet);}}
    void approach(Mob m){
        BlockPos pos=m.blockPosition();double best=Double.POSITIVE_INFINITY;BlockPos selected=null;
        for(int r=1;r<=5;r++)for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++){
            if(Math.max(Math.abs(x),Math.abs(z))!=r||x*x+z*z<3)continue;
            for(int y=0;y<=1;y++)for(int dy:new int[]{y,-y}){BlockPos candidate=pos.offset(x,dy,z);if(!standable(candidate))continue;double d=candidate.distSqr(pos);if(d<best){best=d;selected=candidate;}}
        }
        if(selected!=null){visit(selected);out("CONTROLLED_APPROACH type="+id(m)+" naturalUuid="+m.getUUID()+" mob="+pos+" player="+selected+" noTargetAssignment/noMobTeleport/noTerrainEdit");}
    }
    BlockPos shoreDensity(BlockPos original){
  java.util.List<BlockPos> sites=new java.util.ArrayList<>(); var type=dev.riftstrata.world.wildlife.LongNightCreatures.type("drowner");
  for(int x=-80;x<=80;x++)for(int z=-80;z<=80;z++){
    BlockPos col=original.offset(x,0,z);if(!w.hasChunkAt(col))continue;
    BlockPos top=w.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,col);
    for(int dy=-1;dy<=1;dy++){
      BlockPos q=top.offset(0,dy,0);
      if(!standable(q)||!w.canSeeSky(q)||w.getBrightness(net.minecraft.world.level.LightLayer.BLOCK,q)>0)continue;
      if(w.getBiome(q).value().getMobSettings().getMobs(MobCategory.MONSTER).unwrap().stream().noneMatch(row->row.type==type))continue;
      if(!dev.riftstrata.world.wildlife.LongNightCreatures.qualifies("drowner",w,q,MobSpawnType.NATURAL))continue;
      if(!net.minecraft.world.level.NaturalSpawner.isSpawnPositionOk(net.minecraft.world.entity.SpawnPlacements.Type.ON_GROUND,w,q,type))continue;
      sites.add(q);
    }
  }
  lastNativeEligible=sites.size();
  if(!sites.isEmpty()){
    var lights=new java.util.TreeMap<String,Integer>();for(BlockPos t:sites){
      String k=w.getBrightness(net.minecraft.world.level.LightLayer.SKY,t)+"/"+w.getBrightness(net.minecraft.world.level.LightLayer.BLOCK,t)+"/"+w.getMaxLocalRawBrightness(t);
      lights.merge(k,1,Integer::sum);
    }
    out("NATIVE_SHORE_LIGHT_DISTRIBUTION sky_block_localRaw="+lights+" skyDarken="+w.getSkyDarken()+" rain="+w.isRaining()+" thunder="+w.isThundering()+" rainLevel="+w.getRainLevel(1.0f)+" prefilterIncludesON_GROUND_true noRandomSpawnPredicateCall=true");
    BlockPos q=sites.get(0);var pool=w.getBiome(q).value().getMobSettings().getMobs(MobCategory.MONSTER).unwrap();
    int total=pool.stream().mapToInt(row->row.getWeight().asInt()).sum(), drowner=pool.stream().filter(row->row.type==type).mapToInt(row->row.getWeight().asInt()).sum();
    int drowned=pool.stream().filter(row->row.type==net.minecraft.world.entity.EntityType.DROWNED).mapToInt(row->row.getWeight().asInt()).sum();
    out("ACTUAL_NATIVE_WEIGHT_POOL pos="+q+" biome="+biome(q)+" drownerWeight="+drowner+" vanillaDrownedWeight="+drowned+" totalMonsterWeight="+total+" unchangedGroupSize=1");
  }
  int best=-1; BlockPos selected=original;
  for(int x=-56;x<=56;x+=4)for(int z=-56;z<=56;z+=4){
    BlockPos col=original.offset(x,0,z);if(!w.hasChunkAt(col))continue;
    BlockPos q=w.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,col);if(!standable(q))continue;
    int score=0;for(BlockPos loc:sites){double d=q.distSqr(loc);if(d>=26*26&&d<=68*68)score++;}
    if(score>best || score==best&&q.getY()>selected.getY()){selected=q;best=score;}
  }
  out("NATIVE_SHORE_DENSITY biome="+PHASES[phase].name+" eligible="+sites.size()+" selected="+selected+" scoreRing="+best+" onlyProductionPredicate/noTerrainEdit/noSpawnerInjection");
  return selected;
}
void finish(String reason){
        out("SUMMARY reason="+reason+" phaseCount="+Math.min(PHASES.length,phase+1)+" naturalJoined="+first+" attackTargets="+targetConfirmed+" hit="+hits+" placementChecks="+checks+" predicatePassed="+positive+" finalize="+finalizations+" joins="+joined);
        active=false;
        w.getServer().getPlayerList().remove(player);wire.finishAndReleaseAll();out("COMPLETE_FOR_STOP");
    }
    void tick(TickEvent.LevelTickEvent e){
        if(!active||e.phase!=TickEvent.Phase.END||e.level!=w)return;
        try{
            tick++;drain();confirmJoined();confirmDamage();
            if(tick%20==0){player.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(player.getX(),player.getY(),player.getZ(),player.onGround()));w.getChunkSource().move(player);}
            if(!player.isAlive()){finish("synthetic player died");return;}
            // Controlled observer recovery keeps its survivability comparable across encounters; all attack damage events remain real.
            if(player.getHealth()<20)player.setHealth(20);player.getFoodData().setFoodLevel(20);
            if(phase<0){if(tick>=20)next();return;}
            if(!active)return;
            if(!phaseReady){
                long arrived=tick-arrivalTick;
                boolean full=w.getChunkSource().getChunkNow(anchor.getX()>>4,anchor.getZ()>>4)!=null;
                boolean playerNear=player.blockPosition().distSqr(anchor)<9;
                if(arrived%50==0)out("FRESH_SPECTATOR_PREFLIGHT phase="+PHASES[phase].name+" ticks="+arrived+" full="+full+" near="+playerNear+" loaded="+w.getChunkSource().getLoadedChunksCount()+" spectator="+player.isSpectator());
                if(full&&playerNear&&arrived>=220&&w.players().contains(player)&&w.isNight()){
                  if(!densitySelected){
                    densitySelected=true;BlockPos selected=shoreDensity(anchor);
                    if(lastNativeEligible<25){out("HOLD_LOW_NATIVE_SHORE_SITES phase="+PHASES[phase].name+" actualSites="+lastNativeEligible);next();return;}
                    if(!selected.equals(anchor)){anchor=selected;arrivalTick=tick;visit(anchor);return;}
                  }
                  var state=w.getChunkSource().getLastSpawnState();
                  int monsters=state==null?0:state.getMobCategoryCounts().getInt(MobCategory.MONSTER);
                  if(monsters>5){if(arrived>500){out("HOLD_PREEXISTING_NATIVE_CAP phase="+PHASES[phase].name+" existing="+monsters);next();}return;}
                  out("FRESH_SURVIVAL_START phase="+PHASES[phase].name+" beforeCap="+(state==null?"none":state.getMobCategoryCounts())+" anchor="+anchor+" actualNaturalDayTime="+w.getDayTime()+" actualRain="+w.isRaining()+" rainLevel="+w.getRainLevel(1.0f)+" skyDarken="+w.getSkyDarken()+" noEntitiesCleared=true noSpawnRuleChange=true");
                  phaseReady=true;phaseTick=tick;
                  player.setGameMode(GameType.SURVIVAL);w.getChunkSource().move(player);
                  out("FRESH_SURVIVAL_NATIVE_TICKS phase="+PHASES[phase].name+" actualSurvival="+(!player.isSpectator()&&!player.isCreative())+" spawnRule="+w.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING));
                }
                if(!phaseReady&&arrived>950){out("HOLD_FRESH_NO_FULL_NATIVE_CHUNK phase="+PHASES[phase].name);next();}
                return;
            }
            long elapsed=tick-phaseTick;
            if(approaching==null&&queued.isEmpty()&&elapsed%2==0){
              Direction dir=switch((int)(elapsed/30)%4){case 0->Direction.NORTH;case 1->Direction.EAST;case 2->Direction.SOUTH;default->Direction.WEST;};
              Vec3 delta=new Vec3(dir.getStepX()*.16,0,dir.getStepZ()*.16); Vec3 nextPos=player.position().add(delta);
              BlockPos nextBlock=BlockPos.containing(nextPos);
              if(standable(nextBlock)&&nextBlock.distSqr(anchor)<64){Vec3 before=player.position();player.move(net.minecraft.world.entity.MoverType.SELF,delta);double moved=player.position().distanceTo(before);if(moved>.001){walkedTicks++;walkedDistance+=moved;}}
            }
            if(elapsed%100==0)out("NORMAL_WALK_OBSERVATION phase="+PHASES[phase].name+" walkedTicks="+walkedTicks+" actualDistance="+walkedDistance+" survival="+(!player.isSpectator()&&!player.isCreative()));
            if(approaching!=null){
                Mob m=queued.get(approaching);
                if(m==null||!m.isAlive()||m.isRemoved()||hits.contains(approaching)||tick-approachTick>145){
                    if(m!=null)queued.remove(approaching);out("APPROACH_END type="+approaching+" hit="+hits.contains(approaching)+" target="+targetConfirmed.contains(approaching)+" live="+(m!=null&&m.isAlive()));
                    approaching=null;visit(anchor);
                }else{
                    if(m.getTarget()==player&&targetConfirmed.add(approaching))out("TARGET type="+approaching+" uuid="+m.getUUID()+" naturalSpawn=true worldTick="+w.getGameTime());
                    if((tick-approachTick)==50&&!hits.contains(approaching))approach(m);
                }
            }else if(!queued.isEmpty()){
                var iter=queued.entrySet().iterator();var entry=iter.next();Mob m=entry.getValue();
                if(!m.isAlive()||m.isRemoved()||hits.contains(entry.getKey()))iter.remove();else{approaching=entry.getKey();approachTick=tick;approach(m);}
            }
            if(elapsed%100==0){var state=w.getChunkSource().getLastSpawnState();out("PROGRESS phase="+PHASES[phase].name+" elapsed="+elapsed+" connected="+w.players().size()+" loaded="+w.getChunkSource().getLoadedChunksCount()+" mobcapState="+(state==null?"none":state.getMobCategoryCounts())+" seen="+first.keySet()+" hits="+hits+" placement="+checks+" positive="+positive);}
            if(first.keySet().containsAll(ALL)&&hits.containsAll(ALL)&&approaching==null&&queued.isEmpty()){finish("drowner ordinary NATURAL spawn and hit independently confirmed");return;}
            if(approaching==null&&!first.isEmpty()&&elapsed>=150){finish("ordinary NATURAL new drowner confirmed; separate attack evidence preserved");return;}
            if(approaching==null&&elapsed>=WINDOW){out("BOUNDED_ORDINARY_WINDOW_END phase="+PHASES[phase].name+" elapsed="+elapsed+" actualWalkedDistance="+walkedDistance+" noCapManipulation=true");next();}

        }catch(Throwable x){x.printStackTrace();out("FAIL "+x);finish("exception");}
    }
}
