package privatemoonqa;

import net.minecraft.core.BlockPos;
import dev.riftstrata.wall.*;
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





 static ServerLevel w;static ServerPlayer p;static dev.riftstrata.wyrm.EidolonWyrm boss;
 static final BlockPos START=new BlockPos(330,48,-546), BOSS_START=new BlockPos(332,48,-546);
 static final Vec3 EAST=new Vec3(379.5,48.0,-545.5), WEST=Vec3.atBottomCenterOf(START), OUT=new Vec3(330.5,63.30,-545.5);
 static final java.util.Set<Integer> playerBorders=new java.util.TreeSet<>(), bossBorders=new java.util.TreeSet<>();
 static final java.util.Set<String> acts=new java.util.TreeSet<>();
 static Vec3 lastHead, lastPlayer;static int stage,age,since,initialTickets,headSamples,rockHits,notWet,stalled,recoverySamples;
 static double headMinX=Double.POSITIVE_INFINITY,headMaxX=Double.NEGATIVE_INFINITY,maxHeadStep;
 static int minChunks=Integer.MAX_VALUE,maxChunks;
 static void check(boolean value,String why){if(!value)throw new IllegalStateException(why);}
 static void begin(int n){stage=n;since=age;}
 static boolean chunkReady(BlockPos at){return w.getChunkSource().getChunkNow(at.getX()>>4,at.getZ()>>4)!=null;}
 @SubscribeEvent public static void commands(net.minecraftforge.event.RegisterCommandsEvent e){
   e.getDispatcher().register(net.minecraft.commands.Commands.literal("bosscommitqa").requires(x->x.hasPermission(4)).executes(c->{
     w=c.getSource().getServer().overworld();initialTickets=w.getForcedChunks().size();
     check(w.getSeed()==12001&&initialTickets==0,"exact no-forced-chunk natural cold donor");
     p=join(w,new GameProfile(UUID.fromString("fae628cb-d6c1-4a56-9f59-7a58bb2ed5d2"),"WyrmChunkSwim"),START);
     p.setGameMode(GameType.SURVIVAL);p.setNoGravity(true);
     p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.WATER_BREATHING,2400));
     p.teleportTo(w,WEST.x,WEST.y,WEST.z,0,0);
     begin(1);return 1;
   }));
 }
 static void end(boolean ok,String note){
   stage=-1;
   System.out.println("BOSSCOMMIT_CHUNK_SUMMARY playerBorders="+playerBorders+" headBorders="+bossBorders+" headMinX="+headMinX
      +" headMaxX="+headMaxX+" headSamples="+headSamples+" rockHit="+rockHits+" nonWaterCenter="+notWet+" maxNativeHeadStep="+maxHeadStep
      +" loadedChunks="+minChunks+".."+maxChunks+" acts="+acts+" retreatSamples="+recoverySamples);
   System.out.println("BOSSCOMMIT_END "+(ok?"PASS":"HOLD")+" forced="+w.getForcedChunks().size()+" "+note);
 }
 static void seeBorders(double from,double to,java.util.Set<Integer> set){
   double lo=Math.min(from,to), hi=Math.max(from,to);
   for(int edge:new int[]{336,352,368})if(lo<edge&&hi>=edge)set.add(edge);
 }
 static double toward(Vec3 target,double speed){
   var old=p.position();var delta=target.subtract(old);
   if(delta.lengthSqr()<.04)return old.distanceTo(target);
   var next=old.add(delta.normalize().scale(Math.min(speed,delta.length())));
   p.setDeltaMovement(Vec3.ZERO);
   p.connection.handleMovePlayer(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.Pos(next.x,next.y,next.z,false));
   var now=p.position();
   if(now.distanceToSqr(old)<.00001){
     if(++stalled>65)throw new IllegalStateException("native player movement stalled at "+old+" toward "+target);
   }else stalled=0;
   return now.distanceTo(target);
 }
 static void observe(){
   check(w.getServer().isSameThread(),"probe is on native main server thread");
   check(w.getForcedChunks().size()==initialTickets,"no production/fixture forced chunk additions");
   if(lastPlayer!=null)seeBorders(lastPlayer.x,p.getX(),playerBorders);
   lastPlayer=p.position();
   if(boss==null||!boss.isAlive())return;
   var center=boss.getBoundingBox().getCenter();acts.add(boss.action().name());
   headMinX=Math.min(headMinX,center.x);headMaxX=Math.max(headMaxX,center.x);
   var box=boss.getBoundingBox().inflate(1);
   if(lastHead!=null)box=box.minmax(new net.minecraft.world.phys.AABB(lastHead,center).inflate(1));
   for(int sx=(int)Math.floor(box.minX)>>4;sx<=((int)Math.floor(box.maxX)>>4);sx++)
     for(int sz=(int)Math.floor(box.minZ)>>4;sz<=((int)Math.floor(box.maxZ)>>4);sz++)
       check(w.getChunkSource().getChunkNow(sx,sz)!=null,"observer collision query touches an unloaded chunk "+sx+","+sz);
   if(w.getBlockCollisions(boss,boss.getBoundingBox().deflate(.02)).iterator().hasNext())rockHits++;
   boolean wet=w.getFluidState(BlockPos.containing(center)).is(net.minecraft.tags.FluidTags.WATER);
   if(!wet)notWet++;
   if(lastHead!=null){
    seeBorders(lastHead.x,center.x,bossBorders);
    var hit=w.clip(new net.minecraft.world.level.ClipContext(lastHead,center,net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,boss));
    if(hit.getType()!=net.minecraft.world.phys.HitResult.Type.MISS)rockHits++;
    maxHeadStep=Math.max(lastHead.distanceTo(center),maxHeadStep);
    check(lastHead.distanceToSqr(center)<9,"unexpected motion discontinuity");
   }
   lastHead=center;headSamples++;
   if(age%20==0){int c=w.getChunkSource().getLoadedChunksCount();minChunks=Math.min(minChunks,c);maxChunks=Math.max(maxChunks,c);}
   if(boss.action().name().equals("RETREAT"))recoverySamples++;
   check(rockHits==0,"native head intersects rock or center sweep crosses collision block");
 }
 @SubscribeEvent public static void run(TickEvent.ServerTickEvent event){
   if(event.phase!=TickEvent.Phase.END||stage<=0)return;
   try{
    check(++age<2900,"bounded natural movement phase "+stage);
    check(p.isAlive()&&p.level()==w,"same valid Survival player");p.setHealth(p.getMaxHealth());
    observe();
    if(stage==1){
     if(!chunkReady(START)||!w.isPositionEntityTicking(BOSS_START)||!p.isUnderWater()||age-since<25)return;
     check(p.position().distanceToSqr(WEST)<2,"initial one native spawn/move acknowledgment");
     boss=dev.riftstrata.wyrm.WyrmContent.ADULT.get().create(w);check(boss!=null,"production entity");
     var spawn=Vec3.atBottomCenterOf(BOSS_START);boss.moveTo(spawn.x,spawn.y,spawn.z,0,0);
     check(w.getFluidState(BOSS_START).is(net.minecraft.tags.FluidTags.WATER)&&w.noCollision(boss,boss.getBoundingBox()),"real unmodified water start");
     check(w.addFreshEntity(boss),"controlled native adult placement");begin(2);return;
    }
    if(stage==2){
     check(boss.isAlive()&&p.isUnderWater(),"live native pursuit across water");
     if(toward(EAST,.115)<.21){System.out.println("BOSSCOMMIT_PLAYER_EAST "+p.position());begin(3);}return;
    }
    if(stage==3){
     check(boss.isAlive()&&p.isUnderWater(),"head can continue pursuing along regular player loaded water");
     toward(EAST,.11);if(bossBorders.size()>=3||age-since>260){begin(4);}return;
    }
    if(stage==4){
     check(boss.isAlive()&&p.isUnderWater(),"alive alternating movement, no out-of-water handoff");
     if(toward(WEST,.115)<.21){check(playerBorders.size()==3&&bossBorders.size()==3,"native head reaches all three player-crossed edges");begin(5);}return;
    }
    if(stage==5){if(toward(OUT,.20)<.21&&!p.isInWater()){begin(6);return;}return;}
    if(stage==6){
     if(!boss.isRemoved()){
      if(age-since==25)check(boss.action().name().equals("RETREAT"),"actual exit changes active adult to retreat");
      return;
     }
     check(recoverySamples>0&&rockHits==0&&notWet==0,"real retreat and no block/water violations");
     end(true,"both actors cross three block chunk boundaries; ordinary synthetic movement, no forced chunks or teleport after setup");return;
    }
   }catch(Exception x){end(false,x.toString());}
 }
}
