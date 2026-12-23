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





    static ServerLevel w; static ServerPlayer p;static dev.riftstrata.moon.MoonLord boss;
    static final BlockPos PAD=new BlockPos(18,105,18);
    static final BlockPos TABLE=PAD.offset(4,1,0);
    static int stage,age,shots,dead,drops,eyesMask,phaseTime,close;
    static final java.util.Set<Integer> action=new java.util.TreeSet<>();
    static void ck(boolean v,String s){if(!v)throw new IllegalStateException(s);}
    static void say(String x){System.out.println("MOON15_"+x);}
    static Item item(String n){return net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation("riftstrata",n));}
    static int count(Item i){return p.getInventory().countItem(i);}
    @SubscribeEvent public static void command(net.minecraftforge.event.RegisterCommandsEvent e){
      e.getDispatcher().register(net.minecraft.commands.Commands.literal("moon15qa").requires(x->x.hasPermission(4)).executes(c->{
        w=c.getSource().getServer().getLevel(net.minecraft.world.level.Level.END);
        ck(stage==0&&w!=null,"native End");
        w.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(false,w.getServer());
        p=join(w,new GameProfile(UUID.fromString("15151500-0000-4000-8000-000000000015"),"Moon15Stock"),PAD.above(5));p.setGameMode(GameType.SURVIVAL);
        p.teleportTo(w,18.5,110,18.5,0,0);stage=1;return 1;
      }));
    }
    @SubscribeEvent public static void death(net.minecraftforge.event.entity.living.LivingDeathEvent e){
      if(e.getEntity()==boss&&e.getSource().getEntity()==p&&e.getSource().getDirectEntity() instanceof net.minecraft.world.entity.projectile.AbstractArrow){
        dead++;phaseTime=age;
      }
    }
    @SubscribeEvent public static void drops(net.minecraftforge.event.entity.living.LivingDropsEvent e){
      if(e.getEntity()==boss)for(var x:e.getDrops())if(x.getItem().is(item("luminite_shard")))drops+=x.getItem().getCount();
    }
    static void walk(Vec3 d){
      var pos=p.position();var q=pos.add(d.x,0,d.z);
      if(q.distanceToSqr(Vec3.atCenterOf(PAD))>20*20)q=pos.add(Vec3.atCenterOf(PAD).subtract(pos).multiply(1,0,1).normalize().scale(.25));
      p.connection.handleMovePlayer(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.Pos(q.x,q.y,q.z,true));
    }
    static void aim(Vec3 t){
      var a=t.subtract(p.getEyePosition());p.setYRot((float)Math.toDegrees(Math.atan2(-a.x,a.z)));p.setXRot((float)-Math.toDegrees(Math.atan2(a.y,a.horizontalDistance())));
    }
    static void bow(){
      int target=-1;for(int i=0;i<4;i++)if(boss.canHit(i)){target=i;break;}
      if(target<0)return;
      aim(boss.getParts()[target].getBoundingBox().getCenter());
      if(p.isUsingItem()&&p.getTicksUsingItem()>=20){p.releaseUsingItem();shots++;}
    }
    static ItemStack take(Item item,int n){
      for(int i=0;i<36;i++){var s=p.getInventory().getItem(i);if(!s.is(item)||s.getCount()<n)continue;return s.split(n);}
      throw new IllegalStateException("missing crafting ingredient "+item);
    }
    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent t){
      if(t.phase!=TickEvent.Phase.END||stage<=0)return;
      try{
        ck(++age<6000&&p.isAlive()&&p.getMaxHealth()==20,"bounded living 20HP player");
        if(stage==1){
          if(age%20!=0||!w.isPositionEntityTicking(PAD)||!w.hasChunksAt(PAD.offset(-23,0,-23),PAD.offset(23,20,23)))return;
          for(var a:BlockPos.betweenClosed(PAD.offset(-22,0,-22),PAD.offset(22,0,22))){
            w.setBlockAndUpdate(a,Blocks.END_STONE.defaultBlockState());
            if(Math.abs(a.getX()-PAD.getX())==22||Math.abs(a.getZ()-PAD.getZ())==22)w.setBlockAndUpdate(a.above(),Blocks.END_STONE.defaultBlockState());
          }
          w.setBlockAndUpdate(PAD,Blocks.OBSIDIAN.defaultBlockState());for(var side:Direction.Plane.HORIZONTAL)w.setBlockAndUpdate(PAD.relative(side),Blocks.PURPUR_BLOCK.defaultBlockState());
          w.setBlockAndUpdate(TABLE,Blocks.CRAFTING_TABLE.defaultBlockState());
          p.connection.teleport(18.5,106,18.5,0,0);
          for(var en:Map.of(net.minecraft.world.entity.EquipmentSlot.HEAD,Items.DIAMOND_HELMET,
            net.minecraft.world.entity.EquipmentSlot.CHEST,Items.DIAMOND_CHESTPLATE,net.minecraft.world.entity.EquipmentSlot.LEGS,Items.DIAMOND_LEGGINGS,
            net.minecraft.world.entity.EquipmentSlot.FEET,Items.DIAMOND_BOOTS,net.minecraft.world.entity.EquipmentSlot.OFFHAND,Items.SHIELD).entrySet()){var armor=new ItemStack(en.getValue());if(en.getKey()!=net.minecraft.world.entity.EquipmentSlot.OFFHAND)armor.enchant(net.minecraft.world.item.enchantment.Enchantments.ALL_DAMAGE_PROTECTION,4);p.setItemSlot(en.getKey(),armor);};

          p.getInventory().setItem(0,new ItemStack(item("celestial_sigil"),1));
          var bow=new ItemStack(Items.BOW);bow.enchant(net.minecraft.world.item.enchantment.Enchantments.POWER_ARROWS,4);
          p.getInventory().setItem(1,bow);for(int i=2;i<6;i++)p.getInventory().setItem(i,new ItemStack(Items.ARROW,64));
          p.getInventory().setItem(6,new ItemStack(Items.GOLDEN_APPLE,14));
          p.getInventory().setItem(7,new ItemStack(Items.AMETHYST_SHARD,2));p.getInventory().setItem(8,new ItemStack(Items.ENDER_EYE));p.getInventory().setItem(10,new ItemStack(Items.OBSIDIAN));
          stage=2;return;
        }
        if(stage==2){
          if(!p.onGround())return;
          var s=p.getMainHandItem();
          ck(p.gameMode.useItem(p,w,s,InteractionHand.MAIN_HAND).consumesAction()&&s.isEmpty(),"real End altar sigil consumes exactly one");
          var ls=w.getEntitiesOfClass(dev.riftstrata.moon.MoonLord.class,p.getBoundingBox().inflate(16),x->x.isAlive());
          ck(ls.size()==1,"one Moon");boss=ls.get(0);p.getInventory().selected=1;
          stage=3;say("SUMMON "+boss.getUUID()+" ritual=real_End_altar");return;
        }
        if(stage==3&&boss.isAlive()){
          action.add(boss.action());
          if(eyesMask!=boss.broken()){eyesMask=boss.broken();say("BREAK mask="+eyesMask+" tick="+age+" rootHP="+boss.getHealth()+" nativeTrueEyes="+w.getEntitiesOfClass(dev.riftstrata.moon.MoonTrueEye.class,boss.getBoundingBox().inflate(24),x->x.isAlive()).size());}
          var off=boss.position().subtract(p.position()).multiply(1,0,1);
          var dir=off.lengthSqr()<.05?new Vec3(1,0,0):off.normalize();
          walk(off.lengthSqr()<64?dir.scale(-.21):off.lengthSqr()>125?dir.scale(.24):new Vec3(-dir.z,0,dir.x).scale(.23));
          if(age%100==0)say("TRACE "+age+" shots="+shots+" hp="+p.getHealth()+" core="+boss.getHealth()+" eyes="+eyesMask);
          if(p.isUsingItem()&&p.getUseItem().is(Items.GOLDEN_APPLE))return;
          if(p.getHealth()<=12&&!p.getInventory().getItem(6).isEmpty()){
            p.stopUsingItem();p.getInventory().selected=6;p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);return;
          }
          p.getInventory().selected=1;
          if(!p.isUsingItem())p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);
          bow();return;
        }
        if(stage==3){
          ck(dead==1&&drops==4&&eyesMask==7&&shots>=10&&action.contains(6),"real bow, all eye shields and core, exact single drop");
          p.stopUsingItem();stage=4;
        }
        if(stage==4){
          ck(age-phaseTime<470,"native pickup timeout");
          if(count(item("luminite_shard"))==4){
            ck(w.getEntitiesOfClass(dev.riftstrata.moon.MoonTrueEye.class,boss.getBoundingBox().inflate(32),x->x.isAlive()).isEmpty(),"eyes cleaned after true kill");
            say("PICKUP actual_shards=4 HP="+p.getHealth());stage=5;return;
          }
          var rs=w.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,boss.getBoundingBox().inflate(25),x->x.getItem().is(item("luminite_shard")));
          if(!rs.isEmpty())walk(rs.get(0).position().subtract(p.position()).multiply(1,0,1).normalize().scale(.24));return;
        }
        if(stage==5){
          var goal=Vec3.atBottomCenterOf(TABLE).add(0,0,1.8);var vec=goal.subtract(p.position()).multiply(1,0,1);
          if(vec.lengthSqr()>.18){walk(vec.normalize().scale(Math.min(.22,vec.length())));return;}
          p.getInventory().selected=0;
          var h=new BlockHitResult(Vec3.atCenterOf(TABLE),Direction.SOUTH,TABLE,false);
          p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,h);
          ck(p.containerMenu instanceof net.minecraft.world.inventory.CraftingMenu,"native table opened");
          var m=p.containerMenu;var shard=item("luminite_shard");var ward=item("lunar_ward");
          var in=new ItemStack[]{take(Items.AMETHYST_SHARD,2).split(1),take(shard,1),new ItemStack(Items.AMETHYST_SHARD),take(shard,1),take(Items.ENDER_EYE,1),take(shard,1),ItemStack.EMPTY,take(Items.OBSIDIAN,1),ItemStack.EMPTY};
          for(int i=0;i<9;i++)m.getSlot(i+1).set(in[i]);
          ck(m.getSlot(0).getItem().is(ward),"native recipe output with earned shards");
          m.clicked(0,0,net.minecraft.world.inventory.ClickType.PICKUP,p);
          var earned=m.getCarried();ck(earned.is(ward)&&count(shard)==1,"native clicked result spent 3 actual shards");
          m.setCarried(ItemStack.EMPTY);p.closeContainer();p.setItemInHand(InteractionHand.MAIN_HAND,earned);
          float mp=dev.riftstrata.progression.PlayerProgression.getMana(p);
          ck(p.gameMode.useItem(p,w,earned,InteractionHand.MAIN_HAND).consumesAction(),"crafted Ward native activation");
          float delta=mp-dev.riftstrata.progression.PlayerProgression.getMana(p);
          ck(Math.abs(delta-12)<.1&&earned.getDamageValue()==1&&p.getCooldowns().isOnCooldown(ward)
              &&p.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE),"actual 12mana, wear, cooldown and resistance");
          stage=-1;say("END PASS causalNativeBowShots="+shots+" originalFour=4 leftover=1 craftedWardMana="+delta+" forced="+w.getForcedChunks().size());
        }
      }catch(Throwable t2){stage=-1;say("END HOLD "+t2);t2.printStackTrace();}
    }
}
