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



    static ServerLevel w;
    static ServerPlayer p;
    static dev.riftstrata.kingslime.KingSlime boss;
    static BlockPos pad;
    static int stage, age, sinceKill, shots, hits, deaths, rewards;
    static boolean heavy, ordinary; static int moved;
    static net.minecraft.world.item.Item crown, hopper;
    static void require(boolean b,String s){if(!b)throw new IllegalStateException(s);}
    static void say(String s){System.out.println("SLIME11_"+s);}
    @SubscribeEvent public static void command(net.minecraftforge.event.RegisterCommandsEvent e){
      var D=net.minecraft.commands.Commands.class;
      e.getDispatcher().register(net.minecraft.commands.Commands.literal("slime11qa").requires(q->q.hasPermission(4)).executes(c->{
        require(stage==0,"only one execution");
        w=c.getSource().getServer().overworld();w.setDayTime(14000);
        w.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DAYLIGHT).set(false,w.getServer());
        w.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(false,w.getServer());
        say("SETUP unrelated native natural spawns off; Crown/offspring untouched");
        pad=new BlockPos(214,65,-1994);
        p=join(w,new GameProfile(UUID.fromString("11301111-0000-4000-8000-000000000011"),"Slime11QA"),pad.offset(8,1,0));
        p.setGameMode(GameType.SURVIVAL);p.connection.teleport(222.5,70,-1993.5,90,0);stage=1;return 1;
      }));
    }
    static boolean range(){return boss!=null&&boss.isAlive();}
    @SubscribeEvent public static void damage(net.minecraftforge.event.entity.living.LivingDamageEvent e){
      if(range()&&e.getEntity()==boss&&e.getSource().getEntity()==p)hits++;
    }
    @SubscribeEvent public static void death(net.minecraftforge.event.entity.living.LivingDeathEvent e){
      if(e.getEntity()==boss&&e.getSource().getEntity()==p){deaths++;say("DEATH "+boss.getUUID());}
    }
    @SubscribeEvent public static void drops(net.minecraftforge.event.entity.living.LivingDropsEvent e){
      if(e.getEntity()==boss&&e.getSource().getEntity()==p)for(var x:e.getDrops())if(x.getItem().is(hopper))rewards+=x.getItem().getCount();
    }
    static int inventory(Item i){return p.getInventory().countItem(i);}
    static void useCrown(){
      var stack=p.getMainHandItem();
      int before=stack.getCount();
      var click=new BlockHitResult(Vec3.atCenterOf(pad).add(0,.5,0),Direction.UP,pad,false);
      require(p.gameMode.useItemOn(p,w,stack,InteractionHand.MAIN_HAND,click).consumesAction(),"crown interaction failed");
      require(stack.getCount()==before-1,"crown must consume once");
      var found=w.getEntitiesOfClass(dev.riftstrata.kingslime.KingSlime.class,new net.minecraft.world.phys.AABB(pad).inflate(8),x->x.isAlive());
      require(found.size()==1,"one summoned root");
      boss=found.get(0);
      require(boss.getHealth()==140,"starting health");
      say("SUMMON "+boss.getUUID()+" crownBefore="+before+" crownAfter="+stack.getCount());
    }
    static void walk(Vec3 delta){
      Vec3 old=p.position(); Vec3 v=old.add(delta.x,0,delta.z);
      p.connection.handleMovePlayer(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.Pos(v.x,v.y,v.z,true));
      if(old.distanceToSqr(p.position())>0.0001)moved++;
    }
    @SubscribeEvent public static void drive(TickEvent.ServerTickEvent e){
      if(e.phase!=TickEvent.Phase.END||stage<=0)return;
      try {
        require(++age<4000,"tick budget");
        require(p.isAlive()&&p.getMaxHealth()==20,"20HP Survival actor alive");
        if(stage==1){
          if(!w.isPositionEntityTicking(pad)||age%20!=0)return;
          require(dev.riftstrata.WildEncounters.swamp(w,pad.above()),"authentic swamp at requested pad");
          // Tagged arena-only setup, after native biome and actual chunk readiness.
          for(BlockPos at:BlockPos.betweenClosed(pad.offset(-16,0,-16),pad.offset(16,0,16))){
            w.setBlockAndUpdate(at,Blocks.COBBLESTONE.defaultBlockState());
            for(int y=1;y<=4;y++)w.setBlockAndUpdate(at.above(y),Blocks.AIR.defaultBlockState());
            int ax=Math.abs(at.getX()-pad.getX()), az=Math.abs(at.getZ()-pad.getZ());
            if(ax==16||az==16){w.setBlockAndUpdate(at.above(),Blocks.COBBLESTONE.defaultBlockState());w.setBlockAndUpdate(at.above(2),Blocks.COBBLESTONE.defaultBlockState());}
            else if(ax%5==0&&az%5==0&&(ax+az)>0)w.setBlockAndUpdate(at.above(),Blocks.TORCH.defaultBlockState());
          }
          p.connection.teleport(pad.getX()+4.5,pad.getY()+1,pad.getZ()+.5,90,0);
          for(var entry:Map.of(net.minecraft.world.entity.EquipmentSlot.HEAD,Items.IRON_HELMET,
             net.minecraft.world.entity.EquipmentSlot.CHEST,Items.IRON_CHESTPLATE,
             net.minecraft.world.entity.EquipmentSlot.LEGS,Items.IRON_LEGGINGS,
             net.minecraft.world.entity.EquipmentSlot.FEET,Items.IRON_BOOTS,
             net.minecraft.world.entity.EquipmentSlot.OFFHAND,Items.SHIELD).entrySet())
             p.setItemSlot(entry.getKey(),new ItemStack(entry.getValue()));
          crown=dev.riftstrata.kingslime.KingSlimeContent.CROWN.get();hopper=dev.riftstrata.kingslime.KingSlimeContent.HOPPER.get();
          p.getInventory().setItem(0,new ItemStack(crown,2));p.getInventory().setItem(1,new ItemStack(Items.BOW));
          p.getInventory().setItem(2,new ItemStack(Items.ARROW,64));p.getInventory().setItem(4,new ItemStack(Items.GOLDEN_APPLE,4));p.getInventory().selected=0;
          stage=2;return;
        }
        if(stage==2){useCrown();p.getInventory().selected=1;stage=3;return;}
        if(stage==3&&range()){
          heavy|=boss.heavy(); ordinary|=!boss.heavy();
          Vec3 to=boss.position().subtract(p.position());double dist=to.horizontalDistance();
          Vec3 horizontal=dist<.20?new Vec3(-1,0,0):to.multiply(1,0,1).normalize();
          Vec3 delta=horizontal.scale(dist<6?-.23:dist>10?.23:0);
          if(Vec3.atBottomCenterOf(pad).distanceToSqr(p.position().add(delta))>=14*14)
            delta=new Vec3(-horizontal.z,0,horizontal.x).scale(.24);
          walk(delta);
          if(age%100==0)say("TICK "+age+" acceptedMoves="+moved+" player="+p.position()+" hp="+p.getHealth()+" boss="+boss.getHealth()+" shots="+shots+" hits="+hits);
          if(age>260&&moved<5)throw new IllegalStateException("accepted movement too low");
          
          Vec3 aim=boss.getBoundingBox().getCenter().subtract(p.getEyePosition());
          p.setYRot((float)Math.toDegrees(Math.atan2(-aim.x,aim.z)));
          p.setXRot((float)-Math.toDegrees(Math.atan2(aim.y,aim.horizontalDistance())));
          if(p.isUsingItem()&&p.getUseItem().is(Items.GOLDEN_APPLE))return;
          if(p.getHealth()<=10&&!p.getInventory().getItem(4).isEmpty()){
            p.stopUsingItem();p.getInventory().selected=4;
            p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);return;
          }
          if(dist<2.45){
            if(!p.isUsingItem()||p.getUsedItemHand()!=InteractionHand.OFF_HAND){
              p.stopUsingItem();p.gameMode.useItem(p,w,p.getOffhandItem(),InteractionHand.OFF_HAND);
            }
            return;
          }
          if(p.isUsingItem()&&p.getUsedItemHand()==InteractionHand.OFF_HAND)p.stopUsingItem();
          p.getInventory().selected=1;
          if(!p.isUsingItem())p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);
          else if(p.getTicksUsingItem()>=20){p.releaseUsingItem();++shots;}
          return;
        }
        if(stage==3){
          require(deaths==1&&rewards==1&&hits>=2&&heavy&&ordinary,"one earned reward and observed normal/heavy fights");
          p.stopUsingItem();stage=4;sinceKill=age;
          say("COMBAT shots="+shots+" hits="+hits+" hp="+p.getHealth()+" reward="+rewards);
        }
        if(stage==4){
          var loot=w.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,new net.minecraft.world.phys.AABB(pad).inflate(22),x->x.getItem().is(hopper));
          if(inventory(hopper)==0){
            require(age-sinceKill<260,"player pickup deadline; actual loot="+loot.size());
            if(!loot.isEmpty())walk(loot.get(0).position().subtract(p.position()).multiply(1,0,1).normalize().scale(.2));
            return;
          }
          var unique=boss.getUUID();
          if(age-sinceKill<40)return;
          Vec3 to=Vec3.atBottomCenterOf(pad).add(4,1,0).subtract(p.position()).multiply(1,0,1);
          if(to.lengthSqr()>.15){walk(to.normalize().scale(Math.min(.22,to.length())));return;}
          int slot=-1;
          for(int i=0;i<36;i++)if(p.getInventory().getItem(i).is(hopper)){slot=i;break;}
          require(slot>=0&&inventory(hopper)==1,"one authentic item pickup");
          var reward=p.getInventory().getItem(slot);
          p.getInventory().setItem(slot,p.getInventory().getItem(3));p.getInventory().setItem(3,reward);p.getInventory().selected=3;
          require(p.gameMode.useItem(p,w,reward,InteractionHand.MAIN_HAND).consumesAction(),"hopper grounded activate");
          require(reward.getDamageValue()==1&&p.getCooldowns().isOnCooldown(hopper)&&p.getDeltaMovement().y>.70,"actual lift, wear and cooldown");
          p.getInventory().selected=0;useCrown();require(!boss.getUUID().equals(unique),"distinct second challenge");
          stage=-1;say("END PASS first="+unique+" second="+boss.getUUID()+" forced="+w.getForcedChunks().size());
        }
      } catch(Throwable x){stage=-1;say("END HOLD "+x);x.printStackTrace();}
    }
}
