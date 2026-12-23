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
                if(local.player()==p&&message instanceof net.minecraft.network.protocol.game.ClientboundSystemChatPacket c
                    &&c.overlay()&&c.content().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents tr
                    &&tr.getKey().equals("riftstrata.court_lord.summon.busy"))busy++;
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






 static final BlockPos DAIS=new BlockPos(367,84,464);
 static final Vec3 CENTER=Vec3.atBottomCenterOf(DAIS.above());
 static final Vec3 SAVED=new Vec3(366.2642706570999,85,463.83395718161665);
 static final UUID ACTOR=UUID.fromString("64646400-0000-4000-8000-000000000064"), FIRST=UUID.fromString("3fbbd0d9-6c67-46a9-b117-eb86d236859c");
 static final java.lang.reflect.Field F,A;
 static {try{
   F=dev.riftstrata.boss.courtlord.CourtLord.class.getDeclaredField("PHASE");F.setAccessible(true);
   A=dev.riftstrata.boss.courtlord.CourtLord.class.getDeclaredField("age");A.setAccessible(true);
 }catch(Exception e){throw new RuntimeException(e);}}
 static ServerLevel w;static ServerPlayer p;static dev.riftstrata.boss.courtlord.CourtLord boss;
 static int stage,age,since,hits,shields,rewards,deaths,physical,busy,guard;
 static void check(boolean b,String why){if(!b)throw new IllegalStateException(why);}
 static void say(String s){System.out.println("COURT64_"+s);}
 static int move()throws Exception{return boss.getEntityData().get((net.minecraft.network.syncher.EntityDataAccessor<Integer>)F.get(null));}
 static java.util.List<dev.riftstrata.boss.courtlord.CourtLord> active(){return w.getEntitiesOfClass(dev.riftstrata.boss.courtlord.CourtLord.class,p.getBoundingBox().inflate(28),x->x.isAlive());}
 static void go(int x){stage=x;since=age;}
 static int count(net.minecraft.world.item.Item i){return p.getInventory().countItem(i);}
 static void wallet(){check(count(Items.AMETHYST_SHARD)==2&&count(Items.EMERALD)==3&&count(Items.IRON_INGOT)==5,"same original rewards retained and never duplicated");}
 @SubscribeEvent public static void cmd(net.minecraftforge.event.RegisterCommandsEvent e){
  e.getDispatcher().register(net.minecraft.commands.Commands.literal("court64qa").requires(c->c.hasPermission(4)&&Boolean.getBoolean("riftstrata.qa.court.rematch")).executes(c->{
    var r=net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,new net.minecraft.resources.ResourceLocation("riftstrata:far_rift"));
    w=c.getSource().getServer().getLevel(r);
    check(w!=null&&w.getSeed()==2029&&w.getForcedChunks().isEmpty()&&stage==0,"saved genuine Far Rift court");
    p=join(w,new GameProfile(ACTOR,"Court64Stock"),DAIS.above());
    check(p.level()==w&&!p.isCreative()&&!p.isSpectator()&&p.position().distanceTo(SAVED)<.04,"same persisted Survival actor and position (no teleport)");
    wallet();
    check(p.getInventory().getItem(1).is(Items.DIAMOND_SWORD)&&p.getOffhandItem().is(Items.SHIELD),"original stored sword and shield");go(1);return 1;
  }));
 }
 @SubscribeEvent public static void attack(net.minecraftforge.event.entity.living.LivingDamageEvent e){
  if(e.getEntity()==boss&&e.getSource().getEntity()==p&&e.getSource().getDirectEntity()==p&&e.getAmount()>0){hits++;say("SWORD_NATIVE actual="+e.getAmount());}
 }
 @SubscribeEvent public static void block(net.minecraftforge.event.entity.living.ShieldBlockEvent e){
  if(e.getEntity()==p&&e.getDamageSource().getEntity()==boss){shields++;say("SHIELD_NATIVE actual="+e.getBlockedDamage());}
 }
 @SubscribeEvent public static void death(net.minecraftforge.event.entity.living.LivingDeathEvent e){if(e.getEntity()==boss)deaths++;}
 @SubscribeEvent public static void drops(net.minecraftforge.event.entity.living.LivingDropsEvent e){if(e.getEntity()==boss)rewards+=e.getDrops().size();}
 static net.minecraft.world.InteractionResult ritual(){
  p.stopUsingItem();p.getInventory().selected=0;p.setShiftKeyDown(true);
  var q=new BlockHitResult(Vec3.atCenterOf(DAIS).add(0,.5,0),Direction.UP,DAIS,false);
  var result=p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,q);
  p.setShiftKeyDown(false);wallet();check(p.level()==w,"no canonical ritual emergency fallthrough");return result;
 }

 static void follow(Vec3 target,double slow){
  Vec3 old=p.position(),delta=target.subtract(old).multiply(1,0,1);
  if(delta.lengthSqr()<.008)return;
  Vec3 n=old.add(delta.normalize().scale(Math.min(slow,delta.length())));
  p.connection.handleMovePlayer(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.Pos(n.x,n.y,n.z,true));
  if(p.position().distanceToSqr(old)>.0001)physical++;
 }
 static void aim(Vec3 target){
  var v=target.subtract(p.getEyePosition());p.setYRot((float)Math.toDegrees(Math.atan2(-v.x,v.z)));p.setXRot((float)-Math.toDegrees(Math.atan2(v.y,v.horizontalDistance())));
 }
 static boolean authentic(){
  var c=w.getChunkSource().getChunkNow(23,28);
  if(c==null)return false;
  var s=w.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).get(new net.minecraft.resources.ResourceLocation("riftstrata:far_rift/sites/collapsed_palace"));
  var start=c.getStartForStructure(s);
  if(start==null||!start.isValid()||start.getPieces().size()!=1||!(start.getPieces().get(0) instanceof net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece piece))return false;
  BlockPos focus=piece.getPosition().offset(net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.transform(
     new BlockPos(8,0,9),net.minecraft.world.level.block.Mirror.NONE,piece.getRotation(),BlockPos.ZERO));
  return focus.equals(DAIS)&&w.getBlockState(DAIS).is(Blocks.SMOOTH_BASALT);
 }

 @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e){
   if(e.phase!=TickEvent.Phase.END||stage<=0)return;
   try{
    check(++age<2550&&p.isAlive()&&p.level()==w&&!p.isCreative()&&w.getForcedChunks().isEmpty(),"bounded real old Survival player and local chunks");wallet();
    if(stage==1){
      if(age<30||!w.isPositionEntityTicking(DAIS))return;
      check(authentic()&&w.getGameTime()<11911&&active().isEmpty(),"native original palace and cooldown is pending");
      check(ritual()==net.minecraft.world.InteractionResult.FAIL,"native cooldown blocks canonical same-shard retry");go(2);return;
    }
    if(stage==2){
      check(active().isEmpty(),"no early duplicate before allowed re-challenge");
      if(w.getGameTime()<11911)return;
      check(busy==1,"one actual busy hint, no debit or extra payout");
      check(ritual().consumesAction(),"canonical same old shards may retry after actual cooldown");go(3);return;
    }
    if(stage==3){
      var a=active();if(a.isEmpty()){check(age-since<240,"original scheduler spawned second true boss after warning");return;}
      check(a.size()==1&&!a.get(0).getUUID().equals(FIRST)&&a.get(0).getHealth()==170,"one distinct native full-HP re-challenge while first remains dead");
      boss=a.get(0);var tag=boss.saveWithoutId(new CompoundTag());
      check(tag.getBoolean("CourtManaged")&&tag.getLong("CourtHome")==DAIS.above().asLong(),"same original natural altar");
      say("SUMMON_DISTINCT first="+FIRST+" second="+boss.getUUID()+" gameTime="+w.getGameTime()+" busy="+busy);go(4);return;
    }
    check(boss.isAlive()&&p.getHealth()>5&&age-since<650&&rewards==0&&deaths==0,"no second kill or accidental payouts");
    if(hits>0&&shields>0){p.stopUsingItem();say("END PASS uuid="+boss.getUUID()+" sameActor="+ACTOR+" swordHits="+hits+" shieldBlocks="+shields+" actualMoves="+physical+" oldReward=3emerald/5iron retained; newLoot=0");stage=-1;return;}
    int m=move(),clock=A.getInt(boss);double a=age*.032;
    follow(CENTER.add(1.78*Math.cos(a),0,1.78*Math.sin(a)),m==2?.22:.13);
    aim(boss.getBoundingBox().getCenter());
    p.getInventory().selected=1;
    if(m==2){if(!p.isUsingItem()||p.getUsedItemHand()!=InteractionHand.OFF_HAND){p.stopUsingItem();check(p.gameMode.useItem(p,w,p.getOffhandItem(),InteractionHand.OFF_HAND).consumesAction(),"native original shield raise");}return;}
    if(p.isUsingItem())p.stopUsingItem();
    if(hits==0&&(m==3||m==0&&guard==0)&&p.getAttackStrengthScale(0)>.99&&p.canReach(boss,0)){
      if(m==0)guard++;p.connection.handleInteract(net.minecraft.network.protocol.game.ServerboundInteractPacket.createAttackPacket(boss,false));
    }
   }catch(Throwable x){stage=-1;say("END HOLD "+x);x.printStackTrace();}
 }
}
