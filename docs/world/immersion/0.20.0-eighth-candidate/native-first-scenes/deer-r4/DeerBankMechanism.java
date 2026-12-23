package privateqa.deerbank302;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.nio.file.*;
import java.lang.reflect.Field;
import java.util.*;
import dev.riftstrata.world.riftlife.StarDeer;
import dev.riftstrata.world.riftlife.RiftHound;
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
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

@Mod("privatedeerbank302")
public final class DeerBankMechanism {
    static final ResourceLocation REALM=new ResourceLocation("riftstrata","far_rift");
    BlockPos POOL;
    static final BlockPos START=new BlockPos(248,112,-148);
    static final int[][] DRY_START_OFFSETS={{2,0},{-2,0},{0,2},{0,-2},{2,1},{2,-1},{-2,1},{-2,-1},{1,2},{1,-2},{-1,2},{-1,-2}};
    BlockPos selectedStart; int expectedCursor,expectedSample,expectedIndex;
    long expectedNext; boolean forecastLogged;
    static final BlockPos ACTOR_SITE=new BlockPos(244,114,-148);
    BlockPos THREAT_SITE; int setupMinX,setupMaxX,setupMinZ,setupMaxZ;
    UUID deerId; int forecastMatches,blockedByHounds,blockedTerrain;
    static final UUID ACTOR=UUID.fromString("30200000-1000-4000-8000-000000000002");
    static final int MAX_TICKS=2200;
    enum Phase {LOAD, DRY, APPROACH, DRINKING, THREAT, END}
    Phase phase=Phase.LOAD; ServerLevel w; ServerPlayer player; Connection conn; EmbeddedChannel wire;
    StarDeer deer; EntityDataAccessor<Long> drink; Object drinkGoal; WrappedGoal drinkWrapper; Field approachingField, bankField, standField, nextField, cursorField; long age,phaseTick,placedAt=-1,startStamp=-1,endStamp=-1;
    int drySamples,drinkSamples,threatSamples,maxAge,actualMoveTicks; boolean pathSeen,everMoved,threatSeen;
    static void out(String s){System.out.println("DEERBANK302 "+s);}
    @SuppressWarnings("unchecked")
    public DeerBankMechanism(){
        if(!Boolean.getBoolean("privatedeerbank302"))return;
        try{Field f=StarDeer.class.getDeclaredField("DRINK_START");f.setAccessible(true);drink=(EntityDataAccessor<Long>)f.get(null);}
        catch(ReflectiveOperationException e){throw new IllegalStateException("private read-only drink observation missing",e);}
        var bus=MinecraftForge.EVENT_BUS;bus.addListener(this::start);bus.addListener(this::tick);
    }
    void start(ServerStartedEvent e){
        var srv=e.getServer();var path=srv.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
        var pin=System.getProperty("privatedeerbank302.pin","");
        if(!pin.matches("[0-9a-f]{64}")||!path.getFileName().toString().equals("Deer302BankSynthetic")
            ||!path.getParent().getFileName().toString().equals("bank-"+pin.substring(0,8)+"-r4")
            ||!Files.isRegularFile(path.getParent().resolve("private-deerbank302.sentinel")))
            throw new IllegalStateException("private cold arm only");
        w=srv.getLevel(ResourceKey.create(Registries.DIMENSION,REALM));
        if(w==null||w.getSeed()!=12001L||!w.getForcedChunks().isEmpty())throw new IllegalStateException("natural source world required");
        player=new ServerPlayer(srv,w,new GameProfile(ACTOR,"DeerBank302QA"));
        conn=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(conn);conn.setProtocol(ConnectionProtocol.PLAY);
        wire.runPendingTasks();srv.getPlayerList().placeNewPlayer(conn,player);srv.getConnection().getConnections().add(conn);
        player.setGameMode(GameType.CREATIVE);
        player.getAbilities().flying=true;player.onUpdateAbilities();
        player.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.DIAMOND_HELMET));
        player.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.DIAMOND_CHESTPLATE));
        player.setItemSlot(EquipmentSlot.LEGS,new ItemStack(Items.DIAMOND_LEGGINGS));
        player.setItemSlot(EquipmentSlot.FEET,new ItemStack(Items.DIAMOND_BOOTS));
        player.setShiftKeyDown(true);
        playerAt(ACTOR_SITE);out("START seed=12001 pin="+pin+" creativeObserver=true controlledNewDeerPending=true controlledPlatform=true originalNaturalPoolUntouched=true");
    }
    void playerAt(BlockPos pos){
        var p=Vec3.atBottomCenterOf(pos);
        player.teleportTo(w,p.x,p.y,p.z,Set.of(),0,0);w.getChunkSource().move(player);
    }
    boolean loaded(BlockPos p){return !w.isOutsideBuildHeight(p)&&w.hasChunkAt(p);}
    boolean bank(BlockPos p){
        return loaded(p)&&loaded(p.below())&&loaded(p.above())&&w.getBlockState(p.below()).is(Blocks.MOSS_BLOCK)
            &&w.getBlockState(p).isAir()&&w.getBlockState(p.above()).isAir();
    }
    boolean source(){
        if(POOL==null||!loaded(POOL)||!w.getBlockState(POOL).is(Blocks.WATER)||!w.getFluidState(POOL).isSource())return false;
        for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++){
            var p=POOL.offset(x,0,z);
            if(!loaded(p.below())||!loaded(p.above(2))||!w.getBlockState(p.below()).is(Blocks.END_STONE)
                ||!w.getBlockState(p.above()).isAir()||!w.getBlockState(p.above(2)).isAir())return false;
            if((x!=0||z!=0)&&!w.getBlockState(p).is(Blocks.MOSS_BLOCK))return false;
        }
        return true;
    }
    boolean localWater(BlockPos feet){
        for(Direction d:Direction.Plane.HORIZONTAL){
            var p=feet.relative(d);
            for(int down=0;down<=1;down++){var q=p.below(down);if(loaded(q)&&w.getFluidState(q).is(FluidTags.WATER))return true;}
        }
        return false;
    }
    boolean poolAdjacent(){
        var p=deer.blockPosition();
        return Math.abs(POOL.getX()-p.getX())+Math.abs(POOL.getZ()-p.getZ())==1&&Math.abs(POOL.getY()-p.getY())<=1;
    }
    boolean clearPlacement(BlockPos start){
        if(!bank(start)||localWater(start)||!w.isPositionEntityTicking(start)){blockedTerrain++;return false;}
        var body=deer.getBoundingBox().move(Vec3.atBottomCenterOf(start).subtract(deer.position()));
        if(!w.noCollision(deer,body)){blockedTerrain++;return false;}
        if(!w.getEntitiesOfClass(RiftHound.class,body.inflate(10,3,10),e->e.isAlive()).isEmpty()){blockedByHounds++;return false;}
        return true;
    }
    boolean preparePredictedPlatform(long now) throws ReflectiveOperationException {
        long next=nextField.getLong(drinkGoal);
        int cursor=cursorField.getInt(drinkGoal),id=deer.getId(),first=Math.floorMod(cursor+id*17,338);
        BlockPos chosen=null;int best=999,index=-1,sampleValue=-1;
        for(int i=0;i<32;i++){
            int sample=(first+i*17)%338;
            if(sample<169)continue; // real source must be ONE below dry feet
            int plane=sample%169,dx=plane%13-6,dz=plane/13-6;
            int dist=dx*dx+dz*dz;
            if(dist<4||dist>25)continue;
            forecastMatches++;
            if(dist<best){best=dist;chosen=START.offset(dx,-1,dz);index=i;sampleValue=sample;}
        }
        if(chosen==null)return false;
        int x0=Math.min(START.getX(),chosen.getX())-2,x1=Math.max(START.getX(),chosen.getX())+2;
        int z0=Math.min(START.getZ(),chosen.getZ())-2,z1=Math.max(START.getZ(),chosen.getZ())+2;
        // The test-only platform is wholly inside actual loaded empty air; no terrain erased.
        // At most 81 cells per layer, two layers and exactly one source. No global scan.
        for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++)for(int y=START.getY()-2;y<=START.getY()+2;y++){
            var p=new BlockPos(x,y,z);
            if(!loaded(p)||!w.getWorldBorder().isWithinBounds(p)||!w.getBlockState(p).isAir()||!w.getFluidState(p).isEmpty()){
                blockedTerrain++;return false;
            }
        }
        AABB testBox=new AABB(x0,START.getY()-2,z0,x1+1,START.getY()+3,z1+1).inflate(10,3,10);
        if(!w.getEntitiesOfClass(RiftHound.class,testBox,e->e.isAlive()).isEmpty()){blockedByHounds++;return false;}
        POOL=chosen;setupMinX=x0;setupMaxX=x1;setupMinZ=z0;setupMaxZ=z1;
        expectedCursor=cursor;expectedNext=next;expectedSample=sampleValue;expectedIndex=index;
        out("FORECAST_SELECTED controlledPlatformStart="+START+" next="+next+" now="+now+" cursor="+cursor
            +" entityId="+id+" sample="+sampleValue+" candidateIndex="+index+" source="+POOL+" readOnly=true preJoin=true");
        int writes=0;
        for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++){
            var top=new BlockPos(x,START.getY()-1,z);
            if(!w.setBlock(top.below(),Blocks.END_STONE.defaultBlockState(),3))throw new IllegalStateException("test base write rejected");
            writes++;
            if(!top.equals(POOL)){
                if(!w.setBlock(top,Blocks.MOSS_BLOCK.defaultBlockState(),3))throw new IllegalStateException("test bank write rejected");
                writes++;
            }
        }
        if(!w.setBlock(POOL,Blocks.WATER.defaultBlockState(),3))throw new IllegalStateException("test source write rejected");
        writes++;
        out("CONTROLLED_PLATFORM_BUILT writes="+writes+" source="+POOL+" sourceLevelZero="+w.getFluidState(POOL).isSource()
            +" initialDry="+bank(START)+" adjacent="+localWater(START)+" originalNaturalPoolUntouched=true");
        return source()&&bank(START)&&!localWater(START);
    }
    BlockPos threatStand(){
        var feet=deer.blockPosition();
        for(Direction dir:Direction.Plane.HORIZONTAL)for(int distance=2;distance<=3;distance++){
            var p=feet.relative(dir,distance);
            if(p.getX()>=setupMinX&&p.getX()<=setupMaxX&&p.getZ()>=setupMinZ&&p.getZ()<=setupMaxZ&&bank(p))return p;
        }
        return null;
    }
    void drain(){
        wire.runPendingTasks();wire.runScheduledPendingTasks();
        for(int i=0;i<2048;i++){Object q=wire.readOutbound();if(q==null)break;
            if(q instanceof ClientboundKeepAlivePacket k)player.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));
            else if(q instanceof ClientboundPlayerPositionPacket k)player.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(k.getId()));
            ReferenceCountUtil.release(q);}
    }
    void bindGoal() throws ReflectiveOperationException {
        for(Field selector:Mob.class.getDeclaredFields()){
            if(selector.getType()!=GoalSelector.class)continue;
            selector.setAccessible(true);
            var goals=(GoalSelector)selector.get(deer);
            for(var wrapped:goals.getAvailableGoals()){
                var g=wrapped.getGoal();
                if(!g.getClass().getName().endsWith("$DrinkAtBank"))continue;
                drinkGoal=g;drinkWrapper=wrapped;
                approachingField=g.getClass().getDeclaredField("approaching");
                bankField=g.getClass().getDeclaredField("bank");
                standField=g.getClass().getDeclaredField("stand");
                nextField=g.getClass().getDeclaredField("next");cursorField=g.getClass().getDeclaredField("probeCursor");
                approachingField.setAccessible(true);bankField.setAccessible(true);standField.setAccessible(true);
                nextField.setAccessible(true);cursorField.setAccessible(true);
                return;
            }
        }
        throw new IllegalStateException("exact production drink goal not found");
    }
    void finish(String why){
        phase=Phase.END;out("SUMMARY reason="+why+" controlledDeerUUID="+deerId+" forecastMatches="+forecastMatches+" blockedByHounds="+blockedByHounds+" blockedTerrain="+blockedTerrain+" placedOnce="+(placedAt>=0)+" actualPath="+pathSeen
            +" moved="+everMoved+" moveTicks="+actualMoveTicks+" drySamples="+drySamples+" drinkSamples="+drinkSamples+" maxAge="+maxAge
            +" threatSeen="+threatSeen+" threatSamples="+threatSamples+" controlledSourceStillReal="+source()+" forced="+w.getForcedChunks().size());
        w.getServer().getPlayerList().remove(player);w.getServer().getConnection().getConnections().remove(conn);
        wire.finishAndReleaseAll();out("COMPLETE_FOR_STOP");
    }
    void tick(TickEvent.LevelTickEvent e){
        if(w==null||phase==Phase.END||e.phase!=TickEvent.Phase.END||e.level!=w)return;
        try{
            age++;drain();long now=w.getGameTime();
            if(!player.isAlive()||!w.getForcedChunks().isEmpty()){finish("hold-actor");return;}
            if(phase==Phase.LOAD){
                if(age>500){finish("hold-load-or-no-safe-forecast");return;}
                if(age<100||!w.isPositionEntityTicking(ACTOR_SITE)||!w.isPositionEntityTicking(START))return;
                if(deer==null){
                    var type=ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation("riftstrata","star_deer"));
                    if(type==null||!(type.create(w) instanceof StarDeer d)){finish("hold-create");return;}
                    deer=d;deerId=d.getUUID();bindGoal();
                    out("CONTROLLED_ENTITY_CREATED uuid="+deerId+" id="+deer.getId()+" preJoin=true initialNext="+nextField.getLong(drinkGoal)
                        +" initialCursor="+cursorField.getInt(drinkGoal)+" drinkStamp="+deer.getEntityData().get(drink));
                }
                if(!preparePredictedPlatform(now)){finish("hold-platform-preflight");return;}
                selectedStart=START;
                if(localWater(selectedStart)||deer.getEntityData().get(drink)>=0){finish("hold-precondition");return;}
                var pos=Vec3.atBottomCenterOf(selectedStart);
                // One normal controlled entity creation and initial placement. No artificial water,
                // goal state, navigation, position updates, RNG changes or deleted wildlife.
                deer.moveTo(pos.x,pos.y,pos.z,0,0);
                deer.finalizeSpawn(w,w.getCurrentDifficultyAt(selectedStart),MobSpawnType.COMMAND,null,null);
                if(!w.addFreshEntity(deer)){finish("hold-controlled-join-rejected");return;}
                placedAt=now;phase=Phase.APPROACH;phaseTick=now;drySamples=1;
                out("PLACED_ONCE uuid="+deerId+" spawnType=COMMAND actualFeet="+deer.blockPosition()+" sourceDistance="+Math.sqrt(POOL.distSqr(deer.blockPosition()))
                    +" waterAdjacent="+localWater(deer.blockPosition())+" drinkStamp="+deer.getEntityData().get(drink));return;
            }
            if(deer==null||!deer.isAlive()||w.getEntity(deerId)!=deer||!source()){finish("hold-source-or-animal");return;}
            long stamp=deer.getEntityData().get(drink);
            if(phase==Phase.APPROACH){
                if(now-phaseTick>MAX_TICKS){finish("hold-no-legal-approach");return;}
                if(!forecastLogged && cursorField.getInt(drinkGoal)!=expectedCursor){
                    forecastLogged=true;out("FORECAST_OBSERVED tick="+now+" expectedNext="+expectedNext
                        +" oldCursor="+expectedCursor+" actualCursor="+cursorField.getInt(drinkGoal)
                        +" expectedSample="+expectedSample+" expectedIndex="+expectedIndex
                        +" actualApproaching="+approachingField.getBoolean(drinkGoal)+" actualBank="+bankField.get(drinkGoal));
                }
                if(!pathSeen&&forecastLogged&&now-phaseTick>150){finish("hold-forecast-did-not-yield-native-path");return;}
                if(!pathSeen&&now-phaseTick>240){finish("hold-no-safe-native-probe-after-spawn");return;}
                var path=deer.getNavigation().getPath();
                if(approachingField.getBoolean(drinkGoal)&&POOL.equals(bankField.get(drinkGoal))&&path!=null&&!path.isDone()&&path.getNodeCount()>=1&&path.getNodeCount()<=16){
                    var end=path.getNode(path.getNodeCount()-1).asBlockPos();
                    if(end.equals(standField.get(drinkGoal))&&Math.abs(end.getX()-POOL.getX())+Math.abs(end.getZ()-POOL.getZ())==1
                        &&Math.abs(end.getY()-POOL.getY())<=1){
                        if(!pathSeen)out("NATIVE_DRINK_GOAL_PATH_TO_REAL_BANK nodes="+path.getNodeCount()+" end="+end+" tick="+now);
                        pathSeen=true;
                    }
                }
                if(!deer.blockPosition().equals(selectedStart)){everMoved=true;actualMoveTicks++;}
                if(stamp>=0){
                    if(!poolAdjacent()||!bank(deer.blockPosition())||!pathSeen||!everMoved){finish("hold-unattributed-drink");return;}
                    startStamp=stamp;phase=Phase.DRINKING;phaseTick=now;
                    out("DRINK_ACTUAL stamp="+stamp+" feet="+deer.blockPosition()+" pool="+POOL+" tick="+now);
                }
                return;
            }
            if(phase==Phase.DRINKING){
                if(stamp==startStamp&&poolAdjacent()&&bank(deer.blockPosition())&&deer.onGround()&&!deer.isInWaterOrBubble()){
                    drinkSamples++;maxAge=Math.max(maxAge,(int)(now-stamp));return;
                }
                if(stamp>=0||maxAge<38){finish("hold-interrupted-first-drink");return;}
                endStamp=now;out("FULL_DRINK_STOP start="+startStamp+" stop="+endStamp+" samples="+drinkSamples+" maxAge="+maxAge);
                THREAT_SITE=threatStand();if(THREAT_SITE==null){finish("hold-threat-site");return;}
                player.setGameMode(GameType.SURVIVAL);player.getAbilities().flying=false;player.onUpdateAbilities();player.setShiftKeyDown(false);playerAt(THREAT_SITE);phase=Phase.THREAT;phaseTick=now;
                return;
            }
            if(phase==Phase.THREAT){
                if(deer.distanceToSqr(player)<49&&deer.hasLineOfSight(player)&&!player.isShiftKeyDown())threatSeen=true;
                if(threatSeen&&stamp<0)threatSamples++;
                if(stamp>=0&&deer.distanceToSqr(player)<49&&deer.hasLineOfSight(player)){finish("fail-threat-drink");return;}
                if(now-phaseTick>=30)finish(threatSeen&&threatSamples>=20?"complete":"hold-threat-unobserved");
            }
        }catch(Throwable e2){out("HOLD_EXCEPTION "+e2.getClass().getName()+": "+e2.getMessage());finish("hold-exception");}
    }
}
