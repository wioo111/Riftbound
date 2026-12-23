package privateqa.thermal33;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.Set;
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
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;

@Mod("riftthermal33qa")
public final class ThermalRoute {
    static final UUID ID=UUID.fromString("92ad74b4-43e1-4392-ae22-a05533000033");
    static final int[][] PATH={
        {899,28,-1831},{899,28,-1832},{899,27,-1832},{899,26,-1832},
        {899,25,-1832},{899,24,-1832},{899,23,-1832},{899,22,-1832},
        {899,21,-1832},{899,21,-1831},{899,21,-1830},{899,21,-1829},
        {899,21,-1828},{899,21,-1827},{899,20,-1827},{899,20,-1826},
        {899,20,-1825},{899,20,-1824},{900,20,-1824},{900,20,-1823},{900,20,-1822}};
    static final BlockPos CHEST=new BlockPos(900,20,-1821);
    private ServerLevel world;
    private ServerPlayer player;
    private Connection connection;
    private EmbeddedChannel channel;
    private int tick,phase,at=1,stalls,steps,wet,air=300;
    private double distance;
    private boolean active;
    private String loot="";

    public ThermalRoute(){
        if(Boolean.getBoolean("riftthermal33qa")){
            MinecraftForge.EVENT_BUS.addListener(this::start);
            MinecraftForge.EVENT_BUS.addListener(this::tick);
        }
    }
    private static void log(String msg){System.out.println("THERMAL33_NATIVE "+msg);}
    private static void need(boolean yes,String why){if(!yes)throw new IllegalStateException(why);}
    private static BlockPos point(int i){int[] p=PATH[i];return new BlockPos(p[0],p[1],p[2]);}

    private void start(ServerStartedEvent event){
        var s=event.getServer();
        if(!s.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().toString().endsWith("Thermal33Synthetic"))
            throw new IllegalStateException("private observer requires disposable Thermal33Synthetic save");
        world=s.overworld();
        need(world.getSeed()==-50119L&&world.players().isEmpty(),"wrong cold world or existing players");
        player=new ServerPlayer(s,world,new GameProfile(ID,"Thermal33Probe"));
        connection=new Connection(PacketFlow.SERVERBOUND);
        channel=new EmbeddedChannel(connection);
        connection.setProtocol(ConnectionProtocol.PLAY);channel.runPendingTasks();
        s.getPlayerList().placeNewPlayer(connection,player);
        s.getConnection().getConnections().add(connection);
        player.setGameMode(GameType.SURVIVAL);
        player.getInventory().clearContent();
        player.removeAllEffects();
        player.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.TURTLE_HELMET));
        player.setItemInHand(InteractionHand.MAIN_HAND,
            PotionUtils.setPotion(new ItemStack(Items.POTION),Potions.WATER_BREATHING));
        Vec3 p=Vec3.atBottomCenterOf(point(0));
        player.teleportTo(world,p.x,p.y,p.z,Set.of(),0,0);
        player.setDeltaMovement(Vec3.ZERO);
        world.getChunkSource().move(player);
        active=true;
        log("START survival=true fixture_supplied_turtle_shell=true fixture_supplied_water_breathing_potion=1 initial_position=bell4 teleports_during_route=0");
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
    private void close(String why){
        if(!active)return;
        active=false;
        log(why);
        world.getServer().getConnection().getConnections().remove(connection);
        world.getServer().getPlayerList().remove(player);
        channel.finishAndReleaseAll();
        log("READY_FOR_CLEAN_STOP");
    }
    private void tick(TickEvent.LevelTickEvent e){
        if(!active||e.phase!=TickEvent.Phase.END||e.level!=world)return;
        try{
            drain();tick++;
            need(tick<1200&&player.isAlive()&&player.getHealth()==20,"time limit or damage");
            player.setDeltaMovement(Vec3.ZERO);
            if(tick%20==0){
                player.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(player.getX(),player.getY(),player.getZ(),player.onGround()));
                world.getChunkSource().move(player);
            }
            if(tick<70||!world.isPositionEntityTicking(player.blockPosition()))return;
            if(phase==0){
                need(world.getBlockState(point(0)).isAir()&&!player.isUnderWater(),"initial dry bell missing");
                if(player.getMainHandItem().is(Items.POTION)&&!player.isUsingItem())
                    player.gameMode.useItem(player,world,player.getMainHandItem(),InteractionHand.MAIN_HAND);
                var effect=player.getEffect(MobEffects.WATER_BREATHING);
                if(player.getMainHandItem().is(Items.GLASS_BOTTLE)&&effect!=null&&effect.getDuration()>1000){
                    phase=1;log("VANILLA_DRINK bottle=true duration="+effect.getDuration());
                }
                return;
            }
            need(player.hasEffect(MobEffects.WATER_BREATHING)&&player.getItemBySlot(EquipmentSlot.HEAD).is(Items.TURTLE_HELMET),"ordinary equipment contract failed");
            if(player.isUnderWater())wet++;
            air=Math.min(air,player.getAirSupply());
            if(phase==1&&at==PATH.length){
                need(player.isUnderWater()&&player.blockPosition().equals(point(PATH.length-1)),"chest approach not reached under water");
                need(world.getBlockEntity(CHEST) instanceof ChestBlockEntity,"missing naturally generated thermal chest");
                var hit=new BlockHitResult(Vec3.atCenterOf(CHEST).add(0,0,-.5),Direction.NORTH,CHEST,false);
                need(player.getEyePosition().distanceTo(hit.getLocation())<3,"ordinary chest reach failed");
                var result=player.gameMode.useItemOn(player,world,player.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
                need(result.consumesAction()&&player.containerMenu instanceof ChestMenu,"no normal chest menu");
                var menu=(ChestMenu)player.containerMenu;
                for(int i=0;i<27;i++){
                    if(menu.getSlot(i).getItem().isEmpty())continue;
                    ItemStack took=menu.quickMoveStack(player,i);
                    if(!took.isEmpty()){
                        loot=net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(took.getItem())+"@"+took.getCount();
                        break;
                    }
                }
                need(!loot.isEmpty(),"no native loot transferred");
                player.closeContainer();
                log("NATIVE_CHEST use="+result+" loot="+loot+" pos="+CHEST);
                phase=2;at=PATH.length-2;return;
            }
            if(phase==2&&at==-1){
                need(!player.isUnderWater()&&!player.isInWater()&&player.blockPosition().equals(point(0))
                    &&world.getBlockState(point(0)).isAir()&&world.getBlockState(point(0).above()).isAir()
                    &&wet>40&&steps==40&&distance>39.0&&air>=295,"dry bell return evidence incomplete");
                close("PASS completed_moves="+steps+" actual_distance="+distance+" wet_ticks="+wet+" min_air="+air+" hp="+player.getHealth()+" loot="+loot+" dry_return=true");return;
            }
            Vec3 next=Vec3.atBottomCenterOf(point(at));
            Vec3 gap=next.subtract(player.position());
            if(gap.length()<.05){steps++;at+=phase==1?1:-1;return;}
            Vec3 step=gap.length()>.18?gap.normalize().scale(.18):gap;
            Vec3 prior=player.position();
            player.move(MoverType.SELF,step);
            double moved=player.position().distanceTo(prior);
            distance+=moved;
            if(moved<Math.min(.03,step.length()/2))need(++stalls<=12,"native collision at "+point(at));
            else stalls=0;
        }catch(Throwable problem){problem.printStackTrace();close("HOLD "+problem);}
    }
}
