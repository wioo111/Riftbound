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
      new Phase("swamp_density_known",Set.of("drowner"),Set.of("swamp","mangrove_swamp"),65,false)
    };
    final java.util.ArrayList<BlockPos> nativeCandidates=new java.util.ArrayList<>();
    int calls=0; boolean withinControlledCall; final java.util.Set<UUID> controlled=new java.util.HashSet<>();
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
        Connection c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();s.getPlayerList().placeNewPlayer(c,player);player.setGameMode(GameType.SURVIVAL);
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
        Mob m=(Mob)event.getEntity();String n=id(m);if(!ALL.contains(n))return;if(withinControlledCall)controlled.add(m.getUUID());out("CONTROLLED_ORIGIN uuid="+m.getUUID()+" accelerated="+withinControlledCall);finalize.put(m.getUUID(),n);finalizations.merge(n,1,Integer::sum);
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
        var p=PHASES[phase];BlockPos center;
        if(p.name.equals("mangrove_known_positive"))center=new BlockPos(616,63,-1734);
        else if(p.name.equals("swamp_density_known"))center=new BlockPos(228,63,-1972);
        else if(p.name.equals("beach_density_known"))center=new BlockPos(-280,63,208);
        else if(p.name.startsWith("village"))center=new BlockPos(1320,69,-1828); // prior independently verified seed2029 natural healthy savanna village
        else{
            BlockPos origin=new BlockPos(w.getSharedSpawnPos().getX(),p.centerY,w.getSharedSpawnPos().getZ());
            var found=w.findClosestBiome3d(b->b.unwrapKey().map(k->p.biomes.contains(k.location().getPath())).orElse(false),origin,4096,48,16);
            if(found==null){out("NO_BIOME phase="+p.name);next();return;}center=found.getFirst();
            out("LOCATE phase="+p.name+" biome="+found.getSecond().unwrapKey().map(k->k.location().toString()).orElse("unknown")+" noisePos="+center);
        }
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
      if(dev.riftstrata.world.wildlife.LongNightCreatures.qualifies("drowner",w,q,MobSpawnType.NATURAL))sites.add(q);
    }
  }
  int best=-1; BlockPos selected=original;
  for(int x=-56;x<=56;x+=4)for(int z=-56;z<=56;z+=4){
    BlockPos col=original.offset(x,0,z);if(!w.hasChunkAt(col))continue;
    BlockPos q=w.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,col);if(!standable(q))continue;
    int score=0;for(BlockPos loc:sites){double d=q.distSqr(loc);if(d>=26*26&&d<=68*68)score++;}
    if(score>best){selected=q;best=score;}
  }
  out("NATIVE_SHORE_DENSITY biome="+PHASES[phase].name+" eligible="+sites.size()+" selected="+selected+" scoreRing="+best+" onlyProductionPredicate/noTerrainEdit/noSpawnerInjection");
  return selected;
}
@SuppressWarnings("unchecked")
    void nativeBurst(long elapsed){
      if(elapsed==80){
        nativeCandidates.clear();var type=dev.riftstrata.world.wildlife.LongNightCreatures.type("drowner");
        for(int dx=-72;dx<=72;dx++)for(int dz=-72;dz<=72;dz++){
          int d2=dx*dx+dz*dz;if(d2<28*28||d2>70*70)continue;BlockPos q=anchor.offset(dx,0,dz);
          if(!w.hasChunkAt(q))continue;BlockPos top=w.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,q);
          for(int dy=-1;dy<=1;dy++){BlockPos at=top.offset(0,dy,0);
            if(!standable(at)||!w.isPositionEntityTicking(at)||!w.getBiome(at).value().getMobSettings().getMobs(MobCategory.MONSTER).unwrap().stream().anyMatch(row->row.type==type))continue;
            if(!net.minecraft.world.entity.SpawnPlacements.checkSpawnRules((net.minecraft.world.entity.EntityType)type,w,MobSpawnType.NATURAL,at,w.random))continue;
            var mob=type.create(w); if(mob!=null){mob.moveTo(at.getX()+.5,at.getY(),at.getZ()+.5,0,0);if(w.noCollision(mob,mob.getBoundingBox()))nativeCandidates.add(at);}
          }
        }
        out("DROWNER_ACTUAL_NATIVE_ELIGIBLE sites="+nativeCandidates.size()+" first="+nativeCandidates.stream().limit(6).toList()+" noInjectedEntities");
      }
      if(elapsed<80||elapsed%5!=0||nativeCandidates.isEmpty()||calls>=200||!first.isEmpty())return;
      for(int i=0;i<4&&calls<200&&first.isEmpty();i++){
        BlockPos at=nativeCandidates.get(w.random.nextInt(nativeCandidates.size()));
        if(player.distanceToSqr(at.getX(),at.getY(),at.getZ())<=26*26)continue;
        withinControlledCall=true;
        try{net.minecraft.world.level.NaturalSpawner.spawnCategoryForPosition(MobCategory.MONSTER,w,at);calls++;}
        finally{withinControlledCall=false;}
      }
      if(elapsed%50==0)out("DROWNER_CONTROLLED_NATIVE_CALLS calls="+calls+" unchangedWeights_noEntityInjection_noCapTurnover=true");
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
                var state=w.getChunkSource().getLastSpawnState();int spawnable=state==null?0:state.getSpawnableChunkCount();
                boolean full=w.getChunkSource().getChunkNow(anchor.getX()>>4,anchor.getZ()>>4)!=null;
                boolean entityTick=w.isPositionEntityTicking(anchor);
                boolean playerNear=player.blockPosition().distSqr(anchor)<25;
                long arrived=tick-arrivalTick;
                int residents=w.getEntitiesOfClass(net.minecraft.world.entity.npc.Villager.class,new AABB(anchor).inflate(48),v->v.isAlive()).size();
                if(arrived%50==0)out("READINESS phase="+PHASES[phase].name+" arrived="+arrived+" full="+full+" entityTick="+entityTick+" spawnableChunks="+spawnable+" player="+player.blockPosition()+" playerNear="+playerNear+" survival="+(!player.isCreative()&&!player.isSpectator())+" connected="+w.players().contains(player)+" actualVillagers="+residents+" village="+w.isVillage(anchor)+" skyDarken="+w.getSkyDarken()+" night="+w.isNight()+" loaded="+w.getChunkSource().getLoadedChunksCount());
                if(full&&entityTick&&spawnable>0&&playerNear&&w.players().contains(player)&&(!villageSettling||arrived>=200&&residents>0)) {
                  if(!densitySelected){
                    if(arrived<350)return;
                    densitySelected=true; BlockPos selected=shoreDensity(anchor);
                    if(!selected.equals(anchor)){anchor=selected;arrivalTick=tick;visit(anchor);return;}
                  }

                   if(villageSettling){villageSettling=false;w.setDayTime(18000);return;}
                   if(w.isNight()&&w.getMoonPhase()==0){phaseReady=true;phaseTick=tick;out("READY_NATIVE_NIGHT phase="+PHASES[phase].name+" full="+full+" entityTick="+entityTick+" spawnableChunks="+spawnable+" pos="+player.blockPosition()+" villagers="+residents+" village="+w.isVillage(anchor)+" skyDarken="+w.getSkyDarken()+" loaded="+w.getChunkSource().getLoadedChunksCount());}
                }
                if(!phaseReady&&arrived>650){out("HOLD_NO_VALID_PLAYER_REGION phase="+PHASES[phase].name+" no natural outcome counted");next();}return;
            }
            long elapsed=tick-phaseTick;nativeBurst(elapsed);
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
            // Phase 1 allows untouched natural population. After 300 ticks, a bounded population turnover removes only unrelated vanilla hostile mobs
            // in visited test region to create enough genuine spawn opportunities for rare types. Reported separately, never claimed production spawn-rate.
            if(false){
                int count=0;
                for(var mob:w.getEntitiesOfClass(Mob.class,new AABB(anchor).inflate(128),m->m.isAlive()&&m.getType().getCategory()==MobCategory.MONSTER&&ForgeRegistries.ENTITY_TYPES.getKey(m.getType()).getNamespace().equals("minecraft")&&!m.isPersistenceRequired())){mob.discard();if(++count==120)break;}
                out("CONTROLLED_CAP_TURNOVER phase="+PHASES[phase].name+" discardedVanillaHostiles="+count+" noSpawnInjection=true");
            }
            if(!first.isEmpty()&&approaching==null&&queued.isEmpty()){finish("new drowner original-chain spawn confirmed; accelerated UUIDs="+controlled);return;}
            if(approaching==null&&(elapsed>=WINDOW||elapsed>=250&&first.keySet().containsAll(PHASES[phase].wanted)&&hits.containsAll(PHASES[phase].wanted)))next();
        }catch(Throwable x){x.printStackTrace();out("FAIL "+x);finish("exception");}
    }
}
