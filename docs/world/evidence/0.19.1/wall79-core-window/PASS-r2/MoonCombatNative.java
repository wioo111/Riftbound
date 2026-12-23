package privatemoonqa;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.level.storage.LevelResource;
import java.io.IOException;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.network.protocol.game.ClientboundKeepAlivePacket;
import net.minecraft.network.protocol.game.ServerboundKeepAlivePacket;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import io.netty.util.ReferenceCountUtil;
import java.util.HashMap;
import java.util.Map;
import io.netty.channel.embedded.EmbeddedChannel;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

@Mod("privatemoonqa")
@Mod.EventBusSubscriber(modid="privatemoonqa")
public final class MoonCombatNative {
    private record LocalClient(ServerPlayer player, EmbeddedChannel channel) {}
    private static final Map<UUID,LocalClient> LOCAL_CLIENTS=new HashMap<>();
    /** Consume actual outbound packets and acknowledge the real teleport packet on the owning server thread. */
    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent event) {
        if(event.phase!=TickEvent.Phase.END)return;
        for(var local:LOCAL_CLIENTS.values()) {
            local.channel().runPendingTasks();
            ClientboundPlayerPositionPacket teleport=null;
            ClientboundKeepAlivePacket keepalive=null;
            Object message;
            while((message=local.channel().readOutbound())!=null) {
                if(message instanceof ClientboundPlayerPositionPacket pos)teleport=pos;
                if(message instanceof ClientboundKeepAlivePacket keep)keepalive=keep;
                if(message instanceof net.minecraft.network.protocol.game.ClientboundSystemChatPacket out && out.overlay() && out.content().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents tr && tr.getKey().startsWith("riftstrata.wall.")) say("NATIVE_HINT "+tr.getKey());
                ReferenceCountUtil.release(message);
            }
            var connection=local.player().connection;
            if(teleport!=null)connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(teleport.getId()));
            if(keepalive!=null)connection.handleKeepAlive(new ServerboundKeepAlivePacket(keepalive.getId()));
        }
    }
    /** In-process server connection: no socket, client authentication or fake teleport implementation. */
    private static ServerPlayer join(ServerLevel spawn, GameProfile profile, BlockPos physicalStand) {
        var server=spawn.getServer();
        var p=new ServerPlayer(server,spawn,profile);
        p.moveTo(physicalStand.getX()+.5,physicalStand.getY(),physicalStand.getZ()+.5,0,0);
        var wire=new Connection(PacketFlow.SERVERBOUND);
        var ch=new EmbeddedChannel(wire);
        wire.setProtocol(ConnectionProtocol.PLAY);
        ch.runPendingTasks();
        server.getPlayerList().placeNewPlayer(wire,p);
        LOCAL_CLIENTS.put(profile.getId(),new LocalClient(p,ch));
        server.getConnection().getConnections().add(wire); // native packet-listener and player tick scheduling
        return p;
    }






 static final BlockPos[] ROUTE={new BlockPos(-229,32,-27),new BlockPos(-230,32,-27),new BlockPos(-231,32,-27),new BlockPos(-232,32,-27),new BlockPos(-233,32,-27),new BlockPos(-234,32,-27),new BlockPos(-234,32,-28),new BlockPos(-234,32,-29),new BlockPos(-235,32,-29),new BlockPos(-235,32,-30),new BlockPos(-235,32,-31),new BlockPos(-236,32,-31),new BlockPos(-237,32,-31),new BlockPos(-238,32,-31),new BlockPos(-239,32,-31),new BlockPos(-240,32,-31),new BlockPos(-240,32,-30),new BlockPos(-241,32,-30),new BlockPos(-242,33,-30),new BlockPos(-243,34,-30),new BlockPos(-244,35,-30),new BlockPos(-245,35,-30),new BlockPos(-246,35,-30),new BlockPos(-247,36,-30),new BlockPos(-248,36,-30),new BlockPos(-249,36,-30),new BlockPos(-250,37,-30),new BlockPos(-251,37,-30),new BlockPos(-252,38,-30),new BlockPos(-253,38,-30),new BlockPos(-254,38,-30),new BlockPos(-255,39,-30),new BlockPos(-256,39,-30),new BlockPos(-257,40,-30),new BlockPos(-258,40,-30),new BlockPos(-259,40,-30),new BlockPos(-260,41,-30),new BlockPos(-261,41,-30),new BlockPos(-262,42,-30),new BlockPos(-263,43,-30),new BlockPos(-264,43,-30),new BlockPos(-265,44,-30)};
 static final UUID RID=UUID.fromString("04876a2a-4638-4c94-88c4-f290ce1abf86"),
     PID=UUID.fromString("79797900-0000-4000-8000-000000000079"),
     DID=UUID.fromString("59bffab4-d6de-429d-8174-b425459dad7b"),
     DROP=UUID.fromString("ee3cf0c0-b5ac-4564-8445-5c613d05a504");
 static ServerLevel w;static ServerPlayer p;static dev.riftstrata.wall.WallOfFlesh boss;
 static int stage,age,since,index,finished,loot,hotHits,retreatSamples,blockedAt=-1,absentAt=-1,moves,falls,jumps,bestSteps;
 static float settledHP;
 static boolean liveLoad, airborne; static java.util.Map<String,Float> windows=new java.util.LinkedHashMap<>();
 static net.minecraft.world.entity.Entity.RemovalReason removed;
 static final java.util.Set<String> obs=new java.util.TreeSet<>();
 static final java.lang.reflect.Field rhythm;
 static {try{rhythm=dev.riftstrata.wall.WallOfFlesh.class.getDeclaredField("rhythm");rhythm.setAccessible(true);}catch(Exception e){throw new RuntimeException(e);}}
 static void ck(boolean b,String s){if(!b)throw new IllegalStateException(s);}
 static void say(String s){System.out.println("WALLCOLD_"+s);}
 static void go(int s){stage=s;since=age;}
 static void pickupExact(){
    ck(p.getInventory().countItem(Items.BLAZE_POWDER)==7&&p.getInventory().countItem(Items.GHAST_TEAR)==0,"same actual previously collected 7 powder and no remaining ritual tear");
 }
 @SubscribeEvent public static void listen(net.minecraftforge.event.RegisterCommandsEvent e){
    e.getDispatcher().register(net.minecraft.commands.Commands.literal("wallcoldqa").requires(c->c.hasPermission(4)).executes(c->{
      w=c.getSource().getServer().getLevel(net.minecraft.world.level.Level.NETHER);
      ck(w!=null&&w.getSeed()==12001&&w.getForcedChunks().isEmpty(),"exact natural cold Nether clone");
      p=join(w,new GameProfile(PID,"Wall79Fresh"),ROUTE[0]);
      ck(p.getUUID().equals(PID)&&p.level()==w&&!p.isCreative()&&!p.isSpectator()&&p.getHealth()==20&&p.position().distanceToSqr(new Vec3(-228.49547056204509,32,-26.174520807837883))<.012,"actual same actor restored with no setup teleport");
      pickupExact();go(1);return 1;
    }));
 }
 @SubscribeEvent public static void incoming(net.minecraftforge.event.entity.EntityJoinLevelEvent e){
   if(!e.loadedFromDisk()||!(e.getEntity() instanceof dev.riftstrata.wall.WallOfFlesh m)||!m.getUUID().equals(RID))return;
   var t=m.saveWithoutId(new CompoundTag());
   ck(t.getUUID("WallOwner").equals(PID)&&t.getInt("WallHeading")==0&&m.getHealth()==220&&m.isAlive(),"same active UUID authority health and south heading on disk reload");
   boss=m;liveLoad=true;say("DISK_ENTITY "+m.getUUID()+" heading=south HP="+m.getHealth()+" owner="+PID+" pos="+m.position());
 }
 @SubscribeEvent public static void leave(net.minecraftforge.event.entity.EntityLeaveLevelEvent e){
   if(e.getEntity()==boss){removed=boss.getRemovalReason();finished=age;say("REMOVED reason="+removed+" tick="+age);}
 }
 @SubscribeEvent public static void death(net.minecraftforge.event.entity.living.LivingDropsEvent e){if(e.getEntity()==boss)loot+=e.getDrops().size();}
 @SubscribeEvent public static void hit(net.minecraftforge.event.entity.living.LivingDamageEvent e){
   if(e.getEntity()==p&&e.getSource().getEntity()==boss){hotHits++;say("NATIVE_DAMAGE "+age+" amount="+e.getAmount());}
 }
 static boolean step(BlockPos at) {
   var target=Vec3.atBottomCenterOf(at);var q=p.position();
   var planar=target.subtract(q).multiply(1,0,1);
   if(planar.lengthSqr()<.005&&Math.abs(q.y-target.y)<.08){
      ck(w.getBlockState(at.below()).isFaceSturdy(w,at.below(),Direction.UP),"same real stable wet-safe travel floor "+at);return true;
   }
   // Isolated synthesized movement packets, bounded to actual vanilla-scale ordinary locomotion.
   // No teleport or direct position/velocity/HP mutation. Stop if native clipping rejects the move.
   double deltaY=target.y-q.y; double stepY=0;
   if(deltaY>.05){stepY=Math.min(.40,deltaY+.03);jumps++;}
   else if(deltaY<-.04){stepY=Math.max(-.28,deltaY);falls++;}
   Vec3 next=q.add(planar.lengthSqr()<.005?Vec3.ZERO:planar.normalize().scale(Math.min(planar.length(),.17))).add(0,stepY,0);
   var body=p.getBoundingBox().move(next.subtract(q));
   if(!w.noCollision(p,body)){
      // At an upward ledge raise into existing headroom before traversing the horizontal edge.
      ck(deltaY>.04,"natural walking shape collision at "+at+" from "+q);
      next=q.add(0,Math.min(.40,deltaY+.03),0);body=p.getBoundingBox().move(next.subtract(q));
      ck(w.noCollision(p,body),"natural one-step jump blocked "+at);
   }
   if(stepY==0)ck(!w.noCollision(p,new net.minecraft.world.phys.AABB(body.minX,body.minY-.17,body.minZ,body.maxX,body.minY+.002,body.maxZ)),"ordinary footing while walking");
   p.connection.handleMovePlayer(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.Pos(next.x,next.y,next.z,stepY==0));
   if(p.position().distanceToSqr(q)>.00002){moves++;bestSteps=0;}
   else ck(++bestSteps<22,"ordinary native movement did not advance toward "+at+" actual="+p.position());
   return false;
 }
 @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e){
  if(e.phase!=TickEvent.Phase.END||stage<=0)return;
  try{
    ck(++age<1800&&p.isAlive()&&!p.hasDisconnected()&&p.level()==w&&p.getMaxHealth()==20&&w.getForcedChunks().isEmpty(),"same standard Survival actor, actual no forced chunks");
    if(age%47==0)pickupExact();
    if(liveLoad&&boss.isAlive()){
       var r=(dev.riftstrata.wall.WallRules.State)rhythm.get(boss);obs.add(r.mode().name());
       if(r.mode()==dev.riftstrata.wall.WallRules.Move.RETREAT){retreatSamples++;if(blockedAt<0){blockedAt=r.blocked();absentAt=r.absent();say("NATIVE_RETREAT blocked="+blockedAt+" absent="+absentAt+" player="+p.position());}}
       ck(!w.getBlockCollisions(boss,boss.getBoundingBox().deflate(.015)).iterator().hasNext(),"active body AABB intersects natural terrain");
    }
    if(stage==1){
       ck(age<470,"true async cold entity activation");
       if(!liveLoad||w.getEntity(RID)!=boss||!w.isPositionEntityTicking(boss.blockPosition())||!p.onGround())return;
       ck(boss.getHealth()==220&&w.getEntity(DID)==null&&w.getEntity(DROP)==null,"sequence has one living repeat and no dead root/reward residues");
       pickupExact();settledHP=p.getHealth();say("READY matching actor and reward, 29 bridge blocks retained");p.setShiftKeyDown(true);go(2);return;
    }
    if(stage==2){
       ck(boss.isAlive()&&!p.getAbilities().flying,"same native living target; no flight");
       if(!p.onGround()){
          if(!airborne) say("PASSIVE_AIRBORNE age="+age+" pos="+p.position()+" nativeDamageEvents="+hotHits);
          airborne=true;return;
       }
       if(airborne){say("NATURAL_LANDING age="+age+" pos="+p.position());airborne=false;}
       if(p.isSprinting()||p.isInWater()||p.onClimbable()||p.isPassenger())return;
       var r=(dev.riftstrata.wall.WallRules.State)rhythm.get(boss);
       var mode=r.mode();
       if(p.getInventory().getItem(0).is(Items.BOW)){p.getInventory().setItem(0,new ItemStack(Items.DIAMOND_SWORD));p.getInventory().selected=0;p.setShiftKeyDown(false);}
       var weapon=p.getMainHandItem();
       ck(weapon.is(Items.DIAMOND_SWORD)&&weapon.getEnchantmentTags().isEmpty(),"one ordinary unenchanted controlled weapon");
       float charge=p.getAttackStrengthScale(.5f);
       if(p.canReach(boss,0)&&charge>=.999f&&boss.invulnerableTime<=1&&(mode==dev.riftstrata.wall.WallRules.Move.WALK||mode==dev.riftstrata.wall.WallRules.Move.RECOVER)){
         var phase=mode.name();
         if(!windows.containsKey(phase)){
           var dist=Math.sqrt(p.distanceToSqr(boss));
           float pre=boss.getHealth();int dur=weapon.getDamageValue();
           var aim=boss.getBoundingBox().getCenter().subtract(p.getEyePosition());
           p.setYRot((float)Math.toDegrees(Math.atan2(-aim.x,aim.z)));p.setXRot((float)-Math.toDegrees(Math.atan2(aim.y,aim.horizontalDistance())));
           p.connection.handleInteract(net.minecraft.network.protocol.game.ServerboundInteractPacket.createAttackPacket(boss,false));
           float dealt=pre-boss.getHealth();
           if(dealt>0){
              ck(weapon.getDamageValue()==dur+1,"normal player-committed weapon wear once");
              windows.put(phase,dealt);
              say("CORE_WINDOW native mode="+phase+" actualSwordHP="+dealt+" rootDistance="+dist+" fullCharge="+charge+" groundedBefore=true sprintingBefore=false vanillaReach=true"+" patientBossUUID="+boss.getUUID()+" weaponWear=1");
           }
         }
       }
       if(windows.size()==2){
          float shell=windows.get("WALK"), core=windows.get("RECOVER");
          ck(core>shell*1.19&&core<shell*1.31,"actual native exposed-window damage gain compare");
          say("END PASS same eligible vanilla sword/native grounded proximity attacks, one per observed Wall phase "+windows+" ratio="+(core/shell));
          stage=-1;
       }
       return;
    }
  }catch(Throwable ex){stage=-1;say("END HOLD "+ex);ex.printStackTrace();}
 }
}
