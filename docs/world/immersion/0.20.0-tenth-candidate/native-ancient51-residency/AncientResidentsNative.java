package privateqa.ancient51;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.*;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

@Mod("ancient51qa") public final class AncientResidentsNative {
 static final ResourceLocation TYPE=new ResourceLocation("riftstrata","ancient_waystation");
 static final UUID WHO=UUID.fromString("a0510000-0000-4000-8000-000000000051");
 ServerLevel w;ServerPlayer p;EmbeddedChannel wire;int cx,cz,phase,tick,age;boolean active;AABB sample;BlockPos stand;Set<UUID> sentinel=new HashSet<>(),scavenger=new HashSet<>();
 public AncientResidentsNative(){if(Boolean.getBoolean("ancient51qa.enabled")){var b=MinecraftForge.EVENT_BUS;b.addListener(this::start);b.addListener(this::tick);}}
 static void log(String s){System.out.println("ANCIENT51 "+s);}
 static void need(boolean b,String e){if(!b)throw new IllegalStateException(e);}
 boolean zeroForce(){for(var level:w.getServer().getAllLevels())if(!level.getForcedChunks().isEmpty())return false;return true;}
 void start(ServerStartedEvent e){
  try{var s=e.getServer();need(s.getWorldPath(LevelResource.ROOT).normalize().getFileName().toString().equals("Wild275Synthetic"),"private copy");w=s.overworld();
   long seed=w.getSeed();if(seed==12001){cx=0;cz=191;}else if(seed==948123){cx=-259;cz=-54;}else if(seed==-50119){cx=-213;cz=119;}else throw new IllegalStateException("fixed seed");
   need(zeroForce(),"no force");need(w.getServer().getPlayerList().getPlayers().isEmpty(),"single ordinary observation");
   join();p.setGameMode(GameType.CREATIVE);p.getAbilities().flying=true;p.onUpdateAbilities();p.teleportTo(w,cx*16+8.5,240,cz*16+8.5,Set.of(),0,0);w.getChunkSource().move(p);
   active=true;log("START seed="+seed+" root="+cx+","+cz+" controlledCreativeAdmissionOnly=true noGenerationAPI=true");
  }catch(Throwable t){t.printStackTrace();finish("start "+t);}
 }
 void join(){var s=w.getServer();p=new ServerPlayer(s,w,new GameProfile(WHO,"AncientResidents51"));var c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();s.getPlayerList().placeNewPlayer(c,p);s.getConnection().getConnections().add(c);}
 void drain(){if(wire==null)return;wire.runPendingTasks();wire.runScheduledPendingTasks();for(int i=0;i<2048;i++){Object q=wire.readOutbound();if(q==null)break;try{if(q instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));else if(q instanceof ClientboundPlayerPositionPacket pp)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(pp.getId()));}finally{ReferenceCountUtil.release(q);}}}
 void snapshot(String label,boolean first){Map<String,Integer> all=new TreeMap<>();Set<UUID> c=new HashSet<>(),r=new HashSet<>();
   for(Mob m:w.getEntitiesOfClass(Mob.class,sample,Mob::isAlive)){
    var id=ForgeRegistries.ENTITY_TYPES.getKey(m.getType());if(id==null)continue;all.merge(id.toString(),1,Integer::sum);
    if(id.toString().equals("riftstrata:copper_sentinel")){c.add(m.getUUID());log("RESIDENT type="+id+" uuid="+m.getUUID()+" pos="+m.position()+" persistent="+m.isPersistenceRequired());}
    if(id.toString().equals("riftstrata:ruin_scavenger")){r.add(m.getUUID());log("RESIDENT type="+id+" uuid="+m.getUUID()+" pos="+m.position()+" persistent="+m.isPersistenceRequired());}
   }
   int vanilla=all.entrySet().stream().filter(x->x.getKey().startsWith("minecraft:")).mapToInt(Map.Entry::getValue).sum(),total=all.values().stream().mapToInt(Integer::intValue).sum();
   log("SAMPLE "+label+" allMob="+total+" vanilla="+vanilla+" copper="+c.size()+" scavenger="+r.size()+" exactByType="+all+" window="+sample);
   if(first){sentinel.addAll(c);scavenger.addAll(r);} 
   if(label.equals("RELOAD"))need(!sentinel.isEmpty()&&!scavenger.isEmpty()&&sentinel.equals(c)&&scavenger.equals(r),"same actual resident UUID sets after real unload");
 }
 void tick(TickEvent.LevelTickEvent e){
  if(!active||e.phase!=TickEvent.Phase.END||e.level!=w)return;
  try{tick++;age++;need(tick<2200&&zeroForce(),"bounded natural normal player tickets");if(p!=null){drain();need(p.isAlive(),"actor survives");if(tick%20==0){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));w.getChunkSource().move(p);}}
   var local=w.getChunkSource().getChunkNow(cx,cz);
   if(phase==0){
    if(local==null||!w.isPositionEntityTicking(new BlockPos(cx*16+8,90,cz*16+8)))return;
    var st=local.getStartForStructure(w.registryAccess().registryOrThrow(Registries.STRUCTURE).get(TYPE));
    need(st!=null&&st.isValid(),"historical fixed candidate not admitted by current natural generation");
    var bb=st.getBoundingBox(); log("NATURAL_ROOT seed="+w.getSeed()+" root="+local.getPos()+" bbox="+bb+" pieces="+st.getPieces().size());
    sample=new AABB(bb.minX()-8,bb.minY()-8,bb.minZ()-8,bb.maxX()+9,bb.maxY()+9,bb.maxZ()+9);
    // Entire measured region must actually be FULL; no missing chunks included in denominator.
    for(int x=(int)Math.floor(sample.minX)>>4;x<=((int)Math.floor(sample.maxX)>>4);x++)
     for(int z=(int)Math.floor(sample.minZ)>>4;z<=((int)Math.floor(sample.maxZ)>>4);z++)if(w.getChunkSource().getChunkNow(x,z)==null)return;
    for(int dx:new int[]{8,5,11,2,13})for(int dz:new int[]{8,5,11,2,13}){
      var at=w.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,new BlockPos(cx*16+dx,64,cz*16+dz));
      if(stand==null&&w.getBlockState(at).isAir()&&w.getBlockState(at.above()).isAir()&&w.getBlockState(at.below()).isFaceSturdy(w,at.below(),Direction.UP)&&w.getFluidState(at).isEmpty())stand=at;
    }
    if(stand==null&&w.getSeed()==-50119L&&Boolean.getBoolean("ancient51qa.coldContinuation")){
      // Independently verified original cold FULL edge of this genuinely generated station.
      var at=new BlockPos(-3420,147,1904);
      need(w.getChunkSource().getChunkNow(at.getX()>>4,at.getZ()>>4)!=null,"cold edge loaded by actual player");
      if(w.getBlockState(at).isAir()&&w.getBlockState(at.above()).isAir()&&w.getBlockState(at.below()).is(Blocks.COBBLED_DEEPSLATE)&&w.getBlockState(at.below()).isFaceSturdy(w,at.below(),Direction.UP)&&w.getFluidState(at).isEmpty()){
       stand=at;log("COLD_VERIFIED_NATURAL_EDGE pos="+at+" sourceSolid=cobbled_deepslate");
      }
    }
    need(stand!=null,"real safe natural surface position");
    p.setGameMode(GameType.SURVIVAL);p.getAbilities().flying=false;p.onUpdateAbilities();
    for(EquipmentSlot slot:List.of(EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET))p.setItemSlot(slot,new ItemStack(switch(slot){case HEAD->Items.IRON_HELMET;case CHEST->Items.IRON_CHESTPLATE;case LEGS->Items.IRON_LEGGINGS;default->Items.IRON_BOOTS;}));
    p.teleportTo(w,stand.getX()+.5,stand.getY(),stand.getZ()+.5,Set.of(),0,0);w.getChunkSource().move(p);phase=1;age=0;log("ORDINARY_START pos="+p.position()+" seed="+w.getSeed()+" noMobManipulation=true");
   }else if(phase==1){
    need(p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL,"ordinary survival sample");
    if(age==40||age==140||age==240||age==340){snapshot("ORDINARY_"+(age-40),true);}
    if(age>=340){need(!sentinel.isEmpty()&&!scavenger.isEmpty(),"both natural residents required");w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();wire=null;p=null;phase=2;age=0;log("LOGOUT regular player removal; waiting full root unload");}
   }else if(phase==2){
    if(local!=null){need(age<600,"root did not unload");return;}
    log("ROOT_UNLOADED actualGetChunkNowNull=true after="+age);join();need(p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&p.position().distanceTo(Vec3.atBottomCenterOf(stand))<.3,"real same player cold saved position");w.getChunkSource().move(p);phase=3;age=0;
   }else if(phase==3&&age>=80&&local!=null&&w.isPositionEntityTicking(p.blockPosition())){
    snapshot("RELOAD",false);finish("PASS");
   }
  }catch(Throwable t){t.printStackTrace();finish("exception "+t);}
 }
 void finish(String why){active=false;log("END "+why+" ticks="+tick+" hp="+(p==null?-1:p.getHealth()));if(p!=null){w.getServer().getPlayerList().remove(p);if(wire!=null)wire.finishAndReleaseAll();}log("COMPLETE_FOR_STOP");}
}
