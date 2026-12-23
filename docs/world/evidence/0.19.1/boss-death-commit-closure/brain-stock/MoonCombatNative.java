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




    static ServerLevel w; static ServerPlayer p; static dev.riftstrata.brain.CthulhuBrain brain;
    static final BlockPos ORIGIN=new BlockPos(-527,-30,33);
    static int stage,ticks,shots,guardLoot,brainDrops,bodyDamage,openingAt=-1,phase=-1,phaseTime,deadAt,potions;
    static int heldTicks; static float startHP; static boolean shieldProof, sawEcho, sawLanding, sawRecall, liveFocus;
    static Vec3 priorBrain; static final java.util.Set<UUID> guards=new java.util.HashSet<>(), killed=new java.util.HashSet<>();
    static final java.util.Set<Integer> phases=new java.util.HashSet<>();
    static Item item(String id){return net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation("riftstrata",id));}
    static void say(String x){System.out.println("BRAIN12_"+x);}
    static void check(boolean b,String x){if(!b)throw new IllegalStateException(x);}
    @SubscribeEvent public static void command(net.minecraftforge.event.RegisterCommandsEvent e){
      e.getDispatcher().register(net.minecraft.commands.Commands.literal("brain12qa").requires(q->q.hasPermission(4)).executes(c->{
        check(stage==0,"only one execution");w=c.getSource().getServer().overworld();
        w.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(false,w.getServer());
        w.getServer().setDifficulty(net.minecraft.world.Difficulty.HARD,true);
        p=join(w,new GameProfile(UUID.fromString("12121200-0000-4000-8000-000000000011"),"Brain12QA"),ORIGIN);
        p.setGameMode(GameType.SURVIVAL); p.connection.teleport(ORIGIN.getX()+.5,ORIGIN.getY()+2,ORIGIN.getZ()+.5,0,0); stage=1;
        return 1;
      }));
    }
    static boolean guard(net.minecraft.world.entity.Entity e){return e instanceof dev.riftstrata.brain.BrainGuard && e.level()==w;}
    @SubscribeEvent public static void joined(net.minecraftforge.event.entity.EntityJoinLevelEvent e){if(stage>=2&&guard(e.getEntity()))guards.add(e.getEntity().getUUID());}
    @SubscribeEvent public static void death(net.minecraftforge.event.entity.living.LivingDeathEvent e){
      if(brain==null||e.getSource().getEntity()!=p)return;
      if(guard(e.getEntity()))killed.add(e.getEntity().getUUID());
      if(e.getEntity()==brain){deadAt=ticks;say("DEATH actual root "+brain.getUUID()+" guards="+killed.size());}
    }
    @SubscribeEvent public static void drops(net.minecraftforge.event.entity.living.LivingDropsEvent e){
      if(guard(e.getEntity()))guardLoot+=e.getDrops().size();
      if(e.getEntity()==brain)for(var x:e.getDrops())if(x.getItem().is(item("neural_tissue")))brainDrops+=x.getItem().getCount();
    }
    @SubscribeEvent public static void hit(net.minecraftforge.event.entity.living.LivingDamageEvent e){
      if(e.getEntity()==brain&&e.getSource().getEntity()==p)bodyDamage++;
    }
    static void walk(Vec3 wish){
      Vec3 c=Vec3.atBottomCenterOf(ORIGIN), now=p.position();
      if(now.add(wish).distanceToSqr(c)>13*13) wish=c.subtract(now).multiply(1,0,1).normalize().scale(.22);
      var v=now.add(wish.x,0,wish.z);
      p.connection.handleMovePlayer(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.Pos(v.x,v.y,v.z,true));
    }
    static void aim(Vec3 target){
      Vec3 a=target.subtract(p.getEyePosition());
      p.setYRot((float)Math.toDegrees(Math.atan2(-a.x,a.z)));p.setXRot((float)-Math.toDegrees(Math.atan2(a.y,a.horizontalDistance())));
    }
    static void fire(Vec3 target){
      aim(target);
      if(!p.isUsingItem())p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);
      else if(p.getTicksUsingItem()>=20){p.releaseUsingItem();shots++;}
    }
    @SubscribeEvent public static void drive(TickEvent.ServerTickEvent e){
      if(e.phase!=TickEvent.Phase.END||stage<=0)return;
      try {
        check(++ticks<5500,"bounded test");
        check(p.isAlive()&&p.getMaxHealth()==20,"20HP Survival remained alive");
        if(stage==1){
          if(ticks%20!=0||!w.isPositionEntityTicking(ORIGIN)||!w.hasChunksAt(ORIGIN.offset(-17,-2,-17),ORIGIN.offset(17,10,17)))return;
          check(w.getBiome(ORIGIN).is(new net.minecraft.resources.ResourceLocation("riftstrata:crimson")),"authentic Crimson position");
          for(BlockPos at:BlockPos.betweenClosed(ORIGIN.offset(-15,0,-15),ORIGIN.offset(15,0,15))){
            w.setBlockAndUpdate(at.below(),Blocks.COBBLESTONE.defaultBlockState());
            for(int y=0;y<8;y++)w.setBlockAndUpdate(at.above(y),Blocks.AIR.defaultBlockState());
            w.setBlockAndUpdate(at.above(8),Blocks.COBBLESTONE.defaultBlockState());
            if(Math.abs(at.getX()-ORIGIN.getX())==15||Math.abs(at.getZ()-ORIGIN.getZ())==15)
              for(int y=0;y<8;y++)w.setBlockAndUpdate(at.above(y),Blocks.COBBLESTONE.defaultBlockState());
          }
          p.connection.teleport(ORIGIN.getX()+.5,ORIGIN.getY(),ORIGIN.getZ()+.5,0,0);
          for(var en:Map.of(net.minecraft.world.entity.EquipmentSlot.HEAD,Items.IRON_HELMET,
               net.minecraft.world.entity.EquipmentSlot.CHEST,Items.IRON_CHESTPLATE,net.minecraft.world.entity.EquipmentSlot.LEGS,Items.IRON_LEGGINGS,
               net.minecraft.world.entity.EquipmentSlot.FEET,Items.IRON_BOOTS,net.minecraft.world.entity.EquipmentSlot.OFFHAND,Items.SHIELD).entrySet())
               p.setItemSlot(en.getKey(),new ItemStack(en.getValue()));
          p.getInventory().setItem(0,new ItemStack(item("bloody_spine"),2));p.getInventory().setItem(1,new ItemStack(Items.BOW));
          for(int i=2;i<6;i++)p.getInventory().setItem(i,new ItemStack(Items.ARROW,64));
          p.getInventory().setItem(6,new ItemStack(Items.GOLDEN_APPLE,8));
          stage=2;return;
        }
        if(stage==2){
          check(!w.canSeeSky(p.blockPosition())&&w.getFluidState(p.blockPosition()).isEmpty()&&p.getY()<=35,"production underground dry location");
          var stack=p.getMainHandItem();
          check(p.gameMode.useItem(p,w,stack,InteractionHand.MAIN_HAND).consumesAction()&&stack.getCount()==1,"native Spine consumed once");
          var all=w.getEntitiesOfClass(dev.riftstrata.brain.CthulhuBrain.class,p.getBoundingBox().inflate(10),x->x.isAlive());
          check(all.size()==1,"exactly one real brain");brain=all.get(0);startHP=brain.getHealth();p.getInventory().selected=1;
          say("SUMMON "+brain.getUUID()+" hp="+startHP+" Hard=true setup=crimson_enclosed_floor,world_natural_spawns_off");
          stage=3;return;
        }
        if(stage==3&&brain.isAlive()){
          var a=brain.action();phases.add(a);if(a!=phase){phase=a;phaseTime=ticks;say("PHASE "+a+" at="+ticks+" guards="+guards.size()+"/"+killed.size()+" brainHP="+brain.getHealth());}
          var center=brain.getBoundingBox().getCenter(); Vec3 offset=brain.position().subtract(p.position()).multiply(1,0,1);
          Vec3 dir=offset.lengthSqr()<.05?new Vec3(1,0,0):offset.normalize();
          double d=offset.horizontalDistance();
          var step=d<5?dir.scale(-.26):d>9?dir.scale(.23):new Vec3(dir.z,0,-dir.x).scale(.21);
          if(a==3||a==4)step=new Vec3(dir.z,0,-dir.x).scale(.27);
          walk(step);
          if(ticks%100==0)say("TRACE tick="+ticks+" pos="+p.position()+" hp="+p.getHealth()+" shots="+shots+" guards="+guards.size()+"/"+killed.size()+" bodyHits="+bodyDamage);
          if(p.isUsingItem()&&p.getUseItem().is(Items.GOLDEN_APPLE))return;
          if(p.getHealth()<11&&!p.getInventory().getItem(6).isEmpty()){
             p.stopUsingItem();p.getInventory().selected=6;p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);return;
          }
          p.getInventory().selected=1;
          if(a==0){
             if(shots<2){fire(center);return;}
             if(!shieldProof&&guards.size()==20){check(bodyDamage==0&&brain.getHealth()==startHP,"phase1 body protected");shieldProof=true;}
             var list=w.getEntitiesOfClass(dev.riftstrata.brain.BrainGuard.class,p.getBoundingBox().inflate(24),x->x.isAlive()&&guards.contains(x.getUUID())&&p.hasLineOfSight(x));
             list.sort(java.util.Comparator.comparingDouble(p::distanceToSqr));
             if(!list.isEmpty())fire(list.get(0).getBoundingBox().getCenter());return;
          }
          check(killed.size()==20,"all actual guard kills before core phase");
          if(a==1){p.stopUsingItem();return;}
          if(a==3&&!sawEcho){
             var vec=new Vec3(brain.echoX(),0,brain.echoZ());
             if(vec.lengthSqr()>=2){
               int empty=0;
               for(int i=1;i<=3;i++){
                 Vec3 fake=vec.add(vec.scale(-1).yRot(i*(float)(Math.PI/2)));
                 var box=brain.getBoundingBox().move(fake);
                 if(w.noCollision(brain,box)&&!brain.getBoundingBox().intersects(box)&&w.getEntities(brain,box,x->x instanceof dev.riftstrata.brain.CthulhuBrain || x instanceof dev.riftstrata.brain.BrainGuard).isEmpty())empty++;
               }
               if(empty>0){sawEcho=true;say("ECHO_SERVER_ONLY real="+brain.getUUID()+" legalDecoyBoxesWithoutBossOrGuard="+empty);}
             }
          }
          if(a==4&&priorBrain!=null&&brain.position().distanceToSqr(priorBrain)>4)sawLanding=true;
          priorBrain=brain.position();
          if(!phases.contains(5))return;
          if(a==4&&p.distanceToSqr(brain)<10){
            aim(center);
            if(!p.isUsingItem()||p.getUsedItemHand()!=InteractionHand.OFF_HAND){p.stopUsingItem();p.gameMode.useItem(p,w,p.getOffhandItem(),InteractionHand.OFF_HAND);}return;
          }
          if(p.isUsingItem()&&p.getUsedItemHand()==InteractionHand.OFF_HAND)p.stopUsingItem();
          fire(center);return;
        }
        if(stage==3){
          check(deadAt>0&&shieldProof&&guards.size()==20&&killed.size()==20&&guardLoot==0&&bodyDamage>0&&phases.containsAll(java.util.Set.of(0,1,2,3,4,5))&&sawEcho&&sawLanding,"real shield/guards/windup/teleport/recovery/decoy/root proof");
          check(brainDrops==3,"three neural tissue exact");p.stopUsingItem();stage=4;
        }
        if(stage==4){
          check(ticks-deadAt<400,"pickup bounded");
          var tissue=item("neural_tissue");
          if(p.getInventory().countItem(tissue)==3){stage=-1;say("END PASS matter=3 (actual pickup) guards="+killed.size()+" phases="+phases+" shots="+shots+" bodyDamageEvents="+bodyDamage+" hp="+p.getHealth()+" forced="+w.getForcedChunks().size());return;}
          var near=w.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,p.getBoundingBox().inflate(30),x->x.getItem().is(tissue));
          if(!near.isEmpty())walk(near.get(0).position().subtract(p.position()).multiply(1,0,1).normalize().scale(.25));
        }
      }catch(Throwable x){stage=-1;say("END HOLD "+x);x.printStackTrace();}
    }
}
