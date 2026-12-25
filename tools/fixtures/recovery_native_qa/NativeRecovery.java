package privateqa.recoverynative;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.nio.file.*;
import java.util.*;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.network.*;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;

/** Rebuilt observer, not production. Ordinary native spectator tickets only.
 * No terrain writer, commands, force, or survival/GUI claim. */
@Mod("privateqa_recoverynative")
public final class NativeRecovery {
    static final long[] SEEDS={7105814753089342048L,5976480557733175271L,5189741696187694218L,8417549588219743953L,-8331096617781326846L,-3124860284662227210L};
    static final int[][] CENTERS={{-10,11},{-12,2},{7,16},{-14,11},{-3,-4},{5,-11}};
    static final UUID FRESH=UUID.fromString("d2200000-2026-4000-8000-000000000441"),COLD=UUID.fromString("d2200000-2026-4000-8000-000000000442");
    final int index=Integer.getInteger("recovery.index",-1);
    final String mode=System.getProperty("recovery.mode",""),expected=System.getProperty("recovery.digest","");
    ServerLevel w;Structure structure;RandomSpreadStructurePlacement spread;ChunkPos root,tile;
    final ArrayDeque<ChunkPos> candidates=new ArrayDeque<>(),tiles=new ArrayDeque<>();
    final Set<ChunkPos> full=new HashSet<>();
    final Map<ChunkPos,List<Witness>> rows=new HashMap<>();
    record Witness(String id,BlockPos at,String kind,String value){}
    ServerPlayer actor;Connection connection;EmbeddedChannel wire;int ticks,examined,fullSince=-1,checked,invalid;boolean running,selected;
    static void need(boolean x,String why){if(!x)throw new IllegalStateException(why);}
    static void log(String s){System.out.println("RECOVERY_QA "+s);}
    static String xyz(BlockPos p){return p.getX()+","+p.getY()+","+p.getZ();}
    static String box(BoundingBox b){return b.minX()+","+b.minY()+","+b.minZ()+","+b.maxX()+","+b.maxY()+","+b.maxZ();}
    static String canonical(Tag t){
        if(t instanceof CompoundTag c){var b=new StringBuilder("{");for(var k:new TreeSet<>(c.getAllKeys()))b.append(k.length()).append(':').append(k).append('=').append(canonical(c.get(k))).append(';');return b.append('}').toString();}
        if(t instanceof ListTag l){var b=new StringBuilder("[");for(var v:l)b.append(canonical(v)).append(';');return b.append(']').toString();}
        return t.toString();
    }
    static final Set<String> FOUR=Set.of("minecraft:zombie","minecraft:skeleton","minecraft:spider","minecraft:creeper");
    static final Set<String> SPECIALS=Set.of("minecraft:enderman","minecraft:witch","minecraft:slime","minecraft:drowned","minecraft:husk","minecraft:stray","minecraft:cave_spider");
    static Map<String,List<String>> weightRows(net.minecraft.world.level.biome.MobSpawnSettings settings,boolean expected,boolean modified){
        var out=new TreeMap<String,List<String>>();
        for(var row:settings.getMobs(net.minecraft.world.entity.MobCategory.MONSTER).unwrap()){
            String id=BuiltInRegistries.ENTITY_TYPE.getKey(row.type).toString();
            if(!FOUR.contains(id)&&!SPECIALS.contains(id))continue;
            int w=row.getWeight().asInt();if(expected&&modified&&FOUR.contains(id))w=w==0?0:Math.max(1,(int)((3L*w+5)/10));
            out.computeIfAbsent(id,k->new ArrayList<>()).add(w+"@"+row.minCount+":"+row.maxCount);
        }
        out.values().forEach(Collections::sort);return out;
    }
    void inspectLoadedSpawns(){
        var registry=w.registryAccess().registryOrThrow(Registries.BIOME);int examined=0,effected=0,originalRows=0;var four=new HashSet<String>();var mismatches=new ArrayList<String>();
        for(var key:registry.registryKeySet()){
            var h=registry.getHolderOrThrow(key);var b=h.value();boolean target=h.is(net.minecraft.tags.BiomeTags.IS_OVERWORLD)||key.location().toString().equals("riftstrata:corruption")||key.location().toString().equals("riftstrata:crimson");
            var original=b.modifiableBiomeInfo().getOriginalBiomeInfo().mobSpawnSettings();var old=weightRows(original,false,target);var expect=weightRows(original,true,target);var live=weightRows(b.getMobSettings(),false,target);
            if(!expect.equals(live))mismatches.add(key.location()+" expected="+expect+" actual="+live);
            if(target&&!old.equals(expect))effected++;examined++;
            for(String type:FOUR)if(target&&old.containsKey(type)){four.add(type);originalRows+=old.get(type).size();}
            log("REGISTRY_SPAWN biome="+key.location()+" inScope="+target+" original="+old+" actual="+live);
        }
        log("REGISTRY_SPAWN_TOTAL biomes="+examined+" changed="+effected+" fourRows="+originalRows+" seen="+new TreeSet<>(four)+" mismatches="+mismatches);
        need(examined>0&&effected>0&&originalRows>0&&four.equals(FOUR)&&mismatches.isEmpty(),"actual registered group weights/specials differ; see spawn rows (no density claim)");
    }
    public NativeRecovery(){if(Set.of("detached","physical","cold").contains(mode)){var bus=MinecraftForge.EVENT_BUS;bus.addListener(this::start);bus.addListener(this::tick);}}
    boolean noForce(){for(var l:w.getServer().getAllLevels())if(!l.getForcedChunks().isEmpty())return false;return true;}
    void start(ServerStartedEvent e){try{
        var server=e.getServer();w=server.overworld();
        // Require the actually transformed SRG method in the running Forge JVM.
        var clicked=net.minecraft.world.inventory.AbstractContainerMenu.class.getDeclaredMethod("riftstrata$nativeClicked",int.class,int.class,net.minecraft.world.inventory.ClickType.class,net.minecraft.world.entity.player.Player.class);
        need(clicked.getReturnType()==void.class,"chest click exact declared wrapper");
        log("CHEST_CLICK_TRANSFORM installed=true method="+clicked.getName());var dir=server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
        need(dir.getFileName().toString().equals("RecoveryBadlandsSynthetic")&&dir.toRealPath().equals(dir),"exact private directory");
        var marker=dir.resolveSibling("recovery-native-private");need(Files.isRegularFile(marker)&&!Files.isSymbolicLink(marker)&&Files.readString(marker).strip().equals("private recovery native QA"),"private sentinel");
        need(index>=0&&index<6&&w.getSeed()==SEEDS[index]&&w.players().isEmpty()&&noForce(),"fixed cohort and zero force");
        var id=new ResourceLocation("riftstrata","wild_badlands_settlement");
        structure=w.registryAccess().registryOrThrow(Registries.STRUCTURE).get(id);
        var set=w.registryAccess().registryOrThrow(Registries.STRUCTURE_SET).get(id);
        need(structure!=null&&set!=null&&set.structures().size()==1&&set.structures().get(0).weight()==1&&set.structures().get(0).structure().value()==structure&&set.placement() instanceof RandomSpreadStructurePlacement,"exact actual native singleton");
        var raw=net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity.class.getDeclaredMethod("riftstrata$nativeUnpackLoot",net.minecraft.world.entity.player.Player.class);
        need(raw.getReturnType()==void.class,"original loot unpack transform absent");log("CHEST_UNPACK_TRANSFORM installed=true method="+raw.getName());
        inspectLoadedSpawns();
        spread=(RandomSpreadStructurePlacement)set.placement();need(spread.spacing()==48,"exact native spacing");
        for(int d=0;d<=8;d++)for(int x=-d;x<=d;x++)for(int z=-d;z<=d;z++)if(Math.max(Math.abs(x),Math.abs(z))==d)candidates.add(spread.getPotentialStructureChunk(w.getSeed(),(CENTERS[index][0]+x)*48,(CENTERS[index][1]+z)*48));
        need(candidates.size()==289&&new HashSet<>(candidates).size()==289,"exact candidate roster");
        if(!mode.equals("detached")){
            need(expected.matches("[a-f0-9]{64}"),"reviewed exact detached digest");
            var ids=new HashSet<String>();for(String line:Files.readAllLines(dir.resolveSibling("witnesses.tsv"))){
                if(line.isBlank()||line.startsWith("#"))continue;var a=line.split("\t",-1);need(a.length==6&&ids.add(a[0]),"unique exact witness");
                var at=new BlockPos(Integer.parseInt(a[1]),Integer.parseInt(a[2]),Integer.parseInt(a[3]));need(Set.of("block","air","support","loot").contains(a[4]),"known physical witness kind");
                rows.computeIfAbsent(new ChunkPos(at),k->new ArrayList<>()).add(new Witness(a[0],at,a[4],a[5]));
            }
            need(ids.size()<=250000,"bounded exact witnesses");
        }
        running=true;log("START index="+index+" seed="+w.getSeed()+" mode="+mode);
        if(mode.equals("cold")){
            root=new ChunkPos(Integer.parseInt(System.getProperty("recovery.cx")),Integer.parseInt(System.getProperty("recovery.cz")));
            need(candidates.contains(root),"exact native root in cohort");selected=true;beginActor();tiles.add(root);next();
        }
    }catch(Throwable t){hold(t);}}
    void choose()throws Exception{
        if(candidates.isEmpty()){log("NO_ELIGIBLE fixed289=true");finish();return;}
        var q=candidates.remove();var chunks=w.getChunkSource();var g=chunks.getGenerator();
        need(chunks.getChunkNow(q.x,q.z)==null,"candidate already FULL "+q);
        // Same native anchor Y as BadlandsProductionTown.nativePlan and GenerationStub.
        // No terrain-score or preference filter.
        long c0=System.nanoTime();int x=q.getMiddleBlockX(),z=q.getMiddleBlockZ(),y=g.getBaseHeight(x,z,Heightmap.Types.WORLD_SURFACE_WG,w,chunks.randomState());
        boolean placement=spread.isStructureChunk(chunks.getGeneratorState(),q.x,q.z);
        boolean biome=structure.biomes().contains(g.getBiomeSource().getNoiseBiome(x>>2,y>>2,z>>2,chunks.randomState().sampler()));
        log("CANDIDATE i="+examined+++" root="+q.x+","+q.z+" placement="+placement+" biome="+biome+" surfaceY="+y);
        log("NATIVE_CANDIDATE_NS root="+q.x+","+q.z+" nanos="+(System.nanoTime()-c0));
        if(!placement||!biome)return;
        root=q;selected=true;log("FIRST_ELIGIBLE root="+root.x+","+root.z+" noReplacement=true");
        long g0=System.nanoTime();var actual=structure.generate(w.registryAccess(),g,g.getBiomeSource(),chunks.randomState(),w.getStructureManager(),w.getSeed(),root,0,w,structure.biomes()::contains);
        log("NATIVE_GENERATE_NS root="+root.x+","+root.z+" nanos="+(System.nanoTime()-g0));
        need(chunks.getChunkNow(root.x,root.z)==null,"detached no native target load");
        if(!actual.isValid()){log("SELECTED_HOLD root="+root.x+","+root.z+" reason=invalidNativeStart");finish();return;}
        long i0=System.nanoTime();String digest=identity(actual);var footprint=footprint(actual);
        log("OBSERVER_SIGNATURE_FOOTPRINT_NS nanos="+(System.nanoTime()-i0));
        var descriptor=actual.getPieces().get(0).createTag(StructurePieceSerializationContext.fromLevel(w));
        need(descriptor.contains("TownOrigin",Tag.TAG_LONG)&&descriptor.contains("TownTurn",Tag.TAG_STRING),"missing actual native town layout descriptor");
        need(descriptor.contains("TownVersion",Tag.TAG_INT)&&descriptor.contains("TownApproachEnd",Tag.TAG_INT)&&descriptor.contains("TownApproachMode",Tag.TAG_INT)&&descriptor.contains("TownApproachEndX",Tag.TAG_INT),"missing native producer approach fields");
        log("LAYOUT origin="+xyz(BlockPos.of(descriptor.getLong("TownOrigin")))+" turn="+descriptor.getString("TownTurn")+" version="+descriptor.getInt("TownVersion")+" approachEnd="+descriptor.getInt("TownApproachEnd")+" approachMode="+descriptor.getInt("TownApproachMode")+" approachEndX="+descriptor.getInt("TownApproachEndX"));
        need(footprint.stream().allMatch(c->chunks.getChunkNow(c.x,c.z)==null),"target footprint all unloaded");
        emitFootprint(footprint);log("DETACHED root="+root.x+","+root.z+" pieces="+actual.getPieces().size()+" bbox="+box(actual.getBoundingBox())+" digest="+digest);
        if(mode.equals("detached")){finish();return;}
        need(digest.equals(expected),"same current exact native detached start");need(footprint.containsAll(rows.keySet()),"all witnesses in actual footprint");beginActor();tiles.add(root);footprint.remove(root);tiles.addAll(footprint);next();
    }
    String identity(StructureStart start)throws Exception{
        need(start!=null&&start.isValid()&&start.getChunkPos().equals(root)&&start.getStructure()==structure&&!start.getPieces().isEmpty()&&start.getPieces().size()<=512,"exact bounded native start");
        var ctx=StructurePieceSerializationContext.fromLevel(w);var st=new StringBuilder();
        for(var p:start.getPieces())st.append(canonical(p.createTag(ctx))).append('\n');
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(st.toString().getBytes(StandardCharsets.UTF_8)));
    }
    TreeSet<ChunkPos> footprint(StructureStart s){
        var out=new TreeSet<ChunkPos>(Comparator.comparingInt((ChunkPos q)->q.x).thenComparingInt(q->q.z));out.add(root);
        for(var p:s.getPieces()){var b=p.getBoundingBox();for(int x=b.minX()>>4;x<=b.maxX()>>4;x++)for(int z=b.minZ()>>4;z<=b.maxZ()>>4;z++){need(Math.max(Math.abs(x-root.x),Math.abs(z-root.z))<=8,"native reference radius");out.add(new ChunkPos(x,z));}}
        need(out.size()<=289,"bounded complete footprint");return out;
    }
    void emitFootprint(Set<ChunkPos> f){for(var c:f)log("FOOTPRINT chunk="+c.x+","+c.z);}
    void beginActor(){
        UUID id=mode.equals("cold")?COLD:FRESH;var s=w.getServer();need(!Files.exists(s.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(id+".dat")),"distinct virgin observer actor");
        actor=new ServerPlayer(s,w,new GameProfile(id,"RecoveryNativeQA"));connection=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(connection);connection.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();
        s.getPlayerList().placeNewPlayer(connection,actor);s.getConnection().getConnections().add(connection);need(actor.getInventory().isEmpty(),"no provided inventory");actor.setGameMode(GameType.SPECTATOR);
    }
    void next(){
        tile=tiles.poll();fullSince=-1;
        if(tile==null){log("NATIVE_FOOTPRINT_COMPLETE chunks="+full.size()+" witnesses="+checked+" defects="+invalid+" controlledSpectator=true");need(invalid==0,"physical witness mismatch");finish();return;}
        // Ordinary player ticket; this is controlled generation and inspection,
        // not target approach gameplay. No forced ticket or manual chunk request.
        actor.teleportTo(w,tile.getMiddleBlockX()+48.5,w.getMaxBuildHeight()-5,tile.getMiddleBlockZ()+.5,Set.of(),0,0);w.getChunkSource().move(actor);
    }
    void pump(){wire.runPendingTasks();wire.runScheduledPendingTasks();Object m;for(int i=0;i<4096&&(m=wire.readOutbound())!=null;i++)try{
        if(m instanceof ClientboundKeepAlivePacket a)actor.connection.handleKeepAlive(new ServerboundKeepAlivePacket(a.getId()));
        if(m instanceof ClientboundPlayerPositionPacket a)actor.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(a.getId()));
    }finally{ReferenceCountUtil.release(m);}}
    void inspect(ChunkPos q){
        var c=w.getChunkSource().getChunkNow(q.x,q.z);need(c!=null,"actual local FULL read");
        need(q.equals(root)||c.getReferencesForStructure(structure).contains(root.toLong()),"actual native reference "+q);
        for(var row:rows.getOrDefault(q,List.of())){
            var at=row.at();var state=c.getBlockState(at);String id=BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();boolean ok=switch(row.kind()){
                case "block"->id.equals(row.value());
                case "air"->state.isAir()&&state.getFluidState().isEmpty();
                case "support"->!state.hasBlockEntity()&&state.getFluidState().isEmpty()&&state.isCollisionShapeFullBlock(w,at)&&!(state.getBlock() instanceof FallingBlock)&&id.equals(row.value());
                case "loot"->{var be=c.getBlockEntity(at);yield be!=null&&be.saveWithoutMetadata().getString("LootTable").equals(row.value());}
                default->false;};
            checked++;if(!ok)invalid++;
            log("WITNESS id="+row.id()+" pos="+xyz(at)+" kind="+row.kind()+" actual="+id+" exact="+ok);
        }
    }
    void tick(TickEvent.ServerTickEvent e){if(!running||e.phase!=TickEvent.Phase.END)return;try{
        need(noForce()&&++ticks<24000,"bounded zero force");
        if(!selected){choose();return;}if(actor==null)return;
        pump();if(w.getChunkSource().getChunkNow(tile.x,tile.z)==null){fullSince=-1;return;}if(fullSince<0)fullSince=ticks;if(ticks-fullSince<20)return;
        if(full.isEmpty()){
            var st=w.getChunkSource().getChunkNow(root.x,root.z).getStartForStructure(structure);need(identity(st).equals(expected),"actual generated or cold native start identity");
            var f=footprint(st);need(f.containsAll(rows.keySet()),"witnesses covered by actual native footprint");
            if(mode.equals("cold")){emitFootprint(f);f.remove(root);tiles.addAll(f);}
            log("ACTUAL_ROOT root="+root.x+","+root.z+" digest="+expected+" pieces="+st.getPieces().size());
        }
        inspect(tile);full.add(tile);log("FULL chunk="+tile.x+","+tile.z);next();
    }catch(Throwable t){hold(t);}}
    void hold(Throwable t){t.printStackTrace(System.out);log("HOLD "+t);finish();}
    void finish(){running=false;if(actor!=null){w.getServer().getConnection().getConnections().remove(connection);w.getServer().getPlayerList().remove(actor);wire.finishAndReleaseAll();actor=null;}log("STOP_NOW");}
}
