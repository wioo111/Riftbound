package privateqa.wild275;
import com.mojang.authlib.GameProfile;import com.mojang.serialization.JsonOps;import io.netty.channel.embedded.EmbeddedChannel;import io.netty.util.ReferenceCountUtil;import java.util.*;
import net.minecraft.core.*;import net.minecraft.core.registries.Registries;import net.minecraft.network.*;import net.minecraft.network.protocol.PacketFlow;import net.minecraft.network.protocol.game.*;import net.minecraft.resources.*;import net.minecraft.server.level.*;import net.minecraft.world.*;import net.minecraft.world.entity.*;import net.minecraft.world.item.Items;import net.minecraft.world.level.*;import net.minecraft.world.level.block.*;import net.minecraft.world.level.block.entity.*;import net.minecraft.world.level.storage.LevelResource;import net.minecraft.world.level.levelgen.structure.*;import net.minecraft.world.level.levelgen.structure.pools.*;import net.minecraft.world.level.levelgen.structure.placement.*;import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;import net.minecraft.world.phys.*;import net.minecraftforge.common.MinecraftForge;import net.minecraftforge.event.TickEvent;import net.minecraftforge.event.server.ServerStartedEvent;import net.minecraftforge.fml.common.Mod;
@Mod("riftwild275qa") public final class Recovery34 {
 static final UUID ID=UUID.fromString("68006800-0000-4000-8000-000000009801");
 static final ResourceLocation WAYSTATION=new ResourceLocation("riftstrata","ancient_waystation"), NOOK=new ResourceLocation("riftstrata","ancient/library_reading_nook");
 static final List<ChunkPos> CANDIDATES=List.of(new ChunkPos(-219,-150),new ChunkPos(0,191),new ChunkPos(207,-213),new ChunkPos(190,-54));
 ServerLevel w;ServerPlayer p;Connection c;EmbeddedChannel wire;Structure type;RegistryOps<com.google.gson.JsonElement> ops;ChunkPos selected;PoolElementStructurePiece expected,actual;boolean active;int ticks,phase,index,moves;long archiveSeed;List<BlockPos> route=List.of();
 public Recovery34(){if(Boolean.getBoolean("qa.night293294295")){var bus=MinecraftForge.EVENT_BUS;bus.addListener(this::start);bus.addListener(this::tick);}}
 static void log(String x){System.out.println("NIGHT293294295_NOOK68_"+x);}static void need(boolean b,String s){if(!b)throw new IllegalStateException(s);}
 boolean noForce(){for(var l:w.getServer().getAllLevels())if(!l.getForcedChunks().isEmpty())return false;return true;}
 BlockPos at(PoolElementStructurePiece a,int x,int y,int z){return a.getPosition().offset(StructureTemplate.transform(new BlockPos(x,y,z),Mirror.NONE,a.getRotation(),BlockPos.ZERO));}
 BlockPos at(int x,int y,int z){return at(actual,x,y,z);}
 String id(PoolElementStructurePiece a){return SinglePoolElement.CODEC.encodeStart(ops,(SinglePoolElement)a.getElement()).getOrThrow(false,x->{throw new IllegalStateException(x);}).getAsJsonObject().get("location").getAsString();}
 void start(ServerStartedEvent e){try{w=e.getServer().overworld();need(w.getSeed()==12001L&&w.getDifficulty()==Difficulty.NORMAL&&noForce()&&e.getServer().getWorldPath(LevelResource.ROOT).toString().contains("Night293294295Synthetic"),"isolated native seed");
 var regs=w.registryAccess();ops=RegistryOps.create(JsonOps.INSTANCE,regs);type=Objects.requireNonNull(regs.registryOrThrow(Registries.STRUCTURE).get(WAYSTATION));var g=w.getChunkSource().getGenerator();
 var placement=(RandomSpreadStructurePlacement)Objects.requireNonNull(regs.registryOrThrow(Registries.STRUCTURE_SET).get(new ResourceLocation("riftstrata","ancient_waystations"))).placement();
 for(var q:CANDIDATES){need(w.getChunkSource().getChunkNow(q.x,q.z)==null,"candidate not already loaded "+q);
 if(!placement.isStructureChunk(w.getChunkSource().getGeneratorState(),q.x,q.z)){log("DETACHED_REJECT_PLACEMENT "+q);continue;}
 var start=type.generate(regs,g,g.getBiomeSource(),w.getChunkSource().randomState(),w.getStructureManager(),w.getSeed(),q,0,w,type.biomes()::contains);
 if(!start.isValid()){log("DETACHED_REJECT_TERRAIN "+q);continue;}
 var children=new ArrayList<String>();PoolElementStructurePiece found=null;
 for(var piece:start.getPieces())if(piece instanceof PoolElementStructurePiece a&&a.getElement() instanceof SinglePoolElement){String id=id(a);children.add(id);if(id.equals(NOOK.toString()))found=a;}
 log("DETACHED_ACTUAL_NATIVE_POOL "+q+" children="+children+" NOOK="+(found!=null)+" no chunk loading/placement");
 if(found!=null){expected=found;selected=q;break;}}
 if(expected==null){finish("HOLD no naturally selected reading-nook in four predetermined valid candidates; none generated");return;}
 var s=e.getServer();p=new ServerPlayer(s,w,new GameProfile(ID,"Nook68QA"));c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();s.getPlayerList().placeNewPlayer(c,p);s.getConnection().getConnections().add(c);
 need(p.getInventory().isEmpty()&&p.getHealth()==20,"fresh empty native actor");
 p.setGameMode(GameType.CREATIVE);BlockPos admission=at(expected,4,1,1);
 p.teleportTo(w,admission.getX()+.5,admission.getY(),admission.getZ()+.5,Set.of(),0,0);w.getChunkSource().move(p);active=true;log("CONTROL single player ticket admission at predicted real nook threshold="+admission+" selected="+selected+" no new terrain commands/force");
 }catch(Throwable x){x.printStackTrace();finish("HOLD_SETUP "+x);}}
 void drain(){wire.runPendingTasks();wire.runScheduledPendingTasks();for(int i=0;i<2048;i++){Object x=wire.readOutbound();if(x==null)break;if(x instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));else if(x instanceof ClientboundPlayerPositionPacket pp)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(pp.getId()));ReferenceCountUtil.release(x);}}
 boolean dry(BlockPos p){return w.hasChunkAt(p)&&w.getBlockState(p).isAir()&&w.getBlockState(p.above()).isAir()&&w.getBlockState(p.below()).isFaceSturdy(w,p.below(),Direction.UP);}
 boolean walk(){if(index==route.size())return true;BlockPos b=route.get(index);need(dry(b),"actual dry route "+b);
 Vec3 dest=Vec3.atBottomCenterOf(b),old=p.position(),flat=dest.subtract(old).multiply(1,0,1);need(Math.abs(dest.y-old.y)<.25,"actual level original aisle");
 if(flat.lengthSqr()<.012){log("NATIVE_STAND "+index+" "+b+" HP="+p.getHealth());index++;return index==route.size();}
 Vec3 next=old.add(flat.normalize().scale(Math.min(.13,flat.length())));
 need(w.noCollision(p,p.getBoundingBox().move(next.subtract(old))),"actual collision clearance "+next);
 p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(next.x,next.y,next.z,true));if(p.position().distanceToSqr(old)>.00002)moves++;
 return false;}
 void go(int stage,List<BlockPos> path){phase=stage;route=path;index=0;}
 List<BlockPos> center(int lo,int hi){var out=new ArrayList<BlockPos>();for(int z=lo;z<=hi;z++)out.add(at(4,1,z));return out;}
 void click(BlockPos pos){var shape=w.getBlockState(pos).getShape(w,pos,net.minecraft.world.phys.shapes.CollisionContext.of(p));for(var box:shape.toAabbs()){
 Vec3 point=box.getCenter().add(pos.getX(),pos.getY(),pos.getZ()),delta=point.subtract(p.getEyePosition());if(delta.length()>4.5)continue;
 var hit=w.clip(new ClipContext(p.getEyePosition(),point.add(delta.normalize().scale(.02)),ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
 if(hit.getType()==HitResult.Type.BLOCK&&hit.getBlockPos().equals(pos)){need(p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit).consumesAction(),"actual native click "+pos);return;}}
 throw new IllegalStateException("native visible ray absent "+pos);}
 void chest(boolean initialize){need(w.getBlockEntity(at(3,1,5)) instanceof RandomizableContainerBlockEntity,"original archive barrel");var n=w.getBlockEntity(at(3,1,5)).saveWithFullMetadata();need(n.getString("LootTable").equals("riftstrata:chests/ancient/archive")&&!n.contains("Items"),"unopened original archive barrel/table");if(initialize)archiveSeed=n.getLong("LootTableSeed");else need(archiveSeed==n.getLong("LootTableSeed"),"original archive barrel seed unchanged");}
 void tick(TickEvent.LevelTickEvent e){if(!active||e.phase!=TickEvent.Phase.END||e.level!=w)return;try{ticks++;drain();need(noForce()&&p.isAlive()&&p.getHealth()>=14&&ticks<=750,"native bounded route safety");if(ticks%20==0)w.getChunkSource().move(p);
 if(phase==0){var ch=w.getChunkSource().getChunkNow(selected.x,selected.z);if(ch==null||!w.isPositionEntityTicking(p.blockPosition()))return;var start=ch.getStartForStructure(type);if(start==null||!start.isValid())return;
 for(var piece:start.getPieces())if(piece instanceof PoolElementStructurePiece a&&a.getElement() instanceof SinglePoolElement&&id(a).equals(NOOK.toString()))actual=a;
 need(actual!=null&&actual.getPosition().equals(expected.getPosition())&&actual.getRotation()==expected.getRotation(),"actual normal FULL generated exact selected nook");
 for(int x:new int[]{6})for(int z:new int[]{7,8})for(int y:new int[]{1,2})need(w.getBlockState(at(x,y,z)).is(Blocks.BOOKSHELF),"new actual shelf "+at(x,y,z));
 need(w.getBlockEntity(at(5,1,5)) instanceof LecternBlockEntity l&&!l.getBook().isEmpty()&&w.getBlockEntity(at(6,1,9)) instanceof LecternBlockEntity ll&&ll.getBook().is(Items.WRITTEN_BOOK),"both original and new lecterns with real book");
 need(dry(at(4,1,1))&&p.position().distanceTo(Vec3.atBottomCenterOf(at(4,1,1)))<.25,"real safe entry, no re-position");chest(true);p.setGameMode(GameType.SURVIVAL);
 log("ACTUAL_FULL_NATURAL_START "+selected+" pos="+actual.getPosition()+" rot="+actual.getRotation()+" unchanged original archive barrel seed="+archiveSeed);
 go(1,center(1,5));return;}
 if(phase==1&&walk()){chest(false);need(p.position().distanceTo(Vec3.atCenterOf(at(3,1,5)))<2,"actual normal old chest access");var path=center(5,6);for(int z=6;z<=9;z++)path.add(at(5,1,z));go(2,path);return;}
 if(phase==2&&walk()){var le=(LecternBlockEntity)w.getBlockEntity(at(6,1,9));need(le.getPage()==0,"original new readable page 0");click(at(6,1,9));need(p.containerMenu instanceof net.minecraft.world.inventory.LecternMenu,"actual native vanilla lecture GUI menu");need(p.containerMenu.clickMenuButton(p,2)&&le.getPage()==1,"actual vanilla next page button");need(p.containerMenu.clickMenuButton(p,1)&&le.getPage()==0,"actual vanilla previous page button");p.closeContainer();log("ACTUAL_READ_BOTH_PAGES same desk="+at(6,1,9)+" page1 then page0; original written book retained");
 var path=new ArrayList<BlockPos>();path.add(at(4,1,9));for(int z=8;z>=1;z--)path.add(at(4,1,z));go(3,path);return;}
 if(phase==3&&walk()){chest(false);need(p.getInventory().isEmpty()&&p.getHealth()>=14,"no added or removed original loot");finish("PASS real newly generated nook, two distinct native routes/read pages, original desk/barrel retained unchanged, returned threshold moves="+moves);return;}
 }catch(Throwable x){x.printStackTrace();finish("HOLD "+x);}}
 void finish(String x){active=false;log("RESULT "+x+" ticks="+ticks+" selected="+selected+" noForce="+(w!=null&&noForce()));if(p!=null&&p.connection!=null){w.getServer().getConnection().getConnections().remove(c);w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();}log("COMPLETE_FOR_STOP");}
}
