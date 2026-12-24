package privateqa.bolt;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.*;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import dev.riftstrata.progression.MagicBolt;
import dev.riftstrata.progression.PlayerProgression;

@Mod("privateboltqa") @Mod.EventBusSubscriber(modid="privateboltqa")
public final class Boundary209 {
    static final UUID CASTER=UUID.fromString("d131a265-a7ed-4247-b355-e2baeabcdd35"), VIEWER=UUID.fromString("d131a265-a7ed-4247-b355-e2baeabcdd36");
    static final Vec3 ORIGIN=new Vec3(.5,128,.5), VIEW=new Vec3(.5,128,5.5);
    static ServerLevel level;
    record Local(ServerPlayer player,Connection wire,EmbeddedChannel channel){}
    static Local caster, viewer;
    record Mark(int hints,int sounds,int particles){}
    record Edge(Vec3 pos,int yaw,BlockPos unloaded){}
    static final ArrayList<MagicBolt> bolts=new ArrayList<>();
    static int stage, ticks, stageStart, loads, sounds;
    static boolean running, scoped;
    static MagicBolt absent;
    static float afterMana, viewerHp;
    static int afterWear;
    static int explicitLoads, explicitSounds;
    static void need(boolean b,String why){if(!b)throw new IllegalStateException(why);}
    static Local join(UUID id,String name,Vec3 pos){
        var server=level.getServer();
        var p=new ServerPlayer(server,level,new GameProfile(id,name));
        p.moveTo(pos.x,pos.y,pos.z,0,0);
        var wire=new Connection(PacketFlow.SERVERBOUND);var channel=new EmbeddedChannel(wire);
        wire.setProtocol(ConnectionProtocol.PLAY);channel.runPendingTasks();
        server.getPlayerList().placeNewPlayer(wire,p);server.getConnection().getConnections().add(wire);
        p.setGameMode(GameType.SURVIVAL);p.connection.teleport(pos.x,pos.y,pos.z,0,0);
        return new Local(p,wire,channel);
    }
    static void leave(Local a){if(a==null)return;var s=level.getServer();s.getConnection().getConnections().remove(a.wire);s.getPlayerList().remove(a.player);a.channel.finishAndReleaseAll();}
    static void cleanup(){running=false;leave(caster);caster=null;leave(viewer);viewer=null;}
    @SubscribeEvent public static void cmd(net.minecraftforge.event.RegisterCommandsEvent e){
       if(!Boolean.getBoolean("riftstrata.qa.boundary209"))return;
       e.getDispatcher().register(net.minecraft.commands.Commands.literal("boundary209qa").requires(c->c.hasPermission(4)).executes(c->{
          level=c.getSource().getServer().overworld();need(level.getSeed()==2029&&level.getServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().endsWith("Boundary209Synthetic"),"exact private world");
          need(level.players().isEmpty()&&level.getForcedChunks().isEmpty(),"no competing players/tickets");
          level.getServer().setDifficulty(net.minecraft.world.Difficulty.PEACEFUL,true);
          caster=join(CASTER,"PrismBoundaryQA",ORIGIN);viewer=join(VIEWER,"BoltObserverQA",VIEW);
          var p=caster.player;
          p.getInventory().setItem(0,new ItemStack(dev.riftstrata.DestroyerContent.LANCE.get()));
          p.getInventory().setItem(1,new ItemStack(dev.riftstrata.progression.ProgressionContent.STARLIGHT_STAFF.get()));
          running=true;return 1;
       }));
    }
    @SubscribeEvent public static void load(net.minecraftforge.event.level.ChunkEvent.Load e){if(scoped&&e.getLevel()==level)loads++;}
    @SubscribeEvent public static void play(net.minecraftforge.event.PlayLevelSoundEvent.AtPosition e){if(scoped&&e.getLevel()==level)sounds++;}
    @SubscribeEvent public static void born(net.minecraftforge.event.entity.EntityJoinLevelEvent e){
        if(running&&!e.loadedFromDisk()&&e.getLevel()==level&&e.getEntity() instanceof MagicBolt b&&b.getOwner()==(caster==null?null:caster.player)){
            bolts.add(b);System.out.println("BOUND209_BORN "+b.getUUID()+" owner="+b.getOwner().getUUID()+" vel="+b.getDeltaMovement());
        }
    }
    static Mark drain(Local a){
        if(a==null)return new Mark(0,0,0);
        a.channel.runPendingTasks();int h=0,s=0,p=0;Object q;
        while((q=a.channel.readOutbound())!=null){
            try{
                if(q instanceof ClientboundPlayerPositionPacket v)a.player.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(v.getId()));
                if(q instanceof ClientboundKeepAlivePacket v)a.player.connection.handleKeepAlive(new ServerboundKeepAlivePacket(v.getId()));
                if(q instanceof ClientboundSystemChatPacket v&&v.overlay()&&v.content().getContents() instanceof TranslatableContents t&&t.getKey().equals("riftstrata.prism.wait_for_terrain"))h++;
                if(q instanceof ClientboundSetActionBarTextPacket v&&v.getText().getContents() instanceof TranslatableContents t&&t.getKey().equals("riftstrata.prism.wait_for_terrain"))h++;
                if(q instanceof ClientboundSoundPacket)s++;
                if(q instanceof ClientboundLevelParticlesPacket)p++;
            }finally{ReferenceCountUtil.release(q);}
        }
        return new Mark(h,s,p);
    }
    static void clear(){drain(caster);drain(viewer);}
    static boolean loaded(BlockPos p){return level.getChunkSource().getChunkNow(p.getX()>>4,p.getZ()>>4)!=null&&level.hasChunkAt(p);}
    // Find a true existing FULL-to-unavailable south boundary, no synchronous chunk requests.
    static Edge boundary(){
        int y=130;
        for(int r=0;r<=20;r++)for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++){
            if(Math.max(Math.abs(x),Math.abs(z))!=r)continue;
            Vec3 pos=new Vec3(x*16+8.5,y,z*16+15.75);
            BlockPos b=BlockPos.containing(pos), next=BlockPos.containing(pos.add(0,0,1.6));
            if(!loaded(b)||level.hasChunkAt(next)||level.getChunkSource().getChunkNow(next.getX()>>4,next.getZ()>>4)!=null)continue;
            if(!level.getBlockState(b).isAir()||!level.getBlockState(b.above()).isAir())continue;
            return new Edge(pos,0,next);
        }
        throw new IllegalStateException("no real loaded/unavailable boundary in bounded 41x41 read-only chunks");
    }
    static void startScope(){loads=sounds=0;scoped=true;}
    static void endScope(){scoped=false;explicitLoads=loads;explicitSounds=sounds;}
    static void prism(){
        var p=caster.player;var o=viewer.player;
        Edge e=boundary();Vec3 save=p.position(),os=o.position();
        float py=p.getYRot(),px=p.getXRot(),oy=o.getYRot(),ox=o.getXRot();
        p.getInventory().selected=0;var item=p.getMainHandItem();float mana=PlayerProgression.getMana(p);
        need(mana>=14&&item.getDamageValue()==0&&!p.getCooldowns().isOnCooldown(item.getItem()),"prism fresh paid resource precondition");
        clear();
        try{
            // Controlled atomic actor position/aim only, no new player-ticket tick.
            p.moveTo(e.pos.x,e.pos.y,e.pos.z,0,0);o.moveTo(e.pos.x-1,e.pos.y,e.pos.z-1,0,0);
            Vec3 from=p.getEyePosition(),to=from.add(p.getLookAngle().scale(24));
            need(loaded(BlockPos.containing(from))&&!level.hasChunkAt(e.unloaded)&&!level.hasChunksAt(BlockPos.containing(from),BlockPos.containing(to)),"actual loaded ray negative");
            startScope();
            var result=p.gameMode.useItem(p,level,item,InteractionHand.MAIN_HAND);endScope();
            Mark receiver=drain(caster),other=drain(viewer);
            need(result==InteractionResult.FAIL&&PlayerProgression.getMana(p)==mana&&item.getDamageValue()==0&&!p.getCooldowns().isOnCooldown(item.getItem()),"failed native gate no pay/claim/wear");
            need(receiver.hints==1&&other.hints==0&&receiver.sounds+other.sounds+receiver.particles+other.particles==0&&explicitLoads==0&&explicitSounds==0&&!level.hasChunkAt(e.unloaded)&&level.getForcedChunks().isEmpty(),"wait-only cue/no native force/trace");
            System.out.println("BOUND209_PRISM result="+result+" from="+from+" to="+to+" absent="+e.unloaded+" mp="+mana+" wear=0 cooldown=false receipts="+receiver+"/"+other+" loads="+explicitLoads);
        }finally{scoped=false;p.moveTo(save.x,save.y,save.z,py,px);o.moveTo(os.x,os.y,os.z,oy,ox);}
    }
    static MagicBolt cast(){
        var p=caster.player;p.getInventory().selected=1;var item=p.getMainHandItem();
        float pre=PlayerProgression.getMana(p);int wear=item.getDamageValue(),n=bolts.size();
        need(pre>=12&&!p.getCooldowns().isOnCooldown(item.getItem()),"natural recharge ready");
        var use=p.gameMode.useItem(p,level,item,InteractionHand.MAIN_HAND);
        need(use.consumesAction()&&bolts.size()==n+1&&PlayerProgression.getMana(p)==pre-12&&item.getDamageValue()==wear+1&&p.getCooldowns().isOnCooldown(item.getItem()),"actual original cast exactly once");
        System.out.println("BOUND209_PAID original mp="+pre+"->"+PlayerProgression.getMana(p)+" wear="+wear+"->"+item.getDamageValue());
        return bolts.get(n);
    }
    static void unavailable(){
        Edge e=boundary();MagicBolt b=cast();clear();
        var p=caster.player;var o=viewer.player;Vec3 os=o.position();
        float oy=o.getYRot(),ox=o.getXRot();
        float mp=PlayerProgression.getMana(p);int wear=p.getMainHandItem().getDamageValue();
        try{
            // Existing genuine projectile, relocated once before its real production callback.
            // Explicit direct tick() because ordinary entity-ticking radius need not reach this loaded edge.
            b.setPos(e.pos.x,e.pos.y,e.pos.z);o.moveTo(e.pos.x-1,e.pos.y,e.pos.z-1,0,0);
            BlockPos next=BlockPos.containing(b.position().add(b.getDeltaMovement()));
            need(b.getOwner()==p&&loaded(b.blockPosition())&&!level.hasChunkAt(next)&&next.getZ()>>4==e.unloaded.getZ()>>4,"real existing bolt and unavailable next chunk");
            clear();startScope();b.tick();endScope();Mark self=drain(caster),other=drain(viewer);
            need(b.isRemoved()&&b.getRemovalReason()==net.minecraft.world.entity.Entity.RemovalReason.DISCARDED&&PlayerProgression.getMana(p)==mp&&p.getMainHandItem().getDamageValue()==wear&&p.getCooldowns().isOnCooldown(p.getMainHandItem().getItem()),"real early discard/no extra spend");
            need(self.hints+other.hints+self.sounds+other.sounds+self.particles+other.particles==0&&explicitLoads==0&&explicitSounds==0&&!level.hasChunkAt(next)&&level.getForcedChunks().isEmpty(),"unavailable boundary no effect/load");
            System.out.println("BOUND209_UNAVAILABLE direct_native_tick=true uuid="+b.getUUID()+" next="+next+" mp="+mp+" wear="+wear+" receipts="+self+"/"+other+" loads="+explicitLoads);
        }finally{scoped=false;o.moveTo(os.x,os.y,os.z,oy,ox);}
    }
    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!running)return;
        try{
            ticks++;Mark m=drain(caster),v=drain(viewer);
            need(ticks<1400,"bounded observer");
            if(stage==0){
                if(ticks<60||!level.isPositionEntityTicking(BlockPos.containing(ORIGIN)))return;
                need(caster.player.position().distanceTo(ORIGIN)<.05&&viewer.player.position().distanceTo(VIEW)<.05,"original controlled stone arena");
                prism();unavailable();stage=1;stageStart=ticks;return;
            }
            if(stage==1){
                if(PlayerProgression.getMana(caster.player)<12||caster.player.getCooldowns().isOnCooldown(caster.player.getMainHandItem().getItem()))return;
                need(ticks-stageStart>20,"ordinary time passed");
                absent=cast();afterMana=PlayerProgression.getMana(caster.player);afterWear=caster.player.getMainHandItem().getDamageValue();viewerHp=viewer.player.getHealth();clear();
                leave(caster);caster=null;
                System.out.println("BOUND209_LOGOUT real original caster left; bolt="+absent.getUUID()+" viewerHP="+viewerHp+" originalMana="+afterMana+" wear="+afterWear);
                stage=2;stageStart=ticks;return;
            }
            if(stage==2){
                need(viewer.player.getHealth()==viewerHp&&v.hints==0&&v.sounds==0&&v.particles==0,"remaining viewer no damage/contact/quiet packet");
                need(absent.getOwner()==null&&absent.isRemoved()&&absent.getRemovalReason()==net.minecraft.world.entity.Entity.RemovalReason.DISCARDED,"actual scheduled owner-absent discard");
                if(ticks-stageStart<5)return;
                need(level.getForcedChunks().isEmpty(),"no forced chunks");
                System.out.println("BOUND209_PASS uuid="+absent.getUUID()+" normal_server_tick=true viewerHP="+viewerHp+" noOwner=true noImpact=true secondPaidMP="+afterMana+" wear="+afterWear);cleanup();
            }
        }catch(Throwable x){System.out.println("BOUND209_HOLD "+x);x.printStackTrace();cleanup();}
    }
}
