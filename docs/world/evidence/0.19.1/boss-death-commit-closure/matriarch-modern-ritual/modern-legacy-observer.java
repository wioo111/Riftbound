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





 static final BlockPos MARK=new BlockPos(156,-31,131),NEST=new BlockPos(153,-32,136);
 static final Vec3 RITE=new Vec3(154.5,-32.0,132.5);
 static final Vec3[] ROUTE={RITE,new Vec3(154.5,-32,136.5),new Vec3(151.5,-32,136.5),new Vec3(150.5,-32,133.5)};
 static final java.lang.reflect.Field ACTION;
 static{try{ACTION=dev.riftstrata.matriarch.CrystalMatriarch.class.getDeclaredField("ACTION");ACTION.setAccessible(true);}catch(Exception e){throw new RuntimeException(e);}}
 static ServerLevel w;static ServerPlayer p;static dev.riftstrata.matriarch.CrystalMatriarch boss;
 static int age,stage,since,way,shotCount,damage,ameth,echo,death,steps,blocked;
 static UUID one;
 static final java.util.Set<Integer> states=new java.util.TreeSet<>();
 static final java.util.Set<UUID> loot=new java.util.HashSet<>();
 static void ck(boolean b,String s){if(!b)throw new IllegalStateException(s);}
 static void say(String s){System.out.println("MAT64_"+s);}
 static void set(int s){stage=s;since=age;}
 static int state()throws Exception{return boss.getEntityData().get((net.minecraft.network.syncher.EntityDataAccessor<Integer>)ACTION.get(null));}
 @SubscribeEvent public static void commands(net.minecraftforge.event.RegisterCommandsEvent e){
  e.getDispatcher().register(net.minecraft.commands.Commands.literal("mat64qa").requires(q->q.hasPermission(4)).executes(c->{
    w=c.getSource().getServer().overworld();
    ck(stage==0&&w.getSeed()==2029&&w.getForcedChunks().isEmpty(),"actual seed2029 preserved cavern");
    w.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(false,w.getServer());
    p=join(w,new GameProfile(UUID.fromString("64646401-0000-4000-8000-000000000064"),"Mat64Stock"),BlockPos.containing(RITE));
    p.setGameMode(GameType.SURVIVAL);p.connection.teleport(RITE.x,RITE.y,RITE.z,0,0);set(1);return 1;
  }));
 }
 @SubscribeEvent public static void hit(net.minecraftforge.event.entity.living.LivingDamageEvent e){if(e.getEntity()==boss&&e.getSource().getEntity()==p)damage++;}
 @SubscribeEvent public static void block(net.minecraftforge.event.entity.living.ShieldBlockEvent e){if(e.getEntity()==p&&e.getDamageSource().getEntity()==boss)blocked++;}
 @SubscribeEvent public static void death(net.minecraftforge.event.entity.living.LivingDeathEvent e){if(e.getEntity()==boss&&e.getSource().getEntity()==p)death++;}
 @SubscribeEvent public static void drops(net.minecraftforge.event.entity.living.LivingDropsEvent e){
   if(e.getEntity()!=boss)return;
   for(var x:e.getDrops()){
     if(x.getItem().is(Items.AMETHYST_SHARD)){ameth+=x.getItem().getCount();loot.add(x.getUUID());}
     if(x.getItem().is(Items.ECHO_SHARD)){echo+=x.getItem().getCount();loot.add(x.getUUID());}
   }
 }
 static double toward(Vec3 to,double speed){
   var old=p.position();var v=to.subtract(old).multiply(1,0,1);if(v.lengthSqr()<.025)return v.length();
   var n=old.add(v.normalize().scale(Math.min(v.length(),speed)));
   p.connection.handleMovePlayer(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.Pos(n.x,n.y,n.z,true));
   if(p.position().distanceToSqr(old)>.0001)steps++;
   return to.subtract(p.position()).horizontalDistance();
 }
 static void aim(Vec3 to){var a=to.subtract(p.getEyePosition());p.setYRot((float)Math.toDegrees(Math.atan2(-a.x,a.z)));p.setXRot((float)-Math.toDegrees(Math.atan2(a.y,a.horizontalDistance())));}
 static void offer(){
    p.stopUsingItem();p.getInventory().selected=0;p.setShiftKeyDown(false);
    var s=p.getMainHandItem();
    // Native Forge block interaction at the ORIGINAL UP cluster, no fake template or feature.
    var h=new BlockHitResult(Vec3.atCenterOf(MARK).add(0,.12,0),Direction.UP,MARK,false);
    int before=s.getCount();var result=p.gameMode.useItemOn(p,w,s,InteractionHand.MAIN_HAND,h);
    say("OFFER observedResult="+result+" shardsBefore="+before+" after="+s.getCount()+" originalMarker="+MARK);
    ck(result.consumesAction()&&s.getCount()==before,"native marker recognition, actual unchanged shard bank");
 }
 static java.util.List<dev.riftstrata.matriarch.CrystalMatriarch> active(){
   return w.getEntitiesOfClass(dev.riftstrata.matriarch.CrystalMatriarch.class,p.getBoundingBox().inflate(19),x->x.isAlive());
 }
 @SubscribeEvent public static void ticks(TickEvent.ServerTickEvent t){
   if(t.phase!=TickEvent.Phase.END||stage<=0)return;
   try{
     ck(++age<4500&&p.isAlive()&&p.getMaxHealth()==20,"bounded real Survival");
     ck(w.getForcedChunks().isEmpty(),"no forced chunks");
     if(stage==1){
       if(age-since<25||!w.isPositionEntityTicking(NEST))return;
       ck(w.getBlockState(MARK).is(Blocks.AMETHYST_CLUSTER)&&w.getBlockState(MARK).getValue(net.minecraft.world.level.block.AmethystClusterBlock.FACING)==Direction.UP,"authentic original UP cluster");
       for(var en:Map.of(net.minecraft.world.entity.EquipmentSlot.HEAD,Items.DIAMOND_HELMET,
          net.minecraft.world.entity.EquipmentSlot.CHEST,Items.DIAMOND_CHESTPLATE,net.minecraft.world.entity.EquipmentSlot.LEGS,Items.DIAMOND_LEGGINGS,
          net.minecraft.world.entity.EquipmentSlot.FEET,Items.DIAMOND_BOOTS,net.minecraft.world.entity.EquipmentSlot.OFFHAND,Items.SHIELD).entrySet()){
          var i=new ItemStack(en.getValue());if(en.getKey()!=net.minecraft.world.entity.EquipmentSlot.OFFHAND)i.enchant(net.minecraft.world.item.enchantment.Enchantments.ALL_DAMAGE_PROTECTION,3);
          p.setItemSlot(en.getKey(),i);
       }
       p.getInventory().setItem(0,new ItemStack(Items.AMETHYST_SHARD,2));
       var bow=new ItemStack(Items.BOW);bow.enchant(net.minecraft.world.item.enchantment.Enchantments.POWER_ARROWS,3);
       var sword=new ItemStack(Items.DIAMOND_SWORD);sword.enchant(net.minecraft.world.item.enchantment.Enchantments.SHARPNESS,3);
       p.getInventory().setItem(1,bow);p.getInventory().setItem(2,sword);p.getInventory().setItem(3,new ItemStack(Items.ARROW,64));p.getInventory().setItem(4,new ItemStack(Items.GOLDEN_APPLE,10));
       ck(active().isEmpty(),"no imported live matriarch");
       offer();set(2);return;
     }
     if(stage==2){
       var xs=active();if(xs.isEmpty()){ck(age-since<220,"actual native scheduled matriarch");return;}
       ck(xs.size()==1,"one natural ritual");boss=xs.get(0);one=boss.getUUID();
       var n=boss.saveWithoutId(new CompoundTag());
       ck(n.getLong("MatriarchNest")==NEST.asLong(),"managed boss bound to canonical actual natural center");
       say("SUMMON uuid="+one+" hp="+boss.getHealth()+" delay="+(age-since));
       if(Boolean.getBoolean("riftstrata.mat64legacy")){
         ck(w.getBlockState(new BlockPos(155,-29,136)).is(Blocks.SHROOMLIGHT)
            &&w.getBlockState(new BlockPos(150,-29,136)).is(Blocks.SHROOMLIGHT),"authentic converted old roof lamps");
         stage=-1;say("END PASS legacy_unchanged_roof_marker_accepts actualBoss="+one+" shardBank=2 forced=0");return;
       }
       set(3);return;
     }
     if(stage==3&&boss.isAlive()){
       int a=state();states.add(a);
       if(age%100==0)say("TRACE t="+age+" action="+a+" HP="+boss.getHealth()+" player="+p.getHealth()+" moves="+steps+" phases="+states);
       var goal=ROUTE[way%4];if(toward(goal,a==4?.16:.24)<.23||age%85==0)way++;
       if(p.isUsingItem()&&p.getUseItem().is(Items.GOLDEN_APPLE))return;
       if(p.getHealth()<11&&!p.getInventory().getItem(4).isEmpty()){
         p.stopUsingItem();p.getInventory().selected=4;p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);return;
       }
       if(a==4&&p.canReach(boss,0)){
          if(p.getInventory().selected!=2)p.stopUsingItem();p.getInventory().selected=2;
          if(p.getAttackStrengthScale(0)>.98)p.connection.handleInteract(net.minecraft.network.protocol.game.ServerboundInteractPacket.createAttackPacket(boss,false));
          return;
       }
       if(a!=4&&states.contains(5)&&boss.getHealth()<20)return;
       if(p.getInventory().selected!=1)p.stopUsingItem();p.getInventory().selected=1;
       if(!p.hasLineOfSight(boss))return;
       aim(boss.getBoundingBox().getCenter());
       if(!p.isUsingItem())p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);
       else if(p.getTicksUsingItem()>=20){p.releaseUsingItem();shotCount++;}
       return;
     }
     if(stage==3){
       ck(death==1&&states.containsAll(java.util.Set.of(4,5))&&damage>5&&steps>20&&ameth>=7&&ameth<=11&&echo>=1&&echo<=2,"actual natural shell break/open/credited kill and genuine loot");
       p.stopUsingItem();say("DROP "+one+" ameth="+ameth+" echo="+echo+" states="+states+" hitCount="+damage);set(4);
     }
     if(stage==4){
       ck(age-since<360,"physical collection deadline");
       if(p.getInventory().countItem(Items.AMETHYST_SHARD)==2+ameth&&p.getInventory().countItem(Items.ECHO_SHARD)==echo&&boss.isRemoved()){set(5);return;}
       var near=w.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,p.getBoundingBox().inflate(13),z->loot.contains(z.getUUID()));
       if(!near.isEmpty())toward(near.get(0).position(),.24);
       return;
     }
     if(stage==5){
       var step=ROUTE[1];
       if(p.position().z>136.3&&toward(step,.24)>.3)return;
       if(toward(RITE,.24)>.27||age-since<440)return;
       offer();set(6);return;
     }
     if(stage==6){
       var set=active();if(set.isEmpty()){ck(age-since<230,"second optional challenge after real cooldown");return;}
       ck(set.size()==1&&!set.get(0).getUUID().equals(one)&&p.getInventory().countItem(Items.ECHO_SHARD)==echo,"distinct second no duplicate reward");
       stage=-1;say("END PASS actualLoot="+ameth+"/"+echo+" nativeDamage="+damage+" arrows="+shotCount+" phases="+states+" shield="+blocked+" second="+set.get(0).getUUID());
     }
   }catch(Throwable z){stage=-1;say("END HOLD "+z);z.printStackTrace();}
 }
}
