package privatemoonqa;
import net.minecraft.world.entity.Mob;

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





 static final String kind=System.getProperty("riftstrata.active64.kind","sky");
 static final String mode=System.getProperty("riftstrata.active64.mode","cold");
 static final UUID want=UUID.fromString(System.getProperty("riftstrata.active64.uuid","624d47da-5c18-41fd-8828-6b893e177678"));
 static final UUID actorId=UUID.fromString(System.getProperty("riftstrata.active64.actor","64646402-0000-4000-8000-000000000064"));
 static ServerLevel realm;
 static ServerPlayer player, spectator;
 static Mob boss;
 static int ticks,phase,initial=-1,harm,loot,retreat=-1,remove=-1,after,baseline;
 static float hpNaN=Float.NaN;
 static boolean read, sawBroken;
 static int arrows,arrowHits,matRemaining,matObserved,routePoint;
 static final Vec3[] MAT_ROUND={new Vec3(154.5,-32,132.5),new Vec3(154.5,-32,136.5),new Vec3(151.5,-32,136.5),new Vec3(150.5,-32,133.5)};
 static void matFight() {
   var old=player.position();var diff=MAT_ROUND[routePoint%MAT_ROUND.length].subtract(old).multiply(1,0,1);
   if(diff.horizontalDistance()<.23||ticks%85==0)routePoint++;
   else {var next=old.add(diff.normalize().scale(Math.min(.24,diff.horizontalDistance())));
     player.connection.handleMovePlayer(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.Pos(next.x,next.y,next.z,true));}
   var bag=player.getInventory();
   if(player.isUsingItem()&&player.getUseItem().is(net.minecraft.world.item.Items.GOLDEN_APPLE))return;
   if(player.getHealth()<11&&bag.getItem(4).is(net.minecraft.world.item.Items.GOLDEN_APPLE)){
     player.stopUsingItem();bag.selected=4;player.gameMode.useItem(player,realm,player.getMainHandItem(),net.minecraft.world.InteractionHand.MAIN_HAND);return;}
   if(bag.selected!=1)player.stopUsingItem();
   if(!player.hasLineOfSight(boss))return;
   ck(bag.getItem(1).is(net.minecraft.world.item.Items.BOW),"same original actor's surviving bow");
   bag.selected=1;
   var to=boss.getBoundingBox().getCenter().subtract(player.getEyePosition());
   player.setYRot((float)Math.toDegrees(Math.atan2(-to.x,to.z)));player.setXRot((float)-Math.toDegrees(Math.atan2(to.y,to.horizontalDistance())));
   if(!player.isUsingItem())player.gameMode.useItem(player,realm,player.getMainHandItem(),net.minecraft.world.InteractionHand.MAIN_HAND);
   else if(player.getTicksUsingItem()>=20){player.releaseUsingItem();arrows++;}
 }
 
 static net.minecraft.world.entity.Entity.RemovalReason reason;
 static final Map<Class<?>,java.lang.reflect.Field> phases=new HashMap<>();
 static final BlockPos court=new BlockPos(367,85,464);
 static void ck(boolean b,String m){if(!b)throw new IllegalStateException(m);}
 static void say(String m){System.out.println("ACTIVE64_"+m);}
 static int action(Mob e) throws Exception {
    var f=phases.get(e.getClass());
    if(f==null){f=e.getClass().getDeclaredField(kind.equals("mat")?"ACTION":"PHASE");f.setAccessible(true);phases.put(e.getClass(),f);}
    return e.getEntityData().get((net.minecraft.network.syncher.EntityDataAccessor<Integer>)f.get(null));
 }
 static String key(Mob m){return net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES.getKey(m.getType()).toString();}
 static boolean matching(Mob m){return key(m).equals(switch(kind){case "mat"->"riftstrata:crystal_matriarch";case "court"->"riftstrata:court_lord";default->"riftstrata:sky_whale";});}
 @SubscribeEvent public static void loaded(net.minecraftforge.event.entity.EntityJoinLevelEvent e){
   if(!(e.getLevel() instanceof ServerLevel)||!(e.getEntity() instanceof Mob m)||!matching(m))return;
   if(m.getUUID().equals(want)&&e.loadedFromDisk()){
      try{read=true;initial=action(m);hpNaN=m.getHealth();if(kind.equals("mat")){
      var tag=m.saveWithoutId(new net.minecraft.nbt.CompoundTag());
      matRemaining=tag.getInt("MatriarchOpen");
      if(mode.equals("cold"))ck(tag.getBoolean("MatriarchShellBroken")&&matRemaining>=1&&matRemaining<=52,"actual cold broken shell and native remaining OPEN");
     }say("READ exactly "+want+" hp="+hpNaN+" phase="+initial+" saved="+m.saveWithoutId(new net.minecraft.nbt.CompoundTag()));}
      catch(Exception x){throw new RuntimeException(x);}
   }
 }
 @SubscribeEvent public static void gone(net.minecraftforge.event.entity.EntityLeaveLevelEvent e){
    if(e.getEntity()==boss){reason=boss.getRemovalReason();remove=ticks;say("REMOVE "+boss.getUUID()+" "+reason);}
 }
 @SubscribeEvent public static void dmg(net.minecraftforge.event.entity.living.LivingDamageEvent e){
    if(boss!=null&&e.getEntity()==boss&&e.getSource().getEntity()==player&&e.getSource().getDirectEntity() instanceof net.minecraft.world.entity.projectile.AbstractArrow && e.getAmount()>0)arrowHits++;
    if(boss!=null&&e.getSource().getEntity()==boss&&e.getEntity()==player){harm++;say("HARM t="+ticks+" from actual boss amount="+e.getAmount());}
 }
 @SubscribeEvent public static void drop(net.minecraftforge.event.entity.living.LivingDropsEvent e){
    if(e.getEntity()==boss)loot+=e.getDrops().size();
 }
 @SubscribeEvent public static void register(net.minecraftforge.event.RegisterCommandsEvent e){
   e.getDispatcher().register(net.minecraft.commands.Commands.literal("active64qa").requires(c->c.hasPermission(4)).executes(c->{
     var s=c.getSource().getServer();
     realm=kind.equals("mat")?s.overworld():s.getLevel(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,new net.minecraft.resources.ResourceLocation("riftstrata:far_rift")));
     ck(realm!=null&&realm.getSeed()==(kind.equals("sky")?735:2029)&&realm.getForcedChunks().isEmpty(),"sealed input, right seed, no forced chunks");
     var start=kind.equals("mat")?new BlockPos(154,-32,132):kind.equals("court")?court:new BlockPos(-16,77,3);
     player=join(realm,new GameProfile(actorId,kind.equals("sky")?"Sky64Stock":kind.equals("mat")?"Mat64Stock":"Court64Stock"),start);
     ck(player.level()==realm&&!player.isCreative()&&!player.isSpectator()&&player.getMaxHealth()==20,"ordinary restored player");
     phase=1;return 1;
   }));
 }
 @SubscribeEvent public static void activeTick(TickEvent.ServerTickEvent e){
   if(e.phase!=TickEvent.Phase.END||phase<=0)return;
   try{
     ck(++ticks<2100&&realm.getForcedChunks().isEmpty(),"bounded game time and ordinary chunk loading");
     if(phase==1){
       var live=realm.getEntity(want);
       if(!(live instanceof Mob m)||!m.isAlive()||!read){ck(ticks<450,"known real saved UUID physically loaded");return;}
       boss=m;
       ck(matching(m)&&hpNaN>0&&m.isAlive()&&m.getUUID().equals(want),"one actual original managed encounter positive");
       if(mode.equals("warm")){phase=4;after=ticks;return;}
       ck(initial==(kind.equals("mat")?(Integer.getInteger("riftstrata.active64.matInitial",0)):3),"actual disk phase recovery, not stale attack");
       baseline=harm;after=ticks;phase=2;return;
     }
     if(phase==4){
       var view=boss.saveWithoutId(new net.minecraft.nbt.CompoundTag());
       int a=action(boss);
       boolean exact=kind.equals("mat")?a==Integer.getInteger("riftstrata.active64.warmPhase",2):a==Integer.getInteger("riftstrata.active64.warmPhase",1);
       if(exact&&kind.equals("mat")&&a==2){
         var origin=boss.getClass().getDeclaredField("beamOrigin");origin.setAccessible(true);
         var endpoint=boss.getClass().getDeclaredField("beamEnd");endpoint.setAccessible(true);
         exact=origin.get(boss)!=null&&endpoint.get(boss)!=null;
       }
       if(kind.equals("mat")&&Integer.getInteger("riftstrata.active64.warmPhase",2)==4){
         if(a==5&&!sawBroken){sawBroken=true;player.stopUsingItem();say("BROKEN native hp="+boss.getHealth()+" arrows="+arrows+" actualArrowHits="+arrowHits);ck(arrowHits>0&&boss.getHealth()<=82.56f,"normal vanilla arrow damage crossed actual 48% shell threshold");}
         ck(boss.isAlive()&&player.getHealth()>4,"abort on real unsafe state; never set HP");
         exact=a==4&&sawBroken&&view.getBoolean("MatriarchShellBroken")&&view.getInt("MatriarchOpen")>=42;
         if(!exact&&!sawBroken){matFight();if(ticks%100==0)say("FIGHT native positive arrows="+arrows+" hp="+boss.getHealth()+" player="+player.getHealth());}
       }
       if(!exact){ck(ticks-after<1500,"real broken shell and actual OPEN before save");return;}
       if(kind.equals("mat")){ck((a==4)==(view.getInt("MatriarchOpen")>0),"true bounded saved exposure contract");}
       say("END PASS WARM uuid="+want+" trueActivePhase="+a+" health="+boss.getHealth()+" age="+ticks+" saved="+view);
       phase=-1;return;
     }
     if(phase==2){
       ck(harm==baseline&&boss.isAlive()&&loot==0,"no stale native damage or loot after restoring attack phase");
       if(kind.equals("mat")&&initial==4){
         var tag=boss.saveWithoutId(new net.minecraft.nbt.CompoundTag());
         int left=tag.getInt("MatriarchOpen");
         ck(tag.getBoolean("MatriarchShellBroken")&&left<=matRemaining,"after native reload no shell reset or OPEN extension");
         if(left>0){ck(action(boss)==4&&ticks-after<90,"bounded open countdown");if(left<matRemaining)matObserved++;return;}
         ck(action(boss)==0&&matObserved>0,"natural same-session OPEN expires to IDLE");
         say("OPEN_NATIVE_EXPIRES from="+matRemaining+" decreasingObservations="+matObserved);
       }
       if(ticks-after<12)return;
       var pos=player.blockPosition();
       spectator=join(realm,new GameProfile(UUID.fromString("64006400-0000-4000-8000-000000000099"),"Read64Spectator"),pos);
       spectator.setGameMode(GameType.SPECTATOR);
       spectator.teleportTo(realm,player.getX(),player.getY(),player.getZ(),0,0);
       player.connection.disconnect(net.minecraft.network.chat.Component.literal("Controlled offline player departure"));
       after=ticks;phase=3;return;
     }
     if(phase==3){
       if(ticks-after<20)return;
       ck(player.hasDisconnected()&&spectator.isSpectator()&&realm.isPositionEntityTicking(boss.blockPosition()),"legitimate eligible-player departure; spectator maintains native loaded chunks only");
       if(!boss.isRemoved()&&action(boss)==6&&!kind.equals("mat"))retreat=ticks;
       if(!boss.isRemoved())return;
       ck(reason==net.minecraft.world.entity.Entity.RemovalReason.DISCARDED&&loot==0&&harm==baseline&&(kind.equals("mat")||retreat>0),"normal managed abandonment no attributed reward; retreat pose where expected");
       say("END PASS COLD "+kind+" uuid="+want+" restoredPhase="+initial+" observedWithdraw="+retreat+" removeTick="+remove+" nativeLoot="+loot+" staleHarm=0");
       phase=-1;
     }
   }catch(Throwable x){phase=-1;say("END HOLD "+x.getMessage());x.printStackTrace();}
 }
}
