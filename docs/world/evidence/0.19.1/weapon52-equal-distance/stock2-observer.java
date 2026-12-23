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
                if(message instanceof net.minecraft.network.protocol.game.ClientboundCooldownPacket cd&&local.player()==p
                   &&phase==3&&equipped!=null&&cd.getItem()==equipped.getItem()&&cd.getDuration()>0)nativeCooldown=cd.getDuration();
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
    static final BlockPos P=new BlockPos(17,144,17);
    record Cell(String name,Item item,int type,boolean group,boolean burst,double distance,boolean bonus){}
    static final java.util.List<Cell> work=new java.util.ArrayList<>();
    static final java.util.List<net.minecraft.world.entity.monster.Zombie> targets=new java.util.ArrayList<>();
    static int phase,age,since,index,attempts,accepts,wear,attacks,events,nativeCooldown;
    static ServerPlayer shieldPlayer;static ItemStack shield;static int shieldCase;static boolean offered,launched;
    static final java.util.Map<String,Float> noShieldLoss=new java.util.HashMap<>();
    static float mpStart,mpSpent;static ItemStack equipped;static Cell c;
    static long lastUse=-1000, earliestPositive=Long.MAX_VALUE;
    static void ck(boolean b,String s){if(!b)throw new IllegalStateException(s);}
    static void say(String s){System.out.println("WEAPON52_"+s);}
    static Item item(String n){return net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation("riftstrata",n));}
    static float mana(){return dev.riftstrata.progression.PlayerProgression.getMana(p);}
    static void addCells(){
      Item[] list={item("prism_lance"),item("starlight_staff"),item("rimeblade"),item("rimeblade"),Items.BOW,Items.CROSSBOW,Items.DIAMOND_SWORD};
      String[] names={"prism","star","rime","rime_sneak","bow","crossbow","diamond"};
      for(int j=0;j<list.length;j++){
        var i=list[j];int t=j;if(j==3)t=3;
        for(boolean group:new boolean[]{false,true})
          for(boolean sustained:new boolean[]{false,true})
            work.add(new Cell(names[j],i,t,group,sustained,5,j==3));
      }
      work.add(new Cell("rime_sneak_base20_control",item("rimeblade"),3,false,false,5,false));
      work.add(new Cell("legal_melee_diamond",Items.DIAMOND_SWORD,6,false,false,2.5,false));
      work.add(new Cell("diamond_sharpness_3",Items.DIAMOND_SWORD,6,false,false,2.5,true));
      work.add(new Cell("bow_power_3",Items.BOW,4,false,false,5,true));
      work.add(new Cell("bow_plain_recheck",Items.BOW,4,false,false,5,false));
    }
    @SubscribeEvent public static void commands(net.minecraftforge.event.RegisterCommandsEvent e){
      e.getDispatcher().register(net.minecraft.commands.Commands.literal("weapon52qa").requires(q->q.hasPermission(4)).executes(x->{
        w=x.getSource().getServer().overworld();ck(phase==0,"single activation");
        w.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(false,w.getServer());
        p=join(w,new GameProfile(UUID.fromString("52525200-0000-4000-8000-000000000052"),"Weapon52Stock"),P.above(4));
        p.setGameMode(GameType.SURVIVAL);p.connection.teleport(P.getX()+.5,P.getY()+4,P.getZ()+.5,0,0);phase=1;return 1;
      }));
    }
    @SubscribeEvent public static void damage(net.minecraftforge.event.entity.living.LivingDamageEvent e){
      if(phase==3&&e.getSource().getEntity()==p&&targets.contains(e.getEntity()))events++;
    }
    static boolean spawn(){
      var base=p.position();
      for(var xyz:(c.group?new double[][]{{0,0},{-.83,.70},{.83,.70},{0,1.32}}:new double[][]{{0,0}})){
        var z=net.minecraft.world.entity.EntityType.ZOMBIE.create(w);if(z==null)return false;
        z.setNoAi(true);z.setBaby(false);
        // Consistent measurement fixture: larger native health reservoir avoids censoring sustained output.
        // No armor changes beyond clearing standard equipment, no damage/cooldown or invulnerability overrides.
        z.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200);
        z.setHealth(200);
        z.moveTo(base.x+xyz[0],base.y,base.z+c.distance+xyz[1],180,0);
        if(!w.addFreshEntity(z))return false;
        targets.add(z);
      }return true;
    }
    static void aim(){
      var at=targets.get(0).getBoundingBox().getCenter();
      if(c.type==2||c.type==3) at=at.subtract(0,0,0).add(0,.5,0);
      var a=at.subtract(p.getEyePosition());
      p.setYRot((float)Math.toDegrees(Math.atan2(-a.x,a.z)));p.setXRot((float)-Math.toDegrees(Math.atan2(a.y,a.horizontalDistance())));
    }
    static void right(){
      float before=mana();boolean cooled=p.getCooldowns().isOnCooldown(equipped.getItem());
      var d=equipped.getDamageValue();var rs=p.gameMode.useItem(p,w,equipped,InteractionHand.MAIN_HAND);
      attempts++;float delta=before-mana();mpSpent+=Math.max(0,delta);
      int paid=equipped.getDamageValue()-d;
      if(paid>0||p.getCooldowns().isOnCooldown(equipped.getItem())&&!cooled){
        accepts++;if(lastUse>=0)earliestPositive=Math.min(earliestPositive,age-lastUse);lastUse=age;
      }
      if(c.type<=3&&(!rs.consumesAction()||cooled))
        ck(paid==0&&delta<.001,"rejected/cooldown must not debit or wear "+c.name);
    }
    static void work(){
      aim();
      int n=age-since;
      if(c.type<=3){
        if(c.burst?n%5==0:(n==1||n==2))right();
        return;
      }
      if(c.type==6){
        if((c.burst&&n%13==1)||(!c.burst&&n==1)){
          // Forge vanilla interact-packet handling enforces reach, unlike direct Player.attack at 5m.
          var target=targets.get(0);
          boolean withinNominal=p.canReach(target,0);
          if(withinNominal){p.connection.handleInteract(net.minecraft.network.protocol.game.ServerboundInteractPacket.createAttackPacket(target,false));attacks++;}
          else if(!c.burst||n==1)say("MELEE_NOMINAL name="+c.name+" measuredCenterDist="+p.distanceTo(target)+" nativeReach="+p.getEntityReach()+" packetNotSent=true");
        }return;
      }
      if(!c.burst&&attacks>0)return;
      if(c.type==5&&net.minecraft.world.item.CrossbowItem.isCharged(equipped)){right();attacks++;return;}
      if(!p.isUsingItem()){right();return;}
      if(p.getTicksUsingItem()>=(c.type==4?20:25)){
        p.releaseUsingItem();if(c.type==4)attacks++;
      }
    }
    static void stopCell(){
      var losses=targets.stream().map(z->200-z.getHealth()).toList();var hit=losses.stream().filter(v->v>0).count();
      say("CASE name="+c.name+" distance="+c.distance+" layout="+(c.group?"four":"one")+" window="+(c.burst?240:65)
          +" hpLoss="+losses+" affected="+hit+" manaStart="+mpStart+" consumed="+mpSpent+" end="+mana()
          +" wear="+equipped.getDamageValue()+" attempts="+attempts+" acceptedPaidOrCooldown="+accepts+" nativePhysicalActions="+attacks
          +" nativeCooldown="+nativeCooldown+" measuredRecast="+(earliestPositive==Long.MAX_VALUE?"n/a":earliestPositive)+" nativeDamageEvents="+events);
      if(c.type==6&&c.distance==5)ck(hit==0,"5m vanilla melee should be out of stock reach");
      if(c.name.endsWith("base20_control"))ck(hit==0&&mpSpent==0&&equipped.getDamageValue()==0,"starting 20MP legitimately refuses empowered rime cast");
      if(c.type==6&&c.distance==2.5)ck(hit==1,"2.5m legal vanilla melee should deal damage");
      for(var z:targets)z.discard();targets.clear();
      p.stopUsingItem();p.setShiftKeyDown(false);index++;phase=2;since=age;
    }
    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent t){
      if(t.phase!=TickEvent.Phase.END||phase<=0)return;
      try{
        ck(++age<30000&&p.isAlive()&&p.getMaxHealth()==20,"bounded consistent actor");
        if(phase==1){
          if(age%20!=0||!w.isPositionEntityTicking(P))return;
          for(var pos:BlockPos.betweenClosed(P.offset(-4,0,-4),P.offset(4,0,12))){
            w.setBlockAndUpdate(pos,Blocks.COBBLESTONE.defaultBlockState());
            w.setBlockAndUpdate(pos.above(5),Blocks.COBBLESTONE.defaultBlockState());
          }
          p.connection.teleport(P.getX()+.5,P.getY()+1,P.getZ()+.5,0,0);addCells();index=Integer.getInteger("riftstrata.weapon52.start",0);ck(index>=0&&index<work.size(),"bounded resume index");phase=2;since=age;return;
        }
        if(phase==2){
          if(index>=work.size()){
            p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST,ItemStack.EMPTY);
            var pos=P.offset(0,1,5);
            shieldPlayer=join(w,new GameProfile(UUID.fromString("52525200-0000-4000-8000-000000000053"),"Weapon52Shield"),pos);
            shieldPlayer.setGameMode(GameType.SURVIVAL);
            phase=4;since=age;return;
          }
          if(age-since<20||!p.onGround())return;
          var next=work.get(index);
          if(c!=next){
          c=next;equipped=new ItemStack(c.item);
          if(c.bonus&&c.type==3){
            var armor=new ItemStack(Items.LEATHER_CHESTPLATE);
            var enchant=net.minecraftforge.registries.ForgeRegistries.ENCHANTMENTS.getValue(new net.minecraft.resources.ResourceLocation("riftstrata","mana_capacity"));
            ck(enchant!=null,"capacity enchant registry");
            armor.enchant(enchant,2);p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST,armor);
            ck(dev.riftstrata.progression.PlayerProgression.getMaxMana(p)>=35,"empowered native legal mana");
          }else p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST,ItemStack.EMPTY);
          if(c.bonus&&c.type==4)equipped.enchant(net.minecraft.world.item.enchantment.Enchantments.POWER_ARROWS,3);
          if(c.bonus&&c.type==6)equipped.enchant(net.minecraft.world.item.enchantment.Enchantments.SHARPNESS,3);
          p.getInventory().setItem(0,equipped);p.getInventory().setItem(1,new ItemStack(Items.ARROW,64));p.getInventory().selected=0;since=age;
          return;
          }
          // Let native stationary regeneration recover the same declared start in each trial.
          // No observer mana writes, and native recharge remains active during each window.
          if(mana()+.001<dev.riftstrata.progression.PlayerProgression.getMaxMana(p))return;
          if(p.getCooldowns().isOnCooldown(c.item))return;
          if(c.type==6&&p.getAttackStrengthScale(0)<1)return;
          p.setShiftKeyDown(c.type==3);ck(spawn(),"native identical target insert");
          attempts=accepts=attacks=events=nativeCooldown=0;mpSpent=0;mpStart=mana();lastUse=-1000;earliestPositive=Long.MAX_VALUE;
          phase=3;since=age;return;
        }
        if(phase==4){
          if(age-since<40||mana()<19.999)return;
          if(shieldCase>=6){phase=-1;say("END PASS zombieCases="+work.size()+" pvpShieldCases=6 prismRimeShield=NOT_RUN_not_legal_vanilla_Enemy");return;}
          // Independent PvP control: a real player may legally intercept vanilla arrows and starlight, but isn't Enemy.
          var pos=P.offset(0,1,5);
          shieldPlayer.connection.teleport(pos.getX()+.5,pos.getY(),pos.getZ()+.5,shieldCase%3==2?0:180,0);
          shieldPlayer.setHealth(20);
          shieldPlayer.stopUsingItem();
          shield=new ItemStack(Items.SHIELD);shieldPlayer.setItemInHand(InteractionHand.OFF_HAND,shield);
          equipped=new ItemStack(shieldCase<3?Items.BOW:item("starlight_staff"));p.getInventory().selected=0;
          p.getInventory().setItem(0,equipped);p.getInventory().setItem(1,new ItemStack(Items.ARROW,12));p.setShiftKeyDown(false);p.stopUsingItem();
          offered=false;launched=false;phase=5;since=age;return;
        }
        if(phase==5){
          int n=age-since;
          if(n==15&&shieldCase%3!=0)shieldPlayer.gameMode.useItem(shieldPlayer,w,shield,InteractionHand.OFF_HAND);
          if(n<25)return;
          if(!offered){
            ck(shieldCase%3==0?!shieldPlayer.isBlocking():shieldPlayer.isBlocking(),"real shield stance");
            Vec3 a=shieldPlayer.getBoundingBox().getCenter().subtract(p.getEyePosition());
            p.setYRot((float)Math.toDegrees(Math.atan2(-a.x,a.z)));p.setXRot((float)-Math.toDegrees(Math.atan2(a.y,a.horizontalDistance())));
            var out=p.gameMode.useItem(p,w,equipped,InteractionHand.MAIN_HAND);ck(out.consumesAction(),"native PvP weapon use");
            offered=true;if(shieldCase>=3)launched=true;
          }
          if(shieldCase<3&&!launched&&p.getTicksUsingItem()>=20){p.releaseUsingItem();launched=true;}
          if(n>=65){
            float lost=20-shieldPlayer.getHealth();String name=shieldCase<3?"bow":"star";
            if(shieldCase%3==0){noShieldLoss.put(name,lost);ck(lost>0,"unshielded PvP true damage "+name);}
            if(shieldCase%3==1)ck(lost==0&&shield.getDamageValue()>0,"physical front shield cancels damage "+name);
            if(shieldCase%3==2)ck(lost>0&&shield.getDamageValue()==0,"rear cannot use same front shield to block "+name);
            say("SHIELD weapon="+name+" mode="+shieldCase%3+" playerHpLoss="+lost+" shieldWear="+shield.getDamageValue()+" normalBaseline="+noShieldLoss.get(name));
            shieldPlayer.stopUsingItem();shieldCase++;phase=4;since=age;
          }
          return;
        }
        if(phase==3){
          int limit=c.burst?240:65;
          if(age-since<=limit)work();
          else if(age-since>=limit+15)stopCell();
        }
      }catch(Throwable x){phase=-1;say("END HOLD "+x);x.printStackTrace();}
    }
}
