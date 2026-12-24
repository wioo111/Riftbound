package privateqa.wild275;
import com.mojang.authlib.GameProfile;import com.mojang.serialization.JsonOps;import io.netty.channel.embedded.EmbeddedChannel;import io.netty.util.ReferenceCountUtil;import java.util.*;
import java.nio.file.*;import net.minecraft.core.*;import net.minecraft.core.registries.Registries;import net.minecraft.network.*;import net.minecraft.network.protocol.PacketFlow;import net.minecraft.network.protocol.game.*;import net.minecraft.resources.*;import net.minecraft.server.level.*;import net.minecraft.world.*;import net.minecraft.world.entity.*;import net.minecraft.world.item.Items;import net.minecraft.world.level.*;import net.minecraft.world.level.block.*;import net.minecraft.world.level.block.entity.*;import net.minecraft.world.level.storage.LevelResource;import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;import net.minecraft.world.level.levelgen.RandomState;import net.minecraft.world.level.levelgen.structure.*;import net.minecraft.world.level.levelgen.structure.pools.*;import net.minecraft.world.level.levelgen.structure.placement.*;import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;import net.minecraft.world.phys.*;import net.minecraftforge.common.MinecraftForge;import net.minecraftforge.event.TickEvent;import net.minecraftforge.event.server.ServerStartedEvent;import net.minecraftforge.fml.common.Mod;
@Mod("riftwild275qa") public final class Recovery34 {
 static final UUID ID=UUID.fromString("68006800-0000-4000-8000-000000009801");
 static final ResourceLocation WAYSTATION=new ResourceLocation("riftstrata","ancient_waystation"), NOOK=new ResourceLocation("riftstrata","ancient/library_reading_nook");
 record Candidate(long seed,ChunkPos chunk,String label){}
 static final long BUDGET_NS=120_000_000_000L;
 ServerLevel w;ServerPlayer p;Connection c;EmbeddedChannel wire;Structure type;RegistryOps<com.google.gson.JsonElement> ops;ChunkPos selected;long selectedSeed;PoolElementStructurePiece expected,actual;boolean active;int ticks,phase,index,moves;long archiveSeed;List<BlockPos> route=List.of();
 public Recovery34(){if(Boolean.getBoolean("qa.night293294295")){var bus=MinecraftForge.EVENT_BUS;bus.addListener(this::start);bus.addListener(this::tick);}}
 static void log(String x){System.out.println("NIGHT293294295_NOOK68_"+x);}static void need(boolean b,String s){if(!b)throw new IllegalStateException(s);}
 boolean noForce(){for(var l:w.getServer().getAllLevels())if(!l.getForcedChunks().isEmpty())return false;return true;}
 BlockPos at(PoolElementStructurePiece a,int x,int y,int z){return a.getPosition().offset(StructureTemplate.transform(new BlockPos(x,y,z),Mirror.NONE,a.getRotation(),BlockPos.ZERO));}
 BlockPos at(int x,int y,int z){return at(actual,x,y,z);}
 String id(PoolElementStructurePiece a){return SinglePoolElement.CODEC.encodeStart(ops,(SinglePoolElement)a.getElement()).getOrThrow(false,x->{throw new IllegalStateException(x);}).getAsJsonObject().get("location").getAsString();}
 void start(ServerStartedEvent e){try{w=e.getServer().overworld();need(Set.of(12001L,948123L,-50119L).contains(w.getSeed())&&w.getDifficulty()==Difficulty.NORMAL&&noForce()&&e.getServer().getWorldPath(LevelResource.ROOT).toString().contains("Night293294295Synthetic"),"isolated native seed");
 var regs=w.registryAccess();ops=RegistryOps.create(JsonOps.INSTANCE,regs);type=Objects.requireNonNull(regs.registryOrThrow(Registries.STRUCTURE).get(WAYSTATION));var g=(NoiseBasedChunkGenerator)w.getChunkSource().getGenerator();
 var placement=(RandomSpreadStructurePlacement)Objects.requireNonNull(regs.registryOrThrow(Registries.STRUCTURE_SET).get(new ResourceLocation("riftstrata","ancient_waystations"))).placement();
 var rows=new ArrayList<Candidate>();for(String line:Files.readAllLines(Path.of(System.getProperty("qa.nook.plan")))){String[] a=line.split("\t");need(a.length==4,"pinned plan format");rows.add(new Candidate(Long.parseLong(a[0]),new ChunkPos(Integer.parseInt(a[1]),Integer.parseInt(a[2])),a[3]));}
 need(rows.size()==459,"bounded immutable plan");
 String only=System.getProperty("qa.nook.only","");
 if(!only.isBlank()){String[] a=only.split(",");long seed=Long.parseLong(a[0]);int x=Integer.parseInt(a[1]),z=Integer.parseInt(a[2]);need(seed==w.getSeed(),"selected target donor seed exact");rows.removeIf(v->v.seed()!=seed||v.chunk().x!=x||v.chunk().z!=z);need(rows.size()==1,"selected already verified plan root");}
 Map<Long,RandomState> rs=new HashMap<>();Map<Long,ChunkGeneratorStructureState> states=new HashMap<>();
 long began=System.nanoTime();int attempted=0,valid=0;
 for(var v:rows){if(System.nanoTime()-began>BUDGET_NS){log("DETACHED_TIME_BOUND attempted="+attempted+" remaining="+(rows.size()-attempted));break;}
 long seed=v.seed();var q=v.chunk();attempted++;if(seed==w.getSeed())need(w.getChunkSource().getChunkNow(q.x,q.z)==null,"candidate not already loaded "+q);
 var random=rs.computeIfAbsent(seed,k->RandomState.create(g.generatorSettings().value(),regs.lookupOrThrow(Registries.NOISE),k));var state=states.computeIfAbsent(seed,k->ChunkGeneratorStructureState.createForNormal(random,k,g.getBiomeSource(),regs.lookupOrThrow(Registries.STRUCTURE_SET)));
 ChunkPos nativePotential=placement.getPotentialStructureChunk(seed,Math.floorDiv(q.x,placement.spacing())*placement.spacing(),Math.floorDiv(q.z,placement.spacing())*placement.spacing());
 need(nativePotential.equals(q),"native random placement differs from offline shortlist");
 if(!placement.isStructureChunk(state,q.x,q.z)){log("DETACHED_REJECT_PLACEMENT seed="+seed+" chunk="+q+" label="+v.label());continue;}
 var start=type.generate(regs,g,g.getBiomeSource(),random,w.getStructureManager(),seed,q,0,w,type.biomes()::contains);
 if(!start.isValid()){log("DETACHED_REJECT_TERRAIN seed="+seed+" chunk="+q+" label="+v.label());continue;}
 valid++;var children=new ArrayList<String>();PoolElementStructurePiece found=null;
 for(var piece:start.getPieces())if(piece instanceof PoolElementStructurePiece a&&a.getElement() instanceof SinglePoolElement){String id=id(a);children.add(id);if(id.equals(NOOK.toString()))found=a;}
 log("DETACHED_ACTUAL_NATIVE_POOL seed="+seed+" chunk="+q+" children="+children+" NOOK="+(found!=null)+" no chunk loading/placement");
 if(found!=null){expected=found;selected=q;selectedSeed=seed;log("ACTUAL_SELECTED seed="+seed+" root="+q.x+","+q.z+" templateOrigin="+found.getPosition()+" rotation="+found.getRotation()+" attempted="+attempted+" valid="+valid+" totalBound="+rows.size());break;}}
 if(expected==null){finish("HOLD bounded survey attempted="+attempted+" valid="+valid+" totalBound="+rows.size()+" no native selected nook");return;}
 if(selectedSeed!=w.getSeed()){finish("SELECTED_OTHER_SEED actual detached root="+selectedSeed+","+selected.x+","+selected.z+" no terrain created; next run must use exact pinned matching donor and --only");return;}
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
