package privateqa.hunter259;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.*;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/** Private observer only; no direct world/structure generation, entity writes or loot edits. */
@Mod("hunter259qa")
public final class HunterProps259 {
  static final ResourceLocation TYPE=new ResourceLocation("riftstrata","wild_badlands_settlement");
  static final UUID WHO=UUID.fromString("25900000-0000-4000-8000-000000012001");
  static final BlockPos[] ANCHORS={new BlockPos(5608,81,785),new BlockPos(5608,81,791)};
  static final BlockPos[] SUPPORT={new BlockPos(5608,81,786),new BlockPos(5608,81,790)};
  static final int[] FACING={2,3}; // CW180 original local SOUTH and NORTH
  static final Item[] ITEMS={Items.ARROW,Items.SHIELD};
  static final int[] DAMAGE={0,335};
  static final int[][] ROUTE={{5609,79,783},{5610,79,783},{5610,79,784},{5610,79,785},{5610,79,786},{5610,79,787},{5609,79,787},{5609,79,788},{5609,79,789},{5609,79,790},{5609,79,791},{5609,79,792}};
  static final AABB SITE=new AABB(5574,72,766,5617,90,801), LOCAL=SITE.inflate(8,4,8);
  static final Set<String> RESIDENTS=Set.of("riftstrata:bell_keeper","riftstrata:ash_feather_hunter","riftstrata:corpse_dog","riftstrata:bone_stitcher");
  ServerLevel w; ServerPlayer p; EmbeddedChannel wire; boolean active;
  int tick,phase,age,waypoint,prop,stuck; final boolean cold=Boolean.getBoolean("hunter259qa.cold");
  final UUID[] ids=new UUID[2]; final Set<UUID> oldDrops=new HashSet<>(), proofDrops=new HashSet<>();
  static void log(String s){System.out.println("HUNTER259 "+s);}
  static void need(boolean ok,String msg){if(!ok)throw new IllegalStateException(msg);}
  public HunterProps259(){if(Boolean.getBoolean("hunter259qa.enabled")){var bus=MinecraftForge.EVENT_BUS;bus.addListener(this::start);bus.addListener(this::tick);}}
  boolean zeroForced(){for(var level:w.getServer().getAllLevels())if(!level.getForcedChunks().isEmpty())return false;return true;}
  void start(ServerStartedEvent e){
    try{
      var s=e.getServer();need(s.getWorldPath(LevelResource.ROOT).normalize().getFileName().toString().equals("Hunter259Synthetic"),"private world");
      w=s.overworld();need(w.getSeed()==12001&&zeroForced()&&s.getPlayerList().getPlayers().isEmpty(),"fixed seed/no tickets/no other players");
      p=new ServerPlayer(s,w,new GameProfile(WHO,"Hunter259Observer"));var c=new Connection(PacketFlow.SERVERBOUND);
      wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();
      s.getPlayerList().placeNewPlayer(c,p);s.getConnection().getConnections().add(c);
      if(cold){
        need(p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL,"same saved ordinary actor");
        for(int i=0;i<2;i++)ids[i]=UUID.fromString(System.getProperty("hunter259qa.frame"+i));
        need(p.position().distanceTo(Vec3.atBottomCenterOf(at(ROUTE.length-1)))<.35,"same saved final stand; no TP");
        log("COLD_ACTOR uuid="+p.getUUID()+" pos="+p.position()+" hp="+p.getHealth()+" expectedRemoved="+Arrays.toString(ids));
      }else{
        // Only controlled arrival to make NORMAL PLAYER tickets. No generate or force-load API.
        p.setGameMode(GameType.CREATIVE);p.getAbilities().flying=true;p.onUpdateAbilities();
        p.teleportTo(w,5624.5,240,808.5,Set.of(),0,0);w.getChunkSource().move(p);
        log("START seed=12001 root=351,50 actualPlayerChunkResidency=true creativeAdmissionOnly=true");
      }
      active=true;
    }catch(Throwable t){t.printStackTrace();finish("HOLD start "+t);}
  }
  static BlockPos at(int n){var a=ROUTE[n];return new BlockPos(a[0],a[1],a[2]);}
  void drain(){
    wire.runPendingTasks();wire.runScheduledPendingTasks();
    for(int i=0;i<2048;i++){Object q=wire.readOutbound();if(q==null)break;
      try{if(q instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));
          else if(q instanceof ClientboundPlayerPositionPacket pp)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(pp.getId()));}
      finally{ReferenceCountUtil.release(q);}
    }
  }
  boolean loaded(){
    for(int x=348;x<=351;x++)for(int z=47;z<=50;z++)if(w.getChunkSource().getChunkNow(x,z)==null)return false;
    return w.isPositionEntityTicking(ANCHORS[0])&&w.isPositionEntityTicking(ANCHORS[1]);
  }
  void root(){
    var ch=w.getChunkSource().getChunkNow(351,50);need(ch!=null,"actual FULL root");
    var st=ch.getStartForStructure(w.registryAccess().registryOrThrow(Registries.STRUCTURE).get(TYPE));
    need(st!=null&&st.isValid()&&st.getPieces().size()==1,"one natural valid settlement start");
    need(st.getPieces().get(0) instanceof PoolElementStructurePiece,"native pool piece");
    var piece=(PoolElementStructurePiece)st.getPieces().get(0);
    var bb=piece.getBoundingBox();need(bb.minX()==5574&&bb.minY()==72&&bb.minZ()==766&&bb.maxX()==5616&&bb.maxY()==89&&bb.maxZ()==800,"exact native piece BB");
    need(piece.getPosition().equals(new BlockPos(5616,72,800))&&piece.getRotation()==Rotation.CLOCKWISE_180,"actual origin/rotation");
    // Official cold read independently checks exact pool location/processors.
    CompoundTag serialized=st.createTag(net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext.fromLevel(w),ch.getPos());
    var pool=serialized.getList("Children",10).getCompound(0).getCompound("pool_element");
    need(pool.getString("location").equals("riftstrata:wild_badlands/settlement_a")&&pool.getString("processors").equals("riftstrata:long_night/frame_anchor"),"exact real active A template and registered processor");
    log("ROOT actualFULL="+ch.getPos()+" rotation="+piece.getRotation()+" origin="+piece.getPosition()+" raw="+serialized);
  }
  List<ItemFrame> frames(){return w.getEntitiesOfClass(ItemFrame.class,SITE.inflate(1),ItemFrame::isAlive);}
  CompoundTag raw(Entity e){return e.saveWithoutId(new CompoundTag());}
  BlockPos anchor(ItemFrame f){var n=raw(f);return new BlockPos(n.getInt("TileX"),n.getInt("TileY"),n.getInt("TileZ"));}
  ItemFrame find(int i){var frames=frames().stream().filter(f->anchor(f).equals(ANCHORS[i])).toList();need(frames.size()==1,"one exact frame anchor "+Arrays.asList(ANCHORS[i])+" count="+frames.size());return frames.get(0);}
  void geometry(){
    for(int i=0;i<2;i++)need(w.getBlockState(ANCHORS[i]).isAir()&&w.getBlockState(SUPPORT[i]).is(Blocks.DARK_OAK_PLANKS),"actual frame dry clear cell and exact original wall "+i);
    need(w.getBlockState(new BlockPos(5611,80,790)).isAir()&&w.getBlockState(new BlockPos(5611,79,790)).is(Blocks.DARK_OAK_PLANKS),"actual original authored slit and foot board");
    for(int i=0;i<ROUTE.length;i++){var q=at(i);need(w.getBlockState(q).isAir()&&w.getBlockState(q.above()).isAir()&&w.getFluidState(q).isEmpty()&&w.getBlockState(q.below()).isFaceSturdy(w,q.below(),Direction.UP),"actual dry route "+q);}
    log("GEOMETRY actualOriginalSupportAndSlit=true dryRoute="+ROUTE.length);
  }
  void residentSnapshot(){
    var residents=new TreeMap<String,List<UUID>>();
    for(Mob m:w.getEntitiesOfClass(Mob.class,LOCAL,Mob::isAlive)){
      var id=String.valueOf(ForgeRegistries.ENTITY_TYPES.getKey(m.getType()));
      if(RESIDENTS.contains(id))residents.computeIfAbsent(id,k->new ArrayList<>()).add(m.getUUID());
    }
    need(residents.keySet().equals(RESIDENTS)&&residents.values().stream().allMatch(l->l.size()==1),"exact original four residents "+residents);
    log("RESIDENTS actualFour="+residents);
  }
  void initialFrames(){
    need(frames().size()==2,"exact two real item frames; no extras");
    for(int i=0;i<2;i++){
      var f=find(i);var n=raw(f);var item=f.getItem();ids[i]=f.getUUID();
      double z=ANCHORS[i].getZ()+(FACING[i]==2?.96875:.03125);
      var expected=new Vec3(ANCHORS[i].getX()+.5,ANCHORS[i].getY()+.5,z);
      need(f.position().distanceTo(expected)<.00001&&n.getByte("Facing")==FACING[i]&&!n.getBoolean("Fixed")&&!n.getBoolean("Invulnerable")&&item.is(ITEMS[i])&&item.getCount()==1&&item.getDamageValue()==DAMAGE[i],"actual original item/frame anchor/facing "+i+" "+n);
      log("FRAME index="+i+" uuid="+ids[i]+" Tile="+anchor(f)+" facing="+n.getByte("Facing")+" pos="+f.position()+" item="+item.save(new CompoundTag())+" ordinaryBreakable=true");
    }
  }
  void ordinary(){
    need(p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&p.isAlive()&&p.getHealth()>=9&&p.getActiveEffects().isEmpty()&&zeroForced(),"ordinary survival safety hp="+p.getHealth()+" pos="+p.position());
  }
  void ground(){
    Vec3 before=p.position();p.move(MoverType.PLAYER,new Vec3(0,-.03125,0));
    need(p.onGround()&&Math.abs(before.y-p.getY())<.08&&w.noCollision(p,p.getBoundingBox()),"native floor collision before attack");
  }
  void aimAndAttack(ItemFrame f){
    ordinary();ground();
    if(!p.getMainHandItem().isEmpty()){
      // Vanilla pickup may have filled the previous empty hand. Select an existing empty hotbar slot through normal packet.
      int empty=-1;for(int slot=0;slot<9;slot++)if(p.getInventory().getItem(slot).isEmpty()){empty=slot;break;}
      need(empty>=0,"an existing empty hotbar slot");
      p.connection.handleSetCarriedItem(new ServerboundSetCarriedItemPacket(empty));
      need(p.getMainHandItem().isEmpty(),"native selected empty hand");
    }
    var eye=p.getEyePosition();var v=f.position().subtract(eye);
    need(v.length()<=3&&w.clip(new ClipContext(eye,f.position(),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getType()==HitResult.Type.MISS,"native clear ray and survival range <=3 "+v.length());
    float yaw=(float)(Math.atan2(v.z,v.x)*180/Math.PI-90),pitch=(float)(-Math.atan2(v.y,v.horizontalDistance())*180/Math.PI);
    p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.PosRot(p.getX(),p.getY(),p.getZ(),yaw,pitch,p.onGround()));
    // Native attack packet, no direct hurt/discard/item writes.
    p.connection.handleInteract(ServerboundInteractPacket.createAttackPacket(f,false));
  }
  List<ItemEntity> drops(int i){return w.getEntitiesOfClass(ItemEntity.class,new AABB(ANCHORS[i]).inflate(3),ItemEntity::isAlive);}
  void captureDrop(int i,Item expected,int damage){
    var found=drops(i).stream().filter(x->!oldDrops.contains(x.getUUID())&&x.getItem().is(expected)&&x.getItem().getDamageValue()==damage).toList();
    need(found.size()==1&&found.get(0).getItem().getCount()==1,"exact one native drop "+expected+" found="+found.size());
    var x=found.get(0);need(proofDrops.add(x.getUUID()),"no repeated native drop UUID");
    log("DROP index="+i+" uuid="+x.getUUID()+" stack="+x.getItem().save(new CompoundTag())+" pos="+x.position());
  }
  void walk(){
    ordinary();var target=Vec3.atBottomCenterOf(at(waypoint));var delta=target.subtract(p.position());
    if(delta.horizontalDistance()<.06&&Math.abs(delta.y)<.12){waypoint++;stuck=0;return;}
    need(Math.abs(delta.y)<.14,"no unnatural ascent/fall");
    var motion=delta.horizontalDistance()>.12?new Vec3(delta.x,0,delta.z).normalize().scale(.12):new Vec3(delta.x,0,delta.z);
    Vec3 before=p.position();p.move(MoverType.PLAYER,motion.add(0,-.03125,0));
    need(p.onGround()&&w.noCollision(p,p.getBoundingBox()),"native route floor and collision");
    if(p.position().distanceTo(before)<.003)need(++stuck<30,"actual route blocked "+target);else stuck=0;
  }
  void tick(TickEvent.LevelTickEvent e){
    if(!active||e.level!=w||e.phase!=TickEvent.Phase.END)return;
    try{
      tick++;age++;need(tick<=2400&&zeroForced()&&p.isAlive(),"bounded healthy native residency");drain();
      if(tick%20==0){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));w.getChunkSource().move(p);}
      if(phase==0){
        if(!loaded())return;
        root();geometry();
        if(cold){ordinary();need(frames().isEmpty(),"no original or new frames after relog");for(UUID id:ids)need(w.getEntity(id)==null,"old frame not restored");phase=8;age=0;log("COLD_NO_FRAME first actual loaded");return;}
        residentSnapshot();initialFrames();
        p.setGameMode(GameType.SURVIVAL);p.getAbilities().flying=false;p.onUpdateAbilities();
        for(EquipmentSlot slot:List.of(EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET))
          p.setItemSlot(slot,new ItemStack(switch(slot){case HEAD->Items.IRON_HELMET;case CHEST->Items.IRON_CHESTPLATE;case LEGS->Items.IRON_LEGGINGS;default->Items.IRON_BOOTS;}));
        var q=at(0);p.teleportTo(w,q.getX()+.5,q.getY(),q.getZ()+.5,Set.of(),0,0);w.getChunkSource().move(p);
        phase=1;age=0;log("SURVIVAL_LAND native support confirmed once pos="+p.position());return;
      }
      if(phase==8){ordinary();if(age>=100){need(loaded()&&frames().isEmpty(),"no respawn after 100 true loaded ticks");for(UUID id:ids)need(w.getEntity(id)==null,"original UUID remains absent");residentSnapshot();finish("PASS cold no restoration");}return;}
      ordinary();
      if(phase==1&&age>=25){
        var f=find(prop);need(f.getUUID().equals(ids[prop])&&f.getItem().is(ITEMS[prop]),"same untouched displayed item");
        oldDrops.clear();for(var d:drops(prop))oldDrops.add(d.getUUID());
        aimAndAttack(f);need(f.isAlive()&&f.getItem().isEmpty(),"first vanilla attack removes display item but leaves frame");
        captureDrop(prop,ITEMS[prop],DAMAGE[prop]);
        phase=2;age=0;
      }else if(phase==2&&age>=5){
        var f=find(prop);need(f.getUUID().equals(ids[prop])&&f.getItem().isEmpty(),"same actual empty frame");
        oldDrops.clear();for(var d:drops(prop))oldDrops.add(d.getUUID());
        aimAndAttack(f);need(!f.isAlive(),"second ordinary attack removes empty frame");
        captureDrop(prop,Items.ITEM_FRAME,0);
        log("BROKEN index="+prop+" originalUUID="+ids[prop]+" intactBacking="+w.getBlockState(SUPPORT[prop]));
        need(w.getBlockState(SUPPORT[prop]).is(Blocks.DARK_OAK_PLANKS),"no wall/block mutation");
        if(prop==0){prop=1;waypoint=1;phase=3;age=0;}
        else{phase=4;age=0;}
      }else if(phase==3){
        if(waypoint<ROUTE.length)walk();else{phase=1;age=25;log("NATIVE_ROUTE reached second view pos="+p.position());}
      }else if(phase==4&&age>=40){
        need(frames().isEmpty()&&proofDrops.size()==4,"both natural frames removed, unique drops");
        for(UUID id:ids)need(w.getEntity(id)==null,"original frame gone");
        residentSnapshot();finish("PASS warm real four ordinary drop records");
      }
    }catch(Throwable t){t.printStackTrace();finish("HOLD "+t);}
  }
  void finish(String why){
    active=false;log("END "+why+" ticks="+tick+" hp="+(p==null?-1:p.getHealth())+" pos="+(p==null?"none":p.position()));
    if(p!=null&&w!=null){w.getServer().getPlayerList().remove(p);if(wire!=null)wire.finishAndReleaseAll();}
    log("COMPLETE_FOR_STOP");
  }
}
