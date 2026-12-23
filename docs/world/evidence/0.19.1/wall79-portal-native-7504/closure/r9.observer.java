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
                if(message instanceof net.minecraft.network.protocol.game.ClientboundSystemChatPacket out && out.overlay() && out.content().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents tr && tr.getKey().startsWith("riftstrata.wall.")) say("NATIVE_HINT "+tr.getKey());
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





 static final UUID PLAYER=UUID.fromString("79797900-0000-4000-8000-000000018961"), SCOUT=UUID.fromString("79797900-0000-4000-8000-000000018962");
 static final BlockPos[] COLD_ROUTE={new BlockPos(-252,66,-43),new BlockPos(-253,66,-43),new BlockPos(-254,66,-43),new BlockPos(-255,66,-43),new BlockPos(-256,66,-43),new BlockPos(-257,66,-43),new BlockPos(-258,66,-43),new BlockPos(-259,66,-43),new BlockPos(-260,66,-43),new BlockPos(-261,67,-43),new BlockPos(-262,67,-43),new BlockPos(-263,67,-43),new BlockPos(-264,68,-43),new BlockPos(-265,68,-43),new BlockPos(-266,68,-43),new BlockPos(-267,68,-43),new BlockPos(-268,68,-43),new BlockPos(-269,68,-43),new BlockPos(-270,68,-43),new BlockPos(-271,69,-43),new BlockPos(-272,69,-43),new BlockPos(-273,69,-43),new BlockPos(-273,68,-42),new BlockPos(-273,68,-41),new BlockPos(-273,67,-40),new BlockPos(-273,66,-39),new BlockPos(-273,65,-38),new BlockPos(-273,64,-37),new BlockPos(-273,63,-36),new BlockPos(-273,62,-35),new BlockPos(-273,61,-34),new BlockPos(-273,60,-33),new BlockPos(-273,59,-32),new BlockPos(-273,59,-31),new BlockPos(-273,58,-30),new BlockPos(-273,57,-29),new BlockPos(-273,56,-28),new BlockPos(-274,55,-28),new BlockPos(-275,55,-28),new BlockPos(-275,54,-27),new BlockPos(-274,53,-27),new BlockPos(-273,53,-27),new BlockPos(-273,52,-26),new BlockPos(-272,51,-26),new BlockPos(-271,50,-26),new BlockPos(-270,49,-26),new BlockPos(-269,48,-26),new BlockPos(-268,47,-26),new BlockPos(-267,46,-26),new BlockPos(-266,45,-26),new BlockPos(-265,45,-26),new BlockPos(-264,44,-26),new BlockPos(-263,43,-26),new BlockPos(-262,43,-26),new BlockPos(-261,43,-26),new BlockPos(-260,42,-26),new BlockPos(-259,42,-26),new BlockPos(-258,41,-26),new BlockPos(-257,41,-26),new BlockPos(-256,40,-26),new BlockPos(-255,40,-26),new BlockPos(-254,39,-26),new BlockPos(-253,39,-26),new BlockPos(-252,39,-26),new BlockPos(-251,38,-26),new BlockPos(-250,38,-26),new BlockPos(-249,38,-26),new BlockPos(-248,37,-26),new BlockPos(-247,37,-26),new BlockPos(-247,37,-27),new BlockPos(-246,36,-27),new BlockPos(-245,35,-27),new BlockPos(-244,35,-27),new BlockPos(-243,34,-27),new BlockPos(-242,33,-27),new BlockPos(-242,33,-28),new BlockPos(-242,33,-29),new BlockPos(-241,32,-29),new BlockPos(-240,32,-29),new BlockPos(-239,32,-29),new BlockPos(-238,32,-29),new BlockPos(-237,32,-29),new BlockPos(-237,32,-30),new BlockPos(-237,32,-31),new BlockPos(-236,32,-31),new BlockPos(-235,32,-31),new BlockPos(-234,32,-31),new BlockPos(-233,32,-31),new BlockPos(-232,32,-31),new BlockPos(-231,32,-31),new BlockPos(-231,32,-30),new BlockPos(-231,32,-29),new BlockPos(-231,32,-28),new BlockPos(-231,32,-27),new BlockPos(-230,32,-27),new BlockPos(-229,32,-27)};
 static final BlockPos OUTSIDE_GUESS=new BlockPos(-1927,63,-281), SHORE=COLD_ROUTE[COLD_ROUTE.length-1].below();
 static ServerLevel ow,nether;
 static ServerPlayer p,scout;
 static BlockPos frame,netherDoor;
 static int stage,age,since,op,accepted,netherIn,breakSince,buildWalkIndex;
 static java.util.List<BlockPos> placementRoute=java.util.List.of(); static BlockPos breakTarget;
 static final java.util.List<Build> build=new java.util.ArrayList<>();
 static java.util.List<BlockPos> walkRoute=java.util.List.of();
 static int walkIndex, stableShore;
 static final java.util.Set<BlockPos> scaff=new java.util.LinkedHashSet<>();
 static final double MAX_REACH=4.5;
 static final int[] Y_OFF={0,1,-1};
 static void ck(boolean condition,String why){if(!condition)throw new IllegalStateException(why);}
 static void say(String s){System.out.println("WALLPORTAL_"+s);}
 static void go(int v){stage=v;since=age;}
 static boolean lowerDry(ServerLevel w,BlockPos p){
     return w.hasChunkAt(p)&&!w.isOutsideBuildHeight(p.above())&&w.getBlockState(p.below()).isFaceSturdy(w,p.below(),Direction.UP)
        &&w.getBlockState(p).getCollisionShape(w,p).isEmpty()&&w.getBlockState(p.above()).getCollisionShape(w,p.above()).isEmpty()
        &&w.getFluidState(p).isEmpty()&&w.getFluidState(p.above()).isEmpty()&&w.getFluidState(p.below()).isEmpty();
 }
 static boolean clearVolume(ServerLevel w,BlockPos b){
     // The sealed R1 save proved these eight naturally supported cells without an artificial slab.
     // All other work stances must pass actual collision, support and continuous ordinary walk checks.
     int[][] foot={{0,0},{1,0},{2,0},{3,0},{1,3},{1,4},{1,5},{2,5}};
     for(int[] p:foot){
        var at=b.offset(p[0],0,p[1]);
        if(!lowerDry(w,at))return false;
        for(int y=0;y<=4;y++) if(!w.getBlockState(at.above(y)).isAir())return false;
     }
     return true;
 }
 static BlockPos findFrame(){
    return clearVolume(ow,OUTSIDE_GUESS)?OUTSIDE_GUESS:null;
 }
 record Build(BlockPos place,BlockPos preStand,boolean platform) {}
 static void initBuild(BlockPos b){
   var floor=b.offset(1,0,1);
   // Six explicitly logged temporary construction cobble blocks, all on naturally stable dry floor, outside portal.
   // They are removed after proving the path, using ordinary Survival digging packets only.
   for(int z:new int[]{5,4,3})build.add(new Build(b.offset(1,0,z),b.offset(2,0,z),true));
   build.add(new Build(b.offset(1,1,4),b.offset(1,1,5),true));
   build.add(new Build(b.offset(1,1,3),b.offset(1,1,5),true));
   build.add(new Build(b.offset(1,2,3),b.offset(1,2,4),true));
   for(int x=0;x<=3;x++)build.add(new Build(b.offset(x,0,0),b.offset(x,0,1),false));
   for(int y=1;y<4;y++)for(int x:new int[]{0,3}) {
     var pos=b.offset(x,y,0);
     var handStand=y==1?b.offset(x,0,1):y==2?b.offset(1,1,5):b.offset(1,3,3);
     build.add(new Build(pos,handStand,false));
   }
   for(int x:new int[]{0,1,2,3})build.add(new Build(b.offset(x,4,0),b.offset(1,3,3),false));
   ck(build.size()==20,"exact vanilla 14 obsidian full frame and six removable scaffold blocks");
 }
 @SubscribeEvent public static void register(net.minecraftforge.event.RegisterCommandsEvent e) {
   e.getDispatcher().register(net.minecraft.commands.Commands.literal("wallportalqa").requires(c->c.hasPermission(4)).executes(c->{
     ow=c.getSource().getServer().overworld();nether=c.getSource().getServer().getLevel(net.minecraft.world.level.Level.NETHER);
     ck(ow.getSeed()==12001&&nether!=null&&ow.getForcedChunks().isEmpty()&&nether.getForcedChunks().isEmpty(),"private exact paired worlds no forced chunks");
     frame=OUTSIDE_GUESS; netherDoor=new BlockPos(-252,66,-41);
     p=join(nether,new GameProfile(PLAYER,"WallPortalSurvivor"),COLD_ROUTE[COLD_ROUTE.length-1]);
     ck(p.level()==nether && p.getUUID().equals(PLAYER) && p.position().distanceToSqr(new Vec3(-228.58076825797218,32.0,-26.50012654843023))<.01
        && Math.abs(p.getHealth()-9.833334)<.001 && !p.isCreative() && !p.isSpectator() && p.getInventory().getItem(2).getDamageValue()==1,"same actor and real R6 portal departure persisted; no setup relocation");
     initBuild(frame);for(var item:build)if(item.platform())scaff.add(item.place());
     walkRoute=java.util.List.of(COLD_ROUTE);
     say("ACTUAL_PATH_FROM_GENERATED_DOOR restoredActor="+p.getUUID()+" pos="+p.position()+" expectedReturnSteps="+(walkRoute.size()-1));
     go(11);return 1;
   }));
 }
 static final java.util.Set<BlockPos> rejectedWorkStands=new java.util.HashSet<>();
 static int rejectedSight;
 static net.minecraft.world.phys.BlockHitResult visibleFaceFrom(ServerLevel w,BlockPos t,Vec3 eye,boolean placing){
     for(Direction face:Direction.values()) {
       var b=placing?t.relative(face.getOpposite()):t;
       if(!w.hasChunkAt(b)||!w.getBlockState(b).isFaceSturdy(w,b,face))continue;
       var center=Vec3.atCenterOf(b).add(.5*face.getStepX(),.5*face.getStepY(),.5*face.getStepZ());
       var u=face.getAxis()==Direction.Axis.X?new Vec3(0,0,1):new Vec3(1,0,0);
       var v=face.getAxis()==Direction.Axis.Y?new Vec3(0,0,1):new Vec3(0,1,0);
       for(double uu:new double[]{0,-.21,.21})for(double vv:new double[]{0,-.21,.21}){
          var aim=center.add(u.scale(uu)).add(v.scale(vv));
          if(eye.distanceTo(aim)>MAX_REACH)continue;
          var in=aim.add(-.02*face.getStepX(),-.02*face.getStepY(),-.02*face.getStepZ());
          var hit=w.clip(new net.minecraft.world.level.ClipContext(eye,in,net.minecraft.world.level.ClipContext.Block.OUTLINE,net.minecraft.world.level.ClipContext.Fluid.NONE,p));
          if(hit.getType()==net.minecraft.world.phys.HitResult.Type.BLOCK&&hit.getBlockPos().equals(b)&&hit.getDirection()==face)return hit;
       }
     }
     return null;
 }
 static net.minecraft.world.phys.BlockHitResult visibleFace(ServerLevel w,BlockPos t){
   return visibleFaceFrom(w,t,p.getEyePosition(),true);
 }
 static java.util.List<BlockPos> reachableBuildStand(BlockPos target,boolean placing){
   var origin=p.blockPosition();
   if(!lowerDry(ow,origin)&&lowerDry(ow,origin.above()))origin=origin.above();
   if(!lowerDry(ow,origin)&&lowerDry(ow,origin.below()))origin=origin.below();
   if(!lowerDry(ow,origin))return java.util.List.of();
   var q=new java.util.ArrayDeque<BlockPos>();var back=new java.util.HashMap<BlockPos,BlockPos>();
   q.add(origin);back.put(origin,null);
   while(!q.isEmpty()&&back.size()<160){
     var n=q.removeFirst();
     var eye=Vec3.atBottomCenterOf(n).add(0,p.getEyeHeight(),0);
     if(!rejectedWorkStands.contains(n)&&(placing||!n.below().equals(target))&&visibleFaceFrom(ow,target,eye,placing)!=null){
       var path=new java.util.ArrayList<BlockPos>();for(var x=n;x!=null;x=back.get(x))path.add(x);java.util.Collections.reverse(path);return path;
     }
     for(Direction d:Direction.Plane.HORIZONTAL)for(int dy:Y_OFF){
       var x=n.relative(d).above(dy);
       if(Math.abs(x.getX()-frame.getX())>5||Math.abs(x.getZ()-frame.getZ())>7||Math.abs(x.getY()-frame.getY())>5)continue;
       if(back.containsKey(x)||!lowerDry(ow,x))continue;
       if(dy>0&&!ow.getBlockState(n.above(2)).getCollisionShape(ow,n.above(2)).isEmpty())continue;
       if(dy<0&&!ow.getBlockState(x.above(2)).getCollisionShape(ow,x.above(2)).isEmpty())continue;
       back.put(x,n);q.add(x);
     }
   }
   return java.util.List.of();
 }
 static boolean chooseAndWalkStand(BlockPos target,boolean placing){
    if(placementRoute.isEmpty()){
      placementRoute=reachableBuildStand(target,placing);buildWalkIndex=0;
      ck(!placementRoute.isEmpty(),"no actually navigable ordinary work position with sightline "+target);
    }
    if(buildWalkIndex<placementRoute.size()){
      if(standOn(placementRoute.get(buildWalkIndex)))buildWalkIndex++;
      return false;
    }
    return true;
 }
 static void clearPlacementRoute(){placementRoute=java.util.List.of();buildWalkIndex=0;}
 static void resetPlacementSearch(){clearPlacementRoute();rejectedWorkStands.clear();rejectedSight=0;}
 static void replanWorkStand(BlockPos target){
     ck(!placementRoute.isEmpty(),"no walked position to replan for "+target);
     var tried=placementRoute.get(placementRoute.size()-1);
     ck(rejectedWorkStands.add(tried)&&++rejectedSight<=10,"bounded actually reachable alternate ray positions for "+target);
     say("RAY_REPLAN actual="+p.position()+" tried="+tried+" target="+target+" attempts="+rejectedSight);
     clearPlacementRoute();
 }
 static void aimAt(net.minecraft.world.phys.BlockHitResult hit){
     var aim=hit.getLocation().subtract(p.getEyePosition());
     p.setYRot((float)Math.toDegrees(Math.atan2(-aim.x,aim.z)));
     p.setXRot((float)-Math.toDegrees(Math.atan2(aim.y,aim.horizontalDistance())));
 }
 static boolean move(Vec3 target,boolean allowInsidePortal) {
    var q=p.position();Vec3 dxz=target.subtract(q).multiply(1,0,1);double y=target.y-q.y; boolean lower=y<-.05;
    if(dxz.lengthSqr()<.014&&Math.abs(y)<.09)return true;
    double vy=y>.05?Math.min(.40,y+.02):lower&&dxz.lengthSqr()<.014?Math.max(-.28,y):0;
    Vec3 next=q.add(dxz.lengthSqr()<.014?Vec3.ZERO:dxz.normalize().scale(Math.min(dxz.length(),.16))).add(0,vy,0);
    var w=p.serverLevel();var bb=p.getBoundingBox().move(next.subtract(q));
    if(!w.noCollision(p,bb)) {
        if(y<=.045)return false;
        next=q.add(0,Math.min(.40,y+.02),0);
        ck(w.noCollision(p,p.getBoundingBox().move(next.subtract(q))),"native collision at "+q+" going "+target);
    }
    p.connection.handleMovePlayer(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.Pos(next.x,next.y,next.z,vy==0&&!lower));
    if(p.position().distanceToSqr(q)>.00002)accepted++;
    return false;
 }
 static boolean standOn(BlockPos target){
    if(Math.abs(target.getY()-p.getY())>1.1&&!p.blockPosition().equals(target)){
       var intermediate=new BlockPos(target.getX(),(int)Math.floor(p.getY())+(target.getY()>p.getY()?1:-1),target.getZ());
       if(lowerDry(p.serverLevel(),intermediate))return move(Vec3.atBottomCenterOf(intermediate),false);
    }
    return move(Vec3.atBottomCenterOf(target),false);
 }
 static BlockPos currentPortal(ServerLevel w,Vec3 pos){
    for(var b:BlockPos.betweenClosed(BlockPos.containing(pos).offset(-2,-2,-2),BlockPos.containing(pos).offset(2,3,2)))
       if(w.hasChunkAt(b)&&w.getBlockState(b).is(Blocks.NETHER_PORTAL))return b.immutable();
    return null;
 }
 static BlockPos outsidePortalStand(ServerLevel w,BlockPos door,Vec3 here) {
    var ax=w.getBlockState(door).getValue(net.minecraft.world.level.block.NetherPortalBlock.AXIS);
    for(int dy:new int[]{0,1,-1,-2,2})for(Direction d:ax==Direction.Axis.X?new Direction[]{Direction.SOUTH,Direction.NORTH}:new Direction[]{Direction.EAST,Direction.WEST}){
       var t=door.relative(d,2).above(dy);
       if(lowerDry(w,t)&&Vec3.atBottomCenterOf(t).distanceToSqr(here)<20)return t;
    }
    return null;
 }
 static java.util.List<BlockPos> dryRoute(ServerLevel w,BlockPos from,BlockPos to){
    var q=new java.util.ArrayDeque<BlockPos>();var parent=new java.util.HashMap<BlockPos,BlockPos>();var dist=new java.util.HashMap<BlockPos,Integer>();
    q.add(from);parent.put(from,null);dist.put(from,0);
    while(!q.isEmpty()&&parent.size()<2000){
      var n=q.removeFirst();var steps=dist.get(n);
      if(n.equals(to)){
        var a=new java.util.ArrayList<BlockPos>();for(var x=n;x!=null;x=parent.get(x))a.add(x);
        java.util.Collections.reverse(a);return a;
      }
      if(steps>=64)continue;
      for(Direction d:Direction.Plane.HORIZONTAL)for(int dy:Y_OFF){
        var x=n.relative(d).above(dy);
        if(parent.containsKey(x)||!lowerDry(w,x))continue;
        if(dy>0&&!w.getBlockState(n.above(2)).getCollisionShape(w,n.above(2)).isEmpty())continue;
        if(dy<0&&!w.getBlockState(x.above(2)).getCollisionShape(w,x.above(2)).isEmpty())continue;
        parent.put(x,n);dist.put(x,steps+1);q.add(x);
      }
    }
    return java.util.List.of();
 }
 static void setNativeCrouch(BlockPos target){
    var current=p.blockPosition();
    boolean crouch=nether.getBlockState(target.below()).is(Blocks.MAGMA_BLOCK)||nether.getBlockState(current.below()).is(Blocks.MAGMA_BLOCK);
    if(crouch!=p.isShiftKeyDown()){
       var action=crouch?net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket.Action.PRESS_SHIFT_KEY:net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket.Action.RELEASE_SHIFT_KEY;
       p.connection.handlePlayerCommand(new net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket(p,action));
       say("NATIVE_MAGMA_CROUCH "+crouch+" current="+current+" target="+target);
    }
 }
 @SubscribeEvent public static void observeDamage(net.minecraftforge.event.entity.living.LivingDamageEvent e){
   if(e.getEntity()==p) say("RETURN_DAMAGE nativeSource="+e.getSource().getMsgId()+" amount="+e.getAmount()+" age="+age+" index="+walkIndex);
 }
 @SubscribeEvent public static void tick(TickEvent.ServerTickEvent ev){
  if(ev.phase!=TickEvent.Phase.END||stage<=0)return;
  try{
   ck(++age<5200&&ow.getForcedChunks().isEmpty()&&nether.getForcedChunks().isEmpty(),"bounded stock ticket behavior");
   if(stage==1){
     if(age<35)return;
     frame=findFrame();
     if(frame==null){ck(age<500,"sealed compact footprint not native dry/supported after ordinary local load; never build a floor");return;}
     var start=frame.offset(2,0,5);
     p=join(ow,new GameProfile(PLAYER,"WallPortalSurvivor"),start);
     // Only the initial placement of a fresh actor is staged; survival movement after this never teleports.
     p.setGameMode(GameType.SURVIVAL);var first=Vec3.atBottomCenterOf(start);p.teleportTo(ow,first.x,first.y,first.z,0,0);
     scout.connection.disconnect(net.minecraft.network.chat.Component.literal("Natural site located"));
     p.getInventory().setItem(0,new ItemStack(Items.OBSIDIAN,14));
     p.getInventory().setItem(1,new ItemStack(Items.COBBLESTONE,6));
     p.getInventory().setItem(2,new ItemStack(Items.FLINT_AND_STEEL));
     p.getInventory().setItem(3,new ItemStack(Items.IRON_PICKAXE));
     initBuild(frame);say("NATURAL_OVERWORLD_PLATFORM "+frame+" no modified ground, starting inventory fixed 14 obsidian 6 removable cobble and flint");
     go(2);return;
   }
   ck(p.isAlive()&&p.getMaxHealth()==20&&!p.isCreative()&&!p.isSpectator()&&!p.getAbilities().flying,"same genuine Survival actor "+p.getUUID());
   if(stage==2){
      if(op==build.size()){go(3);return;}
      var b=build.get(op);var world=p.serverLevel();
      if(!chooseAndWalkStand(b.place(),true)){ck(age-since<190,"real physical scaff/stair approach "+b.preStand());return;}
      var hit=visibleFace(world,b.place());
      if(hit==null){replanWorkStand(b.place());return;}
      aimAt(hit);
      var mat=b.platform()?Items.COBBLESTONE:Items.OBSIDIAN;
      p.getInventory().selected=b.platform()?1:0;int before=p.getInventory().countItem(mat);
      var r=p.gameMode.useItemOn(p,world,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
      ck(r.consumesAction()&&world.getBlockState(b.place()).is(b.platform()?Blocks.COBBLESTONE:Blocks.OBSIDIAN)
          &&p.getInventory().countItem(mat)==before-1,"real BlockItem placement and exact one debit "+b.place());
      if(b.platform())scaff.add(b.place());
      say("PLACED "+mat+" "+b.place()+" actualFrom="+p.position()+" before="+before+" after="+p.getInventory().countItem(mat));
      op++;since=age;resetPlacementSearch();return;
   }
   if(stage==3){
      var target=frame.offset(1,1,0);
      if(!chooseAndWalkStand(target,true)){ck(age-since<180,"ordinary descent from temporary structure to ignition");return;}
      var hit=visibleFace(ow,target);if(hit==null){replanWorkStand(target);return;}
      aimAt(hit);
      p.getInventory().selected=2;
      var r=p.gameMode.useItemOn(p,ow,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
      ck(r.consumesAction()&&ow.getBlockState(target).is(Blocks.NETHER_PORTAL)&&p.getMainHandItem().getDamageValue()==1,
         "actual flint and steel lit genuine complete obsidian portal once");
      say("IGNITED original vanilla Overworld door="+target+" material 14/6 paid actual");
      go(4);return;
   }
   if(stage==4){
      if(p.level()==nether){
       netherIn=age;netherDoor=currentPortal(nether,p.position());ck(netherDoor!=null,"native Nether transfer must be alongside a real PortalForcer destination");
       say("NETHER_ARRIVAL same="+p.getUUID()+" actual="+p.position()+" realPortal="+netherDoor+" predicted ideal was (-237,32,-32), no imposed destination");
       go(5);return;
      }
      move(Vec3.atBottomCenterOf(frame.offset(1,1,0)),true);
      ck(age-since<440,"ordinary portal admission actual tick; no command fallback");
      return;
   }
   if(stage==5){
      var exit=outsidePortalStand(nether,netherDoor,p.position());ck(exit!=null,"actual auto destination safe adjacent natural stand unavailable");
      if(!standOn(exit)){ck(age-since<240,"ordinary native exit from actual Nether door");return;}
      walkRoute=dryRoute(nether,exit,SHORE.above());ck(!walkRoute.isEmpty(),"actual generated portal cannot reach exact natural shore via loaded dry route");
      say("ACTUAL_PATH_FROM_GENERATED_DOOR size="+walkRoute.size()+" arrivalExit="+exit+" start="+SHORE);walkIndex=0;go(6);return;
   }
   if(stage==11){
      ck(age-since<420,"bounded local ordinary actor tickets at prior shore");
      var shoreFoot=COLD_ROUTE[COLD_ROUTE.length-1];
      if(!nether.isPositionEntityTicking(shoreFoot))return;
      var support=nether.getBlockState(SHORE);
      if(age==1 || stableShore==0) say("NATIVE_SHORE_DIAGNOSTICS foot="+shoreFoot+" lip="+SHORE+" material="+support.getBlock()+" grounded="+p.onGround());
      ck(lowerDry(nether,shoreFoot)&&support.is(Blocks.NETHERRACK)
         &&Direction.Plane.HORIZONTAL.stream().anyMatch(q->nether.getFluidState(SHORE.relative(q)).is(net.minecraft.tags.FluidTags.LAVA)),
         "actual dry natural shore adjacent to lava remains intact");
      double sq=p.position().distanceToSqr(Vec3.atBottomCenterOf(shoreFoot));
      if(!p.blockPosition().equals(shoreFoot)||sq>.18){
         ck(Math.abs(p.getX()-shoreFoot.getX()-.5)<1.2&&Math.abs(p.getZ()-shoreFoot.getZ()-.5)<1.2,"actual actor stays next to shoreline");
         stableShore=0;standOn(shoreFoot);return;
      }
      if(!p.onGround()){stableShore=0;return;}
      if(++stableShore<4)return;
      say("NATURAL_SHORE_COLD_STABLE actor="+p.getUUID()+" feet="+p.position()+" sq="+sq+" hp="+p.getHealth()+" food="+p.getFoodData().getFoodLevel()+" noFoodSupplied=true");
      walkIndex=walkRoute.size()-2;go(7);return;
   }
   if(stage==10){
      ck(age<420,"bounded local ordinary actor tickets on prior saved start");
      if(!nether.isPositionEntityTicking(COLD_ROUTE[0]))return;
      ck(nether.getBlockState(netherDoor).is(Blocks.NETHER_PORTAL)&&lowerDry(nether,COLD_ROUTE[0]),"same original vanilla native nether portal and natural dry stance");
      walkIndex=0;go(6);return;
   }
   if(stage==6){
      if(walkIndex>=walkRoute.size()){
         ck(p.position().distanceToSqr(Vec3.atBottomCenterOf(SHORE.above()))<.18,"arrived natural lip on ordinary foot");
         ck(nether.getBlockState(SHORE).is(Blocks.NETHERRACK)&&Direction.Plane.HORIZONTAL.stream().anyMatch(d->nether.getFluidState(SHORE.relative(d)).is(net.minecraft.tags.FluidTags.LAVA)),"original shoreline still recognizable and unmodified");
         say("NATURAL_SHORE_REACHED actor="+p.getUUID()+" actualMoves="+accepted+" pathCells="+walkRoute.size());
         walkIndex=walkRoute.size()-2;go(7);return;
      }
      var wp=walkRoute.get(walkIndex);
      if(!nether.hasChunkAt(wp)){ck(age-since<1800,"normal travel tickets only");return;}
      ck(lowerDry(nether,wp),"cold verified outbound dry natural stance "+wp);
      setNativeCrouch(wp);
      if(standOn(wp)){say("WALK_OUT index="+walkIndex+" feet="+p.position()+" hp="+p.getHealth());walkIndex++;}
      ck(age-since<1800,"physical natural shore outbound route");
      return;
   }
   if(stage==7){
      if(walkIndex>=0){
         ck(p.getHealth()>=5.0f,"return pauses low health without a legal food supply");
         var wp=walkRoute.get(walkIndex);
         if(!nether.hasChunkAt(wp)){ck(age-since<1800,"ordinary return tickets only");return;}
         ck(lowerDry(nether,wp),"cold verified return dry natural stance "+wp);
         setNativeCrouch(wp);
         if(standOn(wp)){say("WALK_BACK index="+walkIndex+" feet="+p.position()+" hp="+p.getHealth());walkIndex--;}
         ck(age-since<1800,"actual return to portal route");return;
      }
      if(p.isOnPortalCooldown())return;
      go(8);return;
   }
   if(stage==8){
      if(p.level()==ow){
         ck(currentPortal(ow,p.position())!=null && p.position().distanceToSqr(Vec3.atBottomCenterOf(frame))<36,
            "actual mapped return to same constructed Overworld portal");
         say("RETURN_STOCK sameActor="+p.getUUID()+" actual="+p.position()+" originalFrame="+frame);resetPlacementSearch();go(9);return;
      }
      move(Vec3.atBottomCenterOf(netherDoor),true);
      ck(age-since<440,"return via same stock portal, no command fallback");
   }
   if(stage==9){
     if(p.level()!=ow){throw new IllegalStateException("possible portal recross; must first exit normally");}
     if(scaff.isEmpty()){
        say("END PASS genuine built Overworld portal, actual stock transfer and return, original natural Nether shore reached, same actor="+p.getUUID()+
            " native moves="+accepted+" temporary ordinary scaffolds dismantled");stage=-1;return;
     }
     if(breakTarget==null)breakTarget=scaff.stream().reduce((a,b)->b).orElseThrow();
     if(!chooseAndWalkStand(breakTarget,false)){ck(age-since<230,"actual stand for temporary scaffold cleanup");return;}
     var hit=visibleFaceFrom(ow,breakTarget,p.getEyePosition(),false);
     if(hit==null){replanWorkStand(breakTarget);return;}
     aimAt(hit);
     p.getInventory().selected=3;
     var a=net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK;
     if(breakSince==0){
        p.connection.handlePlayerAction(new net.minecraft.network.protocol.game.ServerboundPlayerActionPacket(a,breakTarget,hit.getDirection(),1+age));
        breakSince=age;return;
     }
     if(age-breakSince>=18&&ow.getBlockState(breakTarget).is(Blocks.COBBLESTONE)){
        var z=net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action.STOP_DESTROY_BLOCK;
        p.connection.handlePlayerAction(new net.minecraft.network.protocol.game.ServerboundPlayerActionPacket(z,breakTarget,hit.getDirection(),1+age));
     }
     if(ow.getBlockState(breakTarget).isAir()){
        say("REMOVED_TEMPORARY native actual Survival dig "+breakTarget);scaff.remove(breakTarget);breakTarget=null;breakSince=0;resetPlacementSearch();since=age;
     }else ck(age-breakSince<90,"real dig must remove experimental scaffold");
   }
  }catch(Throwable ex){stage=-1;say("END HOLD "+ex);ex.printStackTrace();}
 }
}
