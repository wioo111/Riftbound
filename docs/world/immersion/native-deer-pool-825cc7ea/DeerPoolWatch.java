package privateqa.deer302;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.nio.file.*;
import java.lang.reflect.Field;
import java.util.*;
import dev.riftstrata.world.riftlife.StarDeer;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.*;
import net.minecraft.network.protocol.*;
import net.minecraft.network.protocol.game.*;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.common.Mod;

@Mod("privatedeer302")
public final class DeerPoolWatch {
    static final BlockPos SITE=new BlockPos(295,71,-101);
    static final int[][] CHUNKS={{16,-8},{17,-9},{17,-8},{19,-9}};
    static final int WINDOW=4800;
    static final ResourceLocation REALM=new ResourceLocation("riftstrata","far_rift");
    static final ResourceLocation WOODS=new ResourceLocation("riftstrata","far_rift_starlit_woods");
    static final UUID ACTOR=UUID.fromString("30200000-1000-4000-8000-000000000001");
    final Set<UUID> natural=new HashSet<>(), pending=new HashSet<>();
    final Set<BlockPos> pools=new LinkedHashSet<>();
    final Set<Long> inspected=new HashSet<>();
    final Map<UUID,Long> last=new HashMap<>();
    ServerLevel w; ServerPlayer player; Connection conn; EmbeddedChannel wire;
    EntityDataAccessor<Long> drink;
    boolean active; long start=-1; int waits,dryNegative,bankPositive,duration;
    final Set<UUID> positiveActors=new HashSet<>();
    static void out(String s){System.out.println("DEER302 "+s);}
    @SuppressWarnings("unchecked")
    public DeerPoolWatch(){
        if(!Boolean.getBoolean("privatedeer302"))return;
        try{Field f=StarDeer.class.getDeclaredField("DRINK_START");f.setAccessible(true);drink=(EntityDataAccessor<Long>)f.get(null);}
        catch(ReflectiveOperationException e){throw new IllegalStateException("private read-only drink observation missing",e);}
        var bus=MinecraftForge.EVENT_BUS;
        bus.addListener(this::start);
        bus.addListener(this::tick);
        bus.addListener(EventPriority.LOWEST,this::fin);
        bus.addListener(EventPriority.LOWEST,this::join);
    }
    void start(ServerStartedEvent e){
        var srv=e.getServer();var path=srv.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
        var pin=System.getProperty("privatedeer302.pin","");
        if(!pin.matches("[0-9a-f]{64}")||!path.getFileName().toString().equals("Deer302FreshSynthetic")
            ||!path.getParent().getFileName().toString().equals("fresh-"+pin.substring(0,8))
            ||!Files.isRegularFile(path.getParent().resolve("private-deer302.sentinel")))
            throw new IllegalStateException("private new Far Rift terrain only");
        w=srv.getLevel(ResourceKey.create(Registries.DIMENSION,REALM));
        if(w==null||w.getSeed()!=12001L||!w.getForcedChunks().isEmpty()
            ||!w.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING))throw new IllegalStateException("natural input required");
        player=new ServerPlayer(srv,w,new GameProfile(ACTOR,"Deer302QA"));
        conn=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(conn);conn.setProtocol(ConnectionProtocol.PLAY);
        wire.runPendingTasks();srv.getPlayerList().placeNewPlayer(conn,player);srv.getConnection().getConnections().add(conn);
        player.setGameMode(GameType.SURVIVAL);
        player.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.IRON_HELMET));
        player.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.IRON_CHESTPLATE));
        player.setItemSlot(EquipmentSlot.LEGS,new ItemStack(Items.IRON_LEGGINGS));
        player.setItemSlot(EquipmentSlot.FEET,new ItemStack(Items.IRON_BOOTS));
        // One predeclared ordinary spawn/ticket position in a fresh Far Rift terrain;
        // no force-load command, terrain mutation or entity spawn by this observer.
        var p=Vec3.atBottomCenterOf(SITE);
        player.teleportTo(w,p.x,p.y,p.z,Set.of(),0,0);w.getChunkSource().move(player);
        active=true;out("START pin="+pin+" seed="+w.getSeed()+" site="+SITE+" oneActorSetup=true newFarTerrain=true forced=0");
    }
    void fin(MobSpawnEvent.FinalizeSpawn e){
        if(active&&e.getLevel().getLevel()==w&&e.getEntity() instanceof StarDeer&&e.getSpawnType()==MobSpawnType.NATURAL)
            pending.add(e.getEntity().getUUID());
    }
    void join(EntityJoinLevelEvent e){
        if(active&&e.getLevel()==w&&e.getEntity() instanceof StarDeer d&&!e.loadedFromDisk()&&pending.remove(d.getUUID())){
            natural.add(d.getUUID());out("NATURAL_JOIN uuid="+d.getUUID()+" pos="+d.blockPosition()+" tick="+w.getGameTime());
        }
    }
    boolean loaded(BlockPos p){return w.hasChunkAt(p)&&!w.isOutsideBuildHeight(p);}
    boolean water(BlockPos p){
        return loaded(p)&&loaded(p.below())&&loaded(p.above())&&w.getFluidState(p).is(FluidTags.WATER)
            &&w.getBlockState(p.below()).isFaceSturdy(w,p.below(),Direction.UP)
            &&w.getBlockState(p.above()).getCollisionShape(w,p.above()).isEmpty();
    }
    boolean naturalPool(BlockPos p){
        if(!loaded(p)||!w.getBiome(p).is(WOODS)||!w.getBlockState(p).is(Blocks.WATER)||!w.getFluidState(p).isSource())return false;
        for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++){
            var q=p.offset(dx,0,dz);
            if(!loaded(q)||!loaded(q.below())||!loaded(q.above())||!loaded(q.above(2))
                ||!w.getBiome(q).is(WOODS)||!w.getBlockState(q.below()).is(Blocks.END_STONE)
                ||!w.getBlockState(q.above()).isAir()||!w.getBlockState(q.above(2)).isAir())return false;
            if((dx!=0||dz!=0)&&!w.getBlockState(q).is(Blocks.MOSS_BLOCK))return false;
        }
        return true;
    }
    void pools(){
        for(int[] c:CHUNKS){
            long key=ChunkPos.asLong(c[0],c[1]);
            if(inspected.contains(key))continue;
            var chunk=w.getChunkSource().getChunkNow(c[0],c[1]);if(chunk==null)continue;
            inspected.add(key);
            for(int lx=2;lx<=13;lx++)for(int lz=2;lz<=13;lz++){
                int x=c[0]*16+lx,z=c[1]*16+lz;
                var p=new BlockPos(x,w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z)-1,z);
                if(naturalPool(p)){pools.add(p.immutable());out("POOL_NATURAL_SOURCE pos="+p+" completeNative5x5=true tick="+w.getGameTime());}
            }
        }
    }
    void observations(){
        for(StarDeer d:w.getEntitiesOfClass(StarDeer.class,new AABB(SITE).inflate(64),m->m.isAlive()&&natural.contains(m.getUUID()))){
            long stamp=d.getEntityData().get(drink);var feet=d.blockPosition();
            if(!loaded(feet.below()))continue;
            boolean moss=w.getBlockState(feet.below()).is(Blocks.MOSS_BLOCK);
            BlockPos target=null;
            for(Direction dir:Direction.Plane.HORIZONTAL){
                var adj=feet.relative(dir);
                if(water(adj)){target=adj;break;}
                if(water(adj.below())){target=adj.below();break;}
            }
            long before=last.getOrDefault(d.getUUID(),-1L);last.put(d.getUUID(),stamp);
            if(moss&&target==null&&stamp<0)dryNegative++;
            if(moss&&target!=null&&pools.contains(target)&&stamp>=0&&!d.isInWaterOrBubble()&&d.onGround()){
                bankPositive++;
                if(before!=stamp||positiveActors.add(d.getUUID())){
                    positiveActors.add(d.getUUID());out("DRINK_NATURAL_ACTUAL uuid="+d.getUUID()+" feet="+feet+" pool="+target+" stamp="+stamp+" tick="+w.getGameTime()+" dryBank=true");
                }
                duration=Math.max(duration,(int)(w.getGameTime()-stamp));
            }
            if(before>=0&&stamp<0)out("DRINK_STOP uuid="+d.getUUID()+" tick="+w.getGameTime()+" oldStamp="+before);
        }
    }
    void drain(){
        wire.runPendingTasks();wire.runScheduledPendingTasks();
        for(int i=0;i<2048;i++){Object q=wire.readOutbound();if(q==null)break;
            if(q instanceof ClientboundKeepAlivePacket k)player.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));
            else if(q instanceof ClientboundPlayerPositionPacket k)player.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(k.getId()));
            ReferenceCountUtil.release(q);}
    }
    void finish(String why){
        out("SUMMARY reason="+why+" inspected="+inspected.size()+" naturalPools="+pools.size()+" naturalDeer="+natural.size()+" dryNegativeSamples="+dryNegative
            +" drinkingSamples="+bankPositive+" drinkingActors="+positiveActors.size()+" maxObservedDrinkAge="+duration+" forced="+w.getForcedChunks().size());
        active=false;w.getServer().getPlayerList().remove(player);w.getServer().getConnection().getConnections().remove(conn);
        wire.finishAndReleaseAll();out("COMPLETE_FOR_STOP");
    }
    void tick(TickEvent.LevelTickEvent e){
        if(!active||e.phase!=TickEvent.Phase.END||e.level!=w)return;
        try{
            waits++;drain();
            if(!player.isAlive()||player.isCreative()||player.isSpectator()||!w.getForcedChunks().isEmpty()){finish("hold-actor");return;}
            if(start<0){
                if(waits>1400){finish("hold-load");return;}
                if(waits<100||!w.isPositionEntityTicking(SITE))return;
                if(!w.getBiome(SITE).is(WOODS)||!w.getBlockState(SITE.below()).is(Blocks.MOSS_BLOCK)){finish("hold-site");return;}
                start=w.getGameTime();
            }
            if(w.getGameTime()%20==0)pools();
            if(w.getGameTime()%5==0)observations();
            if(w.getGameTime()-start>=WINDOW)finish("window-complete");
        }catch(Throwable e2){out("HOLD_EXCEPTION "+e2.getClass().getName()+": "+e2.getMessage());finish("hold-exception");}
    }
}
