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





    static final UUID ACTOR=UUID.fromString("c312ec92-895e-4a95-9609-4a7c2a6b8e2d");
    static final UUID WALL=UUID.fromString("20606e26-a588-4894-a607-b7be64567bb8");
    static final Vec3 SAVED=new Vec3(-214.875,32,23.5);
    static final Vec3 SHORE=new Vec3(-225.5,32,23.5);
    static final BlockPos LIP=new BlockPos(-220,31,23);
    static final Vec3 LIP_STAND=Vec3.atBottomCenterOf(LIP.above());
    static final UUID FRESH=UUID.fromString("79797900-0000-4000-8000-000000000079");
    static ServerLevel w;static ServerPlayer p;static dev.riftstrata.wall.WallOfFlesh boss;
    static int stage,age,since,shots,hits,kills,tearStart,powderStart,tearLoot,powderLoot;
    static final java.util.Set<String> rhythmStates=new java.util.TreeSet<>();
    static final java.util.Set<UUID> lootIds=new java.util.HashSet<>();
    static final java.lang.reflect.Field RHYTHM;
    static {try{RHYTHM=dev.riftstrata.wall.WallOfFlesh.class.getDeclaredField("rhythm");RHYTHM.setAccessible(true);}catch(Exception e){throw new RuntimeException(e);}}
    static void ck(boolean b,String s){if(!b)throw new IllegalStateException(s);}
    static void say(String s){System.out.println("WALL79_"+s);}
    static void set(int n){stage=n;since=age;}
    static void goPotion(){set(11);}
    static int count(Item i){return p.getInventory().countItem(i);}
    @SubscribeEvent public static void command(net.minecraftforge.event.RegisterCommandsEvent e){
      e.getDispatcher().register(net.minecraft.commands.Commands.literal("wall79qa").requires(q->q.hasPermission(4)).executes(c->{
       w=c.getSource().getServer().getLevel(net.minecraft.world.level.Level.NETHER);
       ck(w!=null&&stage==0&&w.getSeed()==12001&&w.getForcedChunks().isEmpty(),"cold exact synthetic 12001 donor");
       w.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(false,w.getServer());
       p=join(w,new GameProfile(FRESH,"Wall79Fresh"),LIP.above());
       p.setGameMode(GameType.SURVIVAL);p.teleportTo(w,LIP_STAND.x,LIP_STAND.y,LIP_STAND.z,0,0);
       ck(p.getUUID().equals(FRESH)&&p.level()==w&&!p.isCreative()&&!p.isSpectator(),"new independent actual survival player");
       set(10);return 1;
      }));
    }
    @SubscribeEvent public static void hit(net.minecraftforge.event.entity.living.LivingDamageEvent e){
      if(e.getEntity()==boss&&e.getSource().getEntity()==p&&e.getSource().getDirectEntity() instanceof net.minecraft.world.entity.projectile.AbstractArrow)hits++;
    }
    @SubscribeEvent public static void death(net.minecraftforge.event.entity.living.LivingDeathEvent e){
      if(e.getEntity()==boss&&e.getSource().getEntity()==p&&e.getSource().getDirectEntity() instanceof net.minecraft.world.entity.projectile.AbstractArrow){kills++;say("DEATH "+boss.getUUID());}
    }
    @SubscribeEvent public static void drops(net.minecraftforge.event.entity.living.LivingDropsEvent e){
      if(e.getEntity()!=boss)return;
      for(var it:e.getDrops()){
        if(it.getItem().is(Items.GHAST_TEAR)){tearLoot+=it.getItem().getCount();lootIds.add(it.getUUID());}
        if(it.getItem().is(Items.BLAZE_POWDER)){powderLoot+=it.getItem().getCount();lootIds.add(it.getUUID());}
      }
      say("LOOT tears="+tearLoot+" powder="+powderLoot+" UUIDs="+lootIds);
    }
    static void walk(Vec3 target,double speed){
      var q=p.position();var dir=target.subtract(q);if(dir.lengthSqr()<.04)return;
      double dy=p.isInLava()&&q.y<32.05?.19:Math.max(-.18,Math.min(.18,target.y-q.y));
      Vec3 step=dir.multiply(1,0,1).normalize().scale(Math.min(speed,dir.horizontalDistance())).add(0,dy,0);
      var n=q.add(step);p.connection.handleMovePlayer(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.Pos(n.x,n.y,n.z,!p.isInLava()&&Math.abs(dy)<.01));
    }
    static void aim(Vec3 target){var a=target.subtract(p.getEyePosition());p.setYRot((float)Math.toDegrees(Math.atan2(-a.x,a.z)));p.setXRot((float)-Math.toDegrees(Math.atan2(a.y,a.horizontalDistance())));}
    static boolean gearCleared(){return !p.hasEffect(net.minecraft.world.effect.MobEffects.REGENERATION)&&!p.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE)&&!p.hasEffect(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE);}
    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e){
      if(e.phase!=TickEvent.Phase.END||stage<=0)return;
      try{
        ck(++age<3200&&p.isAlive()&&!p.hasDisconnected()&&p.level()==w&&p.getMaxHealth()==20,"bounded same genuine survival");
        ck(w.getForcedChunks().isEmpty(),"no forced chunks");
        if(stage==10){
          if(age-since<28||!w.isPositionEntityTicking(LIP)||!p.onGround())return;
          ck(w.getBlockState(LIP).is(Blocks.NETHERRACK),"authentic original natural lip");
          ck(Direction.Plane.HORIZONTAL.stream().anyMatch(d->w.getFluidState(LIP.relative(d)).is(net.minecraft.tags.FluidTags.LAVA)),"natural lava rim");
          for(var en:Map.of(net.minecraft.world.entity.EquipmentSlot.HEAD,Items.DIAMOND_HELMET,net.minecraft.world.entity.EquipmentSlot.CHEST,Items.DIAMOND_CHESTPLATE,
               net.minecraft.world.entity.EquipmentSlot.LEGS,Items.DIAMOND_LEGGINGS,net.minecraft.world.entity.EquipmentSlot.FEET,Items.DIAMOND_BOOTS,
               net.minecraft.world.entity.EquipmentSlot.OFFHAND,Items.SHIELD).entrySet()){
             var gear=new ItemStack(en.getValue());
             if(en.getKey()!=net.minecraft.world.entity.EquipmentSlot.OFFHAND)gear.enchant(net.minecraft.world.item.enchantment.Enchantments.ALL_DAMAGE_PROTECTION,4);
             p.setItemSlot(en.getKey(),gear);
          }
          p.getInventory().setItem(2,new ItemStack(Items.GHAST_TEAR,2));
          p.getInventory().setItem(6,net.minecraft.world.item.alchemy.PotionUtils.setPotion(new ItemStack(Items.POTION),net.minecraft.world.item.alchemy.Potions.LONG_FIRE_RESISTANCE));
          var bow=new ItemStack(Items.BOW);bow.enchant(net.minecraft.world.item.enchantment.Enchantments.POWER_ARROWS,5);
          p.getInventory().setItem(0,bow);
          p.getInventory().setItem(3,net.minecraft.world.item.alchemy.PotionUtils.setPotion(new ItemStack(Items.TIPPED_ARROW,33),net.minecraft.world.item.alchemy.Potions.STRONG_HARMING));
          p.getInventory().setItem(4,new ItemStack(Items.GOLDEN_APPLE,10));
          p.getInventory().selected=6;p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);goPotion();return;
        }
        if(stage==11){
          if(p.isUsingItem()||!p.hasEffect(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE))return;
          ck(p.getMainHandItem().is(Items.GLASS_BOTTLE)&&!p.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE),"ordinary potion finished prior to combat");
          p.getInventory().selected=2;p.setShiftKeyDown(true);
          var h=new BlockHitResult(Vec3.atCenterOf(LIP).add(0,.5,0),Direction.UP,LIP,false);
          var r=p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,h);
          ck(r.consumesAction()&&count(Items.GHAST_TEAR)==2,"genuine natural rim request before one debit");
          say("ARMED nativeLip="+LIP+" player="+p.position()+" zeroDebitUntilSpawn");
          p.setShiftKeyDown(false);set(12);return;
        }
        if(stage==12){
          var roots=w.getEntitiesOfClass(dev.riftstrata.wall.WallOfFlesh.class,p.getBoundingBox().inflate(36),z->z.isAlive());
          if(roots.isEmpty()){ck(age-since<290,"await native scheduler");return;}
          ck(roots.size()==1&&count(Items.GHAST_TEAR)==1,"one spend at genuine spawn");
          boss=roots.get(0);var tag=boss.saveWithoutId(new CompoundTag());
          ck(tag.getUUID("WallOwner").equals(FRESH)&&boss.getHealth()==220,"full runway original owned native boss");
          tearStart=count(Items.GHAST_TEAR);powderStart=count(Items.BLAZE_POWDER);
          p.getInventory().selected=0;
          say("ENTRY "+boss.getUUID()+" hp=220 at="+boss.position()+" original consumed=1");set(4);return;
        }
        if(stage==4&&boss.isAlive()){
          var rhythm=RHYTHM.get(boss).toString();rhythmStates.add(rhythm.split(",")[0]);
          Vec3 desired=SHORE;double x=boss.getX();if(x<-219.8) desired=new Vec3(Math.min(-225.5,x-6.5),32,23.5+1.65*Math.sin(age*.06));
          walk(desired,.25);
          if(age%80==0)say("TRACE age="+age+" bossHP="+boss.getHealth()+" playerHP="+p.getHealth()+" boss="+boss.position()+" p="+p.position()+" hits="+hits+" active="+rhythm);
          if(p.isUsingItem()&&p.getUseItem().is(Items.GOLDEN_APPLE))return;
          if(p.getHealth()<=10&&!p.getInventory().getItem(4).isEmpty()){
            p.stopUsingItem();p.getInventory().selected=4;p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);return;
          }
          p.getInventory().selected=0;
          if(x>-220.1&&boss.getHealth()<49)return; // Nonlethal arrows can precede the dry stretch; delay only potential killing damage.
          aim(boss.getBoundingBox().getCenter().add(0,.6,0));
          if(!p.isUsingItem())p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);
          else if(p.getTicksUsingItem()>=20){p.releaseUsingItem();shots++;}
          return;
        }
        if(stage==4){
          ck(kills==1&&hits>3&&!lootIds.isEmpty()&&tearLoot+powderLoot>=2,"actual credit + original loot");
          p.stopUsingItem();set(5);
        }
        if(stage==5){
          ck(age-since<360,"native pickup deadline");
          if(count(Items.GHAST_TEAR)==tearStart+tearLoot&&count(Items.BLAZE_POWDER)==powderStart+powderLoot&&boss.isRemoved()){
             var out=new java.util.Properties();
             out.setProperty("tears",Integer.toString(count(Items.GHAST_TEAR)));out.setProperty("powder",Integer.toString(count(Items.BLAZE_POWDER)));
             try(var sink=java.nio.file.Files.newOutputStream(w.getServer().getWorldPath(LevelResource.ROOT).resolve("wall79-earned.properties"))){out.store(sink,"actual collected counts, never applied to a player");}
             stage=-1;say("END PASS shots="+shots+" hits="+hits+" actualTearsPicked="+tearLoot+" actualPowderPicked="+powderLoot+" phases="+rhythmStates);return;
          }
          var items=w.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,p.getBoundingBox().inflate(22),i->lootIds.contains(i.getUUID()));
          if(!items.isEmpty())walk(items.get(0).position(),.23);
        }
      }catch(Throwable t){stage=-1;say("END HOLD "+t);t.printStackTrace();}
    }
}
