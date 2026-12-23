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
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

 public final class EcoCounter {

 static final String[] IDS={"crag_burrower","corrosion_wing","blood_sac_crawler","crimson_hunter"};
 ServerLevel w;ServerPlayer p;EmbeddedChannel wire;int tick,phase=-1,age;Mob mob,boss;BlockPos base;boolean active,wallIntact=true;float startHp; int bossAge; boolean bossStage=false;boolean opened=false; final Set<UUID> deathReceipts=new HashSet<>();final List<Mob> peaceful=new ArrayList<>();final Map<String,UUID> persistence=new LinkedHashMap<>();
 public EcoCounter(){if(Boolean.getBoolean("riftwild275qa")){var bus=MinecraftForge.EVENT_BUS;bus.addListener(this::tick);bus.addListener(this::drops);}}
 static void out(String s){System.out.println("WILD275_NATIVE "+s);}
 void start(ServerStartedEvent e){
  var s=e.getServer();if(!s.getWorldPath(LevelResource.ROOT).toString().contains("Synthetic")&&!s.getWorldPath(LevelResource.ROOT).toString().contains("Bench"))throw new IllegalStateException("private QA only");
  w=s.overworld();w.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,s);w.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,s);w.setDayTime(18000);
  p=new ServerPlayer(s,w,new GameProfile(UUID.fromString("6b458fee-ded2-4a59-80be-c3617df4e275"),"EcologyCounterObserver"));Connection c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();s.getPlayerList().placeNewPlayer(c,p);p.setGameMode(GameType.SURVIVAL);
  base=w.getSharedSpawnPos().atY(180);visit(base.offset(4,1,0));active=true;
 }
 void visit(BlockPos at){p.teleportTo(w,at.getX()+.5,at.getY(),at.getZ()+.5,Set.of(),90,0);p.setDeltaMovement(Vec3.ZERO);w.getChunkSource().move(p);}
 void drain(){wire.runPendingTasks();wire.runScheduledPendingTasks();for(int i=0;i<2048;i++){Object x=wire.readOutbound();if(x==null)break;if(x instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));else if(x instanceof ClientboundPlayerPositionPacket pp)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(pp.getId()));ReferenceCountUtil.release(x);}}
 void set(int x,int y,int z,Block b){w.setBlockAndUpdate(base.offset(x,y,z),b.defaultBlockState());}
 void arena(){for(int x=-9;x<=9;x++)for(int z=-4;z<=4;z++){set(x,0,z,Blocks.STONE);for(int y=1;y<=4;y++)set(x,y,z,(x==-9||x==9||Math.abs(z)>=2)?Blocks.STONE:Blocks.AIR);}}
 void wall(){for(int y=1;y<=4;y++)for(int z=-1;z<=1;z++)set(0,y,z,Blocks.STONE);}
 boolean wallOk(){for(int y=1;y<=4;y++)for(int z=-1;z<=1;z++)if(!w.getBlockState(base.offset(0,y,z)).is(Blocks.STONE))return false;return true;}
 Mob spawn(String id,BlockPos at){Mob m=(Mob)ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation("riftstrata",id)).create(w);m.moveTo(at.getX()+.5,at.getY(),at.getZ()+.5,0,0);if(!w.addFreshEntity(m))throw new IllegalStateException(id);return m;}
 void drops(net.minecraftforge.event.entity.living.LivingDropsEvent e){
   if(e.getEntity().level()!=w)return;
   String id=ForgeRegistries.ENTITY_TYPES.getKey(e.getEntity().getType()).getPath();
   if(!java.util.Arrays.asList(IDS).contains(id))return;
   deathReceipts.add(e.getEntity().getUUID());
   out("ECO_REAL_DROPS id="+id+" uuid="+e.getEntity().getUUID()+" playerKill="+(e.getSource().getEntity()==p)+" items="+e.getDrops().stream().map(x->x.getItem().toString()).toList());
 }
 void next(){
  if(mob!=null&&mob.isAlive())mob.discard();phase++;age=0;opened=false;
  if(phase>=IDS.length){
     arena();p.setHealth(20);visit(base.offset(4,1,0));
     for(int i=0;i<IDS.length;i++){Mob m=spawn(IDS[i],base.offset(i*2-4,1,0));peaceful.add(m);}
     boss=spawn("eye_of_cthulhu",base.offset(2,5,0));bossStage=true;bossAge=0;
     out("ECO_BOSS_START activeBoss="+boss.isAlive()+" bossUuid="+boss.getUUID()+" normalEcology="+peaceful.stream().map(Mob::getUUID).toList());return;
  }
  arena();wall();p.setHealth(20);p.removeAllEffects();p.getInventory().clearContent();p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_SWORD));visit(base.offset(4,1,0));
  mob=spawn(IDS[phase],base.offset(-4,1,0));startHp=p.getHealth();
  // Each case uses actual production predicate on out-of-biome high dry fixture.
  boolean allowed=SpawnPlacements.checkSpawnRules(mob.getType(),w,MobSpawnType.NATURAL,base.offset(4,1,0),w.getRandom());
  BlockPos dark=null;BlockPos origin=w.getSharedSpawnPos();
  for(int dx=-16;dx<=16&&dark==null;dx++)for(int dz=-16;dz<=16&&dark==null;dz++)for(int y=-32;y<=35&&dark==null;y++){
    BlockPos q=new BlockPos(origin.getX()+dx,y,origin.getZ()+dz);
    if(!w.hasChunkAt(q)||w.canSeeSky(q)||!w.getBlockState(q).isAir()||!w.getBlockState(q.above()).isAir()||!w.getBlockState(q.below()).isFaceSturdy(w,q.below(),Direction.UP))continue;
    String b=w.getBiome(q).unwrapKey().map(v->v.location().getPath()).orElse("");
    if(!b.equals("corruption")&&!b.equals("crimson"))dark=q;
  }
  if(dark!=null)out("ECO_OUTSIDE_NATIVE_CAVE id="+IDS[phase]+" pos="+dark+" biome="+w.getBiome(dark).unwrapKey().map(v->v.location().toString()).orElse("?")+" productionPredicate="+SpawnPlacements.checkSpawnRules(mob.getType(),w,MobSpawnType.NATURAL,dark,w.getRandom()));
  out("ECO_OUTSIDE_RULE id="+IDS[phase]+" biome="+w.getBiome(base).unwrapKey().map(q->q.location().toString()).orElse("?")+" y="+base.getY()+" allowed="+allowed+" actualProductionPredicate=true");
  out("ECO_WALL_START id="+IDS[phase]+" uuid="+mob.getUUID()+" controlledEntity=true narrowThreeBlockCorridor=true");
 }
 void tick(TickEvent.LevelTickEvent e){
 if(!active||e.phase!=TickEvent.Phase.END||e.level!=w)return;
 try{tick++;drain();p.doTick();if(tick%20==0){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));w.getChunkSource().move(p);}
  if(phase<0){if(tick>=100&&w.isPositionEntityTicking(base))next();return;}age++;
  if(phase>=IDS.length){
    if(bossStage){
      bossAge++;if(p.getHealth()<10)p.setHealth(20);
      if(bossAge>=100){
        out("ECO_BOSS_RESULT sameWorld="+(boss.level()==w)+" bossAlive="+boss.isAlive()+" bossTicks="+boss.tickCount+" ecologyAlive="+peaceful.stream().filter(Entity::isAlive).count()+" ecologyTicks="+peaceful.stream().map(m->Integer.toString(m.tickCount)).toList()+" noTargetAssignments=true");
        if(boss.isAlive())boss.discard();w.getServer().setDifficulty(Difficulty.PEACEFUL,true);bossStage=false;age=0;out("ECO_PEACEFUL_START count="+peaceful.size());
      }return;
    }
    if(age>=40){
    long live=peaceful.stream().filter(Entity::isAlive).count();out("ECO_PEACEFUL_RESULT live="+live+" difficulty="+w.getDifficulty()+" removed="+(live==0));
    w.getServer().setDifficulty(Difficulty.NORMAL,true);arena();
    // Produce exact, named persistent entities for a separate cold reload receipt.
    for(int i=0;i<IDS.length;i++){Mob m=spawn(IDS[i],base.offset(i*2-4,1,0));m.setCustomName(net.minecraft.network.chat.Component.literal("QA_"+IDS[i]));m.setPersistenceRequired();persistence.put(IDS[i],m.getUUID());}
    out("ECO_COLD_SAVE namedControlledUUIDs="+persistence+" notNaturalSpawnRate=true");
    active=false;w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();SuiteCoordinator.done("EcoCounter");
  }return;}
  if(age>=100&&!opened){opened=true;
    out("ECO_WALL_RESULT id="+IDS[phase]+" hp="+startHp+"->"+p.getHealth()+" wallIntact="+wallOk()+" blocked="+(mob.getX()<base.getX()+.1)+" live="+mob.isAlive()+" pos="+mob.blockPosition());
    // Actual player retreat movement over three dry blocks, collision checked independently.
    boolean retreat=true;for(int i=0;i<3;i++){double prior=p.getX();p.move(net.minecraft.world.entity.MoverType.SELF,new Vec3(1,0,0));retreat&=p.getX()>prior+.5;}
    out("ECO_RETREAT_RESULT id="+IDS[phase]+" actualPlayerMove="+retreat+" end="+p.blockPosition()+" hp="+p.getHealth());
    for(int y=1;y<=4;y++)for(int z=-1;z<=1;z++)set(0,y,z,Blocks.AIR);
  }
  if(opened){
    if(!mob.isAlive()||age>=450){out("ECO_KILL_RESULT id="+IDS[phase]+" actualDeath="+!mob.isAlive()+" lootEvent="+deathReceipts.contains(mob.getUUID()));next();return;}
    if(p.getHealth()<10)p.setHealth(20); // controlled player health recovery; no damage alterations for monster
    if(age%15==0){visit(mob.blockPosition().offset(1,0,0));p.attack(mob);}
  }
 }catch(Throwable x){x.printStackTrace();out("FAIL "+x);active=false;SuiteCoordinator.done("EcoCounter");}
 }
}
