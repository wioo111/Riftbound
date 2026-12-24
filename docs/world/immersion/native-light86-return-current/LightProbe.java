package privateqa.light86;
import java.util.*;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.*;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;
@Mod("light86qa") public final class LightProbe {
 static final UUID ID=UUID.fromString("86000000-0000-4000-8000-000000000086");
 static final int CX=-27,CZ=-671;
 final String mode=System.getProperty("light86.mode","");
 ServerLevel w;ServerPlayer p;EmbeddedChannel wire;Connection conn;PoolElementStructurePiece root;
 BlockPos exterior,bank,firstWater;Direction seaLocal;int lane;
 String initialDigest=""; int phase,age,t,wi,stall,moves,up,down,waterDistance,boatMoves,gravityMoves;long waitStart,waitDay;
 List<BlockPos> route=List.of();Boat boat;List<BlockPos> waterLine=List.of();
 static void ck(boolean b,String m){if(!b)throw new IllegalStateException(m);}
 static void log(String s){System.out.println("NATIVE_LIGHT86 "+s);}
 public LightProbe(){if(Boolean.getBoolean("light86.native")){MinecraftForge.EVENT_BUS.addListener(this::start);MinecraftForge.EVENT_BUS.addListener(this::tick);}}
 BlockPos at(int x,int y,int z){return root.getPosition().offset(StructureTemplate.transform(new BlockPos(x,y,z),Mirror.NONE,root.getRotation(),BlockPos.ZERO));}
 BlockPos edge(Direction d,int l,int n,int y){if(d==Direction.NORTH)return at(l,y,-n);if(d==Direction.SOUTH)return at(l,y,6+n);if(d==Direction.WEST)return at(-n,y,l);if(d==Direction.EAST)return at(6+n,y,l);throw new IllegalArgumentException();}
 boolean loaded(BlockPos q){return w.getChunkSource().getChunkNow(q.getX()>>4,q.getZ()>>4)!=null;}
 boolean ladder(BlockPos q){return loaded(q)&&w.getBlockState(q).is(Blocks.LADDER)&&w.getFluidState(q).isEmpty();}
 boolean dry(BlockPos q){return loaded(q)&&w.getFluidState(q).isEmpty()&&w.getBlockState(q).getCollisionShape(w,q).isEmpty();}
 boolean stand(BlockPos q){return dry(q)&&dry(q.above())&&loaded(q.below())&&w.getFluidState(q.below()).isEmpty()&&w.getBlockState(q.below()).isFaceSturdy(w,q.below(),Direction.UP);}
 boolean sea(BlockPos q){return loaded(q)&&loaded(q.below())&&w.getBlockState(q).is(Blocks.WATER)&&w.getFluidState(q).isSource()&&w.getFluidState(q.below()).isSource()&&w.getBlockState(q.above()).isAir();}
 void start(ServerStartedEvent e){try{
  var s=e.getServer();w=s.overworld();ck(Set.of("resume","night").contains(mode)&&s.getWorldPath(LevelResource.ROOT).normalize().getFileName().toString().equals("Light86Synthetic")&&w.getSeed()==3069&&w.getForcedChunks().isEmpty()&&w.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT),"isolated same seed normal day cycle");
  ck(w.getChunkSource().getGenerator() instanceof net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator noise&&noise.stable(net.minecraft.world.level.levelgen.NoiseGeneratorSettings.OVERWORLD),"actual stable default Overworld noise generator, never flat");
  ck(java.nio.file.Files.exists(s.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(ID+".dat")),"new warm or exact cold actor");
  p=new ServerPlayer(s,w,new GameProfile(ID,"Light86QA"));conn=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(conn);conn.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();s.getPlayerList().placeNewPlayer(conn,p);s.getConnection().getConnections().add(conn);
  {ck(p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&p.isAlive()&&p.getHealth()==20
       &&p.position().distanceTo(new Vec3(-417.49916492025346,78.0,-10731.47922514474))<.01
       &&p.getInventory().getItem(1).is(Items.OAK_BOAT)&&p.getInventory().getItem(1).getCount()==1
       &&p.getInventory().items.stream().filter(x->!x.isEmpty()).count()==1
       &&p.getInventory().armor.stream().allMatch(ItemStack::isEmpty)&&p.getOffhandItem().isEmpty(),"same persisted R3 roof survivor and boat, redstone already consumed");
      initialDigest=digest();p.connection.handlePlayerCommand(new ServerboundPlayerCommandPacket(p,ServerboundPlayerCommandPacket.Action.RELEASE_SHIFT_KEY));
      w.getChunkSource().move(p);log("START private exact R3 roof survivor "+p.position()+" day="+w.getDayTime()+" digest="+initialDigest);}

  next(1);
 }catch(Throwable x){hold(x);}}
 void drain(){wire.runPendingTasks();Object q;while((q=wire.readOutbound())!=null)try{if(q instanceof ClientboundPlayerPositionPacket pos)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(pos.getId()));else if(q instanceof ClientboundKeepAlivePacket ping)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(ping.getId()));}finally{ReferenceCountUtil.release(q);}}
 boolean findRoot(){var ch=w.getChunkSource().getChunkNow(CX,CZ);if(ch==null)return false;var type=w.registryAccess().registryOrThrow(Registries.STRUCTURE).get(new ResourceLocation("riftstrata","facility/coastal_lighthouse"));var start=ch.getStartForStructure(type);if(start==null||!start.isValid())return false;ck(start.getPieces().size()==1&&start.getPieces().get(0) instanceof PoolElementStructurePiece,"one native lighthouse root");root=(PoolElementStructurePiece)start.getPieces().get(0);ck(root.getElement().toString().contains("coastal_lighthouse_narrow")&&root.getBoundingBox().getYSpan()==21,"actual current narrow lighthouse");return true;}
 // Finite already loaded local terrain walk search. Never ask world to generate a block.
 List<BlockPos> path(BlockPos from,BlockPos to){var q=new ArrayDeque<BlockPos>();var prev=new HashMap<BlockPos,BlockPos>();q.add(from);prev.put(from,from);var bb=root.getBoundingBox();
 while(!q.isEmpty()&&prev.size()<=512){BlockPos s=q.remove();if(s.equals(to)){var out=new ArrayList<BlockPos>();while(!s.equals(from)){out.add(s);s=prev.get(s);}Collections.reverse(out);return out;}
  for(var dir:Direction.Plane.HORIZONTAL)for(int dy:new int[]{0,1,-1}){var n=s.relative(dir).offset(0,dy,0);if(n.getX()<bb.minX()-10||n.getX()>bb.maxX()+10||n.getZ()<bb.minZ()-10||n.getZ()>bb.maxZ()+10||Math.abs(n.getY()-root.getPosition().getY()-1)>4||prev.containsKey(n)||!stand(n))continue;
   if(dy>0&&!dry(s.above(2)))continue;if(dy<0&&!dry(n.above(2)))continue;prev.put(n,s);q.add(n);}}
 return List.of();}
 void chooseExterior(){for(var side:Direction.Plane.HORIZONTAL)for(int l:new int[]{2,3})for(int y=0;y<=2;y++){var x=edge(side,l,3,y);if(!stand(x))continue;var way=path(x,at(3,1,2));if(!way.isEmpty()){exterior=x;route=way;log("TRUE_EXTERIOR "+x+" dry steps="+way.size());return;}}throw new IllegalStateException("no actual local natural exterior route");}
 void chooseSea(){int surface=w.getSeaLevel()-1-root.getPosition().getY();for(var side:Direction.Plane.HORIZONTAL)for(int l:new int[]{2,3,4}){var line=new ArrayList<BlockPos>();for(int d=1;d<=32;d++){var p=edge(side,l,d,surface);if(sea(p))line.add(p);else if(!line.isEmpty()||d>=5)break;}
  if(line.size()<12)continue;var first=line.get(0);for(var dir:Direction.Plane.HORIZONTAL){var sidePos=first.relative(dir);for(int yy=first.getY()+1;yy<=first.getY()+3;yy++){var b=sidePos.atY(yy);if(!stand(b))continue;var way=path(exterior,b);if(way.isEmpty()&&!exterior.equals(b))continue;seaLocal=side;lane=l;bank=b;firstWater=first;waterLine=List.copyOf(line);route=way;log("TRUE_WATER_ROUTE bank="+b+" first="+first+" length="+line.size()+" localSide="+seaLocal+" lane="+lane);return;}}}
 throw new IllegalStateException("no actual bounded dry bank and 12 connected natural water cells");}
 void holdLadder(boolean yes){if(p.isShiftKeyDown()!=yes)p.connection.handlePlayerCommand(new ServerboundPlayerCommandPacket(p,yes?ServerboundPlayerCommandPacket.Action.PRESS_SHIFT_KEY:ServerboundPlayerCommandPacket.Action.RELEASE_SHIFT_KEY));ck(p.isShiftKeyDown()==yes,"native shift");}
 void next(int n){phase=n;t=0;wi=stall=0;}
 void go(int n,List<BlockPos> path){route=path;next(n);}
 List<BlockPos> reversed(List<BlockPos> a){var b=new ArrayList<>(a);Collections.reverse(b);return b;}
 boolean walk(){if(wi==route.size())return true;var target=route.get(wi);ck(loaded(target)&&++stall<80,"bounded actual waypoint "+target+" pos="+p.position());
  boolean climb=p.onClimbable()||ladder(target)||ladder(target.below());boolean lip=climb&&target.getY()==root.getPosition().getY()+15&&target.equals(at(1,15,2));
  ck((dry(target)||ladder(target))&&(dry(target.above())||ladder(target.above()))&&(stand(target)||climb),"actual feet/head/support "+target);
  Vec3 old=p.position(),aim=Vec3.atBottomCenterOf(target);
  BlockPos rung=ladder(target)?target:ladder(target.below())?target.below():null;
  if(rung!=null){
    // The actual ladder shape is attached on the opposite side from its FACING.
    // Move into the real open face before descending; even millimeter overlap
    // against the rung collision would otherwise make preflight reject gravity.
    Direction face=w.getBlockState(rung).getValue(LadderBlock.FACING);
    aim=aim.add(face.getStepX()*.12,0,face.getStepZ()*.12);
  }
  Vec3 d=aim.subtract(old),flat=d.multiply(1,0,1);
  if(rung!=null&&d.y<-.05&&flat.lengthSqr()>1e-6){
    holdLadder(false);
    Vec3 step=flat.normalize().scale(Math.min(.14,flat.length()));
    ck(w.noCollision(p,p.getBoundingBox().move(step)),"real open ladder facing horizontal clearance");
    p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(old.x+step.x,old.y,old.z+step.z,p.onGround()));
    if(p.position().distanceToSqr(old)<1e-10){p.move(net.minecraft.world.entity.MoverType.PLAYER,step);ck(w.noCollision(p,p.getBoundingBox()),"native ladder alignment collision");}
    if(p.position().distanceToSqr(old)>1e-10){moves++;log("LADDER_NATIVE_ALIGN face="+w.getBlockState(rung).getValue(LadderBlock.FACING)+" from="+old+" actual="+p.position()+" goal="+aim);}
    return false;
  }
  if(flat.lengthSqr()<.012&&Math.abs(d.y)<.17){if(!ladder(target)&&stand(target)){holdLadder(false);p.move(net.minecraft.world.entity.MoverType.PLAYER,new Vec3(0,-.20,0));}log("NATIVE_STAND "+phase+" "+target+" actual="+p.position());wi++;stall=0;return wi==route.size();}
  boolean descend=d.y<-.05;if(climb&&!descend)holdLadder(true);else holdLadder(false);
  double dy=d.y>.05?Math.min(climb?.20:.40,d.y+.03):descend&&flat.lengthSqr()<.014?Math.max(climb?-.14:-.20,d.y):0;
  if(lip&&p.onClimbable()&&flat.lengthSqr()>=.012)dy=Math.min(.20,Math.max(0,target.getY()+.14-old.y));
  var dest=old.add(flat.lengthSqr()<.012?Vec3.ZERO:flat.normalize().scale(Math.min(.14,flat.length()))).add(0,dy,0);
  if(!w.noCollision(p,p.getBoundingBox().move(dest.subtract(old)))){if(dy<=0){if(stall%10==0)log("LADDER_BLOCKED actual collision target="+target+" facingOffset="+aim+" old="+old+" dy="+dy);return false;}dest=old.add(0,dy,0);if(!w.noCollision(p,p.getBoundingBox().move(dest.subtract(old))))return false;}
  p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(dest.x,dest.y,dest.z,dy==0&&!descend&&!climb));
  // At the top of the open ladder, a networkless actor can retain the previous grounded client state.
  // Apply the same bounded native collision motion as a client gravity step only when the packet did not move.
  // Never set position directly, bypass collision, alter terrain, or use velocity injection.
  if(climb&&descend&&dy<0&&p.position().distanceToSqr(old)<.00002&&flat.lengthSqr()<.014){
    ck(!p.isShiftKeyDown()&&w.noCollision(p,p.getBoundingBox().move(0,dy,0)),"released crouch and genuinely clear downward space");
    p.move(net.minecraft.world.entity.MoverType.PLAYER,new Vec3(0,dy,0));
    ck(w.noCollision(p,p.getBoundingBox()),"native post-gravity collision");
    if(p.getY()<old.y-.004){gravityMoves++;p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),false));}
    if(stall%10==0)log("LADDER_DESCENT_DIAGNOSTIC y="+p.getY()+" target="+target+" shift="+p.isShiftKeyDown()+" onClimbable="+p.onClimbable()+" onGround="+p.onGround()+" gravityMoves="+gravityMoves);
  }
  if(p.position().distanceToSqr(old)>.00002){moves++;if(climb&&dy>0)up++;if(climb&&dy<0)down++;}return false;}
 List<BlockPos> upRoof(){var r=new ArrayList<BlockPos>();for(int y=1;y<=15;y++)r.add(at(2,y,2));r.add(at(1,15,2));r.add(at(1,15,3));r.add(at(1,15,4));r.add(at(2,15,4));r.add(at(3,15,4));return r;}
 List<BlockPos> roofReturn(){var r=new ArrayList<BlockPos>();for(var p:List.of(at(2,15,4),at(1,15,4),at(1,15,3),at(1,15,2),at(2,15,2)))r.add(p);for(int y=14;y>=1;y--)r.add(at(2,y,2));r.add(at(3,1,2));return r;}
 List<BlockPos> lamps(){return List.of(at(2,16,3),at(3,16,2),at(4,16,3));}
 boolean allLamps(boolean on){for(var p:lamps()){if(!loaded(p)||!w.getBlockState(p).is(Blocks.REDSTONE_LAMP)||w.getBlockState(p).getValue(BlockStateProperties.LIT)!=on)return false;}return true;}
 BlockHitResult ray(BlockPos pos){Vec3 eye=p.getEyePosition(),target=Vec3.atCenterOf(pos).add(0,.49,0);var hit=w.clip(new ClipContext(eye,target,ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));ck(hit.getType()==HitResult.Type.BLOCK&&hit.getBlockPos().equals(pos)&&hit.getDirection()==Direction.UP&&eye.distanceToSqr(hit.getLocation())<=20.25,"actual repair top face "+hit);return hit;}
 String digest(){try{return HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(p.getInventory().save(new net.minecraft.nbt.ListTag()).toString().getBytes(java.nio.charset.StandardCharsets.UTF_8)));}catch(Exception e){throw new IllegalStateException(e);}}
 void aim(Vec3 v){Vec3 d=v.subtract(p.getEyePosition());float yaw=(float)Math.toDegrees(Math.atan2(-d.x,d.z)),pitch=(float)-Math.toDegrees(Math.atan2(d.y,d.horizontalDistance()));p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Rot(yaw,pitch,p.onGround()));}
 boolean seeLamp(){for(var lp:lamps()){if(!loaded(lp))continue;var h=w.clip(new ClipContext(p.getEyePosition(),Vec3.atCenterOf(lp),ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));if(h.getType()==HitResult.Type.BLOCK&&h.getBlockPos().equals(lp)&&w.getBlockState(lp).getValue(BlockStateProperties.LIT)&&w.getBrightness(net.minecraft.world.level.LightLayer.BLOCK,lp)==15){log("NIGHT_NATIVE_LOS lit native lamp="+lp+" distance="+p.getEyePosition().distanceTo(Vec3.atCenterOf(lp))+" blocklight15 day="+w.getDayTime());return true;}}return false;}
 boolean boatStep(BlockPos q){ck(p.getVehicle()==boat&&boat.getControllingPassenger()==p&&sea(q),"occupied boat and actual water corridor");Vec3 old=boat.position(),dest=Vec3.atBottomCenterOf(q);Vec3 flat=dest.subtract(old).multiply(1,0,1);if(flat.lengthSqr()<.04)return true;Vec3 step=flat.normalize().scale(Math.min(.15,flat.length()));Vec3 moved=old.add(step);ck(w.noCollision(boat,boat.getBoundingBox().move(step)),"actual unobstructed boat water movement");float yaw=(float)Math.toDegrees(Math.atan2(-step.x,step.z));p.connection.handlePaddleBoat(new ServerboundPaddleBoatPacket(true,true));var buf=new FriendlyByteBuf(Unpooled.buffer());try{buf.writeDouble(moved.x);buf.writeDouble(moved.y);buf.writeDouble(moved.z);buf.writeFloat(yaw);buf.writeFloat(0);p.connection.handleMoveVehicle(new ServerboundMoveVehiclePacket(buf));}finally{buf.release();}if(boat.position().distanceTo(old)>.01)boatMoves++;return false;}
 void tick(TickEvent.ServerTickEvent e){if(e.phase!=TickEvent.Phase.END||phase==0)return;try{p.doTick();drain();t++;age++;ck(age<(mode.equals("resume")?1200:15000)&&p.isAlive()&&p.getHealth()>=9&&w.getForcedChunks().isEmpty()&&w.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT),"native safety/time");if(age%20==0&&p.getVehicle()==null){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));w.getChunkSource().move(p);}
 switch(phase){
 case 1:if(t<20)return;if(!findRoot()){if(t%100==0)log("TARGET_WAIT tick="+t+" FULL="+(w.getChunkSource().getChunkNow(CX,CZ)!=null)+" player="+p.position()+" gameTime="+w.getGameTime());ck(t<800,"no true fixed natural root in actual stable noise");return;}{
      ck(allLamps(true)&&w.getBlockState(at(3,16,3)).is(Blocks.REDSTONE_BLOCK)&&digest().equals(initialDigest),"same repaired cold lighthouse and unchanged original boat");
      for(var lp:lamps())ck(w.getBrightness(net.minecraft.world.level.LightLayer.BLOCK,lp)==15,"reloaded native light");
      for(int y=1;y<=14;y++)ck(ladder(at(2,y,2)),"original dry rung "+y);
      ck(root.getPosition().equals(new BlockPos(-420,63,-10730))&&root.getRotation()==Rotation.COUNTERCLOCKWISE_90,"same genuine R2 natural root");
      ck(p.getX()>-417.8&&p.getX()<-417.2&&p.getZ()>-10731.8&&p.getZ()<-10731.2&&p.getY()>63.9&&p.getY()<=78.2,"same saved roof/open shaft no relocation");
      exterior=new BlockPos(-423,64,-10732);ck(stand(exterior),"original R2 exterior dry support");
      holdLadder(false);var downRoute=new ArrayList<BlockPos>();for(int y=Math.min(14,p.blockPosition().getY()-63);y>=1;y--)downRoute.add(at(2,y,2));downRoute.add(at(3,1,2));
      log("COLD_ROOF_READY "+p.position()+" three original lamps light15 unchanged inventory "+initialDigest);
      go(5,downRoute);
    }break;
 case 5:if(walk()){var exit=path(p.blockPosition(),exterior);ck(!exit.isEmpty(),"true dry exit");go(6,exit);}break;
 case 6:if(walk()){ck(p.blockPosition().equals(exterior)&&allLamps(true)&&down>0&&digest().equals(initialDigest)&&p.getHealth()==20,"true R2 natural land roundtrip completed cold, same boat unchanged");
      log("RESUME_PASS digest="+digest()+" exterior="+p.position()+" moves="+moves+" descent="+down+" gravityMoves="+gravityMoves+" HP="+p.getHealth()+" day="+w.getDayTime());
      if(mode.equals("night")){chooseSea();waitStart=w.getGameTime();waitDay=w.getDayTime();next(10);}else finish();
    }break;
 case 10:if(t%200==0)log("NATURAL_CLOCK day="+w.getDayTime()+" game="+w.getGameTime());ck(w.getGameTime()-waitStart<13000&&w.getDayTime()-waitDay>=0,"bounded actual ordinary wait");if(w.isNight()){log("NATIVE_NIGHT natural elapsed="+(w.getGameTime()-waitStart));next(11);}break;
 case 11:if(walk()){p.getInventory().selected=1;ck(p.getMainHandItem().is(Items.OAK_BOAT),"original ordinary boat");aim(Vec3.atCenterOf(firstWater).add(0,.49,0));ck(p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND).consumesAction()&&p.getMainHandItem().isEmpty(),"actual native boat placement");var boats=w.getEntitiesOfClass(Boat.class,new AABB(firstWater).inflate(4));ck(boats.size()==1,"one actual natural water boat");boat=boats.get(0);ck(p.distanceToSqr(boat)<=16&&p.hasLineOfSight(boat)&&p.interactOn(boat,InteractionHand.MAIN_HAND).consumesAction()&&p.getVehicle()==boat,"actual boat mount");next(12);}break;
 case 12:ck(t<600&&w.isNight(),"bounded actual night outward run");if(boatStep(waterLine.get(Math.min(wi,waterLine.size()-1)))){if(++wi==waterLine.size()){ck(seeLamp(),"actual unobstructed night eye ray to lit lamp at outer water");waterDistance=wi;next(13);}}break;
 case 13:ck(t<600&&w.isNight(),"bounded actual night return");if(boatStep(waterLine.get(waterLine.size()-1-wi))){if(++wi==waterLine.size()){ck(seeLamp()&&waterDistance>=12&&boatMoves>0,"actual native night navigation and visible lit source");p.stopRiding();log("COLD_PASS digest="+digest()+" night boat outbound/return "+waterDistance+" actual boat moves="+boatMoves+" HP="+p.getHealth()+" visual client not measured");finish();}}break;
 }
 }catch(Throwable x){hold(x);}}
 void hold(Throwable x){log("HOLD phase="+phase+" tick="+age+" "+x);finish();}
 void finish(){phase=0;if(p!=null){if(p.getVehicle()!=null)p.stopRiding();w.getServer().getConnection().getConnections().remove(conn);w.getServer().getPlayerList().remove(p);p=null;}if(wire!=null){wire.finishAndReleaseAll();wire=null;}log("STOP_NOW");}
}
