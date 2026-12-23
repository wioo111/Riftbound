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
    static dev.riftstrata.Destroyer boss;
    static dev.riftstrata.Eater co;
    static final BlockPos PAD=new BlockPos(12,141,12);
    static int stage,age,shots,bodyHits,loot,charged,beamReady,deathAt,coLive,probes;
    static boolean dayRejected,siblingClean;
    static final java.util.Set<Integer> credited=new java.util.HashSet<>();
    record Impact(UUID target,int role,long tick){}
    static final Map<UUID,Impact> impacts=new HashMap<>();
    static final Map<UUID,Long> hitsTick=new HashMap<>();
    static final java.util.Set<UUID> owned=new java.util.HashSet<>();
    static Item item(String id){return net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation("riftstrata",id));}
    static void check(boolean b,String s){if(!b)throw new IllegalStateException(s);}
    static void say(String s){System.out.println("MACHINE13_"+s);}
    @SubscribeEvent public static void command(net.minecraftforge.event.RegisterCommandsEvent e){
      e.getDispatcher().register(net.minecraft.commands.Commands.literal("machine13qa").requires(x->x.hasPermission(4)).executes(c->{
        check(stage==0,"only one execution");
        w=c.getSource().getServer().overworld();
        w.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(false,w.getServer());
        w.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DAYLIGHT).set(false,w.getServer());
        w.setDayTime(6000);
        p=join(w,new GameProfile(UUID.fromString("13131300-0000-4000-8000-000000000013"),"Machine13QA"),PAD.above());
        p.setGameMode(GameType.SURVIVAL); p.connection.teleport(12.5,145,12.5,0,0);stage=1;return 1;
      }));
    }
    @SubscribeEvent public static void impact(net.minecraftforge.event.entity.ProjectileImpactEvent e){
      if(boss==null||!(e.getProjectile() instanceof net.minecraft.world.entity.projectile.AbstractArrow a)||a.getOwner()!=p
        ||!(e.getRayTraceResult() instanceof net.minecraft.world.phys.EntityHitResult h)
        ||!(h.getEntity() instanceof dev.riftstrata.Destroyer x)||x.role()==3)return;
      if(x==boss||owned.contains(x.getUUID()))impacts.put(a.getUUID(),new Impact(x.getUUID(),x.role(),w.getGameTime()));
    }
    @SubscribeEvent public static void hurt(net.minecraftforge.event.entity.living.LivingDamageEvent e){
      if(e.getEntity()!=boss||e.getSource().getEntity()!=p||!(e.getSource().getDirectEntity() instanceof net.minecraft.world.entity.projectile.AbstractArrow a))return;
      var h=impacts.get(a.getUUID());
      if(h==null||h.tick()!=w.getGameTime())return;
      Long prior=hitsTick.put(a.getUUID(),h.tick());
      check(prior==null||prior!=h.tick(),"same arrow twice in same root tick");
      if(credited.add(h.role()))say("SHARED role="+h.role()+" segment="+h.target()+" arrow="+a.getUUID()+" root="+boss.getUUID()+" damage="+e.getAmount());
      bodyHits++;
    }
    @SubscribeEvent public static void death(net.minecraftforge.event.entity.living.LivingDeathEvent e){
      if(e.getEntity()==boss&&e.getSource().getEntity()==p){deathAt=age;say("DEATH boss="+boss.getUUID()+" siblingAlive="+(co!=null&&co.isAlive()));}
    }
    @SubscribeEvent public static void drops(net.minecraftforge.event.entity.living.LivingDropsEvent e){
      if(e.getEntity()!=boss)return;
      for(var ent:e.getDrops()){
        if(ent.getItem().is(item("destroyer_prism")))loot+=ent.getItem().getCount();
        if(ent.getItem().is(item("charged_prism")))charged+=ent.getItem().getCount();
      }
      say("DROPS prisms="+loot+" charged="+charged);
    }
    static void walk(Vec3 d){
      var pos=p.position();var next=pos.add(d.x,0,d.z);
      if(next.distanceToSqr(Vec3.atCenterOf(PAD))>24*24)next=pos.add(Vec3.atCenterOf(PAD).subtract(pos).multiply(1,0,1).normalize().scale(.23));
      p.connection.handleMovePlayer(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.Pos(next.x,next.y,next.z,true));
    }
    static void aim(Vec3 target){var a=target.subtract(p.getEyePosition());p.setYRot((float)Math.toDegrees(Math.atan2(-a.x,a.z)));p.setXRot((float)-Math.toDegrees(Math.atan2(a.y,a.horizontalDistance())));}
    static int count(String s){return p.getInventory().countItem(item(s));}
    static void shot(dev.riftstrata.Destroyer chosen){
      aim(chosen.getBoundingBox().getCenter().add(chosen.getDeltaMovement().scale(.6)));
      if(!p.isUsingItem())p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);
      else if(p.getTicksUsingItem()>=21){p.releaseUsingItem();shots++;}
    }
    @SubscribeEvent public static void drive(TickEvent.ServerTickEvent e){
      if(e.phase!=TickEvent.Phase.END||stage<=0)return;
      try{
        check(++age<6000&&p.isAlive()&&p.getMaxHealth()==20,"bounded live Survival");
        if(stage==1){
          if(age%20!=0||!w.isPositionEntityTicking(PAD)||!w.hasChunksAt(PAD.offset(-27,0,-27),PAD.offset(27,10,27)))return;
          for(var at:BlockPos.betweenClosed(PAD.offset(-26,0,-26),PAD.offset(26,0,26)))w.setBlockAndUpdate(at,Blocks.COBBLESTONE.defaultBlockState());
          w.setBlockAndUpdate(PAD,Blocks.REDSTONE_LAMP.defaultBlockState());w.setBlockAndUpdate(PAD.below(),Blocks.REDSTONE_BLOCK.defaultBlockState());
          p.connection.teleport(PAD.getX()+.5,PAD.getY()+1,PAD.getZ()+.5,0,0);
          for(var en:Map.of(net.minecraft.world.entity.EquipmentSlot.HEAD,Items.DIAMOND_HELMET,
            net.minecraft.world.entity.EquipmentSlot.CHEST,Items.DIAMOND_CHESTPLATE,net.minecraft.world.entity.EquipmentSlot.LEGS,Items.DIAMOND_LEGGINGS,
            net.minecraft.world.entity.EquipmentSlot.FEET,Items.DIAMOND_BOOTS,net.minecraft.world.entity.EquipmentSlot.OFFHAND,Items.SHIELD).entrySet())p.setItemSlot(en.getKey(),new ItemStack(en.getValue()));
          p.getInventory().setItem(0,new ItemStack(item("mechanical_worm"),2));
          var bow=new ItemStack(Items.BOW);bow.enchant(net.minecraft.world.item.enchantment.Enchantments.POWER_ARROWS,3);
          p.getInventory().setItem(1,bow);for(int i=2;i<6;i++)p.getInventory().setItem(i,new ItemStack(Items.ARROW,64));
          p.getInventory().setItem(6,new ItemStack(Items.GOLDEN_APPLE,12));stage=2;return;
        }
        if(stage==2){
          if(!p.onGround())return;
          check(w.hasNeighborSignal(PAD)&&w.canSeeSky(p.blockPosition()),"physical lamp power and sky");
          var item=p.getMainHandItem();check(!p.gameMode.useItem(p,w,item,InteractionHand.MAIN_HAND).consumesAction()&&item.getCount()==2,"native daytime rejection without debit");
          dayRejected=true;w.setDayTime(14000);stage=3;return;
        }
        if(stage==3){
          var item=p.getMainHandItem();check(p.gameMode.useItem(p,w,item,InteractionHand.MAIN_HAND).consumesAction()&&item.getCount()==1,"native night debit");
          var bosses=w.getEntitiesOfClass(dev.riftstrata.Destroyer.class,p.getBoundingBox().inflate(16),x->x.role()==0&&x.isAlive());
          check(bosses.size()==1,"one machine");boss=bosses.get(0);stage=4;p.getInventory().selected=1;
          say("SUMMON "+boss.getUUID()+" night=true dayReject="+dayRejected+" rootHP="+boss.getHealth());return;
        }
        if(stage==4&&boss.isAlive()){
          if(co==null&&bodyHits>=3){
            co=dev.riftstrata.Riftstrata.EATER.get().create(w);
            check(co!=null,"Eater registry");co.moveTo(p.getX()-13,p.getY(),p.getZ(),0,0);
            check(w.addFreshEntity(co),"controlled sibling insertion");
            say("CO_CONTROLLED "+co.getUUID()+" factory_context=not_ritual");
          }
          var mach=w.getEntitiesOfClass(dev.riftstrata.Destroyer.class,p.getBoundingBox().inflate(40),x->x.isAlive());
          for(var x:mach)if(x!=boss){owned.add(x.getUUID());if(x.role()==3)probes=Math.max(probes,(int)mach.stream().filter(m->m.role()==3).count());}
          if(mach.stream().anyMatch(x->x.charging()))beamReady++;
          if(co!=null&&co.isAlive()&&w.getEntitiesOfClass(dev.riftstrata.Eater.class,p.getBoundingBox().inflate(40),x->x.form()==2).size()>=30&&mach.size()>=25)coLive++;
          var delta=boss.position().subtract(p.position()).multiply(1,0,1);var dir=delta.lengthSqr()<.04?new Vec3(1,0,0):delta.normalize();
          walk(delta.lengthSqr()<60?dir.scale(-.24):new Vec3(dir.z,0,-dir.x).scale(.20));
          if(age%100==0)say("TRACE t="+age+" hp="+p.getHealth()+" rootHP="+boss.getHealth()+" shots="+shots+" roles="+credited+" probes="+probes+" overlap="+coLive+" beam="+beamReady);
          if(p.isUsingItem()&&p.getUseItem().is(Items.GOLDEN_APPLE))return;
          if(p.getHealth()<=11&&!p.getInventory().getItem(6).isEmpty()){
            p.stopUsingItem();p.getInventory().selected=6;p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);return;
          }
          p.getInventory().selected=1;
          mach.stream().filter(x->x.role()!=3&&p.hasLineOfSight(x)&&p.distanceToSqr(x)<30*30)
            .min(java.util.Comparator.<dev.riftstrata.Destroyer>comparingInt(x->credited.contains(x.role())?1:0).thenComparingDouble(p::distanceToSqr)).ifPresent(MoonCombatNative::shot);
          return;
        }
        if(stage==4){
          check(deathAt>0&&loot==3&&charged==1&&credited.containsAll(java.util.Set.of(0,1,2))
            &&beamReady>0&&probes>0&&coLive>10,"credited root/shared roles/beam/probe/sibling and expected rewards");
          check(co!=null&&co.isAlive(),"sibling survived machine death");p.stopUsingItem();stage=5;
        }
        if(stage==5){
          check(age-deathAt<440,"normal pickup deadline");
          if(age-deathAt>8){
            check(w.getEntitiesOfClass(dev.riftstrata.Destroyer.class,p.getBoundingBox().inflate(60),x->owned.contains(x.getUUID())&&x.isAlive()).isEmpty(),"owned parts removed");
            siblingClean=co.isAlive();
          }
          if(count("destroyer_prism")==3&&count("charged_prism")==1&&siblingClean){
             stage=-1;say("END PASS bodyHits="+bodyHits+" roles="+credited+" shots="+shots+" beams="+beamReady+" probesMax="+probes+" siblingLiveTicks="+coLive+" actualPickup=3/1 forced="+w.getForcedChunks().size());return;
          }
          var ls=w.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,p.getBoundingBox().inflate(32),x->x.getItem().is(item("destroyer_prism"))||x.getItem().is(item("charged_prism")));
          if(!ls.isEmpty())walk(ls.get(0).position().subtract(p.position()).multiply(1,0,1).normalize().scale(.23));
        }
      }catch(Throwable t){stage=-1;say("END HOLD "+t);t.printStackTrace();}
    }
}
