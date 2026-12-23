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
    // Selected independent cold FULL habitat centers supplied by the offline scored index.
    static final String SITE_LIST=System.getProperty("riftwild275qa.sites","");
    static final Phase[] PHASES=Arrays.stream(SITE_LIST.split(";")).filter(x->!x.isBlank()).map(x->{
      String g=x.split(",")[0];Set<String> wanted=switch(g){case "village"->Set.of("coffin_revenant","night_hag");case "forest"->Set.of("wendigo","wraith");case "shore"->Set.of("drowner");default->throw new IllegalArgumentException(g);};
      return new Phase(g,wanted,Set.of(),64,false);
    }).toArray(Phase[]::new);
    static final BlockPos[] ORIGINS=Arrays.stream(SITE_LIST.split(";")).filter(x->!x.isBlank()).map(x->{
      String[] a=x.split(",");return new BlockPos(Integer.parseInt(a[1]),Integer.parseInt(a[2]),Integer.parseInt(a[3]));
    }).toArray(BlockPos[]::new);
    int walkedTicks,lastNativeEligible,walkHeading,routeIndex,routeStuck,defenseHits,defenseKills;
    static final boolean DIRECT=Boolean.getBoolean("riftwild275qa.directChain");
    static final List<BlockPos> CHAIN=Arrays.stream(System.getProperty("riftwild275qa.chain","").split(";")).filter(x->!x.isBlank()).map(x->{String[] a=x.split(",");return new BlockPos(Integer.parseInt(a[0]),Integer.parseInt(a[1]),Integer.parseInt(a[2]));}).toList();
    int chainIndex=0,directCalls=0,directEligible=0;boolean withinDirect=false;long firstJoinAt=-1;final Map<UUID,Boolean> directProvenance=new HashMap<>();
    static final List<BlockPos> ROUTE=Arrays.stream(System.getProperty("riftwild275qa.route","").split(";")).filter(x->!x.isBlank()).map(x->{String[] a=x.split(",");return new BlockPos(Integer.parseInt(a[0]),Integer.parseInt(a[1]),Integer.parseInt(a[2]));}).toList();
    double maxNet=0;
 double walkedDistance;boolean rain;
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
        if(PHASES.length!=1||(!DIRECT&&ROUTE.size()!=108)||(DIRECT&&(ROUTE.size()!=1||CHAIN.isEmpty()||CHAIN.size()>400))||!ROUTE.get(0).equals(ORIGINS[0]))throw new IllegalArgumentException("need exact independent shoreline inputs");
        // One bounded QA dusk setup on a private world copy, preserving the saved day index.
        // Thereafter vanilla time progresses uninterrupted; no spawn/cap changes, no repeat draws.
        long saved=w.getDayTime();
        s.setDifficulty(net.minecraft.world.Difficulty.NORMAL,true);
        w.setDayTime((saved/24000L)*24000L+18000L);
        w.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(true,s);
        out("TEST_INITIAL_MIDNIGHT_ONLY before="+saved+" after="+w.getDayTime()+" daylightCycle=true controlledChainMode="+DIRECT);

        if(!w.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING))throw new IllegalStateException("natural spawning disabled");
        player=new ServerPlayer(s,w,new GameProfile(UUID.nameUUIDFromBytes(("DrownerModernV5-"+w.getSeed()).getBytes(java.nio.charset.StandardCharsets.UTF_8)),"Wild275Observer"));
        Connection c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();s.getPlayerList().placeNewPlayer(c,player);player.setGameMode(GameType.SPECTATOR);
        player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_HELMET));player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_CHESTPLATE));player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_LEGGINGS));player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_BOOTS));player.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BREAD,32));player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_SWORD));player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.SHIELD));
        out("START seed="+w.getSeed()+" dayTime="+w.getDayTime()+" moon="+w.getMoonPhase()+" spawn="+w.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)+" difficulty="+w.getDifficulty()+" window="+WINDOW);
        active=true;
    }
    void placement(MobSpawnEvent.SpawnPlacementCheck event){
        if(!active||!phaseReady||event.getLevel().getLevel()!=w||event.getSpawnType()!=MobSpawnType.NATURAL)return;
        var k=ForgeRegistries.ENTITY_TYPES.getKey(event.getEntityType());if(k==null||!k.getNamespace().equals("riftstrata")||!ALL.contains(k.getPath()))return;
        var name=k.getPath();checks.merge(name,1,Integer::sum);
        // Forge event default is vanilla and production predicate result, no mutation of event.
        if(event.getDefaultResult())positive.merge(name,1,Integer::sum);
        var q=event.getPos();out("NATIVE_PLACEMENT_RESULT directCallback="+withinDirect+" type="+name+" nativeMutable="+(q instanceof BlockPos.MutableBlockPos)+" pos="+q+" pass="+event.getDefaultResult()+" habitat="+dev.riftstrata.world.wildlife.LongNightCreatures.qualifies(name,w,q,MobSpawnType.NATURAL)+" biome="+biome(q)+" sky="+w.canSeeSky(q)+" block="+w.getBrightness(net.minecraft.world.level.LightLayer.BLOCK,q));
    }
    void finalizeSpawn(MobSpawnEvent.FinalizeSpawn event){
        if(!active||!phaseReady||event.getLevel().getLevel()!=w||event.getSpawnType()!=MobSpawnType.NATURAL)return;
        Mob m=(Mob)event.getEntity();String n=id(m);if(!ALL.contains(n))return;finalize.put(m.getUUID(),n);directProvenance.put(m.getUUID(),withinDirect);finalizations.merge(n,1,Integer::sum);
        out("FINALIZE directCallback="+withinDirect+" type="+n+" uuid="+m.getUUID()+" position="+m.blockPosition()+" tick="+w.getGameTime()+" spawnReason="+event.getSpawnType()+" biome="+biome(m.blockPosition()));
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
        boolean isFirst=first.putIfAbsent(n,m.getUUID())==null;if(isFirst&&firstJoinAt<0)firstJoinAt=tick;
        if(isFirst||!hits.contains(n)&&!queued.containsKey(n))queued.put(n,m);
        out("JOIN directCallback="+directProvenance.getOrDefault(m.getUUID(),false)+" mode="+(DIRECT?"CONTROLLED_NATIVE_CHAIN_MIXED":"PURE_ORDINARY_NATIVE")+" type="+n+" uuid="+m.getUUID()+" pos="+m.blockPosition()+" biome="+biome(m.blockPosition())+" natural="+m.getSpawnType()+" first="+isFirst+" eventTag=false loadedFromDisk=false actualLevelLookup=true tick="+w.getGameTime()+" phase="+(phase<0?"pre":PHASES[phase].name));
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
    void next(){
        while(++phase<PHASES.length&&first.keySet().containsAll(PHASES[phase].wanted)){}
        if(phase>=PHASES.length){finish("independent cold sites exhausted");return;}
        player.setGameMode(GameType.SPECTATOR);anchor=ORIGINS[phase];
        walkedTicks=0;walkedDistance=0;lastNativeEligible=0;walkHeading=0;
        // One initial positioning per genuinely distinct saved habitat, no block or entity edit.
        visit(anchor);
        phaseTick=tick;arrivalTick=tick;phaseReady=false;densitySelected=false;villageSettling=false;approaching=null;
        out("COLD_FULL_SITE phase="+PHASES[phase].name+" anchor="+anchor+" nativeDayTime="+w.getDayTime()+" elapsedTick="+tick+" wanted="+PHASES[phase].wanted+" noForceLoad=true");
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
    BlockPos shoreDensity(BlockPos original){
      var phaseDef=PHASES[phase];Map<String,List<BlockPos>> byId=new TreeMap<>();
      for(String id:phaseDef.wanted)byId.put(id,new ArrayList<>());
      for(int x=-72;x<=72;x+=2)for(int z=-72;z<=72;z+=2){BlockPos col=original.offset(x,0,z);if(!w.hasChunkAt(col))continue;BlockPos top=w.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,col);
        for(int dy=-2;dy<=1;dy++){BlockPos q=top.offset(0,dy,0);if(!standable(q)||w.getBrightness(net.minecraft.world.level.LightLayer.BLOCK,q)>0)continue;
         for(var row:byId.entrySet()){var type=dev.riftstrata.world.wildlife.LongNightCreatures.type(row.getKey());if(w.getBiome(q).value().getMobSettings().getMobs(MobCategory.MONSTER).unwrap().stream().noneMatch(a->a.type==type))continue;
         if(!dev.riftstrata.world.wildlife.LongNightCreatures.qualifies(row.getKey(),w,q,MobSpawnType.NATURAL)||!net.minecraft.world.level.NaturalSpawner.isSpawnPositionOk(net.minecraft.world.entity.SpawnPlacements.Type.ON_GROUND,w,q,type))continue;row.getValue().add(q);}
        }
      }
      lastNativeEligible=byId.values().stream().mapToInt(List::size).sum();int best=-1;BlockPos chosen=original;
      for(int x=-40;x<=40;x+=4)for(int z=-40;z<=40;z+=4){BlockPos col=original.offset(x,0,z);if(!w.hasChunkAt(col))continue;BlockPos q=w.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,col);if(!standable(q))continue;int score=0;for(var sites:byId.values())for(BlockPos at:sites){double d=q.distSqr(at);if(d>=26*26&&d<=68*68)score++;}if(score>best){best=score;chosen=q;}}
      out("PURE_HABITAT_PREFILTER sampledEvery2Horizontal=true phase="+phaseDef.name+" actualProductionEligible="+byId.entrySet().stream().map(a->a.getKey()+":"+a.getValue().size()).toList()+" selected="+chosen+" score="+best+" noRandomRuleCall=true noBlocksChanged=true");return chosen;
    }

    // Controlled deterministic native-selection verification only. Never use this mode to claim ordinary random generation.
    void directNative(long elapsed){
        if(!DIRECT||!first.isEmpty()||elapsed<100||elapsed%5!=0||directCalls>0)return;
        var type=dev.riftstrata.world.wildlife.LongNightCreatures.type("drowner");
        for(int i=0;i<3&&chainIndex<CHAIN.size()&&first.isEmpty()&&directCalls==0;i++){
          BlockPos at=CHAIN.get(chainIndex++);double distance=player.position().distanceToSqr(Vec3.atBottomCenterOf(at));
          boolean load=w.hasChunkAt(at)&&w.isPositionEntityTicking(at);
          boolean habitat=load&&distance>=26*26&&distance<=100*100&&dev.riftstrata.world.wildlife.LongNightCreatures.qualifies("drowner",w,at,MobSpawnType.NATURAL);
          if(!habitat||!net.minecraft.world.level.NaturalSpawner.isSpawnPositionOk(net.minecraft.world.entity.SpawnPlacements.Type.ON_GROUND,w,at,type)
            ||!w.noCollision(type.getAABB(at.getX()+.5,at.getY(),at.getZ()+.5)))continue;
          // Exactly the Forge-adjusted ordinary pool used by NaturalSpawner.mobsAt in the overworld. No pool alteration.
          var pool=net.minecraftforge.event.ForgeEventFactory.getPotentialSpawns(w,MobCategory.MONSTER,at,
              w.getChunkSource().getGenerator().getMobsAt(w.getBiome(at),w.structureManager(),MobCategory.MONSTER,at));
          int weight=0,total=0;for(var entry:pool.unwrap()){int n=entry.getWeight().asInt();total+=n;if(entry.type==type)weight+=n;}
          out("TRUE_NATIVE_WEIGHTED_POOL pos="+at+" entries="+pool.unwrap()+" targetWeight="+weight+" totalWeight="+total);
          if(weight==0||w.getBrightness(net.minecraft.world.level.LightLayer.BLOCK,at)>0)continue;
          Long chosen=null; int offsetMatches=0,poolMatches=0,monsterMatches=0;
          for(long candidate=0;candidate<1000000;candidate++){
              var probe=net.minecraft.util.RandomSource.create(candidate);
              if(probe.getClass()!=w.getRandom().getClass())throw new IllegalStateException("RNG_IMPLEMENTATION_MISMATCH "+probe.getClass()+" versus "+w.getRandom().getClass());
              if(probe.nextFloat()==0)continue;
              int dx=probe.nextInt(6)-probe.nextInt(6);int dz=probe.nextInt(6)-probe.nextInt(6);
              if(dx!=0||dz!=0)continue;offsetMatches++;
              var selected=pool.getRandom(probe);if(selected.isEmpty()||selected.get().type!=type)continue;poolMatches++;
              var e=selected.get();probe.nextInt(1+e.maxCount-e.minCount);
              // Actual ordinary monster light and spawn-floor checks, on a private RNG only. No entity placement.
              if(!net.minecraft.world.entity.monster.Monster.checkMonsterSpawnRules((net.minecraft.world.entity.EntityType)type,w,MobSpawnType.NATURAL,at,probe))continue;
              monsterMatches++;chosen=candidate;break;
          }
          if(chosen==null){out("CONTROLLED_SEED_SEARCH_NO_MATCH pos="+at+" bounded=1000000 offsetMatches="+offsetMatches+" poolMatches="+poolMatches);chainIndex=CHAIN.size();return;}
          out("CONTROLLED_SINGLE_NATIVE_SEED pos="+at+" seed="+chosen+" sameRngClass="+w.getRandom().getClass().getName()+" offsetMatches="+offsetMatches+" poolMatches="+poolMatches+" monsterMatches="+monsterMatches+" noPoolChange=true noEntityInjection=true");
          directEligible++;withinDirect=true;
          try{
              w.getRandom().setSeed(chosen);
              net.minecraft.world.level.NaturalSpawner.spawnCategoryForPosition(MobCategory.MONSTER,w,at);
              directCalls++;
          }finally{withinDirect=false;}
        }
    }

void finish(String reason){
        out("SUMMARY reason="+reason+" phaseCount="+Math.min(PHASES.length,phase+1)+" naturalJoined="+first+" attackTargets="+targetConfirmed+" hit="+hits+" placementChecks="+checks+" predicatePassed="+positive+" finalize="+finalizations+" joins="+joined+" pathIndex="+routeIndex+" pathTotal="+ROUTE.size()+" maxNet="+maxNet+" defenseHits="+defenseHits+" defenseKills="+defenseKills+" directMode="+DIRECT+" directCalls="+directCalls+" directEligible="+directEligible+" uniqueSitesVisited="+chainIndex);
        active=false;
        w.getServer().getPlayerList().remove(player);wire.finishAndReleaseAll();out("COMPLETE_FOR_STOP");
    }
    void tick(TickEvent.LevelTickEvent e){
        if(!active||e.phase!=TickEvent.Phase.END||e.level!=w)return;
        try{
            tick++;drain();confirmJoined();confirmDamage();
            if(tick%20==0){player.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(player.getX(),player.getY(),player.getZ(),player.onGround()));w.getChunkSource().move(player);}
            if(!player.isAlive()){finish("synthetic player died");return;}
            player.doTick(); // observed ordinary player tick; no health or food reset, no entity removal.
            if(!player.isSpectator()&&!player.isUsingItem()&&player.getHealth()<12&&player.getFoodData().needsFood())for(int j=0;j<9;j++)if(player.getInventory().items.get(j).is(net.minecraft.world.item.Items.BREAD)){player.getInventory().selected=j;player.gameMode.useItem(player,w,player.getMainHandItem(),net.minecraft.world.InteractionHand.MAIN_HAND);break;}
            if(phase<0){if(tick>=20)next();return;}
            if(!active)return;
            if(!phaseReady){
                long arrived=tick-arrivalTick;
                boolean full=w.getChunkSource().getChunkNow(anchor.getX()>>4,anchor.getZ()>>4)!=null;
                boolean playerNear=player.blockPosition().distSqr(anchor)<9;
                if(arrived%50==0)out("FRESH_SPECTATOR_PREFLIGHT phase="+PHASES[phase].name+" ticks="+arrived+" full="+full+" near="+playerNear+" loaded="+w.getChunkSource().getLoadedChunksCount()+" spectator="+player.isSpectator());
                if(full&&playerNear&&arrived>=120&&w.players().contains(player)){
                  if(!standable(anchor)){out("HOLD_COLD_STANDABILITY "+anchor);next();return;}
                  if(!densitySelected&&w.isNight()){
                    densitySelected=true;BlockPos selected=shoreDensity(anchor);
                    if(w.isNight()&&lastNativeEligible<4){out("HOLD_LOW_LIVE_ELIGIBILITY phase="+PHASES[phase].name+" actualSites="+lastNativeEligible);next();return;}
                    // Static anchor only; selection is a measurement, not a second teleport.
                    out("LIVE_DENSITY_NOT_REPOSITIONED selectedHypothetical="+selected+" actualAnchor="+anchor);
                  }
                  var state=w.getChunkSource().getLastSpawnState();
                  out("FRESH_SURVIVAL_START phase="+PHASES[phase].name+" beforeCap="+(state==null?"none":state.getMobCategoryCounts())+" anchor="+anchor+" actualNaturalDayTime="+w.getDayTime()+" actualRain="+w.isRaining()+" rainLevel="+w.getRainLevel(1.0f)+" skyDarken="+w.getSkyDarken()+" noEntitiesCleared=true noSpawnRuleChange=true");
                  phaseReady=true;phaseTick=tick;
                  player.setGameMode(GameType.SURVIVAL);w.getChunkSource().move(player);
                  out("FRESH_SURVIVAL_NATIVE_TICKS phase="+PHASES[phase].name+" actualSurvival="+(!player.isSpectator()&&!player.isCreative())+" spawnRule="+w.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING));
                }
                if(!phaseReady&&arrived>950){out("HOLD_FRESH_NO_FULL_NATIVE_CHUNK phase="+PHASES[phase].name);next();}
                return;
            }
            long elapsed=tick-phaseTick;directNative(elapsed);
            if(!densitySelected&&w.isNight()){densitySelected=true;BlockPos hypothetical=shoreDensity(anchor);out("NIGHT_LIVE_DENSITY actualAnchor="+anchor+" hypothetical="+hypothetical+" noTeleport=true");}

            if(!player.isUsingItem()&&player.getAttackStrengthScale(0.0F)>.90F){
              var approachingHostile=w.getEntitiesOfClass(Mob.class,player.getBoundingBox().inflate(3.1),m->m.isAlive()&&m.getType().getCategory()==MobCategory.MONSTER&&m.getTarget()==player&&player.distanceToSqr(m)<=9&&player.hasLineOfSight(m))
                .stream().min(Comparator.comparingDouble(m->player.distanceToSqr(m))).orElse(null);
              if(approachingHostile!=null){
                float before=approachingHostile.getHealth(), ours=player.getHealth();
                player.getInventory().selected=0;
                if(player.getMainHandItem().is(net.minecraft.world.item.Items.IRON_SWORD)){
                  player.attack(approachingHostile);player.swing(net.minecraft.world.InteractionHand.MAIN_HAND);defenseHits++;
                  if(!approachingHostile.isAlive())defenseKills++;
                  out("NORMAL_DEFENSE target="+ForgeRegistries.ENTITY_TYPES.getKey(approachingHostile.getType())+" uuid="+approachingHostile.getUUID()+" actualBefore="+before+" actualAfter="+approachingHostile.getHealth()+" victimHealth="+ours+" distance="+player.distanceTo(approachingHostile)+" autonomousTarget=true");
                }
              }
            }
            if(!player.isUsingItem()&&routeIndex<ROUTE.size()){
              BlockPos target=ROUTE.get(routeIndex);Vec3 goal=Vec3.atBottomCenterOf(target);Vec3 before=player.position();
              var diff=goal.subtract(before);
              if(diff.horizontalDistance()<.075&&Math.abs(diff.y)<.18){
                out("ORDINARY_PATH_WITNESS index="+routeIndex+" target="+target+" actual="+before+" biome="+biome(player.blockPosition())+" health="+player.getHealth());routeIndex++;routeStuck=0;
              }else{
                player.move(net.minecraft.world.entity.MoverType.SELF,new Vec3(0,-.13,0));
                diff=goal.subtract(player.position());Vec3 horizontal=new Vec3(diff.x,0,diff.z);
                if(horizontal.lengthSqr()>.000001)player.move(net.minecraft.world.entity.MoverType.SELF,horizontal.normalize().scale(Math.min(.17,horizontal.length())));
                double moved=player.position().distanceTo(before);
                if(moved>.003){walkedTicks++;walkedDistance+=moved;routeStuck=0;}else routeStuck++;
                maxNet=Math.max(maxNet,player.position().subtract(Vec3.atBottomCenterOf(ROUTE.get(0))).horizontalDistance());
                if(routeStuck>120){finish("HOLD real path obstructed at "+target);return;}
              }
            }
            if(elapsed%100==0)out("NORMAL_WALK_OBSERVATION phase="+PHASES[phase].name+" walkedTicks="+walkedTicks+" actualDistance="+walkedDistance+" netMax="+maxNet+" routeIndex="+routeIndex+" defenseHits="+defenseHits+" defenseKills="+defenseKills+" hp="+player.getHealth()+" food="+player.getFoodData().getFoodLevel()+" survival="+(!player.isSpectator()&&!player.isCreative()));
            for(Mob m:queued.values())if(m.isAlive()&&m.getTarget()==player&&targetConfirmed.add(id(m)))out("PURE_NATIVE_TARGET type="+id(m)+" uuid="+m.getUUID()+" noControlledApproach=true");
            if(elapsed%100==0){var state=w.getChunkSource().getLastSpawnState();out("PROGRESS phase="+PHASES[phase].name+" elapsed="+elapsed+" nativeDayTime="+w.getDayTime()+" night="+w.isNight()+" connected="+w.players().size()+" loaded="+w.getChunkSource().getLoadedChunksCount()+" mobcapState="+(state==null?"none":state.getMobCategoryCounts())+" seen="+first.keySet()+" hits="+hits+" placement="+checks+" positive="+positive);}
            if(firstJoinAt>=0&&(hits.contains("drowner")||tick-firstJoinAt>=160)){finish("new native Drowner confirmed; bounded actual attack observation");return;}
            if(DIRECT&&(chainIndex>=CHAIN.size()||directCalls>0)&&firstJoinAt<0&&elapsed>=100+((CHAIN.size()+2)/3)*5+30){finish("unique direct native terrain sites exhausted");return;}
            if(elapsed>=WINDOW){out("BOUNDED_ORDINARY_WINDOW_END phase="+PHASES[phase].name+" elapsed="+elapsed+" actualWalkedDistance="+walkedDistance+" pathCompleted="+(routeIndex==ROUTE.size())+" netMax="+maxNet+" nativeDefenseHits="+defenseHits+" nativeDefenseKills="+defenseKills+" noCapManipulation=true");queued.clear();next();}

        }catch(Throwable x){x.printStackTrace();out("FAIL "+x);finish("exception");}
    }
}
