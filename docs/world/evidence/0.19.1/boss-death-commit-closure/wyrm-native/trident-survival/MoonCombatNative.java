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





    static ServerLevel w;static ServerPlayer p;
    static dev.riftstrata.wyrm.EidolonWyrm boss;
    static final BlockPos SITE=new BlockPos(-407,46,-416);
    static final Vec3 DEEP=Vec3.atBottomCenterOf(SITE), SURFACE=new Vec3(-406.5,64.0,-415.5);
    static int age,st,since,shots,hits,drops,scales,killed,moves,retreat,juveniles;
    static double low=999,high=-999;
    static final java.util.Set<String> seen=new java.util.TreeSet<>();
    static final java.util.Set<UUID> missiles=new java.util.HashSet<>();
    static UUID first;
    static boolean checkCold;
    static net.minecraft.world.entity.vehicle.Boat boat;
    static final UUID SECOND=UUID.fromString("d8cdee38-fd85-4563-89d5-94d4a5f670dc");
    static final UUID HELD_REWARD=UUID.fromString("a5d6446a-9fb5-46d5-a05a-4f222d821767");
    static final Vec3 SAVED_POS=new Vec3(-406.51794040656716,49.503908899786296,-405.0123918007089);
    static void ck(boolean b,String s){if(!b)throw new IllegalStateException(s);}
    static void say(String x){System.out.println("WYRM14_"+x);}
    static void set(int x){st=x;since=age;}
    static net.minecraft.world.item.Item conch(){return dev.riftstrata.wyrm.WyrmContent.CALL.get();}
    static net.minecraft.world.item.Item scale(){return dev.riftstrata.wyrm.WyrmContent.SCALE.get();}
    @SubscribeEvent public static void command(net.minecraftforge.event.RegisterCommandsEvent e){
      e.getDispatcher().register(net.minecraft.commands.Commands.literal("wyrm14qa").requires(x->x.hasPermission(4)).executes(c->{
       w=c.getSource().getServer().overworld();
       ck(st==0&&w.getSeed()==12001&&w.getForcedChunks().isEmpty(),"exact seed/donor zero force");
       w.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(false,w.getServer());
       p=join(w,new GameProfile(UUID.fromString("14141400-0000-4000-8000-000000000014"),"Wyrm14Stock"),SITE);
       
       p.setGameMode(GameType.SURVIVAL);
       if(Boolean.getBoolean("riftstrata.wyrm14boat")){checkCold=true;scales=3;set(9);}
       else if(Boolean.getBoolean("riftstrata.wyrm14cold")){
         first=UUID.fromString("ad31cc48-1af3-4ebb-9b4e-c2148c993087");
         checkCold=true; scales=3; set(8);
       }else{p.connection.teleport(DEEP.x,DEEP.y,DEEP.z,0,0);set(1);}
       return 1;
      }));
    }
    @SubscribeEvent public static void hit(net.minecraftforge.event.entity.living.LivingDamageEvent e){
      if(e.getEntity()==boss&&e.getSource().getEntity()==p&&e.getSource().getDirectEntity() instanceof net.minecraft.world.entity.projectile.ThrownTrident a){
        hits++;missiles.add(a.getUUID());
      }
    }
    @SubscribeEvent public static void death(net.minecraftforge.event.entity.living.LivingDeathEvent e){
      if(e.getEntity()==boss&&e.getSource().getEntity()==p&&e.getSource().getDirectEntity() instanceof net.minecraft.world.entity.projectile.ThrownTrident)killed++;
    }
    @SubscribeEvent public static void drops(net.minecraftforge.event.entity.living.LivingDropsEvent e){
      if(e.getEntity()!=boss)return;drops++;
      for(var x:e.getDrops())if(x.getItem().is(scale()))scales+=x.getItem().getCount();
      say("DROPS "+boss.getUUID()+" count="+scales+" batch="+drops);
    }
    static boolean loaded(BlockPos at){return w.getChunkSource().getChunkNow(at.getX()>>4,at.getZ()>>4)!=null;}
    static double swim(Vec3 target,double v){
      Vec3 pos=p.position(),d=target.subtract(pos);if(d.lengthSqr()<.03)return d.length();
      Vec3 n=pos.add(d.normalize().scale(Math.min(v,d.length())));
      if(!loaded(BlockPos.containing(n)))return d.length();
      p.connection.handleMovePlayer(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.Pos(n.x,n.y,n.z,false));
      if(p.position().distanceToSqr(pos)>.0001)moves++;
      return p.position().distanceTo(target);
    }
    static void aim(Vec3 target){
      var a=target.subtract(p.getEyePosition());p.setYRot((float)Math.toDegrees(Math.atan2(-a.x,a.z)));p.setXRot((float)-Math.toDegrees(Math.atan2(a.y,a.horizontalDistance())));
    }
    static int usable(net.minecraft.world.item.Item i){for(int k=0;k<9;k++)if(p.getInventory().getItem(k).is(i))return k;return -1;}
    static void summon(){
      p.stopUsingItem();p.getInventory().selected=0;
      var s=p.getMainHandItem();int before=s.getCount();
      ck(p.gameMode.useItem(p,w,s,InteractionHand.MAIN_HAND).consumesAction()&&s.getCount()==before-1,"native adult conch consumed one");
      var live=w.getEntitiesOfClass(dev.riftstrata.wyrm.EidolonWyrm.class,p.getBoundingBox().inflate(45),x->!x.juvenile()&&x.isAlive());
      ck(live.size()==1,"exact one live adult");boss=live.get(0);
      say("CALL uuid="+boss.getUUID()+" before="+before+" after="+s.getCount()+" player="+p.position()+" boss="+boss.position());
    }
    @SubscribeEvent public static void drive(TickEvent.ServerTickEvent e){
      if(e.phase!=TickEvent.Phase.END||st<=0)return;
      try{
        ck(++age<5800&&p.isAlive()&&p.getMaxHealth()==20,"bounded true Survival");
        ck(w.getForcedChunks().isEmpty(),"no forced chunks");
        if(st==9){
          if(age-since<12)return;
          var same=w.getEntity(SECOND);
          if(same==null&&age-since<160)return;
          ck(same instanceof dev.riftstrata.wyrm.EidolonWyrm, "second original UUID loaded without new spawn");
          boss=(dev.riftstrata.wyrm.EidolonWyrm)same;
          ck(boss.isAlive()&&p.getInventory().countItem(scale())==3&&p.getInventory().countItem(conch())==0,"same 3 earned scales and spent second original conch");
          ck(p.getY()>61&&p.position().subtract(SURFACE).horizontalDistance()<4,"cold natural surface, no synthetic hanging movement");
          boat=net.minecraft.world.entity.EntityType.BOAT.create(w);ck(boat!=null,"vanilla boat entity");
          boat.setPos(p.getX()+.65,p.getY()-.15,p.getZ());
          ck(w.addFreshEntity(boat),"controlled vanilla boat staged beside surface player");
          say("BOAT_OPEN uuid="+boss.getUUID()+" hp="+boss.getHealth()+" survivor="+p.getUUID()+" restored=3");
          set(10);return;
        }
        if(st==10){
          if(p.getVehicle()!=boat){boat.interact(p,InteractionHand.MAIN_HAND);return;}
          say("BOAT_MOUNT actualPassenger=true y="+p.getY());set(11);return;
        }
        if(st==11){
          ck(p.getVehicle()==boat&&p.getInventory().countItem(scale())==3,"real supported boat rider with same rewards");
          if(boss.action().name().equals("RETREAT")&&boss.isAlive())retreat++;
          if(age%100==0)say("BOAT_TRACE age="+age+" action="+boss.action()+" tracked="+(!boss.isRemoved())+" pos="+boss.position()+" retreat="+retreat);
          if(!boss.isRemoved())return;
          ck(retreat>0&&drops==0,"tracked confirmed retreat and no new payout");
          st=-1;say("END PASS sameSecond="+SECOND+" retreatSamples="+retreat+" sameScales=3 newDrops=0 forced="+w.getForcedChunks().size());return;
        }
        if(st==8){
          if(age-since<12||!loaded(BlockPos.containing(-400,50,-402)))return;
          ck(p.position().distanceToSqr(SAVED_POS)<10&&p.getHealth()>0&&p.getHealth()<20,"same native saved actor rejoined, not repositioned");
          ck(p.getInventory().countItem(conch())==1&&p.getInventory().countItem(scale())==0,"cold saved post-fight inventory");
          var item=w.getEntity(HELD_REWARD);
          if(item==null&&age-since<155)return;
          ck(item instanceof net.minecraft.world.entity.item.ItemEntity drop&&drop.getItem().is(scale())&&drop.getItem().getCount()==3,"same sealed loot UUID and three actual scales");
          say("COLD sameActor="+p.getUUID()+" savedPos="+p.position()+" liveSealedDrop="+HELD_REWARD);
          set(4);return;
        }
        if(st==1){
          if(age-since<35||!p.isUnderWater()||!w.isPositionEntityTicking(SITE))return;
          ck(w.getBiome(SITE).is(net.minecraft.world.level.biome.Biomes.DEEP_OCEAN),"actual native deep ocean at monument exterior");
          for(int j=0;j<=16;j++)ck(w.getFluidState(SITE.above(j)).is(net.minecraft.tags.FluidTags.WATER),"real open water column");
          for(var en:Map.of(net.minecraft.world.entity.EquipmentSlot.HEAD,Items.DIAMOND_HELMET,
               net.minecraft.world.entity.EquipmentSlot.CHEST,Items.DIAMOND_CHESTPLATE, net.minecraft.world.entity.EquipmentSlot.LEGS,Items.DIAMOND_LEGGINGS,
               net.minecraft.world.entity.EquipmentSlot.FEET,Items.DIAMOND_BOOTS).entrySet()){
             var gear=new ItemStack(en.getValue());
             gear.enchant(net.minecraft.world.item.enchantment.Enchantments.ALL_DAMAGE_PROTECTION,3);
             if(en.getKey()==net.minecraft.world.entity.EquipmentSlot.FEET)gear.enchant(net.minecraft.world.item.enchantment.Enchantments.DEPTH_STRIDER,3);
             if(en.getKey()==net.minecraft.world.entity.EquipmentSlot.HEAD)gear.enchant(net.minecraft.world.item.enchantment.Enchantments.RESPIRATION,3);
             p.setItemSlot(en.getKey(),gear);
          }
          p.getInventory().setItem(0,new ItemStack(conch(),2));
          for(int i=1;i<=5;i++){
             var tr=new ItemStack(Items.TRIDENT);tr.enchant(net.minecraft.world.item.enchantment.Enchantments.LOYALTY,3);
             // No Impaling bonus assumed for a non-vanilla aquatic MobType.
             p.getInventory().setItem(i,tr);
          }
          p.getInventory().setItem(6,new ItemStack(Items.GOLDEN_APPLE,8));
          p.getInventory().setItem(7,net.minecraft.world.item.alchemy.PotionUtils.setPotion(new ItemStack(Items.POTION),net.minecraft.world.item.alchemy.Potions.LONG_WATER_BREATHING));
          p.getInventory().selected=7;p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);set(2);return;
        }
        if(st==2){
          swim(DEEP,.18);
          if(!p.hasEffect(net.minecraft.world.effect.MobEffects.WATER_BREATHING)||p.isUsingItem())return;
          ck(p.getMainHandItem().is(Items.GLASS_BOTTLE),"actual native potion use finished");
          summon();first=boss.getUUID();set(3);return;
        }
        if(st==3&&boss.isAlive()){
          low=Math.min(low,p.getY());high=Math.max(high,p.getY());
          var action=boss.action().name();seen.add(boss.phase()+":"+action);
          juveniles=Math.max(juveniles,w.getEntitiesOfClass(dev.riftstrata.wyrm.EidolonWyrm.class,p.getBoundingBox().inflate(34),x->x.juvenile()&&x.isAlive()).size());
          if(age%100==0)say("TRACE t="+age+" hp="+p.getHealth()+" adult="+boss.getHealth()+" act="+action+" phase="+boss.phase()+" tridents="+shots+"/"+hits+" pos="+p.position()+" move="+moves);
          var flat=boss.position().subtract(p.position()).multiply(1,0,1);
          var dir=flat.lengthSqr()<.01?new Vec3(1,0,0):flat.normalize();
          var step=flat.lengthSqr()<35?dir.scale(-.22):flat.lengthSqr()>97?dir.scale(.23):new Vec3(-dir.z,0,dir.x).scale(.20);
          var desired=p.position().add(step.x,(48+3*Math.sin(age*.026)-p.getY())*.15,step.z);
          if(desired.subtract(DEEP).horizontalDistance()>10.5)desired=DEEP.add(0,2,0);
          if(w.getFluidState(BlockPos.containing(desired)).is(net.minecraft.tags.FluidTags.WATER))swim(desired,.29);
          if(p.isUsingItem()&&p.getUseItem().is(Items.GOLDEN_APPLE))return;
          if(p.getHealth()<11&&!p.getInventory().getItem(6).isEmpty()){
             p.stopUsingItem();p.getInventory().selected=6;p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);return;
          }
          if(p.isUsingItem()&&p.getUseItem().is(Items.TRIDENT)){
             aim(boss.getBoundingBox().getCenter().add(boss.getDeltaMovement().scale(1.25)));
             if(p.getTicksUsingItem()>=12){p.releaseUsingItem();shots++;}
          }else{
             int i=usable(Items.TRIDENT);
             if(i>=0&&p.hasLineOfSight(boss)&&p.distanceToSqr(boss)<21*21){
               p.getInventory().selected=i;aim(boss.getBoundingBox().getCenter());p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);
             }
          }
          return;
        }
        if(st==3){
          ck(killed==1&&drops==1&&scales>=3&&scales<=5&&hits>=8&&missiles.size()>=8&&moves>30&&high-low>=2.5&&juveniles>0
               &&seen.contains("2:SHED")&&seen.contains("3:SHED"),"actual multi-phase trident combat and normal loot requirements");
          p.stopUsingItem();set(4);say("COMBAT shots="+shots+" hits="+hits+" actualDamageHealth="+p.getHealth()+" verticalSpan="+(high-low)+" phases="+seen);
        }
        if(st==4){
          if(p.getInventory().countItem(scale())==scales){set(5);return;}
          ck(age-since<450,"native scale pickup timeout");
          var list=w.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,p.getBoundingBox().inflate(30),x->x.getItem().is(scale()));
          if(checkCold) list.removeIf(x->!x.getUUID().equals(HELD_REWARD));
          if(!list.isEmpty())swim(list.get(0).position(),.25);
          return;
        }
        if(st==5){
          if(swim(DEEP,.24)>.24||(boss!=null&&!boss.isRemoved()))return;
          summon();ck(!boss.getUUID().equals(first),"distinct second natural entry");set(6);return;
        }
        if(st==6){if(age-since>65&&swim(SURFACE,.27)<.30&&!p.isUnderWater())set(7);return;}
        if(st==7){
          swim(SURFACE,.18);
          if(boss.action().name().equals("RETREAT")&&boss.isAlive())retreat++;
          if(!boss.isRemoved())return;
          ck(retreat>0&&drops==(checkCold?0:1)&&p.getInventory().countItem(scale())==scales,"native retreat releases second adult, no extra drops");
          st=-1;say("END PASS scalesPicked="+scales+" secondRetreatSamples="+retreat+" forced="+w.getForcedChunks().size());
        }
      }catch(Throwable x){st=-1;say("END HOLD "+x);x.printStackTrace();}
    }
}
