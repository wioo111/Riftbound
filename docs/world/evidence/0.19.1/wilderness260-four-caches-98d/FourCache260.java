package privateqa.loot260;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

@Mod("fourcache260qa") public final class FourCache260 {
 record Site(String name,int[] barrel,int[][] route,String missing){}
 static final List<Site> SITES=List.of(new Site("hunter",new int[]{-2043,94,-4555},new int[][]{{-2050,94,-4554},{-2049,94,-4554},{-2048,94,-4554},{-2047,94,-4554},{-2046,94,-4554},{-2045,94,-4554},{-2045,94,-4555},{-2044,94,-4555}},"pale_hunter_bow"),new Site("tower",new int[]{-2040,100,-4552},new int[][]{{-2050,94,-4554},{-2049,94,-4554},{-2048,94,-4554},{-2047,94,-4554},{-2046,94,-4554},{-2045,94,-4554},{-2045,94,-4553},{-2044,94,-4553},{-2043,94,-4553},{-2042,94,-4553},{-2041,94,-4553},{-2040,94,-4553},{-2040,94,-4554},{-2039,94,-4554},{-2038,94,-4554},{-2038,95,-4554},{-2038,96,-4554},{-2038,97,-4554},{-2038,98,-4554},{-2038,99,-4554},{-2038,100,-4554},{-2038,100,-4553},{-2039,100,-4553},{-2040,100,-4553}},"ringing_arrow"),new Site("chapel",new int[]{-2062,88,-4553},new int[][]{{-2050,94,-4554},{-2050,94,-4553},{-2050,94,-4552},{-2051,94,-4552},{-2052,94,-4552},{-2053,94,-4552},{-2054,94,-4552},{-2055,94,-4552},{-2056,94,-4552},{-2056,94,-4551},{-2057,94,-4551},{-2058,94,-4551},{-2059,94,-4551},{-2060,93,-4551},{-2060,92,-4551},{-2060,91,-4551},{-2060,90,-4551},{-2060,89,-4551},{-2060,88,-4551},{-2061,88,-4551},{-2061,88,-4552},{-2061,88,-4553}},"holy_salt_bottle"),new Site("grave",new int[]{-2062,89,-4545},new int[][]{{-2050,94,-4554},{-2050,94,-4554},{-2050,94,-4553},{-2050,94,-4552},{-2050,94,-4551},{-2050,94,-4550},{-2050,94,-4549},{-2050,94,-4548},{-2050,94,-4547},{-2050,94,-4546},{-2051,94,-4546},{-2052,94,-4546},{-2053,94,-4546},{-2054,94,-4546},{-2055,94,-4546},{-2056,94,-4546},{-2057,94,-4546},{-2058,94,-4546},{-2059,94,-4546},{-2059,94,-4545},{-2060,94,-4545},{-2060,94,-4544},{-2060,93,-4543},{-2060,92,-4543},{-2060,91,-4543},{-2060,90,-4543},{-2060,89,-4543},{-2060,89,-4544},{-2060,89,-4545},{-2061,89,-4545}},"gravedigger_shovel"));
 static final UUID ID=UUID.fromString("26000000-0000-4000-8000-000000000735");
 static final BlockPos ORIGIN=new BlockPos(-2050,94,-4554);
 ServerLevel w; ServerPlayer p; EmbeddedChannel wire; Connection conn;
 int site,index=0,direction=1,ticks,stalled,nativeMoves,nativeClimb; double minHp=20; boolean active,preflight;
 final Set<String> opened=new LinkedHashSet<>(),acquired=new LinkedHashSet<>();
 static void require(boolean b,String msg){if(!b)throw new IllegalStateException(msg);}
 static void log(String s){System.out.println("FOURCACHE260_"+s);}
 static BlockPos at(int[] a){return new BlockPos(a[0],a[1],a[2]);}
 public FourCache260(){if(Boolean.getBoolean("fourcache260qa")){
  var bus=MinecraftForge.EVENT_BUS;bus.addListener(this::start);bus.addListener(this::tick);
 }}
 void start(ServerStartedEvent e){
  try {
   var server=e.getServer();w=server.overworld();
   require(server.getWorldPath(LevelResource.ROOT).normalize().getFileName().toString().equals("FourCache260Synthetic")
    &&w.getSeed()==735&&w.players().isEmpty()&&w.getForcedChunks().isEmpty()&&w.getDifficulty()==Difficulty.NORMAL
    &&!java.nio.file.Files.exists(server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(ID+".dat")),"private same untouched seed and ordinary mode");
   p=new ServerPlayer(server,w,new GameProfile(ID,"FourCache260"));p.moveTo(-2049.5,94,-4553.5,0,0);
   conn=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(conn);conn.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();
   server.getPlayerList().placeNewPlayer(conn,p);server.getConnection().getConnections().add(conn);
   require(p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&p.blockPosition().equals(ORIGIN)&&p.getInventory().isEmpty(),"one disclosed initial setup only");
   p.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.IRON_HELMET));p.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.IRON_CHESTPLATE));
   p.setItemSlot(EquipmentSlot.LEGS,new ItemStack(Items.IRON_LEGGINGS));p.setItemSlot(EquipmentSlot.FEET,new ItemStack(Items.IRON_BOOTS));
   p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.SHIELD));p.getInventory().setItem(0,new ItemStack(Items.IRON_SWORD));
   p.getInventory().setItem(1,new ItemStack(Items.BREAD,16));p.getInventory().selected=0;
   active=true;log("START private exact 735 natural settlement, ordinary gear, no terrain edits no force no loot overrides");
  } catch(Throwable t){finish(false,"setup "+t);}
 }
 void drain(){wire.runPendingTasks();wire.runScheduledPendingTasks();Object x;while((x=wire.readOutbound())!=null)try{
  if(x instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));
  else if(x instanceof ClientboundPlayerPositionPacket t)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(t.getId()));
 }finally{ReferenceCountUtil.release(x);}}
 static String key(ItemStack s){return ForgeRegistries.ITEMS.getKey(s.getItem())+"|"+s.getOrCreateTag().copy();}
 Map<String,Integer> stock(){Map<String,Integer> a=new TreeMap<>();for(ItemStack s:p.getInventory().items)if(!s.isEmpty())a.merge(key(s.copy()),s.getCount(),Integer::sum);return a;}
 void loot(Site c){
  BlockPos u=at(c.barrel());require(!opened.contains(c.name()),"never independently reroll cache");
  var entity=w.getBlockEntity(u);require(entity instanceof net.minecraft.world.level.block.entity.BarrelBlockEntity,"native barrel loaded "+u);
  var raw=entity.saveWithoutMetadata();String table="riftstrata:chests/wilderness/"+c.name();
  require(raw.getString("LootTable").equals(table)&&raw.contains("LootTableSeed",4)&&raw.getLong("LootTableSeed")!=0&&!raw.contains("Items"),"authored original untouched loot "+u);
  var eye=p.getEyePosition();var hit=w.clip(new ClipContext(eye,Vec3.atCenterOf(u),ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
  require(hit.getType()==net.minecraft.world.phys.HitResult.Type.BLOCK&&hit.getBlockPos().equals(u)&&eye.distanceToSqr(hit.getLocation())<=20.25,"true visible in reach "+u+" hit="+hit);
  var old=stock();var result=p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
  require(result.consumesAction()&&p.containerMenu!=p.inventoryMenu&&p.containerMenu.slots.size()==63,"true original native barrel menu");
  Map<String,Integer> expected=new TreeMap<>(old); List<String> items=new ArrayList<>(); boolean desired=false;
  for(int k=0;k<27;k++){
   ItemStack item=p.containerMenu.slots.get(k).getItem().copy();if(item.isEmpty())continue;
   String id=String.valueOf(ForgeRegistries.ITEMS.getKey(item.getItem()));
   if(id.startsWith("riftstrata:"))acquired.add(id);
   if(id.equals("riftstrata:"+c.missing()))desired=true;
   items.add(item.save(new net.minecraft.nbt.CompoundTag()).toString());
   expected.merge(key(item.copy()),item.getCount(),Integer::sum);
   require(!p.containerMenu.quickMoveStack(p,k).isEmpty()&&p.containerMenu.slots.get(k).getItem().isEmpty(),"native slot transfer fully completed "+k);
  }
  p.closeContainer();require(expected.equals(stock()),"full tagged item inventory delta after original rolls");
  log("LOOT "+c.name()+" pos="+u+" table="+table+" nativeItems="+items+" desired="+c.missing()+" found="+desired+" originalOpenOnce=true");
  var empty=entity.saveWithoutMetadata();require(!empty.contains("LootTable")&&empty.getList("Items",10).isEmpty(),"loot persisted spent");
  p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
  require(p.containerMenu!=p.inventoryMenu&&p.containerMenu.slots.size()==63,"ordinary re-open without any RNG");
  for(int k=0;k<27;k++)require(p.containerMenu.slots.get(k).getItem().isEmpty(),"opened cache cannot refill");
  p.closeContainer();require(expected.equals(stock()),"reopen no item duplication");opened.add(c.name());
 }
 void tick(TickEvent.LevelTickEvent e){
  if(!active||e.phase!=TickEvent.Phase.END||e.level!=w)return;
  try {
   ticks++;drain();minHp=Math.min(minHp,p.getHealth());
   require(ticks<4200&&p.getHealth()>=9&&p.isAlive()&&w.getForcedChunks().isEmpty(),"survival/elapsed/no force gate HP="+p.getHealth());
   p.setDeltaMovement(Vec3.ZERO);p.doTick();
   if(ticks%20==0){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));w.getChunkSource().move(p);}
   if(ticks<100||!w.isPositionEntityTicking(p.blockPosition()))return;
   if(!preflight){
    var chunk=w.getChunkSource().getChunkNow(-127,-285);if(chunk==null)return;
    var reg=w.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE);
    require(chunk.getAllStarts().values().stream().anyMatch(st->st.isValid()&&"riftstrata:wild_badlands_settlement".equals(String.valueOf(reg.getKey(st.getStructure())))),"same natural FULL start");
    preflight=true;
   }
   if(p.isUsingItem())return;
   if(p.getHealth()<15&&p.getFoodData().needsFood()&&p.getInventory().getItem(1).is(Items.BREAD)){
    p.getInventory().selected=1;if(p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND).consumesAction())return;
   }
   p.getInventory().selected=0;
   if(site>=SITES.size()){require(p.blockPosition().equals(ORIGIN)&&opened.size()==4,"all four physical loops returned");finish(true,"all routes and native one-shot menus");return;}
   Site c=SITES.get(site);BlockPos q=at(c.route()[index]);var goal=Vec3.atBottomCenterOf(q);
   require(w.getChunkSource().getChunkNow(q.getX()>>4,q.getZ()>>4)!=null&&w.getFluidState(q).isEmpty()&&w.getFluidState(q.above()).isEmpty(),"real loaded dry path "+q);
   var gap=goal.subtract(p.position());double mag=gap.length();
   if(mag<.09){
    log("STEP "+c.name()+" goal="+q+" actual="+p.position()+" direction="+direction+" hp="+p.getHealth());
    stalled=0;
    if(direction>0&&index==c.route().length-1){loot(c);direction=-1;index--;return;}
    if(direction<0&&index==0){require(p.blockPosition().equals(ORIGIN),"physical route returns to original street");site++;direction=1;return;}
    index+=direction;return;
   }
   Vec3 v=gap.scale(Math.min(1,.15/mag));boolean climb=p.onClimbable();
   if(climb&&gap.y>.0001&&gap.horizontalDistance()>.12&&Math.abs(gap.y)<1.1) {
    v=new Vec3(0,Math.min(.15,gap.y+.012),0);
   } else if(Math.abs(gap.y)>.10&&gap.horizontalDistance()>.12&&!climb) {
    var flat=new Vec3(gap.x,0,gap.z);v=flat.scale(Math.min(1,.15/flat.length()));
   } else if(Math.abs(gap.y)>.10&&gap.horizontalDistance()<=.12&&!climb&&gap.y>0) {
    throw new IllegalStateException("vertical approach lacks real climbable block "+q);
   }
   Vec3 before=p.position();p.move(MoverType.SELF,v);
   require(w.noCollision(p,p.getBoundingBox()),"native collision after motion");
   if(p.position().distanceTo(before)<.004)require(++stalled<45,"physical route blocked "+q+" at "+p.position());
   else{stalled=0;nativeMoves++;if(climb)nativeClimb++;}
  }catch(Throwable t){finish(false,t.toString());}
 }
 void finish(boolean ok,String reason){
  active=false;log((ok?"PASS ":"HOLD ")+reason+" opened="+opened+" collected="+acquired+" minHP="+minHp+" actualMoveTicks="+nativeMoves+" ladderTicks="+nativeClimb
   +(p==null?"":" finalPos="+p.position()+" hp="+p.getHealth()+" inventoryNBT="+p.getInventory().save(new net.minecraft.nbt.ListTag())));
  if(p!=null&&wire!=null&&p.connection!=null){w.getServer().getConnection().getConnections().remove(conn);w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();}
 }
}
