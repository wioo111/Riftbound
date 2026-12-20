package dev.riftstrata.aerial;

import dev.riftstrata.Riftstrata;
import net.minecraft.client.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.nio.file.*;
import java.util.*;
import dev.riftstrata.combat.AerialPursuit;
import static dev.riftstrata.combat.AerialPursuit.*;

/** In-process fixture only. No entity registration, model, texture or save migration. */
@Mod.EventBusSubscriber(modid="riftstrata",value=Dist.CLIENT)
public final class AirProbe {
    private static String[] tests={"straight","diagonal","high","near","shield","wall","side",
        "repeat","evade","creative","death","save"};
    private static final Tuning PARAMETERS=new Tuning(.85,8,1.8,2.35,.22,22,10,8,18,32,3,5);
    private static final String TAG="riftstrata_aerial_fixture";
    private static final AABB AREA=new AABB(-42,35,-42,42,100,42);
    private static int index,tick,start=75,shot;
    private static String mode;
    private static volatile String label;
    private static AerialPursuit run;
    private static Slime body;
    private static volatile int bodyId=-1;
    private static ServerPlayer player;
    private static volatile Frame view;
    private record Frame(Phase phase,int number,int age,Vec3 at,int tick) {}
    private static void cmd(MinecraftServer s,String c) {
        s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(),c);
    }
    private static void event(Event e) {
        if (e.cue()==Cue.LOCK) body.playSound(Riftstrata.LOCK.get(),1.7f,.85f+.15f*e.number());
        if (e.cue()==Cue.WARNING) body.playSound(Riftstrata.CALL.get(),1,.85f);
        if (e.cue()==Cue.PASS) body.playSound(Riftstrata.RUSH.get(),1.1f,1);
        System.out.printf(Locale.ROOT,"EVENT %s %d %d %s %.4f %.4f %.4f %.5f %.5f %.5f %.2f%n",
            label,tick,e.number(),e.cue(),e.at().x,e.at().y,e.at().z,
            e.direction().x,e.direction().y,e.direction().z,e.hp());
    }

    private static void setup(MinecraftServer s,ServerLevel w,ServerPlayer p) {
        label=tests[index];
        if (body!=null) body.discard();
        cmd(s,"fill -15 64 -18 15 76 20 air");
        player=p;
        p.setGameMode(GameType.SURVIVAL);
        p.teleportTo(w,.5,64,10.5,180,0);
        p.setDeltaMovement(Vec3.ZERO);
        p.setHealth(20);
        p.invulnerableTime=0;
        p.stopUsingItem();
        p.getInventory().clearContent();
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_SWORD));
        if (label.equals("shield")) {
            p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.SHIELD));
            p.startUsingItem(InteractionHand.OFF_HAND);
        }
        body=EntityType.SLIME.create(w);
        body.setSize(2,true);
        body.setNoAi(true);
        body.setNoGravity(true);
        body.addEffect(new net.minecraft.world.effect.MobEffectInstance(
            net.minecraft.world.effect.MobEffects.INVISIBILITY,1200,0,false,false));
        body.setInvisible(true);
        bodyId=body.getId();
        body.setPersistenceRequired();
        body.addTag(TAG);
        double x=label.equals("diagonal")?-5.5:.5;
        double z=switch(label) {case "near" -> 9.4; case "diagonal" -> 5.5; case "straight" -> -8.5; default -> 2.6;};
        body.moveTo(x,label.equals("high")?68.7:64.65,z,0,0);
        w.addFreshEntity(body);
        var c=PARAMETERS;
        int passes=Set.of("repeat","evade").contains(label)?c.passes():1;
        run=new AerialPursuit(new Tuning(c.approach(),c.radius(),c.speed(),c.overrun(),c.substep(),
            c.windup(),c.lock(),c.brake(),c.reposition(),c.recovery(),passes,c.damage()),body,p,AirProbe::event);
    }

    @SubscribeEvent public static void server(TickEvent.ServerTickEvent e) throws Exception {
        var s=e.getServer();
        if (e.phase!=TickEvent.Phase.END || !s.isSingleplayer() || s.getPlayerCount()==0) return;
        Path marker=s.getWorldPath(LevelResource.ROOT).resolve("air.probe");
        if (tick==0) {
            if (!Files.isRegularFile(marker)) return;
            mode=Files.readString(marker).trim();
            if (mode.equals("counter")) tests=new String[]{"side","evade"};
            else if (!Set.of("pursuit","reload").contains(mode)) return;
        }
        tick++;
        var p=s.getPlayerList().getPlayers().get(0);
        var w=s.overworld();
        if (mode.equals("reload")) {
            for (var old:w.getEntitiesOfClass(Slime.class,AREA,a->a.getTags().contains(TAG))) {
                System.out.println("RELOAD cancelled="+old.getUUID()+" hp="+p.getHealth());
                old.discard();
            }
            if (tick==50) {
                System.out.println("RELOAD safe="+p.getHealth()+" remaining="+w.getEntitiesOfClass(Slime.class,AREA,a->a.getTags().contains(TAG)).size());
                Files.writeString(marker,"done");
                Minecraft.getInstance().execute(Minecraft.getInstance()::stop);
            }
            return;
        }
        if (tick==1) {
            p.setGameMode(GameType.CREATIVE);
            p.removeAllEffects();
            cmd(s,"difficulty normal");
            cmd(s,"gamerule doImmediateRespawn true");
            cmd(s,"gamerule doMobSpawning false");
            cmd(s,"gamerule naturalRegeneration false");
            cmd(s,"time set noon");
            cmd(s,"fill -32 63 -32 32 63 32 smooth_stone");
            cmd(s,"kill @e[type=riftstrata:froststone_guardian]");
            cmd(s,"kill @e[type=riftstrata:rift_ray]");
        }
        if (tick<start) return;
        if (tick==start) setup(s,w,p);
        if (run.phase()==Phase.WARN && run.age()==PARAMETERS.lock()+3) {
            switch(label) {
                case "wall" -> cmd(s,"fill -6 64 7 6 71 7 stone");
                case "creative" -> p.setGameMode(GameType.CREATIVE);
                case "death" -> p.kill();
            }
        }
        Vec3 prev=body.position();
        run.tick();
        Vec3 b=body.position();
        boolean reach=body.getBoundingBox().distanceToSqr(p.getEyePosition())<=9 && p.hasLineOfSight(body);
        System.out.printf(Locale.ROOT,"AIR %s %d %d %s %d %.4f %.4f %.4f %.4f %.4f %.4f %.3f %.3f %.2f %b %d%n",
            label,tick,run.number(),run.phase(),run.age(),b.x,b.y,b.z,b.x-prev.x,b.y-prev.y,b.z-prev.z,
            player.getX(),player.getZ(),player.getHealth(),reach,player.getOffhandItem().getDamageValue());
        view=new Frame(run.phase(),run.number(),run.age(),b,tick);
        if (label.equals("save") && run.phase()==Phase.DASH && run.age()==1) {
            System.out.println("SAVE cancelOnLoad="+body.getUUID()+" hp="+p.getHealth());
            Files.writeString(marker,"reload");
            Minecraft.getInstance().execute(Minecraft.getInstance()::stop);
        } else if (run.done()) {
            body.discard();
            start=tick+18;
            if (++index>=tests.length) Minecraft.getInstance().execute(Minecraft.getInstance()::stop);
        }
    }

    @SubscribeEvent public static void client(TickEvent.ClientTickEvent e) {
        var mc=Minecraft.getInstance();
        Frame f=view;
        if (e.phase!=TickEvent.Phase.END || f==null || mc.player==null) return;
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        var v=f.at.subtract(mc.player.position());
        boolean dodge=Set.of("side","evade").contains(label) && f.phase==Phase.WARN && f.age>=PARAMETERS.lock();
        mc.options.keyRight.setDown(dodge);
        boolean close=mode.equals("counter") && f.phase==Phase.RECOVERY;
        mc.options.keyUp.setDown(close && v.horizontalDistance()>2.6);
        if (close || f.phase==Phase.WARN || f.phase==Phase.APPROACH || f.phase==Phase.REPOSITION) {
            mc.player.setYRot((float)Math.toDegrees(Math.atan2(-v.x,v.z)));
            mc.player.setXRot((float)-Math.toDegrees(Math.atan2(v.y-.8,v.horizontalDistance())));
        }
        if (f.tick!=shot && (f.phase==Phase.WARN && f.age==15 || f.phase==Phase.DASH && f.age==4 ||
                f.phase==Phase.RECOVERY && f.age==6 || label.equals("evade") && f.tick%3==0)) {
            shot=f.tick;
            Screenshot.grab(mc.gameDirectory,(mode.equals("counter")?"counter_":"air_")+label+"_"+shot+".png",mc.getMainRenderTarget(),m->{});
        }
    }

    @SubscribeEvent public static void hide(net.minecraftforge.client.event.RenderLivingEvent.Pre<?,?> event) {
        if (event.getEntity().getId()==bodyId && event.getEntity() instanceof Slime) event.setCanceled(true);
    }

    @SubscribeEvent public static void sound(net.minecraftforge.client.event.sound.PlaySoundSourceEvent e) {
        Frame f=view;
        if (f!=null && e.getSound().getLocation().equals(Riftstrata.LOCK.get().getLocation()))
            System.out.println("AUDIO "+label+" "+f.tick+" "+f.number+" "+e.getName());
    }

    @SubscribeEvent public static void outline(net.minecraftforge.client.event.RenderLevelStageEvent event) {
        if (event.getStage()!=net.minecraftforge.client.event.RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Frame f=view;
        var mc=Minecraft.getInstance();
        if (mc.level==null || f==null || f.phase==Phase.DONE || f.phase==Phase.CANCEL) return;
        var entity=mc.level.getEntity(bodyId);
        var camera=event.getCamera().getPosition();
        if (entity==null || camera.distanceToSqr(f.at)<2.25) return;
        var lines=net.minecraft.client.renderer.RenderType.lines();
        var buffers=mc.renderBuffers().bufferSource();
        boolean lock=f.phase==Phase.WARN && f.age>=PARAMETERS.lock();
        net.minecraft.client.renderer.LevelRenderer.renderLineBox(event.getPoseStack(),buffers.getBuffer(lines),
            entity.getBoundingBox().move(camera.reverse()),lock?1f:.2f,lock?.45f:1f,lock?.15f:1f,.85f);
        buffers.endBatch(lines);
    }

    @SubscribeEvent public static void hud(RenderGuiEvent.Post e) {
        Frame f=view;
        var mc=Minecraft.getInstance();
        if (f==null || mc.player==null || f.phase==Phase.DONE || f.phase==Phase.CANCEL) return;
        var v=f.at.subtract(mc.player.position());
        double bearing=net.minecraft.util.Mth.wrapDegrees(Math.toDegrees(Math.atan2(-v.x,v.z))-mc.player.getYRot());
        String direction=Math.abs(bearing)>135?"↓":Math.abs(bearing)<45?"↑":bearing>0?"→":"←";
        boolean locked=f.phase==Phase.WARN && f.age>=PARAMETERS.lock();
        var gui=e.getGuiGraphics();
        gui.drawCenteredString(mc.font,direction+" "+f.number+" "+(locked?"LOCK":f.phase)+" "+f.age,
            gui.guiWidth()/2,gui.guiHeight()/2-34,locked?0xffff8844:0xff66eeff);
    }
}
