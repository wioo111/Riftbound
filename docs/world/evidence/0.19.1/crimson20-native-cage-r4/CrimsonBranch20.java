package privateqa.crimson20;
import net.minecraft.world.Difficulty;
import java.util.*;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.level.*;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.fml.common.Mod;

@Mod("crimsonbranch20qa") public final class CrimsonBranch20 {
    private static final BlockPos WATCH=new BlockPos(-525,58,36);
    private static final BlockPos[] WALK={
      WATCH,new BlockPos(-525,58,35),new BlockPos(-525,58,34),
      new BlockPos(-524,58,34),new BlockPos(-523,58,34),new BlockPos(-522,58,34),
      new BlockPos(-521,58,34),new BlockPos(-520,58,34),new BlockPos(-520,58,35),
      new BlockPos(-520,58,36),new BlockPos(-519,58,36),new BlockPos(-518,58,36)
    };
    private static final BlockPos EAST=new BlockPos(-518,58,35),WEST=new BlockPos(-536,58,31),NORTH=new BlockPos(-527,58,23);
    private static final UUID ID=UUID.fromString("20000000-0000-4000-8000-000000000020");
    private ServerLevel w; private ServerPlayer p; private EmbeddedChannel wire; private SpawnerBlockEntity spawner;
    private final Set<UUID> proposed=new HashSet<>(),joined=new HashSet<>(),windowJoined=new HashSet<>(),entered=new HashSet<>(),pressure=new HashSet<>();
    private final boolean cleared=Boolean.getBoolean("riftstrata.qa.crimsonbranch20.cleared");
    private int stage=0,move,stalled,preStat; private long started,clock,breakAt,began;
    private long intervention=-1,firstObservedAbsent=-1; private float minHp=20;
    private final java.util.Map<UUID,String> sourceTimeline=new java.util.LinkedHashMap<>();
    private final java.util.Map<UUID,String> firstPressure=new java.util.LinkedHashMap<>();
    private net.minecraft.core.Direction face;
    private float miningProgress; private float minDestroyRate=Float.MAX_VALUE, maxDestroyRate;
    private Vec3 miningPosition;
    private void groundAndRay(boolean originalCage){
       Vec3 before=p.position();
       p.move(MoverType.PLAYER,new Vec3(0,-.03125,0));
       require(p.onGround()&&p.position().distanceToSqr(before)<1e-10&&Math.abs(p.getY()-58.0)<1e-8
           &&w.getFluidState(p.blockPosition()).isEmpty()&&w.noCollision(p,p.getBoundingBox()),
           "original dry ground contact pos="+p.position()+" grounded="+p.onGround());
       if(originalCage){
         Vec3 eye=p.getEyePosition();
         var hit=w.clip(new ClipContext(eye,Vec3.atCenterOf(EAST),ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
         require(hit.getType()==HitResult.Type.BLOCK&&hit.getBlockPos().equals(EAST)
             &&eye.distanceToSqr(hit.getLocation())<9.0&&(face==null||face==hit.getDirection()),"native stable reach to original cage "+hit);
         face=hit.getDirection();
       }
    }
    private float destroyRate(){
       float f=w.getBlockState(EAST).getDestroyProgress(p,w,EAST);
       require(Float.isFinite(f)&&f>0&&f<1,"expected gradual native mining rate="+f);
       minDestroyRate=Math.min(minDestroyRate,f);maxDestroyRate=Math.max(maxDestroyRate,f);return f;
    }
    private static final long WINDOW=340;
    private static void require(boolean ok,String s){if(!ok)throw new IllegalStateException(s);}
    public CrimsonBranch20(){if(Boolean.getBoolean("riftstrata.qa.crimsonbranch20")){
       MinecraftForge.EVENT_BUS.addListener(this::cmd);MinecraftForge.EVENT_BUS.addListener(this::tick);
       MinecraftForge.EVENT_BUS.addListener(this::spawn);MinecraftForge.EVENT_BUS.addListener(this::join);}}
    private void cmd(RegisterCommandsEvent e){e.getDispatcher().register(Commands.literal("crimsonbranch20")
       .requires(c->c.getEntity()==null&&c.hasPermission(4)).executes(c->{
       try{
          w=c.getSource().getServer().overworld();
          require(stage==0&&w.getSeed()==12001&&w.getDifficulty()==Difficulty.NORMAL&&w.players().isEmpty()&&w.getForcedChunks().isEmpty()
           &&w.getServer().getWorldPath(LevelResource.ROOT).normalize().getFileName().toString().equals("CrimsonBranch20Synthetic"),"known private natural lair only");
          require(!java.nio.file.Files.exists(w.getServer().getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(ID+".dat")),"fresh actor in cloned world");
          p=new ServerPlayer(w.getServer(),w,new GameProfile(ID,"CrimsonBranch20"));
          p.moveTo(-524.5,58,36.5,0,0);
          var conn=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(conn);conn.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();
          w.getServer().getPlayerList().placeNewPlayer(conn,p);w.getServer().getConnection().getConnections().add(conn);
          require(p.blockPosition().equals(WATCH)&&p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL,"actual standard survival on test's known native upper core approach");
          require(p.getInventory().isEmpty(),"first configured test");
          for(var pair:java.util.Map.of(net.minecraft.world.entity.EquipmentSlot.HEAD,Items.IRON_HELMET,
           net.minecraft.world.entity.EquipmentSlot.CHEST,Items.IRON_CHESTPLATE,
           net.minecraft.world.entity.EquipmentSlot.LEGS,Items.IRON_LEGGINGS,
           net.minecraft.world.entity.EquipmentSlot.FEET,Items.IRON_BOOTS).entrySet())p.setItemSlot(pair.getKey(),new ItemStack(pair.getValue()));
          p.getInventory().setItem(0,new ItemStack(Items.IRON_PICKAXE));p.getInventory().selected=0;
          p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND,new ItemStack(Items.SHIELD));
          started=w.getGameTime();stage=1;move=1;
          System.out.println("CRIMSON20_SETUP initial one QA placement in naturally generated upper hall; no stage edits, one pickaxe and shield, iron; no combat/time or forced chunks");
       }catch(Throwable t){close("HOLD "+t);}return 1;}));}
    private void drain(){
       wire.runPendingTasks();Object o;ClientboundPlayerPositionPacket set=null;
       while((o=wire.readOutbound())!=null)try{
        if(o instanceof ClientboundPlayerPositionPacket pp)set=pp;
        if(o instanceof ClientboundKeepAlivePacket kk)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(kk.getId()));
       }finally{ReferenceCountUtil.release(o);}
       if(set!=null)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(set.getId()));
    }
    private void spawn(MobSpawnEvent.FinalizeSpawn event){
      if(w!=null&&p!=null&&spawner!=null&&event.getLevel().getLevel()==w
       &&event.getSpawnType()==MobSpawnType.SPAWNER&&event.getSpawner()==spawner.getSpawner()
       &&event.getEntity().getType()==net.minecraft.world.entity.EntityType.SPIDER)
        proposed.add(event.getEntity().getUUID());
    }
    private void join(EntityJoinLevelEvent e){
      if(w!=null&&e.getLevel()==w&&!e.loadedFromDisk()&&proposed.contains(e.getEntity().getUUID())){
        UUID key=e.getEntity().getUUID();joined.add(key);
        long t=w.getGameTime();
        sourceTimeline.put(key,"tick="+t+",stage="+stage);
        if(intervention>=0&&t>intervention)windowJoined.add(key);
        System.out.println("CRIMSON20_EAST_JOIN native exact BaseSpawner uuid="+key+" game="+w.getGameTime()+" stage="+stage);
      }
    }
    private boolean approach(BlockPos q){
       require(w.hasChunkAt(q)&&w.getFluidState(q).isEmpty()&&w.getFluidState(q.above()).isEmpty()
           &&w.getBlockState(q.below()).isFaceSturdy(w,q.below(),net.minecraft.core.Direction.UP),"dry original approach floor "+q);
       Vec3 gap=Vec3.atBottomCenterOf(q).subtract(p.position());
       if(gap.length()<.056){stalled=0;return true;}
       var a=p.position();p.move(MoverType.PLAYER,gap.scale(Math.min(1,.13/gap.length())));
       require(w.noCollision(p,p.getBoundingBox()),"vanilla approach collision");
       if(a.distanceTo(p.position())<.015)require(++stalled<25,"actual path blocked "+q);else stalled=0;
       return false;
    }
    private void tick(TickEvent.ServerTickEvent e){
      if(e.phase!=TickEvent.Phase.END||stage<=0||p==null||wire==null)return;
      try {
       drain();long now=w.getGameTime(); if(now==clock)return;clock=now;
       minHp=Math.min(minHp,p.getHealth());
       require(now-started<900&&p.isAlive()&&p.getHealth()>=10&&w.getForcedChunks().isEmpty(),
          "safe bounded live actor and no ticket pos="+p.position()+" hp="+p.getHealth()+" minHp="+minHp);
       if(stage==3&&firstObservedAbsent<0&&!w.getBlockState(EAST).is(Blocks.SPAWNER))firstObservedAbsent=now;
       if(!w.isPositionEntityTicking(p.blockPosition()))return;
       p.setDeltaMovement(Vec3.ZERO);p.doTick();
       if(now%20==0){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));w.getChunkSource().move(p);}
       if(stage==1){
        require(w.hasChunkAt(EAST)&&w.hasChunkAt(WEST)&&w.hasChunkAt(NORTH),"all original arm chunks resident through actor");
        require(w.getBlockEntity(EAST) instanceof SpawnerBlockEntity&&w.getBlockEntity(WEST) instanceof SpawnerBlockEntity
          &&w.getBlockEntity(NORTH) instanceof SpawnerBlockEntity,"all three untouched authored spawners at entry");
        spawner=(SpawnerBlockEntity)w.getBlockEntity(EAST);stage=2;
       }
       if(stage==2){
        if(!approach(WALK[move]))return;
        if(++move<WALK.length)return;
        groundAndRay(true);
        require(w.mayInteract(p,EAST)&&p.getMainHandItem().is(Items.IRON_PICKAXE),"ordinary region and native iron mining");
        preStat=p.getStats().getValue(Stats.BLOCK_MINED.get(Blocks.SPAWNER));breakAt=now;miningPosition=p.position();miningProgress=destroyRate();
        System.out.println("CRIMSON20_DIG_START tick="+now+" face="+face+" grounded="+p.onGround()
            +" initialRate="+miningProgress+" matchedNoMine="+(!cleared)+" pos="+miningPosition);
        if(cleared)p.connection.handlePlayerAction(new ServerboundPlayerActionPacket(ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK,EAST,face,1));
        stage=3;return;
       }
       if(stage==3){
        boolean intact=w.getBlockState(EAST).is(Blocks.SPAWNER);
        if(now-breakAt>180)throw new IllegalStateException("native dig deadline progress="+miningProgress+" grounded="+p.onGround());
        require(p.position().distanceToSqr(miningPosition)<.0144,"mining stance disrupted by real motion");
        groundAndRay(intact);
        if(intact){
         miningProgress+=destroyRate();
         if(miningProgress<1.0F)return;
         if(cleared)p.connection.handlePlayerAction(new ServerboundPlayerActionPacket(ServerboundPlayerActionPacket.Action.STOP_DESTROY_BLOCK,EAST,face,2));
        }
        System.out.println("CRIMSON20_DIG_RESULT ticks="+(now-breakAt)+" progress="+miningProgress+" nativeRate="+minDestroyRate+".."+maxDestroyRate
          +" grounded="+p.onGround()+" cageIntact="+w.getBlockState(EAST).is(Blocks.SPAWNER)
          +" minedDelta="+(p.getStats().getValue(Stats.BLOCK_MINED.get(Blocks.SPAWNER))-preStat)+" damage="+p.getMainHandItem().getDamageValue());
        require(cleared? !w.getBlockState(EAST).is(Blocks.SPAWNER)
         &&p.getStats().getValue(Stats.BLOCK_MINED.get(Blocks.SPAWNER))==preStat+1
         &&p.getMainHandItem().getDamageValue()==1 : w.getBlockState(EAST).is(Blocks.SPAWNER),"real player mined original cage once or exact intact control");
        intervention=now;
        if(cleared&&firstObservedAbsent<0)firstObservedAbsent=now;
        System.out.println("CRIMSON20_CAGE unchanged-or-native-break cleared="+cleared+" treatmentTick="+intervention
         +" firstObservedAbsent="+firstObservedAbsent+" beforeWindowJoined="+joined.size()
         +" statDelta="+(p.getStats().getValue(Stats.BLOCK_MINED.get(Blocks.SPAWNER))-preStat)+" pickDamage="+p.getMainHandItem().getDamageValue());
        stage=4;move=WALK.length-2;return;
       }
       if(stage==4){
        if(!approach(WALK[move]))return;
        if(--move>=0)return;
        require(p.blockPosition().equals(WATCH),"same central observation point in A and B");
        stage=5;began=now;
        System.out.println("CRIMSON20_CENTER tick="+began+" retreatTicks="+(began-intervention)+" watch="+p.position()+" health="+p.getHealth());return;
       }
       if(stage==5){
        require(w.getBlockState(WEST).is(Blocks.SPAWNER)&&w.getBlockState(NORTH).is(Blocks.SPAWNER),"other arms undisturbed");
        for(UUID key:joined){
         var m=w.getEntity(key);
         if(m!=null&&m.isAlive()&&m.getX()>=-532&&m.getX()<=-523&&m.getY()>=57&&m.getY()<61&&m.getZ()>=30&&m.getZ()<=39){
           entered.add(key);
           if(windowJoined.contains(key)&&pressure.add(key)){
             float hostileHp=m instanceof net.minecraft.world.entity.LivingEntity living?living.getHealth():-1;
             String details="enterTick="+now+",pos="+m.position()+",hostileHp="+hostileHp+",actorHp="+p.getHealth();
             firstPressure.put(key,details);
             System.out.println("CRIMSON20_PRESSURE "+key+" "+sourceTimeline.get(key)+" "+details);
           }
         }
        }
        var shield=p.getOffhandItem();if(!p.isUsingItem()&&!shield.isEmpty())
           p.gameMode.useItem(p,w,shield,net.minecraft.world.InteractionHand.OFF_HAND);
        if(now-began<WINDOW)return;
        boolean pass=cleared?windowJoined.isEmpty()&&pressure.isEmpty():!windowJoined.isEmpty()&&!pressure.isEmpty();
        close((pass?"PASS":"HOLD")+" exact distinct east joins="+windowJoined+" reached central="+pressure
            +" sourceTimeline="+sourceTimeline+" preexistingOrLaterCenter="+entered+" centerDetails="+firstPressure
            +" phaseTicks="+(now-began)+" cleared="+cleared+" HP="+p.getHealth()+" minHP="+minHp
            +" shieldDamage="+p.getOffhandItem().getDamageValue());
       }
      }catch(Throwable t){close("HOLD "+t);}
    }
    private void close(String msg){
      System.out.println("CRIMSON20_"+msg);stage=-1;
      if(p!=null){if(p.connection!=null)w.getServer().getConnection().getConnections().remove(p.connection.connection);w.getServer().getPlayerList().remove(p);}
      if(wire!=null)wire.finishAndReleaseAll();p=null;wire=null;
    }
}
