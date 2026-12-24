package privateqa.farrift;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.*;
import net.minecraft.commands.Commands;
import net.minecraft.core.*;
import net.minecraft.network.*;
import net.minecraft.network.protocol.*;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import dev.riftstrata.world.farrift.FarRiftPortal;

@Mod("farrift62coldqa") @Mod.EventBusSubscriber(modid="farrift62coldqa")
public final class Rift62Death{
 static final UUID ID=UUID.fromString("788f03bf-0f1f-48de-a543-dadc6248434f");
 static final String ROOT="riftstrata_far_rift";
 static final BlockPos ENTRY=new BlockPos(-16,80,-96), ARRIVAL=new BlockPos(0,124,0);
 static MinecraftServer server;static ServerLevel over,far;static ServerPlayer p,dead;
 static Connection conn;static EmbeddedChannel wire;static int age,phase,phaseAt,deaths,dropEvents,clones,respawns;
 static boolean running;static double dy;static String damageType="";
 static final Map<UUID,ItemStack> dropStacks=new LinkedHashMap<>();
 static final Set<UUID> joined=new HashSet<>();
 static void need(boolean ok,String why){if(!ok)throw new IllegalStateException(why);}
 static CompoundTag state(){return p.getPersistentData().getCompound(ROOT);}
 static void setPhase(int n){phase=n;phaseAt=age;}
 static void pump(){
   wire.runPendingTasks();Object x;ClientboundPlayerPositionPacket teleport=null;
   while((x=wire.readOutbound())!=null)try{
       if(x instanceof ClientboundPlayerPositionPacket a)teleport=a;
       if(x instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));
   }finally{ReferenceCountUtil.release(x);}
   if(teleport!=null)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(teleport.getId()));
 }
 static void finish(){running=false;if(p!=null){server.getConnection().getConnections().remove(conn);server.getPlayerList().remove(p);wire.finishAndReleaseAll();p=null;}}
 @SubscribeEvent public static void command(RegisterCommandsEvent e){
   if(!Boolean.getBoolean("riftstrata.qa.death62"))return;
   e.getDispatcher().register(Commands.literal("rift62deathqa").requires(c->c.hasPermission(4)&&c.getEntity()==null).executes(c->{
      try{
       server=c.getSource().getServer();over=server.overworld();far=server.getLevel(FarRiftPortal.DIMENSION);
       need(far!=null&&over.getSeed()==735&&server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).toAbsolutePath().normalize().endsWith("Rift62DeathSynthetic"),"exact isolated prior successful save");
       need(over.players().isEmpty()&&far.players().isEmpty()&&over.getForcedChunks().isEmpty()&&far.getForcedChunks().isEmpty(),"no others/forced tickets");
       need(!over.getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)&&!over.getGameRules().getBoolean(GameRules.RULE_DO_IMMEDIATE_RESPAWN),"original vanilla death rules");
       need(java.nio.file.Files.isRegularFile(server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("playerdata/"+ID+".dat")),"original saved actor");
       p=new ServerPlayer(server,over,new GameProfile(ID,"Rift62ColdQA"));
       conn=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(conn);conn.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();
       server.getPlayerList().placeNewPlayer(conn,p);server.getConnection().getConnections().add(conn);
       need(p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&p.serverLevel()==far&&p.getHealth()==20&&p.blockPosition().equals(ARRIVAL)&&state().getBoolean("pair")&&!state().getBoolean("pending")&&BlockPos.of(state().getLong("gate")).equals(ENTRY)&&BlockPos.of(state().getLong("rift_departure")).equals(ARRIVAL),"native exact original arrived player and pair");
       need(p.getInventory().countItem(Items.AMETHYST_SHARD)==2&&p.getInventory().items.stream().filter(s->!s.isEmpty()).count()==1&&p.getInventory().offhand.stream().allMatch(ItemStack::isEmpty)&&p.getInventory().armor.stream().allMatch(ItemStack::isEmpty)&&p.getRespawnPosition()==null,"original shard-only inventory, world-spawn respawn");
       // Private fixture equipment only: distinguish original shards from two disclosed test kit items.
       var helmet=new ItemStack(Items.IRON_HELMET);helmet.setDamageValue(7);p.setItemSlot(EquipmentSlot.HEAD,helmet);
       var shield=new ItemStack(Items.SHIELD);shield.setDamageValue(3);p.setItemInHand(InteractionHand.OFF_HAND,shield);
       System.out.println("DEATH62_SETUP original_uuid="+ID+" far_pos="+p.position()+" original_pair="+state()+" original_shards=2 fixture_gear=iron_helmet_damage7,shield_damage3 deathRules=vanilla");
       running=true;
      }catch(Throwable t){System.out.println("DEATH62_HOLD "+t);t.printStackTrace();finish();}
      return 1;
   }));
 }
 @SubscribeEvent(priority=EventPriority.LOWEST) public static void died(LivingDeathEvent e){
    if(running&&e.getEntity().getUUID().equals(ID)&&e.getEntity()==p&&!e.isCanceled()){
       deaths++;damageType=e.getSource().getMsgId();System.out.println("DEATH62_DEATH source="+damageType+" uuid="+ID+" pos="+p.position()+" fallDistance="+p.fallDistance);
    }
 }
 @SubscribeEvent(priority=EventPriority.LOWEST) public static void drops(LivingDropsEvent e){
   if(running&&e.getEntity()==p&&!e.isCanceled()){
      dropEvents++;for(ItemEntity q:e.getDrops()){dropStacks.put(q.getUUID(),q.getItem().copy());System.out.println("DEATH62_DROP uuid="+q.getUUID()+" stack="+q.getItem().save(new CompoundTag())+" pos="+q.position());}
   }
 }
 @SubscribeEvent public static void born(EntityJoinLevelEvent e){if(running&&!e.loadedFromDisk()&&e.getLevel()==far&&dropStacks.containsKey(e.getEntity().getUUID()))joined.add(e.getEntity().getUUID());}
 @SubscribeEvent public static void clone(PlayerEvent.Clone e){
   if(running&&e.getEntity().getUUID().equals(ID)&&e.isWasDeath()&&e.getOriginal()==dead&&e.getEntity()!=dead){clones++;System.out.println("DEATH62_CLONE death=true original="+e.getOriginal().getUUID()+" new="+e.getEntity().getUUID());}
 }
 @SubscribeEvent public static void respawn(PlayerEvent.PlayerRespawnEvent e){
   if(running&&e.getEntity().getUUID().equals(ID)&&e.getEntity()!=dead){respawns++;System.out.println("DEATH62_RESPAWN_EVENT uuid="+ID+" dim="+e.getEntity().level().dimension()+" hp="+e.getEntity().getHealth());}
 }
 static boolean supported(ServerLevel l,AABB box){return !l.noCollision(p,box.move(0,-.04,0));}
 static boolean emptyGear(){return p.getInventory().items.stream().allMatch(ItemStack::isEmpty)&&p.getInventory().armor.stream().allMatch(ItemStack::isEmpty)&&p.getInventory().offhand.stream().allMatch(ItemStack::isEmpty);}
 static void stepFall(){
   // Native client-like one-packet-per-real-tick walking and gravity. No hurt(), teleport(), health/ground writes or terrain edits.
   Vec3 pos=p.position();double dx=Math.min(.15,3.5-pos.x);
   AABB horizontal=p.getBoundingBox().move(dx,0,0);
   need(far.noCollision(p,horizontal)&&far.getChunkSource().getChunkNow(0,0)!=null,"clear actual departure space");
   boolean floor=supported(far,horizontal);
   if(floor&&dy==0)dy=0;else dy=(dy-.08)*.98;
   double ny=pos.y+dy;
   AABB target=horizontal.move(0,ny-pos.y,0);
   if(!far.noCollision(p,target)){
       // The predeclared exact native moss floor at y75; stop only at its real top.
       need(pos.y>=76&&ny<76&&far.getBlockState(new BlockPos(3,75,0)).is(Blocks.MOSS_BLOCK),"native target collision must be original moss floor");
       ny=76;target=horizontal.move(0,ny-pos.y,0);need(far.noCollision(p,target)&&supported(far,target),"actual top collision");
   }
   boolean onGround=supported(far,target);
   p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(pos.x+dx,ny,pos.z,onGround));
   if(p.isAlive())need(p.position().distanceTo(new Vec3(pos.x+dx,ny,pos.z))<.06,"native accepted step");
   if(age%5==0)System.out.println("DEATH62_MOVE age="+age+" pos="+p.position()+" ground="+onGround+" actualFall="+p.fallDistance+" hp="+p.getHealth());
 }
 static void dropsVerified(){
   need(deaths==1&&damageType.equals("fall")&&dropEvents==1&&dropStacks.size()==3&&joined.containsAll(dropStacks.keySet()),"one native fall, three genuine original item entities");
   boolean shards=false,shield=false,helmet=false;
   for(var slot:dropStacks.entrySet()){
       var s=slot.getValue();var q=far.getEntity(slot.getKey());need(q instanceof ItemEntity i&&i.isAlive()&&ItemStack.matches(i.getItem(),s),"actual live native drop "+slot.getKey());
       if(s.is(Items.AMETHYST_SHARD)&&s.getCount()==2)shards=true;
       if(s.is(Items.SHIELD)&&s.getCount()==1&&s.getDamageValue()==3)shield=true;
       if(s.is(Items.IRON_HELMET)&&s.getCount()==1&&s.getDamageValue()==7)helmet=true;
   }
   need(shards&&shield&&helmet,"no duplicate/missing original stack, gear wear");
 }
 @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e){
   if(!running||e.phase!=TickEvent.Phase.END)return;
   try{
     pump();need(++age<420,"bounded native death and respawn");need(over.getForcedChunks().isEmpty()&&far.getForcedChunks().isEmpty(),"no forced tickets");
     if(phase==0){
       if(age<40||!far.isPositionEntityTicking(ARRIVAL))return;
       need(p.isAlive()&&p.getHealth()==20&&p.position().distanceTo(new Vec3(.5,124,.5))<.05&&far.getBlockState(ARRIVAL.below()).is(Blocks.STONE)&&far.getBlockState(new BlockPos(3,75,0)).is(Blocks.MOSS_BLOCK),"actual saved platform and native fall floor");
       for(int y=76;y<=125;y++)need(far.getBlockState(new BlockPos(3,y,0)).isAir(),"clear original falling column y="+y);
       setPhase(1);return;
     }
     if(phase==1){
       if(p.isAlive()){need(p.serverLevel()==far&&p.getY()>=76&&p.getHealth()==20&&!state().getBoolean("pending"),"actual prior alive state");stepFall();return;}
       dead=p;dropsVerified();need(emptyGear(),"death removes ordinary inventory");
       System.out.println("DEATH62_DEAD actual_native_fall=true pos="+dead.position()+" originals="+dropStacks.keySet());setPhase(2);return;
     }
     if(phase==2){
       need(!p.isAlive(),"dead before vanilla client respawn");
       if(age-phaseAt<25)return;
       dropsVerified();dead.connection.handleClientCommand(new ServerboundClientCommandPacket(ServerboundClientCommandPacket.Action.PERFORM_RESPAWN));
       p=server.getPlayerList().getPlayer(ID);
       need(p!=null&&p!=dead&&p.isAlive()&&p.serverLevel()==over&&p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&p.getHealth()==20&&emptyGear(),"actual new object ordinary safe respawn only");
       System.out.println("DEATH62_NATIVE_RESPAWN uuid="+ID+" pos="+p.position()+" root="+state()+" inventoryEmpty="+emptyGear());setPhase(3);return;
     }
     if(phase==3){
       need(p.isAlive()&&p.getHealth()==20&&p.serverLevel()==over&&!state().getBoolean("pending")&&emptyGear(),"stable ordinary respawn, no stale teleport or items");
       if(age-phaseAt<20)return;
       BlockPos at=p.blockPosition();
       need(over.isPositionEntityTicking(at)&&over.noCollision(p,p.getBoundingBox())&&supported(over,p.getBoundingBox())&&at.distSqr(over.getSharedSpawnPos())<40*40,"actual safe world-spawn support");
       need(over.getChunkSource().getChunkNow(ENTRY.getX()>>4,ENTRY.getZ()>>4)!=null&&over.getBlockState(ENTRY).is(Blocks.LODESTONE)&&over.getBlockState(ENTRY.above(3)).is(Blocks.AMETHYST_BLOCK),"old repaired entry intact");
       for(int x:new int[]{-2,2})need(over.getBlockState(ENTRY.offset(x,1,0)).is(Blocks.CUT_COPPER)&&over.getBlockState(ENTRY.offset(x,2,0)).is(Blocks.CRYING_OBSIDIAN),"old repaired brackets intact");
       need(deaths==1&&clones==1&&respawns==1,"one real death→Forge Clone→vanilla respawn");
       System.out.println("DEATH62_PASS uuid="+ID+" pos="+p.position()+" health="+p.getHealth()+" safeWorldSpawn=true pairAfter="+state()+" actualFall=true drops="+dropStacks.keySet());finish();
     }
   }catch(Throwable t){System.out.println("DEATH62_HOLD "+t);t.printStackTrace();finish();}
 }
}
