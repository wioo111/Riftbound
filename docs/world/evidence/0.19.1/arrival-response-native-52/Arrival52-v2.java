package privateqa.arrival;

import dev.riftstrata.Arrival;
import dev.riftstrata.Riftstrata;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.*;

@Mod("privatearrival52")
@Mod.EventBusSubscriber(modid="privatearrival52")
public class Arrival52 {
    record Case(String id, Arrival arrival) {}
    static final Case[] CASES = {
       new Case("froststone_guardian",Riftstrata.ENTER_FROST), new Case("rift_ray",Riftstrata.ENTER_RAY),
       new Case("eye_of_cthulhu",Riftstrata.ENTER_EYE), new Case("deerclops",Riftstrata.ENTER_DEER),
       new Case("king_slime",Riftstrata.ENTER_SLIME), new Case("eater_of_worlds",Riftstrata.ENTER_EATER),
       new Case("brain_of_cthulhu",Riftstrata.ENTER_BRAIN), new Case("the_destroyer",Riftstrata.ENTER_MACHINE),
       new Case("eidolon_wyrm",Riftstrata.ENTER_ABYSS),new Case("moon_lord",Riftstrata.ENTER_MOON)
    };
    static final class Actor {
        ServerPlayer p; EmbeddedChannel c; String mode; int prompts, success;
        long firstSuccess = -1;
    }
    static final ArrayList<Actor> actors=new ArrayList<>();
    static ServerLevel w; static BlockPos site; static int index=0, phase=0, age=0, started=0, assertions=0;
    static Mob boss; static boolean done = false;
    static final String[] MODES={"correct","wrong","far","stronger","late"};
    static void ck(boolean value,String msg){ if(!value) throw new AssertionError(msg); assertions++; System.out.println("ARRIVAL52_OK "+msg); }
    static void say(String s){System.out.println("ARRIVAL52_"+s);}
    static Actor join(String mode,int i) {
        Actor a=new Actor();a.mode=mode;var server=w.getServer();
        var p=new ServerPlayer(server,w,new GameProfile(UUID.nameUUIDFromBytes(("arrival52-"+mode).getBytes(java.nio.charset.StandardCharsets.UTF_8)),"AR52"+i));
        p.moveTo(site.getX()+2+i,site.getY(),site.getZ()+7,0,0);
        var wire=new Connection(PacketFlow.SERVERBOUND); a.c=new EmbeddedChannel(wire);wire.setProtocol(ConnectionProtocol.PLAY);a.c.runPendingTasks();
        server.getPlayerList().placeNewPlayer(wire,p);server.getConnection().getConnections().add(wire);p.setGameMode(GameType.SURVIVAL);a.p=p;return a;
    }
    static void drain(Actor a) {
        a.c.runPendingTasks();
        Object packet;
        while((packet=a.c.readOutbound())!=null) {
            if(packet instanceof ClientboundPlayerPositionPacket pos)a.p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(pos.getId()));
            else if(packet instanceof ClientboundKeepAlivePacket keep)a.p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(keep.getId()));
            else if(packet instanceof ClientboundSetActionBarTextPacket action && action.getText().getContents() instanceof TranslatableContents tc) capture(a,tc.getKey());
            else if(packet instanceof ClientboundSystemChatPacket chat && chat.overlay() && chat.content().getContents() instanceof TranslatableContents tc) capture(a,tc.getKey());
            ReferenceCountUtil.release(packet);
        }
    }
    static void capture(Actor a,String k){
        if(k.equals("arrival.riftstrata.success")) { a.success++;if(a.firstSuccess<0)a.firstSuccess=w.getGameTime(); }
        else if(k.startsWith("arrival.riftstrata.")) a.prompts++;
    }
    static void fill(BlockPos b,int sx,int sy,int sz,net.minecraft.world.level.block.Block block){
      for(int x=0;x<sx;x++)for(int y=0;y<sy;y++)for(int z=0;z<sz;z++)w.setBlock(b.offset(x,y,z),block.defaultBlockState(),3);
    }
    static BlockPos stand(int i,boolean dive,boolean active) {
        // Five non-overlapping positions, far control > 39 blocks even allowing head movement.
        if(i==2)return site.offset(0,6,43);
        return site.offset(-9+5*i,dive&&active?0:6,8);
    }
    static void pose(Actor a,int i,boolean active,boolean dive) {
        BlockPos bp=stand(i,dive,active);
        a.p.teleportTo(w,bp.getX()+.5,bp.getY(),bp.getZ()+.5,0,0);
        a.p.setDeltaMovement(Vec3.ZERO);
        a.p.setShiftKeyDown(false);a.p.setSprinting(false);
        if(dive&&active) a.p.addEffect(new MobEffectInstance(net.minecraft.world.effect.MobEffects.WATER_BREATHING,300,0));
    }
    static void input(Actor a, Arrival arrival, boolean active) {
        ServerPlayer p=a.p;
        boolean shift=arrival.response()==Arrival.Response.BRACE&&active;
        boolean run=arrival.response()==Arrival.Response.RUN&&active;
        p.connection.handlePlayerCommand(new ServerboundPlayerCommandPacket(p,shift?ServerboundPlayerCommandPacket.Action.PRESS_SHIFT_KEY:ServerboundPlayerCommandPacket.Action.RELEASE_SHIFT_KEY));
        p.connection.handlePlayerCommand(new ServerboundPlayerCommandPacket(p,run?ServerboundPlayerCommandPacket.Action.START_SPRINTING:ServerboundPlayerCommandPacket.Action.STOP_SPRINTING));
        Vec3 look=boss.getBoundingBox().getCenter().subtract(p.getEyePosition()); 
        float yaw=(float)(Math.toDegrees(Math.atan2(-look.x,look.z)));
        float pitch=(float)(-Math.toDegrees(Math.atan2(look.y,Math.sqrt(look.x*look.x+look.z*look.z))));
        switch(arrival.response()){
            case UP -> pitch=active?-60:0;
            case FACE -> {if(!active){yaw+=180;pitch=-pitch;}}
            case AWAY -> {if(active){yaw+=180;pitch=-pitch;}}
            default -> {yaw+=90;pitch=0;}
        }
        p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Rot(yaw,pitch,p.onGround()));
    }
    static boolean wanted(int i,int t){return i==0||i==2||i==3||(i==4&&t>CASES[index].arrival.ticks()+2);}
    static void newCase() {
        Case c=CASES[index]; boolean dive=c.arrival.response()==Arrival.Response.DIVE;
        for(int i=0;i<actors.size();i++){
            Actor a=actors.get(i); a.p.removeAllEffects();a.prompts=0;a.success=0;a.firstSuccess=-1;
            // Coordinate/health fixtures are set only between independent controlled cases.
            a.p.setHealth(a.p.getMaxHealth());a.p.getFoodData().setFoodLevel(20);
            pose(a,i,wanted(i,0),dive); 
            if(i==3) a.p.addEffect(new MobEffectInstance(c.arrival.reward().get(),c.arrival.seconds()*20+250,1));
        }
        // Real registered mob, armed through its own production entrypoint, no direct reward invocation.
        var type=ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation("riftstrata",c.id));
        var entity=type==null?null:type.create(w);
        ck(entity instanceof Mob&&entity instanceof Arrival.Summoned,c.id+" real registered arrival entity");
        boss=(Mob)entity;
        boss.moveTo(site.getX()+.5,site.getY()+(dive?1:6),site.getZ()+.5,0,0);
        boss.setPersistenceRequired();ck(w.addFreshEntity(boss),c.id+" native insert");
        ((Arrival.Summoned)boss).beginArrival();
        started=age;phase=2;
        say("BEGIN id="+c.id+" response="+c.arrival.response()+" total="+c.arrival.ticks()+" entity="+boss.getUUID()+" clock="+w.getGameTime());
    }
    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent event) {
        if(event.phase!=TickEvent.Phase.END||done)return;
        try{
            age++;
            if(w==null){
                w=event.getServer().overworld();site=new BlockPos(0,150,0);
                w.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,event.getServer());
                w.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,event.getServer());
                w.setDayTime(18000); 
                // Shared fixture: raised dry grid, south side water pools and real dry far landing.
                fill(site.offset(-16,-1,-15),33,1,66,Blocks.STONE);
                fill(site.offset(-16,0,4),33,5,10,Blocks.WATER);
                fill(site.offset(-16,5,-15),33,1,29,Blocks.STONE);
                fill(site.offset(-5,0,-5),11,5,9,Blocks.WATER);
                // Far control must be outside radius and not drown.
                fill(site.offset(-4,5,40),9,1,8,Blocks.STONE);
                for(var e:w.getEntitiesOfClass(Mob.class,new net.minecraft.world.phys.AABB(site.offset(-30,-25,-30),site.offset(30,35,35))))e.discard();
                for(int i=0;i<5;i++)actors.add(join(MODES[i],i));
                phase=1;started=age;return;
            }
            for(Actor a:actors)drain(a);
            if(phase==1&&age-started>=25){newCase();return;}
            if(phase==2){
                int t=age-started;Case c=CASES[index];
                for(int i=0;i<5;i++){
                    Actor a=actors.get(i);
                    // DIVE positive enters real water (light water cell) from fixture; late teleports only after response deadline.
                    if(i==4&&c.arrival.response()==Arrival.Response.DIVE&&t==c.arrival.ticks()+3)pose(a,i,true,true);
                    input(a,c.arrival,wanted(i,t));
                }
                if(t==c.arrival.ticks()-2){
                    for(Actor a:actors)say("STATE id="+c.id+" mode="+a.mode+" shift="+a.p.isShiftKeyDown()+" sprint="+a.p.isSprinting()+" water="+a.p.isUnderWater()+" pitch="+a.p.getXRot()+" dist="+a.p.distanceTo(boss)+" prompt="+a.prompts+" success="+a.success);
                }
                if(t>=c.arrival.ticks()+8){
                    for(Actor a:actors){
                        var fx=a.p.getEffect(c.arrival.reward().get());
                        say("CASE id="+c.id+" mode="+a.mode+" prompt="+a.prompts+" success="+a.success+" first="+a.firstSuccess+" effect="+(fx==null?"none":fx.getAmplifier()+":"+fx.getDuration()));
                        boolean correct=a.mode.equals("correct"),strong=a.mode.equals("stronger"),far=a.mode.equals("far");
                        ck(a.prompts==(far?0:1),c.id+" "+a.mode+" original prompt gate");
                        ck(a.success==(correct?1:0),c.id+" "+a.mode+" reward gate");
                        ck(correct?fx!=null&&fx.getAmplifier()==0:strong?fx!=null&&fx.getAmplifier()==1:fx==null,c.id+" "+a.mode+" actual effect");
                    }
                    // Controlled observer removes the test-only entity after the normal entrance; preserve all rewards before doing so.
                    boss.discard();
                    for(var e:w.getEntitiesOfClass(Mob.class,new net.minecraft.world.phys.AABB(site.offset(-30,-25,-30),site.offset(30,35,35))))e.discard();
                    index++;phase=1;started=age;
                    if(index==CASES.length){say("PASS cases="+index+" checks="+assertions);done=true;}
                }
            }
        }catch(Throwable e){say("HOLD "+e);e.printStackTrace();done=true;}
    }
}
