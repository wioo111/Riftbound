package privateqa.worldevents;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.lang.reflect.Method;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.PlayLevelSoundEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod("privateworldeventqa")
@Mod.EventBusSubscriber(modid="privateworldeventqa")
public final class ColdOwnerNative {
    static final BlockPos STAND=new BlockPos(5430,104,3655), VIEW_STAND=new BlockPos(5431,104,3656), SHELTER=new BlockPos(5439,104,3655);
    static final UUID OWNER=UUID.fromString("68880000-0000-4000-8000-000000000001"), VIEWER=UUID.fromString("68880000-0000-4000-8000-000000000002");
    static ServerLevel world;
    static Local owner,viewer;
    static long begin;
    static int stage;
    static boolean running,cancelSound,patched;
    static class Local {
        ServerPlayer player; EmbeddedChannel channel; int snowPackets,snowTotal,sounds;
        double x,y,z;float volume,pitch;
        void reset(){snowPackets=snowTotal=sounds=0;}
    }
    static void need(boolean v,String s){if(!v)throw new IllegalStateException(s);}
    static Local join(UUID id,String name){
        var server=world.getServer();
        var player=new ServerPlayer(server,world,new GameProfile(id,name));
        BlockPos initial=id.equals(OWNER)?STAND:VIEW_STAND;
        player.moveTo(initial.getX()+.5,initial.getY(),initial.getZ()+.5,0,0);
        var wire=new Connection(PacketFlow.SERVERBOUND);var ch=new EmbeddedChannel(wire);
        wire.setProtocol(ConnectionProtocol.PLAY);ch.runPendingTasks();
        server.getPlayerList().placeNewPlayer(wire,player);
        server.getConnection().getConnections().add(wire);
        player.setGameMode(GameType.SURVIVAL);
        player.connection.teleport(initial.getX()+.5,initial.getY(),initial.getZ()+.5,0,0);
        Local out=new Local();out.player=player;out.channel=ch;return out;
    }
    static void drain(Local c){
        c.channel.runPendingTasks();Object packet;
        ClientboundPlayerPositionPacket teleport=null;ClientboundKeepAlivePacket keep=null;
        while((packet=c.channel.readOutbound())!=null){
            if(packet instanceof ClientboundPlayerPositionPacket a)teleport=a;
            if(packet instanceof ClientboundKeepAlivePacket a)keep=a;
            if(packet instanceof ClientboundLevelParticlesPacket a && a.getParticle().getType()==ParticleTypes.SNOWFLAKE){
                c.snowPackets++;c.snowTotal+=a.getCount();
            }
            if(packet instanceof ClientboundSoundPacket a && a.getSound().value().getLocation().equals(SoundEvents.SNOW_STEP.getLocation()) &&
                    a.getSource()==SoundSource.AMBIENT && Math.abs(a.getVolume()-.8F)<.001F && Math.abs(a.getPitch()-.6F)<.001F){
                c.sounds++;c.x=a.getX();c.y=a.getY();c.z=a.getZ();c.volume=a.getVolume();c.pitch=a.getPitch();
            }
            ReferenceCountUtil.release(packet);
        }
        if(teleport!=null)c.player.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(teleport.getId()));
        if(keep!=null)c.player.connection.handleKeepAlive(new ServerboundKeepAlivePacket(keep.getId()));
    }
    static void leave(Local c){
        if(c==null)return;
        var server=world.getServer();server.getConnection().getConnections().remove(c.player.connection.connection);
        server.getPlayerList().remove(c.player);c.channel.finishAndReleaseAll();
    }
    static void finish(String result){
        running=false;cancelSound=false;System.out.println("COLD68_TERMINAL "+result);try{leave(owner);}finally{leave(viewer);}
    }
    @SubscribeEvent public static void register(RegisterCommandsEvent e){
        if(!Boolean.getBoolean("riftstrata.qa.coldowner"))return;
        e.getDispatcher().register(net.minecraft.commands.Commands.literal("coldownerqa").requires(c->c.hasPermission(4)).executes(c->{
            world=c.getSource().getServer().overworld();need(world.getSeed()==-50119,"exact natural donor seed");
            need(world.getServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().endsWith("ColdOwner68Synthetic"),"disposable world");
            need(world.players().isEmpty(),"empty private actor roster");
            String arm=System.getProperty("riftstrata.qa.coldowner.arm");need("A".equals(arm)||"B".equals(arm),"arm");patched="B".equals(arm);
            // No acquisition lottery in this unit probe: the actual production pulse
            // is called once at a true native snowy site. Never forge a SavedData state.
            world.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,world.getServer());
            owner=join(OWNER,"Cold68Owner");viewer=join(VIEWER,"Cold68Viewer");
            begin=world.getGameTime();stage=0;running=true;return 1;
        }));
    }
    @SubscribeEvent public static void cancellation(PlayLevelSoundEvent.AtPosition e){
        if(running&&cancelSound&&e.getLevel()==world&&e.getSound()!=null&&e.getSound().value().getLocation().equals(SoundEvents.SNOW_STEP.getLocation())
                &&e.getSource()==SoundSource.AMBIENT&&Math.abs(e.getOriginalVolume()-.8F)<.001F&&Math.abs(e.getOriginalPitch()-.6F)<.001F)e.setCanceled(true);
    }
    static void checkSite()throws Exception{
        need(owner.player.isAlive()&&viewer.player.isAlive()&&!owner.player.isCreative()&&!viewer.player.isCreative(),"actual two survival players");
        need(owner.player.blockPosition().equals(STAND)&&viewer.player.blockPosition().equals(VIEW_STAND)&&viewer.player.distanceToSqr(owner.player)<16,"both recipients inside real cue range");
        need(world.getChunkSource().getChunkNow(STAND.getX()>>4,STAND.getZ()>>4)!=null&&world.getChunkSource().getChunkNow(SHELTER.getX()>>4,SHELTER.getZ()>>4)!=null,"ordinary loaded native chunks");
        need(world.isRaining()&&world.canSeeSky(STAND)&&world.getBiome(STAND).value().getPrecipitationAt(STAND)==Biome.Precipitation.SNOW,"natural snow/rain/sky");
        Method find=Class.forName("dev.riftstrata.encounter.ColdFrontHint").getDeclaredMethod("find",ServerLevel.class,BlockPos.class);find.setAccessible(true);
        need(SHELTER.equals(find.invoke(null,world,STAND)),"native natural shelter");
    }
    static void pulse()throws Exception{
        checkSite();owner.reset();viewer.reset();
        Method m=Class.forName("dev.riftstrata.encounter.ColdFrontHint").getDeclaredMethod("pulse",ServerLevel.class,Player.class,BlockPos.class);m.setAccessible(true);
        m.invoke(null,world,owner.player,SHELTER);
    }
    static void evidence(String arm){
        for(Local c:new Local[]{owner,viewer})System.out.println("COLD68_RECIPIENT "+arm+" uuid="+c.player.getUUID()+" particles="+c.snowPackets+" count="+c.snowTotal+" sound="+c.sounds+" xyz="+c.x+","+c.y+","+c.z+" volume="+c.volume+" pitch="+c.pitch+" hp="+c.player.getHealth());
    }
    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!running)return;
        try{
            drain(owner);drain(viewer);long now=world.getGameTime();
            if(stage==0&&now-begin>=100){
                // Two known existing positions, only the initial actor placement is controlled.
                owner.player.connection.teleport(STAND.getX()+.5,STAND.getY(),STAND.getZ()+.5,0,0);
                viewer.player.connection.teleport(VIEW_STAND.getX()+.5,VIEW_STAND.getY(),VIEW_STAND.getZ()+.5,0,0);
                begin=now;stage=1;return;
            }
            if(stage==1&&now-begin>=2){pulse();begin=now;stage=2;return;}
            if(stage==2&&now-begin>=2){
                evidence("NORMAL");
                need(owner.snowPackets>0&&(owner.snowTotal==3||owner.snowTotal==7)&&viewer.snowPackets==0,"actual owner-only particle budget");
                need(owner.sounds==1&&viewer.sounds==(patched?0:1),"actual positional sound ownership");
                if(!patched)need(owner.x==viewer.x&&owner.y==viewer.y&&owner.z==viewer.z,"same actual original broadcast position");
                cancelSound=true;pulse();begin=now;stage=3;return;
            }
            if(stage==3&&now-begin>=2){
                evidence("FORGE_CANCEL");
                need(owner.snowPackets>0&&viewer.snowPackets==0&&owner.sounds==0&&viewer.sounds==0,"existing Forge positional cancellation preserves particle-only path");
                finish("PASS arm="+(patched?"B":"A")+" native pulse two real connections; controlled initial actor positions; no natural acquisition claim");
            }
            if(now-begin>500)finish("HOLD timeout");
        }catch(Exception err){err.printStackTrace();finish("HOLD "+err);}
    }
}
