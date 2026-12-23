package privateqa.n4alternate;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.UUID;
import dev.riftstrata.world.wayfinding.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.*;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;

@Mod("nativealt271")
public final class NativeAlternate {
  static final BlockPos OLD=new BlockPos(1321,64,-1878), NEAR=new BlockPos(137,98,-262), FAR=new BlockPos(128,98,-252);
  static final BlockPos FAR_STAND=FAR.south(), DESK=NEAR.offset(0,0,-2), NEAR_STAND=NEAR.north();
  static final ResourceLocation TARGET=new ResourceLocation("riftstrata","corruption_ravine");
  ServerLevel w;ServerPlayer p;EmbeddedChannel channel;int stage,ticks;boolean b;
  public NativeAlternate(){
   if(Boolean.getBoolean("riftalt271.native")){MinecraftForge.EVENT_BUS.addListener(this::start);MinecraftForge.EVENT_BUS.addListener(this::tick);}
  }
  static void log(String s){System.out.println("NATIVE_ALT271 "+s);}
  static void require(boolean v,String s){if(!v)throw new IllegalStateException(s);}
  void start(ServerStartedEvent e){
    var s=e.getServer();
    require(s.getWorldPath(LevelResource.ROOT).normalize().getFileName().toString().equals("Alternate271Synthetic"),"private only");
    w=s.overworld();require(w.getSeed()==2029 && w.getForcedChunks().isEmpty(),"exact original world and no force tickets");
    b=Boolean.getBoolean("riftalt271.expectFixed");
    p=new ServerPlayer(s,w,new GameProfile(UUID.fromString("1fbe64d2-a544-4800-a361-8851953171cc"),"NaturalMap288"));
    var c=new Connection(PacketFlow.SERVERBOUND);channel=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);channel.runPendingTasks();
    s.getPlayerList().placeNewPlayer(c,p);s.getConnection().getConnections().add(c);
    require(p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL,"native save Survival player");
    spawnForFixture(FAR_STAND);Wayfinding.follow(p,TARGET);stage=1;
    log("JOIN original stored synthetic owner; fixture stand shift and desk only; no tickets or manual witness");
  }
  void spawnForFixture(BlockPos a){
    p.teleportTo(w,a.getX()+.5,a.getY(),a.getZ()+.5,0,0);
    w.getChunkSource().move(p); // ordinary player tracking, never a force ticket.
  }
  void drain(){
    channel.runPendingTasks();Object q;
    while((q=channel.readOutbound())!=null)try{
     if(q instanceof ClientboundPlayerPositionPacket pos)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(pos.getId()));
     else if(q instanceof ClientboundKeepAlivePacket ping)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(ping.getId()));
    }finally{ReferenceCountUtil.release(q);}
  }
  boolean loaded(BlockPos v){return w.hasChunkAt(v)&&w.isPositionEntityTicking(v);}
  boolean realLadder(BlockPos v){
    if(!loaded(v)||!w.getBlockState(v).isAir()||!w.getBlockState(v.above()).isAir())return false;
    for(int i=1;i<=3;i++)if(!w.getBlockState(v.below(i)).is(Blocks.LADDER)||!w.getFluidState(v.below(i)).isEmpty())return false;
    return true;
  }
  void tick(TickEvent.ServerTickEvent e){
   if(e.phase!=TickEvent.Phase.END||stage==0)return;
   try{
    p.doTick();drain();ticks++;
    require(ticks<1400,"bounded fixture tick deadline stage="+stage+" actor="+p.position()+" actorTicks="+p.tickCount);
    require(p.isAlive(),"actual survival health "+p.getHealth());
    require(w.getForcedChunks().isEmpty(),"no force tickets");
    if(ticks%20==0) {
     p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));
     w.getChunkSource().move(p);
    }
    if(stage==1){
     var match=Wayfinding.resolve(w,FAR,TARGET);
     if(ticks%80==0) log("DIAG tick="+ticks+" playerTick="+p.tickCount+" pos="+p.position()+
         " physicalFar="+realLadder(FAR)+" physicalNear="+realLadder(NEAR)+" farWorldRoot="+w.hasChunk(9,-17)+" answer="+match+
         " loadedOnly="+readLoaded(FAR));
     // Private observer also dispatches the ordinary production player-tick callback
     // on its actual cadence after accepting movement. No proof/entry or chunk is injected.
     if(realLadder(FAR)&&(p.tickCount+p.getId())%40==0) Wayfinding.playerTick(new TickEvent.PlayerTickEvent(TickEvent.Phase.END,p));
     if(!FAR.equals(match.position())||match.status()!=Wayfinding.Status.ENTRANCE)return;
     if(!loaded(FAR)||!loaded(NEAR))return;
     require(realLadder(FAR)&&realLadder(NEAR),"two unmodified real natural ladders in same root; near="+realLadder(NEAR)+" far="+realLadder(FAR));
     log("NATIVE_WITNESSED_SECOND "+match+"; previous near "+NEAR);
     spawnForFixture(NEAR_STAND);stage=2;return;
    }
    if(!loaded(NEAR)||!loaded(FAR)||!p.blockPosition().equals(NEAR_STAND))return;
    var matches=Wayfinding.resolve(w,NEAR,TARGET);
    require(NEAR.equals(matches.position())&&matches.status()==Wayfinding.Status.ENTRANCE,"old near alternate still directory-first before break");
    require(Wayfinding.isDemolished(w,TARGET,OLD),"earlier independent old-map demolition retained");
    if(Boolean.getBoolean("riftalt271.menu")){
    require(w.getBlockState(DESK).getCollisionShape(w,DESK).isEmpty(),"clear desk setup cell");
    w.setBlockAndUpdate(DESK,Blocks.CARTOGRAPHY_TABLE.defaultBlockState());
    var menu=new CartographyTableMenu(271,p.getInventory(),ContainerLevelAccess.create(w,DESK));
    var original=p.getInventory().getItem(0);
    require(MapItem.getMapId(original)==2&&MapItem.getSavedData(original,w)!=null,"actual saved old map inventory id 2");
    menu.getSlot(0).set(original.copy());menu.getSlot(1).set(new ItemStack(Items.PAPER));
    require(menu.getSlot(2).hasItem(),"old real item legally scales on actual menu; scale="+MapItem.getSavedData(original,w).scale);
    var old=menu.getSlot(2).safeTake(1,64,p);var oldId=MapItem.getMapId(old);
    require(oldId!=null&&oldId!=2&&Wayfinding.rechartedMap(w,oldId).isEmpty()
         &&BlockPos.of(old.getTagElement(VillageWayfinding.MAP_TAG).getLong("anchor")).equals(OLD),"fresh native-scale id, unchanged old anchor, no settled replacement");
    menu.getSlot(0).set(old.copy());
    require(p.gameMode.destroyBlock(NEAR.below())&&w.getBlockState(NEAR.below()).isAir(),"natural nearest fallback newly removed this same tick");
    // Read once in this same tick; no prior invalidation refresh or extra menu action.
    menu.getSlot(1).set(new ItemStack(Items.COMPASS));
    var out=menu.getSlot(2).getItem();
    log("MENU_INITIAL arm="+(b?"B":"A")+" output="+out+" inputs="+menu.getSlot(0).hasItem()+","+menu.getSlot(1).hasItem());
    require(menu.getSlot(0).hasItem()&&menu.getSlot(1).hasItem()&&Wayfinding.rechartedMap(w,oldId).isEmpty(),"preview never spends inputs or creates map");
    if(out.isEmpty()) {
      require(!b,"B immediately previews natural FAR");log("MENU_PASS A_NO_PREVIEW no inputs consumed");
    }else{
      var got=menu.getSlot(2).safeTake(1,64,p);var proof=got.getTagElement(VillageWayfinding.MAP_TAG);
      require(proof!=null&&FAR.equals(BlockPos.of(proof.getLong("anchor")))&&MapItem.getSavedData(got,w)!=null
           &&!menu.getSlot(0).hasItem()&&!menu.getSlot(1).hasItem(),"real result pays one old map and compass for FAR");
      require(ItemStack.isSameItemSameTags(got,Wayfinding.rechartedMap(w,oldId))&&realLadder(FAR),"stable rechart and actual FAR intact");
      p.getInventory().setItem(3,got.copy());log("MENU_PASS arm="+(b?"B":"A")+" actual anchor="+FAR+" map="+MapItem.getMapId(got));
    }
    }else{
    var farBefore=Wayfinding.resolve(w,FAR,TARGET);
    require(FAR.equals(farBefore.position())&&farBefore.status()==Wayfinding.Status.ENTRANCE,"far retained independent evidence immediately before break");
    require(realLadder(NEAR)&&realLadder(FAR),"both natural ladders intact at trigger time");
    require(p.gameMode.destroyBlock(NEAR.below())&&w.getBlockState(NEAR.below()).isAir(),"normal destroy removed nearest rung");
    var retained=Wayfinding.resolve(w,NEAR,TARGET);
    require(NEAR.equals(retained.position())&&retained.status()==Wayfinding.Status.ENTRANCE,"stale stored NEAR before the first live recheck");
    // Production API; avoid UI/menu side effects that may call preview more than once.
    var first=Wayfinding.otherEntrance(w,NEAR,TARGET,OLD,0);
    var nearInvalid=Wayfinding.isInvalidated(w,TARGET,NEAR);
    var next=Wayfinding.otherEntrance(w,NEAR,TARGET,OLD,0);
    log("DIRECT_FIRST arm="+(b?"B":"A")+" result="+first+" nearestInvalid="+nearInvalid+" second="+next);
    require(nearInvalid&&next.map(x->x.position().equals(FAR)).orElse(false)&&realLadder(FAR),"real nearest invalidation and far ladder live control");
    if(b){require(first.map(x->x.position().equals(FAR)).orElse(false),"B first uses intact FAR");log("B_PASS direct first resolved natural FAR");}
    else{require(first.isEmpty(),"A first request skips live FAR");log("A_REPRODUCED direct first missed natural FAR");}
    }
    require(w.getForcedChunks().isEmpty(),"zero force after real menu outcome");finish();
   }catch(Throwable t){log("HOLD "+t);t.printStackTrace();finish();}
  }
  Object readLoaded(BlockPos o)throws Exception{
    var cl=Class.forName("dev.riftstrata.world.wayfinding.WayfindingTargets");
    var tc=Class.forName("dev.riftstrata.world.wayfinding.WayfindingTargets$Target");
    var get=cl.getDeclaredMethod("get",ResourceLocation.class);get.setAccessible(true);
    var loaded=cl.getDeclaredMethod("loaded",ServerLevel.class,tc,int.class,int.class,BlockPos.class);
    loaded.setAccessible(true);return loaded.invoke(null,w,get.invoke(null,TARGET),o.getX()>>4,o.getZ()>>4,o);
  }
  void finish(){
   stage=0;if(p!=null){w.getServer().getPlayerList().remove(p);p=null;}
   if(channel!=null){channel.finishAndReleaseAll();channel=null;}log("STOP_NOW");
  }
}
