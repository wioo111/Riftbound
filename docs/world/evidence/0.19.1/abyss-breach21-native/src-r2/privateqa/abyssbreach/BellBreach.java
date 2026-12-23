package privateqa.abyssbreach;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;

@Mod("abyssbreach21qa")
public final class BellBreach {
 static final UUID ID=UUID.fromString("33000000-0000-4000-8000-000000000001");
 static final String ACTOR="93e4f58880547b1365d8cb1a7d9a83688a01558f3ba74a9f7a6a74e51e539f5c";
 static final Vec3 BREACH_ENTRY=new Vec3(371.5,28,-534.5);
 static final Vec3 SURFACE=new Vec3(349.5,63,-535.5);
 static final BlockPos PANE=new BlockPos(367,29,-535), SOURCE=PANE.west(), DOWN=PANE.below(), SOLID=PANE.south();
 static final BlockPos CROSS=PANE.east(), CONTROL=SOLID.east(), GOOD_FEET=new BlockPos(365,35,-535);
 static final int[] LEGS={0,1,2,3,6,7,8,9};
 ServerLevel world;ServerPlayer player;Connection wire;EmbeddedChannel channel;
 int ticks,leg,step,input=1,started=-1,opened=-1,crossed=-1,wait,stuck,wet,minAir=300,nearEffectTicks,segments;
 int settle,stopAfter,stopIssued=-1;
 double distance;boolean active,dryFallback,waitEffectLogged;
 public BellBreach(){
    if(Boolean.getBoolean("abyssbreach21qa")){
        var bus=MinecraftForge.EVENT_BUS;bus.addListener(this::join);bus.addListener(this::tick);
    }
 }
 static void log(String record){System.out.println("ABYSS_BREACH21 "+record);}
 static void need(boolean a,String why){if(!a)throw new IllegalStateException(why);}
 void join(ServerStartedEvent e){
    var s=e.getServer();world=s.overworld();
    try{
      var root=s.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
      need(root.equals(root.toRealPath())&&root.getFileName().toString().equals("AbyssBreach21Synthetic")
           &&root.getParent().getFileName().toString().matches("breach-r[0-9]+")
           &&root.getParent().getParent().getFileName().toString().equals("qa-abyss21-breach"),"disposable copy required");
      var marker=root.getParent().resolve("private-breach21.sentinel");
      need(Files.isRegularFile(marker)&&!Files.isSymbolicLink(marker)&&Files.readAllLines(marker)
           .equals(List.of("RIFTSTRATA_PRIVATE_BREACH21_R2_FROM_R1",root.toString(),ACTOR)),"private sentinel incorrect");
      var save=s.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(ID+".dat");
      need(Files.isRegularFile(save)&&!Files.isSymbolicLink(save)
           &&HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(save))).equals(ACTOR),"not exact R2 player");
      need(world.getSeed()==12001&&world.players().isEmpty()&&world.getForcedChunks().isEmpty(),"wrong natural world or force tickets");
    }catch(java.io.IOException|java.security.NoSuchAlgorithmException t){throw new IllegalStateException(t);}
    player=new ServerPlayer(s,world,new GameProfile(ID,"Abyss33Route"));
    wire=new Connection(PacketFlow.SERVERBOUND);channel=new EmbeddedChannel(wire);
    wire.setProtocol(ConnectionProtocol.PLAY);channel.runPendingTasks();
    s.getPlayerList().placeNewPlayer(wire,player);s.getConnection().getConnections().add(wire);
    active=true;
    try{
      need(player.position().distanceTo(BREACH_ENTRY)<.0001&&player.gameMode.getGameModeForPlayer()==GameType.SURVIVAL
           &&player.getHealth()==20&&player.getAirSupply()==300,"same natural surface rejoin invalid");
      var carried=player.getEffect(MobEffects.CONDUIT_POWER);
      need(carried!=null&&carried.getDuration()==179,"actual R1 Conduit not present");
      leg=3; step=Path33.ROUTES[LEGS[leg]].length; waitEffectLogged=true;
      log("COLD_CONTINUATION from_r1=true prior_completed_legs=3 native_conduit_ticks="+carried.getDuration()+" position="+player.position()+" no_added_items_or_effects=true");
    }catch(Throwable t){finish("HOLD "+t);}
 }
 void drain(){
    channel.runPendingTasks();channel.runScheduledPendingTasks();
    for(int i=0;i<2048;i++){
      Object o=channel.readOutbound();if(o==null)break;
      if(o instanceof ClientboundPlayerPositionPacket p)player.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(p.getId()));
      if(o instanceof ClientboundKeepAlivePacket p)player.connection.handleKeepAlive(new ServerboundKeepAlivePacket(p.getId()));
      ReferenceCountUtil.release(o);
    }
 }
 void finish(String result){
    if(!active)return;
    active=false;log(result);
    world.getServer().getConnection().getConnections().remove(wire);
    world.getServer().getPlayerList().remove(player);channel.finishAndReleaseAll();log("READY_FOR_CLEAN_STOP");
 }
 void controls(){
    need(world.getChunkSource().getChunkNow(22,-34)!=null&&world.getChunkSource().getChunkNow(23,-34)!=null
         &&world.getForcedChunks().isEmpty(),"both chunks must be player-resident, no force tickets");
    var s=world.getFluidState(SOURCE);
    need(s.is(FluidTags.WATER)&&s.isSource()&&world.getBlockState(DOWN).is(Blocks.GLASS)
         &&world.getBlockState(SOLID).is(Blocks.PRISMARINE_BRICKS)&&world.getFluidState(SOLID).isEmpty(),
         "natural source or solid control changed");
 }
 void attack(){
    controls();
    need(world.getBlockState(PANE).is(Blocks.GLASS)&&world.getBlockState(CROSS).isAir()
         &&world.getBlockState(CONTROL).isAir()&&!player.isUnderWater(),"dry precondition missing");
    var eye=player.getEyePosition();
    var hit=world.clip(new ClipContext(eye,Vec3.atCenterOf(PANE),ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,player));
    need(hit.getType()==HitResult.Type.BLOCK&&hit.getBlockPos().equals(PANE)&&hit.getDirection()==Direction.EAST
         &&eye.distanceToSqr(hit.getLocation())<16,"native block ray misses pane");
    for(int i=0;i<9;i++)if(player.getInventory().getItem(i).isEmpty()){player.getInventory().selected=i;break;}
    need(player.getMainHandItem().isEmpty(),"ordinary empty-hand test");
    need(world.mayInteract(player,PANE)&&world.getWorldBorder().isWithinBounds(PANE),"native protection denies pane");
    float progress=world.getBlockState(PANE).getDestroyProgress(player,world,PANE);
    need(Float.isFinite(progress)&&progress>0&&progress<1,"invalid native destroy progress="+progress);
    stopAfter=(int)Math.ceil(1.0/progress)+2;
    need(stopAfter<=330,"native destroy timing unreasonable="+stopAfter);
    log("NATIVE_DIG_TIMING grounded="+player.onGround()+" eye_wet="+player.isEyeInFluid(FluidTags.WATER)+" progress="+progress+" held_ticks="+stopAfter);
    player.connection.handlePlayerAction(new ServerboundPlayerActionPacket(
         ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK,PANE,Direction.EAST,input++));
    started=ticks;
    log("NATIVE_BREAK_START ray=east hand=empty source="+SOURCE+" glass="+PANE+" dry_next_chunk="+CROSS);
 }
 boolean paidBreach(){
    if(started<0){
      if(settle<4&&!player.onGround()){
        settle++;var before=player.position();player.move(MoverType.SELF,new Vec3(0,-.03125,0));
        log("NATIVE_SETTLE landed="+player.onGround()+" delta="+player.position().subtract(before)+" eye_wet="+player.isEyeInFluid(FluidTags.WATER));return false;
      }
      attack();return false;
    }
    if(opened<0&&stopIssued<0&&ticks-started>=stopAfter&&world.getBlockState(PANE).is(Blocks.GLASS)){
      player.connection.handlePlayerAction(new ServerboundPlayerActionPacket(
           ServerboundPlayerActionPacket.Action.STOP_DESTROY_BLOCK,PANE,Direction.EAST,input++));
      stopIssued=ticks;log("NATIVE_BREAK_STOP held_ticks="+(ticks-started));
    }
    if(opened<0){
      if(world.getBlockState(PANE).is(Blocks.GLASS)){need(stopIssued<0||ticks-stopIssued<=30,"native glass breaking not observed after held progress="+stopAfter+" state="+world.getBlockState(PANE));return false;}
      opened=ticks;log("NATIVE_SINGLE_PANE_OPENED elapsed="+(opened-started)+" state="+world.getBlockState(PANE));
    }
    controls();
    var entered=world.getFluidState(CROSS);
    if(crossed<0&&entered.is(FluidTags.WATER)&&!entered.isSource()){
      crossed=ticks;
      log("NATIVE_CROSS_CHUNK_FLUID source_chunk=22,-34 flooded_chunk=23,-34 elapsed="+(ticks-opened)
           +" source_still_level0=true interior="+world.getBlockState(CROSS)+" lower_pane_intact=true end_wall_intact=true"
           +" protected_behind_solid_now="+world.getBlockState(CONTROL));
    }
    need(ticks-opened<=105,"no naturally flowing water reached the formerly dry neighboring chunk");
    return crossed>=0&&ticks-crossed>=20;
 }
 void tick(TickEvent.LevelTickEvent e){
    if(!active||e.phase!=TickEvent.Phase.END||e.level!=world)return;
    try{
      drain();ticks++;player.setDeltaMovement(Vec3.ZERO);
      need(player.getHealth()==20&&player.isAlive()&&ticks<2350,"oxygen route damage or time limit");
      if(ticks%20==0){
        player.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(player.getX(),player.getY(),player.getZ(),player.onGround()));
        world.getChunkSource().move(player);
      }
      if(ticks<60||!world.isPositionEntityTicking(player.blockPosition()))return;
      need(player.getActiveEffects().stream().allMatch(x->x.getEffect()==MobEffects.CONDUIT_POWER),"unexpected effects: no new potions or buffs");
      if(!waitEffectLogged){
        if(player.hasEffect(MobEffects.CONDUIT_POWER)){need(ticks<270,"saved potion did not naturally expire on surface");return;}
        waitEffectLogged=true;log("SAVED_EFFECT_NATURALLY_EXPIRED no_potions=true");
      }
      if(player.hasEffect(MobEffects.CONDUIT_POWER))nearEffectTicks++;
      if(player.isUnderWater())wet++;
      minAir=Math.min(minAir,player.getAirSupply());need(player.getAirSupply()>=36,"ordinary recovery safety hold");
      if(leg==LEGS.length){
        need(dryFallback&&crossed>=0&&player.position().distanceTo(SURFACE)<.07&&!player.isUnderWater()
             &&player.getAirSupply()>=295&&world.getForcedChunks().isEmpty(),"dry recovery and surface not proved");
        finish("PASS same_surface="+player.position()+" min_air="+minAir+" hp=20 wet_ticks="+wet+" distance="+distance
             +" completed_legs="+segments+" natural_conduit_effect_ticks_seen="+nearEffectTicks+" no_added_effects=true");return;
      }
      var route=Path33.ROUTES[LEGS[leg]];
      if(step==route.length){
        if(leg==3){if(!paidBreach())return;}
        else {
          need(!player.isUnderWater(),"expected still-dry stop missing");
          if(player.getAirSupply()<295&&wait++<110)return;
          need(player.getAirSupply()>=295,"natural oxygen support did not recover");
        }
        if(leg==4){
          need(player.blockPosition().equals(GOOD_FEET)&&world.getBlockState(GOOD_FEET).isAir()
               &&world.getBlockState(GOOD_FEET.above()).isAir(),"other bell dry route missing");
          dryFallback=true;log("RETREAT dry_third_bell="+GOOD_FEET+" oxygen="+player.getAirSupply()+" wall_damaged_elsewhere=true");
        }
        log("ROUTE_LEG "+leg+" pos="+player.blockPosition()+" air="+player.getAirSupply());leg++;step=0;wait=0;segments++;return;
      }
      int[] v=route[step];var goal=Vec3.atBottomCenterOf(new BlockPos(v[0],v[1],v[2]));
      var delta=goal.subtract(player.position());
      if(delta.length()<.055){step++;return;}
      var move=delta.length()>.20?delta.normalize().scale(.20):delta;
      var prior=player.position();player.move(MoverType.SELF,move);
      double d=player.position().distanceTo(prior);distance+=d;
      if(d<Math.min(.04,move.length()/2))need(++stuck<=14,"native collision at "+goal);else stuck=0;
    }catch(Throwable t){t.printStackTrace();finish("HOLD "+t);}
 }
}
