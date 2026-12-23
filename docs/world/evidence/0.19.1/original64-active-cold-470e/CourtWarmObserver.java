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





 static final BlockPos DAIS=new BlockPos(367,84,464);
 static final Vec3 CENTER=Vec3.atBottomCenterOf(DAIS.above()), START=CENTER.add(-1.8,0,.75);
 static final java.lang.reflect.Field F,A;
 static {try{
   F=dev.riftstrata.boss.courtlord.CourtLord.class.getDeclaredField("PHASE");F.setAccessible(true);
   A=dev.riftstrata.boss.courtlord.CourtLord.class.getDeclaredField("age");A.setAccessible(true);
 }catch(Exception e){throw new RuntimeException(e);}}
 static ServerLevel w;static ServerPlayer p;static dev.riftstrata.boss.courtlord.CourtLord boss;
 static int stage,age,since,hits,chargedGuard,shields,emerald,iron,deaths,physical, finaleSamples;
 static float weakGuard=Float.NaN,opportunity=Float.NaN;
 static final java.util.Set<UUID> rewards=new java.util.HashSet<>();
 static final java.util.Set<Integer> phases=new java.util.TreeSet<>();
 static void check(boolean b,String why){if(!b)throw new IllegalStateException(why);}
 static void say(String s){System.out.println("COURT64_"+s);}
 static int move()throws Exception{return boss.getEntityData().get((net.minecraft.network.syncher.EntityDataAccessor<Integer>)F.get(null));}
 static void go(int n){stage=n;since=age;}
 @SubscribeEvent public static void cmd(net.minecraftforge.event.RegisterCommandsEvent e){
  e.getDispatcher().register(net.minecraft.commands.Commands.literal("court64qa").requires(x->x.hasPermission(4)).executes(c->{
    var r=net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,new net.minecraft.resources.ResourceLocation("riftstrata:far_rift"));
    w=c.getSource().getServer().getLevel(r);
    check(w!=null&&w.getSeed()==2029&&w.getForcedChunks().isEmpty()&&stage==0,"exact native Far Rift 2029");
    w.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(false,w.getServer());
    p=join(w,new GameProfile(UUID.fromString("64646400-0000-4000-8000-000000000064"),"Court64Stock"),DAIS.above());
    p.setGameMode(GameType.SURVIVAL);p.teleportTo(w,START.x,START.y,START.z,0,0);go(1);return 1;
  }));
 }
 @SubscribeEvent public static void hurt(net.minecraftforge.event.entity.living.LivingDamageEvent e){
  if(e.getEntity()!=boss||e.getSource().getEntity()!=p)return;
  hits++;
  try{int state=move();if(state==0&&Float.isNaN(weakGuard))weakGuard=e.getAmount();if(state==3&&Float.isNaN(opportunity))opportunity=e.getAmount();}
  catch(Exception x){throw new IllegalStateException(x);}
 }
 @SubscribeEvent public static void shield(net.minecraftforge.event.entity.living.ShieldBlockEvent e){
  if(e.getEntity()==p&&e.getDamageSource().getEntity()==boss)shields++;
 }
 @SubscribeEvent public static void death(net.minecraftforge.event.entity.living.LivingDeathEvent e){
  if(e.getEntity()==boss&&e.getSource().getEntity()==p)deaths++;
 }
 @SubscribeEvent public static void drops(net.minecraftforge.event.entity.living.LivingDropsEvent e){
  if(e.getEntity()!=boss)return;
  for(var x:e.getDrops()){
   if(x.getItem().is(Items.EMERALD)){emerald+=x.getItem().getCount();rewards.add(x.getUUID());}
   if(x.getItem().is(Items.IRON_INGOT)){iron+=x.getItem().getCount();rewards.add(x.getUUID());}
  }
  say("DROPS emerald="+emerald+" iron="+iron+" ids="+rewards);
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
   check(++age<4000&&p.isAlive()&&p.getMaxHealth()==20&&p.level()==w,"bounded same noncreative Survival");
   check(w.getForcedChunks().isEmpty(),"no forced");
   if(stage==1){
    if(age-since<24||!w.isPositionEntityTicking(DAIS))return;
    check(authentic(),"retained native canonical palace Start and transformed source floor");
    for(var en:Map.of(net.minecraft.world.entity.EquipmentSlot.HEAD,Items.DIAMOND_HELMET,
       net.minecraft.world.entity.EquipmentSlot.CHEST,Items.DIAMOND_CHESTPLATE, net.minecraft.world.entity.EquipmentSlot.LEGS,Items.DIAMOND_LEGGINGS,
       net.minecraft.world.entity.EquipmentSlot.FEET,Items.DIAMOND_BOOTS,net.minecraft.world.entity.EquipmentSlot.OFFHAND,Items.SHIELD).entrySet()){
       var gear=new ItemStack(en.getValue());if(en.getKey()!=net.minecraft.world.entity.EquipmentSlot.OFFHAND)gear.enchant(net.minecraft.world.item.enchantment.Enchantments.ALL_DAMAGE_PROTECTION,3);
       p.setItemSlot(en.getKey(),gear);
    }
    p.getInventory().setItem(0,new ItemStack(Items.AMETHYST_SHARD,2));p.getInventory().selected=0;
    var sword=new ItemStack(Items.DIAMOND_SWORD);sword.enchant(net.minecraft.world.item.enchantment.Enchantments.SHARPNESS,3);
    p.getInventory().setItem(1,sword);p.getInventory().setItem(2,new ItemStack(Items.GOLDEN_APPLE,10));p.setShiftKeyDown(true);
    var result=p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,
      new BlockHitResult(Vec3.atCenterOf(DAIS).add(0,.5,0),Direction.UP,DAIS,false));
    check(result.consumesAction()&&p.getMainHandItem().getCount()==2&&p.level()==w,"native canonical crouch ritual, no shard debit or unintended return");
    p.setShiftKeyDown(false);p.getInventory().selected=1;go(2);return;
   }
   if(stage==2){
    var list=w.getEntitiesOfClass(dev.riftstrata.boss.courtlord.CourtLord.class,p.getBoundingBox().inflate(8),x->x.isAlive());
    if(list.isEmpty()){check(age-since<220,"native scheduled one boss");return;}
    check(list.size()==1,"one boss");boss=list.get(0);
    var tag=boss.saveWithoutId(new CompoundTag());check(tag.getBoolean("CourtManaged")&&tag.getLong("CourtHome")==DAIS.above().asLong(),"real scheduled natural palace owner");
    say("SUMMON "+boss.getUUID()+" phaseAfter="+(age-since)+" unchangedShards="+p.getInventory().countItem(Items.AMETHYST_SHARD));go(3);return;
   }
   if(stage==3&&boss.isAlive()){
    int m=move(),clock=A.getInt(boss);phases.add(m);if(m==5)finaleSamples++;
    if(m==1&&clock>=3&&clock<10){stage=-1;say("END PASS armed natural Court FEINT uuid="+boss.getUUID()+" actualAge="+clock+" HP="+boss.getHealth()+" player="+p.getUUID());return;}
    double a=age*.032;
    var goal=CENTER.add(1.78*Math.cos(a),0,1.78*Math.sin(a));
    follow(goal,m==2||m==5?.22:.13);
    aim(boss.getBoundingBox().getCenter());
    if(age%75==0)say("TRACE t="+age+" state="+m+"/"+clock+" boss="+boss.getHealth()+" player="+p.getHealth()+" moves="+physical+" shields="+shields+" phases="+phases);
    if(p.isUsingItem()&&p.getUseItem().is(Items.GOLDEN_APPLE))return;
    if(p.getHealth()<11&&!p.getInventory().getItem(2).isEmpty()){
      p.stopUsingItem();p.getInventory().selected=2;p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);return;
    }
    p.getInventory().selected=1;
    if(m==2||m==5&&clock<43){
      if(!p.isUsingItem()||p.getUsedItemHand()!=InteractionHand.OFF_HAND){p.stopUsingItem();p.gameMode.useItem(p,w,p.getOffhandItem(),InteractionHand.OFF_HAND);}return;
    }
    if(p.isUsingItem()&&p.getUsedItemHand()==InteractionHand.OFF_HAND)p.stopUsingItem();
    if(m==3||(m==0&&chargedGuard<1)){
      if(m==3&&boss.broken()&&finaleSamples<45)return;
      if(p.getAttackStrengthScale(0)<.99||!p.canReach(boss,0))return;
      int before=hits;p.connection.handleInteract(net.minecraft.network.protocol.game.ServerboundInteractPacket.createAttackPacket(boss,false));
      if(m==0&&hits>before)chargedGuard++;
    }
    return;
   }
   if(stage==3){
    check(deaths==1&&hits>=8&&physical>=30&&boss.broken()&&phases.containsAll(java.util.Set.of(0,1,2,3,4,5))
       &&opportunity>weakGuard&&emerald==3&&iron==5,"natural shared guard/armor shatter/finale/legitimate lethal/drop gates");
    p.stopUsingItem();go(4);return;
   }
   if(stage==4){
    check(age-since<340,"native loot pickup");
    if(p.getInventory().countItem(Items.EMERALD)==3&&p.getInventory().countItem(Items.IRON_INGOT)==5&&boss.isRemoved()){
      stage=-1;say("END PASS genuineDrops=3/5 guarded="+weakGuard+" recovery="+opportunity+" nativeShieldBlocks="+shields+" hits="+hits+" FinaleTicks="+finaleSamples+" source=natural_preserved");return;
    }
    var a=w.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,p.getBoundingBox().inflate(8),e2->rewards.contains(e2.getUUID()));
    if(!a.isEmpty())follow(a.get(0).position(),.18);
   }
  }catch(Throwable x){stage=-1;say("END HOLD "+x);x.printStackTrace();}
 }
}
