package privateqa.abyssrevisit;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ConduitBlockEntity;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;

@Mod("abyssrevisit33qa")
public final class ConduitRevisit {
    private static final UUID ID=UUID.fromString("33000000-0000-4000-8000-000000000001");
    private static final BlockPos GAP=new BlockPos(370,28,-542);
    private static final BlockPos SUPPORT=GAP.below();
    private static final BlockPos CORE=new BlockPos(370,28,-544);
    private static final Vec3 SAVED=new Vec3(349.5,63,-535.5);
    private static final String DONOR_ACTOR="6813c75126745bc1c0b40e0ca74711427880c374c449914fcc71f943d9a5842c";
    private ServerPlayer player;
    private ServerLevel world;
    private Connection wire;
    private EmbeddedChannel channel;
    private int ticks,leg,step,stalls,air=300,legAir=300,airWait,chargeWait,moves,wet,conduitTicks;
    private boolean running,repaired;
    private double distance;
    public ConduitRevisit(){
        if(Boolean.getBoolean("abyssrevisit33qa")){
            var bus=MinecraftForge.EVENT_BUS;bus.addListener(this::start);bus.addListener(this::tick);
        }
    }
    private static void log(String msg){System.out.println("ABYSS_REVISIT33 "+msg);}
    private static void need(boolean yes,String why){if(!yes)throw new IllegalStateException(why);}
    private static void guard(net.minecraft.server.MinecraftServer server){
        try{
            // LevelResource.ROOT expands to "." on this release; normalize
            // before checking the dedicated disposable folder name.
            Path root=server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
            need(root.equals(root.toRealPath())&&root.getFileName().toString().equals("Conduit33Synthetic")
                &&root.getParent().getFileName().toString().matches("conduit33-r[0-9]+")
                &&root.getParent().getParent().getFileName().toString().equals("qa-abyss33-revisit"),"disposable copied save path only: "+root);
            Path marker=root.getParent().resolve("private-conduit33.sentinel");
            need(Files.isRegularFile(marker)&&!Files.isSymbolicLink(marker),"private launcher sentinel missing");
            var signature=Files.readAllLines(marker);
            need(signature.equals(java.util.List.of("RIFTSTRATA_PRIVATE_CONDUIT33_V2",root.toString(),DONOR_ACTOR)),
                "private launcher sentinel mismatch");
            Path actor=server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(ID+".dat");
            need(Files.isRegularFile(actor)&&!Files.isSymbolicLink(actor),"exact prior actor save missing");
            String actual=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(actor)));
            need(actual.equals(DONOR_ACTOR),"wrong exact actor donor before vanilla load");
            log("GUARD private_copy_path=true actor_sha="+actual);
        }catch(java.io.IOException|java.security.NoSuchAlgorithmException err){
            throw new IllegalStateException("private fixture guard failed",err);
        }
    }
    void start(ServerStartedEvent e){
        var server=e.getServer();
        guard(server);
        world=server.overworld();
        need(world.getSeed()==12001&&world.players().isEmpty()&&world.getForcedChunks().isEmpty(),"wrong seed, actors or existing forced chunks");
        player=new ServerPlayer(server,world,new GameProfile(ID,"Abyss33Route"));
        wire=new Connection(PacketFlow.SERVERBOUND);channel=new EmbeddedChannel(wire);
        wire.setProtocol(ConnectionProtocol.PLAY);channel.runPendingTasks();
        server.getPlayerList().placeNewPlayer(wire,player);
        server.getConnection().getConnections().add(wire);
        running=true;
        try{
            need(player.position().distanceTo(SAVED)<.0001,"vanilla relog pose differs "+player.position());
            need(player.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&player.getActiveEffects().isEmpty()
                &&player.getHealth()==20&&player.getAirSupply()==300&&countPrismarine()==1&&iron(),"vanilla relog inventory/health/air/effect differs");
            log("REJOIN exact_player="+ID+" exact_saved_pos="+player.position()+" iron=true air=300 hp=20 original_prismarine=1 no_new_items=true teleports=0 effects=0");
        }catch(Throwable t){finish("HOLD "+t);}
    }
    private boolean iron(){
        return player.getItemBySlot(EquipmentSlot.HEAD).is(Items.IRON_HELMET)
            &&player.getItemBySlot(EquipmentSlot.CHEST).is(Items.IRON_CHESTPLATE)
            &&player.getItemBySlot(EquipmentSlot.LEGS).is(Items.IRON_LEGGINGS)
            &&player.getItemBySlot(EquipmentSlot.FEET).is(Items.IRON_BOOTS);
    }
    private int countPrismarine(){
        return player.getInventory().items.stream().filter(s->s.is(Items.PRISMARINE)).mapToInt(s->s.getCount()).sum();
    }
    private void drain(){
        channel.runPendingTasks();channel.runScheduledPendingTasks();
        for(int i=0;i<2048;i++){
            Object o=channel.readOutbound();if(o==null)break;
            if(o instanceof ClientboundPlayerPositionPacket p)player.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(p.getId()));
            if(o instanceof ClientboundKeepAlivePacket p)player.connection.handleKeepAlive(new ServerboundKeepAlivePacket(p.getId()));
            ReferenceCountUtil.release(o);
        }
    }
    private void finish(String why){
        if(!running)return;
        running=false;log(why);
        world.getServer().getConnection().getConnections().remove(wire);
        world.getServer().getPlayerList().remove(player);channel.finishAndReleaseAll();
        log("READY_FOR_CLEAN_STOP");
    }
    private void repair(){
        need(world.getBlockState(GAP).is(Blocks.WATER)&&world.getBlockState(SUPPORT).is(Blocks.SHROOMLIGHT)
            &&world.getBlockEntity(CORE) instanceof ConduitBlockEntity c&&!c.isActive(),"natural inactive frame not present");
        var eye=player.getEyePosition();
        var target=new Vec3(SUPPORT.getX()+.5,SUPPORT.getY()+.9999,SUPPORT.getZ()+.5);
        var hit=world.clip(new ClipContext(eye,target,ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,player));
        need(hit.getType()==HitResult.Type.BLOCK&&hit.getBlockPos().equals(SUPPORT)&&hit.getDirection()==Direction.UP
            &&eye.distanceToSqr(hit.getLocation())<16,"native support ray miss "+hit.getBlockPos()+" "+hit.getDirection());
        for(int i=0;i<9;i++)if(player.getInventory().getItem(i).is(Items.PRISMARINE)){player.getInventory().selected=i;break;}
        need(player.getMainHandItem().is(Items.PRISMARINE)&&countPrismarine()==1,"prior real prize not selected");
        var use=player.gameMode.useItemOn(player,world,player.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
        need(use.consumesAction()&&countPrismarine()==0&&world.getBlockState(GAP).is(Blocks.PRISMARINE),"native frame placement or inventory consumption failed");
        repaired=true;
        log("PLACED ordinary_use="+use+" native_ray_top="+hit.getBlockPos()+" block="+GAP+" previous_loot_spent=1 no_world_setup=true");
    }
    private void tick(TickEvent.LevelTickEvent e){
        if(!running||e.phase!=TickEvent.Phase.END||e.level!=world)return;
        try{
            drain();ticks++;player.setDeltaMovement(Vec3.ZERO);
            need(player.isAlive()&&player.getHealth()==20&&ticks<2600,"damage or bounded time limit");
            if(ticks%20==0){
                player.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(player.getX(),player.getY(),player.getZ(),player.onGround()));
                world.getChunkSource().move(player);
            }
            if(ticks<60||!world.isPositionEntityTicking(player.blockPosition()))return;
            need(player.getActiveEffects().stream().allMatch(v->repaired&&v.getEffect()==MobEffects.CONDUIT_POWER),"unexpected effect (no potions supplied)");
            if(player.isUnderWater())wet++;
            air=Math.min(air,player.getAirSupply());legAir=Math.min(legAir,player.getAirSupply());
            need(player.getAirSupply()>=36,"oxygen safety hold");
            if(leg==Path33.ROUTES.length){
                need(player.position().distanceTo(SAVED)<.07&&!player.isUnderWater()&&player.getAirSupply()>=295&&wet>0
                    &&moves>160&&repaired&&conduitTicks>0&&countPrismarine()==0&&world.getForcedChunks().isEmpty(),"final native return evidence incomplete");
                finish("PASS dry_surface="+player.position()+" min_air="+air+" hp=20 wet_ticks="+wet+" moves="+moves
                   +" actual_distance="+distance+" conduit_ticks="+conduitTicks+" prismarine_left=0");return;
            }
            var route=Path33.ROUTES[leg];
            if(step==route.length){
                if(leg==4){
                    need(player.isUnderWater(),"activation approach must remain in natural water");
                    if(!repaired)repair();
                    var power=player.getEffect(MobEffects.CONDUIT_POWER);
                    if(power==null||!(world.getBlockEntity(CORE) instanceof ConduitBlockEntity c)||!c.isActive()){
                        need(++chargeWait<=80,"normal conduit activation tick never observed");return;
                    }
                    conduitTicks=power.getDuration();log("NATIVE_CONDUIT active=true effect_ticks="+conduitTicks+" exact_core="+CORE+" no_potion=true");
                }else{
                    need(!player.isUnderWater(),"dry stop not reached");
                    if(player.getAirSupply()<295&&airWait++<120)return;
                    need(player.getAirSupply()>=295,"dry air did not recover normally");
                }
                log("LEG "+leg+" air_min="+legAir+" pos="+player.blockPosition()+(leg==4?" underwater=true":" dry=true"));
                leg++;step=0;legAir=300;airWait=0;return;
            }
            int[] v=route[step];var goal=Vec3.atBottomCenterOf(new BlockPos(v[0],v[1],v[2]));
            var delta=goal.subtract(player.position());
            if(delta.length()<.055){moves++;step++;return;}
            var push=delta.length()>.20?delta.normalize().scale(.20):delta;
            var before=player.position();player.move(MoverType.SELF,push);
            double moved=before.distanceTo(player.position());distance+=moved;
            if(moved<Math.min(.04,push.length()/2))need(++stalls<=14,"blocked at "+goal);
            else stalls=0;
        }catch(Throwable t){t.printStackTrace();finish("HOLD "+t);}
    }
}
