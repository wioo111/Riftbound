package privateqa.worldevents;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.*;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import dev.riftstrata.progression.PlayerProgression;

@Mod("privateworldeventqa")
@Mod.EventBusSubscriber(modid="privateworldeventqa")
public final class ManaNative {
    static final BlockPos STAND=new BlockPos(5430,104,3655), VIEW_STAND=new BlockPos(5431,104,3656);
    static final UUID OWNER=UUID.fromString("65000000-0000-4000-8000-000000000001"), VIEWER=UUID.fromString("65000000-0000-4000-8000-000000000002");
    static final int[] WHEN={0,1,2,14,15,25,26};
    static final String[] CASE={"MAIN_AMETHYST","COPY_OFFHAND_LOCKED","OFFHAND_STARLIGHT","DENY_FIRST","DENY_SPAM","DENY_SWITCH_11","DENY_BOUNDARY_12"};
    static ServerLevel world; static Local owner,viewer;
    static long begin,start; static int ready,trial; static boolean running,inAction;
    static Item amethyst,starlight; static int joins; static final Set<UUID> bolts=new HashSet<>();
    record Cue(Vec3 pos,int count,boolean rod) {}
    static final class Local {
        ServerPlayer p; EmbeddedChannel ch; int denied,chimes,shortage; List<Cue> release=new ArrayList<>();
        void reset(){denied=chimes=shortage=0;release.clear();}
    }
    static void need(boolean b,String s){if(!b)throw new IllegalStateException(s);}
    static Local join(UUID id,String name,BlockPos at){
        var server=world.getServer(); var p=new ServerPlayer(server,world,new GameProfile(id,name));
        p.moveTo(at.getX()+.5,at.getY(),at.getZ()+.5,0,-25);
        var wire=new Connection(PacketFlow.SERVERBOUND);var ch=new EmbeddedChannel(wire);
        wire.setProtocol(ConnectionProtocol.PLAY);ch.runPendingTasks();
        server.getPlayerList().placeNewPlayer(wire,p);server.getConnection().getConnections().add(wire);
        p.setGameMode(GameType.SURVIVAL);p.connection.teleport(at.getX()+.5,at.getY(),at.getZ()+.5,0,-25);
        Local out=new Local();out.p=p;out.ch=ch;return out;
    }
    static boolean near(float a,float b){return Math.abs(a-b)<.001F;}
    static void drain(Local c){
        c.ch.runPendingTasks();Object o;
        ClientboundPlayerPositionPacket tp=null;ClientboundKeepAlivePacket keep=null;
        while((o=c.ch.readOutbound())!=null)try{
            if(o instanceof ClientboundPlayerPositionPacket a)tp=a;
            else if(o instanceof ClientboundKeepAlivePacket a)keep=a;
            else if(o instanceof ClientboundSystemChatPacket a && a.overlay() && a.content().getContents() instanceof TranslatableContents t
                &&t.getKey().equals("riftstrata.progression.insufficient"))c.shortage++;
            else if(o instanceof ClientboundSoundPacket a){
                var id=a.getSound().value().getLocation();
                if(id.equals(SoundEvents.AMETHYST_BLOCK_HIT.getLocation())&&a.getSource()==SoundSource.PLAYERS&&near(a.getVolume(),.38F)&&near(a.getPitch(),.52F))c.denied++;
                if(id.equals(SoundEvents.AMETHYST_BLOCK_CHIME.getLocation())&&near(a.getVolume(),1F)&&(near(a.getPitch(),1.45F)||near(a.getPitch(),.85F)))c.chimes++;
            }else if(o instanceof ClientboundLevelParticlesPacket a){
                boolean rod=a.getParticle().getType()==ParticleTypes.END_ROD && a.getCount()==1 && near(a.getXDist(),.018F)&&near(a.getYDist(),.018F)&&near(a.getZDist(),.018F)&&near(a.getMaxSpeed(),.015F);
                boolean dust=a.getParticle().getType()==ParticleTypes.DUST && a.getCount()==4 && near(a.getXDist(),.09F)&&near(a.getYDist(),.08F)&&near(a.getZDist(),.09F)&&near(a.getMaxSpeed(),.005F);
                if(rod||dust)c.release.add(new Cue(new Vec3(a.getX(),a.getY(),a.getZ()),a.getCount(),rod));
            }
        }finally{ReferenceCountUtil.release(o);}
        if(tp!=null)c.p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(tp.getId()));
        if(keep!=null)c.p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(keep.getId()));
    }
    static void leave(Local c){if(c==null)return;var s=world.getServer();s.getConnection().getConnections().remove(c.p.connection.connection);s.getPlayerList().remove(c.p);c.ch.finishAndReleaseAll();}
    static void finish(String result){running=false;System.out.println("MANA65_TERMINAL "+result);try{leave(owner);}finally{leave(viewer);}}
    @SubscribeEvent public static void register(RegisterCommandsEvent e){
        if(!Boolean.getBoolean("riftstrata.qa.mana65"))return;
        e.getDispatcher().register(net.minecraft.commands.Commands.literal("mana65qa").requires(c->c.hasPermission(4)).executes(c->{
            world=c.getSource().getServer().overworld();need(world.getSeed()==-50119,"exact donor seed");
            need(world.getServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().endsWith("Mana65Synthetic"),"disposable world");
            need(world.players().isEmpty(),"no prior actors");
            // Control unrelated ambient hostiles, preserve regular Survival and mana.
            world.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,world.getServer());
            owner=join(OWNER,"Mana65Owner",STAND);viewer=join(VIEWER,"Mana65Viewer",VIEW_STAND);
            amethyst=BuiltInRegistries.ITEM.get(new ResourceLocation("riftstrata","amethyst_staff"));starlight=BuiltInRegistries.ITEM.get(new ResourceLocation("riftstrata","starlight_staff"));
            need(amethyst!=Items.AIR&&starlight!=Items.AIR,"registered staff items");
            begin=world.getGameTime();ready=trial=joins=0;bolts.clear();running=true;return 1;
        }));
    }
    @SubscribeEvent public static void joinBolt(EntityJoinLevelEvent e){
        if(running&&inAction&&e.getLevel()==world&&BuiltInRegistries.ENTITY_TYPE.getKey(e.getEntity().getType()).toString().equals("riftstrata:magic_bolt")){
            need(e.getEntity() instanceof net.minecraft.world.entity.projectile.Projectile p && p.getOwner()==owner.p,"actual projectile owned by actor");
            joins++;need(bolts.add(e.getEntity().getUUID()),"new projectile identity");
        }
    }
    static void live(){need(owner.p.isAlive()&&viewer.p.isAlive()&&!owner.p.isCreative()&&!viewer.p.isCreative()&&!owner.p.isSpectator()&&!viewer.p.isSpectator(),"survival recipients alive");need(owner.p.distanceToSqr(viewer.p)<16,"viewer within range");}
    static Vec3 wrist(ServerPlayer p,InteractionHand hand){
       boolean right=(hand==InteractionHand.MAIN_HAND)==(p.getMainArm()==HumanoidArm.RIGHT);
       return p.getEyePosition().add(p.getLookAngle().scale(.42)).add(Vec3.directionFromRotation(0,p.getYRot()+90).scale(right?.30:-.30)).add(0,-.26,0);
    }
    static void action(int k){
        live();var p=owner.p;long now=world.getGameTime();need(now-start==WHEN[k],"actual game tick schedule");
        var hand=(k==1||k==2||k==5)?InteractionHand.OFF_HAND:InteractionHand.MAIN_HAND;
        var stack=p.getItemInHand(hand);Item expected=(k==2||k==5)?starlight:amethyst;
        need(stack.is(expected),"actual selected hand/item");
        boolean cooldown=p.getCooldowns().isOnCooldown(expected);need(cooldown==(k==1),"actual Item cooldown gate "+k);
        float before=PlayerProgression.getMana(p);need(before==(k==0?20:k<=2?15:3),"mana before "+k+" "+before);
        int wear=stack.getDamageValue(), prior=joins;Vec3 point=wrist(p,hand);
        drain(owner);drain(viewer);owner.reset();viewer.reset();
        inAction=true;InteractionResult result;
        try{result=p.gameMode.useItem(p,world,stack,hand);}finally{inAction=false;}
        boolean success=k==0||k==2;
        // Actual mapped ServerPlayerGameMode.useItem offsets 15..31:
        // getCooldowns/isOnCooldown immediately returns InteractionResult.PASS before Forge or item use.
        // Cooldown was independently verified above; shortage invokes actual SpellItem and must still FAIL.
        need(success?result.consumesAction():k==1?result==InteractionResult.PASS:result==InteractionResult.FAIL,"native use result "+k+" "+result);
        need(PlayerProgression.getMana(p)==(k==0?15:k==1?15:3),"mana after");
        need(p.getItemInHand(hand).getDamageValue()==wear+(success?1:0),"actual hand wear");
        need(joins-prior==(success?1:0),"actual projectile join delta");
        need(p.getCooldowns().isOnCooldown(expected)==(success||k==1),"cooldown after");
        drain(owner);drain(viewer);
        int denied=(k==3||k==6)?1:0;int shortage=k>=3?1:0;
        for(Local c:new Local[]{owner,viewer}){
            need(c.chimes==(success?1:0),"actual chime count "+k+" "+c.p.getUUID());
            need(c.denied==(c==owner?denied:0),"actual private denial "+k+" "+c.p.getUUID());
            need(c.shortage==(c==owner?shortage:0),"actual shortage overlay "+k+" "+c.p.getUUID());
            need(c.release.size()==(k==0?1:k==2?2:0),"real wrist packets "+k+" "+c.release);
            if(success){
                need(c.release.stream().filter(a->!a.rod()).count()==1&&c.release.stream().filter(Cue::rod).count()==(k==2?1:0),"actual dust/rod split");
                for(Cue a:c.release)need(a.pos().distanceToSqr(point)<1e-8,"actual wrist coordinate "+a.pos()+" expected "+point);
            }
            System.out.println("MANA65_CASE "+CASE[k]+" tick="+(now-start)+" uuid="+c.p.getUUID()+" result="+result+" before="+before+" after="+PlayerProgression.getMana(p)+" wear="+wear+"->"+p.getItemInHand(hand).getDamageValue()+" cooldown="+cooldown+" newBolt="+(joins-prior)+" denial="+c.denied+" shortage="+c.shortage+" chime="+c.chimes+" wrist="+point+" release="+c.release);
        }
        if(k==1){
            // Real vanilla selection and off-hand swap packet: old duplicate moves
            // into hotbar slot1, star moves out of that slot into offhand.
            p.connection.handleSetCarriedItem(new ServerboundSetCarriedItemPacket(1));
            p.connection.handlePlayerAction(new ServerboundPlayerActionPacket(ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND,BlockPos.ZERO,Direction.DOWN));
            need(p.getOffhandItem().is(starlight)&&p.getMainHandItem().is(amethyst),"native inventory hand swap");
            p.connection.handleSetCarriedItem(new ServerboundSetCarriedItemPacket(0));
            need(p.getMainHandItem().is(amethyst)&&p.getMainHandItem().getDamageValue()==1,"return to original main stack");
        }
    }
    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!running)return;
        try{
            drain(owner);drain(viewer);long now=world.getGameTime();
            if(now-begin>240){finish("HOLD timeout");return;}
            if(ready==0&&now-begin>=100){
                owner.p.connection.teleport(STAND.getX()+.5,STAND.getY(),STAND.getZ()+.5,0,-25);
                viewer.p.connection.teleport(VIEW_STAND.getX()+.5,VIEW_STAND.getY(),VIEW_STAND.getZ()+.5,0,-25);
                start=now+3;ready=1;return;
            }
            if(ready==1&&now==start){
                live();need(owner.p.blockPosition().equals(STAND)&&viewer.p.blockPosition().equals(VIEW_STAND),"existing native two stand geometry");
                need(PlayerProgression.getMana(owner.p)==20&&PlayerProgression.getMaxMana(owner.p)==20,"fresh natural mana; no restore");
                need(owner.p.getInventory().isEmpty(),"fresh actor inventory");
                owner.p.getInventory().setItem(0,new ItemStack(amethyst));
                owner.p.getInventory().setItem(1,new ItemStack(starlight));
                owner.p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(amethyst));
                owner.p.connection.handleSetCarriedItem(new ServerboundSetCarriedItemPacket(0));ready=2;
                System.out.println("MANA65_SETUP controlled original unenchanted three items only; native survival primary and viewer; no mana reset, no cooldown reset, no forced chunks");
            }
            if(ready==2&&now==start+WHEN[trial]){
                action(trial++);
                if(trial==WHEN.length){need(joins==2&&bolts.size()==2,"exact two native projectiles");finish("PASS cases=7 recipients=14 actual native use");}
            }
        }catch(Throwable ex){ex.printStackTrace();finish("HOLD "+ex);}
    }
}
