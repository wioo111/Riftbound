package privateqa.focuswall;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.*;
import net.minecraft.commands.Commands;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.*;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import dev.riftstrata.progression.PlayerProgression;
@Mod("privatefocuswallqa") @Mod.EventBusSubscriber(modid="privatefocuswallqa")
public final class FocusWall {
 private static final UUID ID=UUID.fromString("81d817ca-f972-4c4d-b1e2-26cc5c4d4287");
 private static ServerPlayer p;
 private static ServerLevel w;
 private static EmbeddedChannel wire;
 private static Connection c;
 private static BlockPos room, shore;
 private static int age, stage, checks;
 private static long phaseAt;
 private record Text(String key,List<String> args){}
 static void check(boolean ok,String note){if(!ok)throw new AssertionError(note);System.out.println("FOCUSWALL_CASE "+(++checks)+" "+note);}
 @SubscribeEvent public static void command(RegisterCommandsEvent e){
  e.getDispatcher().register(Commands.literal("focuswallnativeqa").requires(s->s.hasPermission(4)&&Boolean.getBoolean("riftstrata.qa.focuswall"))
   .executes(ctx->{var server=ctx.getSource().getServer();w=server.overworld();
    var path=server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
    if(!path.getFileName().toString().equals("FocusWallSynthetic"))throw new IllegalStateException("Private synthetic world only: "+path);
    var spawn=w.getSharedSpawnPos();room=new BlockPos(spawn.getX(),Math.min(178,Math.max(105,spawn.getY()+10)),spawn.getZ());
    p=new ServerPlayer(server,w,new GameProfile(ID,"focuswall_probe"));
    p.moveTo(room.getX()+.5,room.getY(),room.getZ()+.5,-90,0);
    c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();
    server.getPlayerList().placeNewPlayer(c,p);server.getConnection().getConnections().add(c);
    p.setGameMode(GameType.SURVIVAL);p.setInvulnerable(true);p.setNoGravity(true);
    p.connection.teleport(p.getX(),p.getY(),p.getZ(),-90,0);
    return 1;}));
 }
 static List<Text> drain(){
  var out=new ArrayList<Text>(); wire.runPendingTasks();Object packet;
  while((packet=wire.readOutbound())!=null){try{
   if(packet instanceof ClientboundPlayerPositionPacket pp)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(pp.getId()));
   else if(packet instanceof ClientboundKeepAlivePacket pp)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(pp.getId()));
   else if(packet instanceof ClientboundSystemChatPacket q&&q.overlay()&&q.content().getContents() instanceof TranslatableContents t)
     out.add(new Text(t.getKey(),Arrays.stream(t.getArgs()).map(String::valueOf).toList()));
  }finally{ReferenceCountUtil.release(packet);}}
  return out;
 }
 static ItemStack held(){return p.getMainHandItem();}
 static InteractionResult use(){return p.gameMode.useItem(p,w,held(),InteractionHand.MAIN_HAND);}
 static void focusFail(String key,String... args){
  drain();var old=held().copy();float mana=PlayerProgression.getMana(p);var result=use();var actual=drain();
  check(result==InteractionResult.FAIL&&actual.equals(List.of(new Text(key,List.of(args))))&&ItemStack.matches(old,held())&&PlayerProgression.getMana(p)==mana
   &&!p.getCooldowns().isOnCooldown(held().getItem()),"focus "+key+" args="+actual+" result="+result+" retained="+ItemStack.matches(old,held())+" mana="+mana);
 }
 static void gaze(){p.moveTo(room.getX()+.5,room.getY(),room.getZ()+.5,-90,0);p.setDeltaMovement(Vec3.ZERO);}
 static void pool(){
  for(int x=-2;x<=6;x++)for(int z=-2;z<=2;z++){
   w.setBlockAndUpdate(room.offset(x,-1,z),Blocks.STONE.defaultBlockState());
   for(int y=0;y<=2;y++)w.setBlockAndUpdate(room.offset(x,y,z),Blocks.WATER.defaultBlockState());
  }
 }
 static Object encounter(){
  try{
   var type=Class.forName("dev.riftstrata.encounter.EncounterSavedData");
   var f=type.getDeclaredMethod("peek",ServerLevel.class,String.class);f.setAccessible(true);
   var data=f.invoke(null,w,"wall_of_flesh");
   return data==null?null:((net.minecraft.world.level.saveddata.SavedData)data).save(new net.minecraft.nbt.CompoundTag());
  }catch(ReflectiveOperationException ex){throw new IllegalStateException(ex);}
 }
 static void wallClick(BlockPos block,Direction dir,String key,boolean consumes){
  drain();var before=held().copy();var old=encounter();
  Vec3 hit=Vec3.atCenterOf(block).add(dir.getStepX()*.5,dir.getStepY()*.5,dir.getStepZ()*.5);
  var result=p.gameMode.useItemOn(p,w,held(),InteractionHand.MAIN_HAND,new BlockHitResult(hit,dir,block,false));
  var actual=drain();
  check(result.consumesAction()==consumes&&actual.equals(key==null?List.of():List.of(new Text(key,List.of())))
    &&ItemStack.matches(before,held())&&Objects.equals(old,encounter()),
    "wall "+dir+" "+block+" overlay="+actual+" result="+result+" untouched="+ItemStack.matches(before,held())+" scheduler unchanged="+Objects.equals(old,encounter()));
 }
 static void run(){
  if(++age>480)throw new AssertionError("fixture never stabilized stage="+stage);
  drain();
  switch(stage){
   case 0->{
    if(age<25||!w.hasChunkAt(room.offset(6,0,2)))return;
    w.setBlockAndUpdate(room.below(),Blocks.STONE.defaultBlockState());
    for(int y=0;y<=2;y++)w.setBlockAndUpdate(room.above(y),Blocks.AIR.defaultBlockState());gaze();
    var focus=BuiltInRegistries.ITEM.get(new ResourceLocation("riftstrata","abyssal_focus"));
    check(focus!=Items.AIR,"native Abyssal Focus registry item");
    p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(focus));
    focusFail("riftstrata.wyrm.focus.submerge");
    var boat=new Boat(w,p.getX(),p.getY(),p.getZ());w.addFreshEntity(boat);
    check(p.startRiding(boat,true),"native mount boundary");
    focusFail("riftstrata.wyrm.focus.dismount");p.stopRiding();boat.discard();gaze();
    pool();w.setBlockAndUpdate(room.east(),Blocks.STONE.defaultBlockState());phaseAt=w.getGameTime();stage=1;
   }
   case 1->{
    if(w.getGameTime()-phaseAt<12||!p.isUnderWater()){gaze();return;}
    gaze();focusFail("riftstrata.wyrm.focus.water");
    w.setBlockAndUpdate(room.east(),Blocks.WATER.defaultBlockState());gaze();
    phaseAt=w.getGameTime();stage=2;
   }
   case 2->{
    if(w.getGameTime()-phaseAt<4)return;
    gaze();check(p.isUnderWater(),"eye actually in water for both mana cases");
    check(PlayerProgression.getMana(p)==20&&PlayerProgression.tryConsumeMana(p,5)&&PlayerProgression.getMana(p)==15,
     "native unaided maximum20 and charge reduces to15");
    focusFail("riftstrata.progression.insufficient","5");
    var enchant=BuiltInRegistries.ENCHANTMENT.get(new ResourceLocation("riftstrata","mana_efficiency"));
    check(enchant!=null,"native efficiency enchantment registry");
    held().enchant(enchant,3);var oldDamage=held().getDamageValue();
    var cast=use();var bad=drain();
    check(cast.consumesAction()&&bad.isEmpty()&&p.getCooldowns().isOnCooldown(held().getItem())
      &&Math.abs(PlayerProgression.getMana(p)-1)<.0001&&held().getDamageValue()==oldDamage+1,
      "efficiency III real cast consumes14 of15 and one durability, applies cooldown: "+cast+" "+bad+" "+PlayerProgression.getMana(p));
    for(int x=-2;x<=6;x++)for(int z=-2;z<=2;z++)for(int y=0;y<=2;y++)
      w.setBlockAndUpdate(room.offset(x,y,z),Blocks.AIR.defaultBlockState());
    gaze();phaseAt=w.getGameTime();stage=4;
   }
   case 4->{
    if(w.getGameTime()-phaseAt<6)return;
    gaze();
    var well=BuiltInRegistries.ITEM.get(new ResourceLocation("riftstrata","deep_well_staff"));
    check(well!=Items.AIR,"native Deep Well registry item");
    p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(well));
    PlayerProgression.restoreMana(p,40);
    check(Math.abs(PlayerProgression.getMana(p)-20)<.0001,"Deep Well precondition real cap is20");
    focusFail("riftstrata.wild_weapons.deep_well_no_target");
    var hostile=Objects.requireNonNull(net.minecraft.world.entity.EntityType.ZOMBIE.create(w));
    hostile.setNoAi(true);hostile.setNoGravity(true);
    var point=room.east(4);hostile.moveTo(point.getX()+.5,point.getY(),point.getZ()+.5,0,0);
    hostile.setDeltaMovement(Vec3.ZERO);hostile.setPersistenceRequired();
    check(w.addFreshEntity(hostile)&&hostile.isAlive()&&p.hasLineOfSight(hostile),"living registered small target in open four blocks ahead");
    try {
      int before=held().getDamageValue();var cast=use();var sent=drain();
      check(cast.consumesAction()&&sent.isEmpty()&&Math.abs(PlayerProgression.getMana(p)-8)<.0001
        &&held().getDamageValue()==before+1&&p.getCooldowns().isOnCooldown(well)
        &&hostile.getDeltaMovement().x<-.2&&hostile.getDeltaMovement().y>0,
        "actual Deep Well pulls without rejection, 20->8 mana, one durability and cooldown; target velocity "+hostile.getDeltaMovement()+" overlays "+sent);
    }finally{hostile.discard();}
    w=w.getServer().getLevel(Level.NETHER);shore=new BlockPos(8,100,8);
    p.teleportTo(w,shore.getX()-1.5,shore.getY()+1,shore.getZ()+.5,-90,0);
    p.setNoGravity(true);p.setDeltaMovement(Vec3.ZERO);phaseAt=w.getGameTime();stage=3;
   }
   case 3->{
    if(w.getGameTime()-phaseAt<15||!w.hasChunkAt(shore.offset(16,0,0)))return;
    var off=shore.west(2);
    w.setBlockAndUpdate(shore,Blocks.NETHERRACK.defaultBlockState());
    w.setBlockAndUpdate(shore.east(),Blocks.LAVA.defaultBlockState());
    w.setBlockAndUpdate(off,Blocks.NETHERRACK.defaultBlockState());
    for(var d:Direction.Plane.HORIZONTAL)if(!off.relative(d).equals(shore)){
      w.setBlockAndUpdate(off.relative(d),Blocks.BLACKSTONE.defaultBlockState());
    }
    for(int z=-2;z<=2;z++)for(int y=-2;y<=11;y++)
      w.setBlockAndUpdate(shore.offset(12,y,z),Blocks.OBSIDIAN.defaultBlockState());
    p.setOnGround(true);p.setShiftKeyDown(true);p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.GHAST_TEAR));
    wallClick(off,Direction.NORTH,null,false);
    wallClick(shore,Direction.NORTH,"riftstrata.wall.shore_face",false);
    wallClick(shore,Direction.UP,"riftstrata.wall.shore_clearance",true);
    finish(true);
   }
   default->throw new AssertionError("invalid fixture stage");
  }
 }
 @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e){
  if(p==null||e.phase!=TickEvent.Phase.END)return;
  try{run();}catch(Throwable t){t.printStackTrace();finish(false);}
 }
 static void finish(boolean pass){
  System.out.println((pass?"FOCUSWALL_PASS ":"FOCUSWALL_HOLD ")+"checked="+checks);
  var server=w.getServer();server.getConnection().getConnections().remove(c);server.getPlayerList().remove(p);wire.finishAndReleaseAll();p=null;
 }
}

