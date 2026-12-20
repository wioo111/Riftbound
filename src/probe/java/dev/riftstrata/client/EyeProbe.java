package dev.riftstrata.client;

import dev.riftstrata.*;
import net.minecraft.client.*;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.nio.file.*;
import java.util.*;

@Mod.EventBusSubscriber(modid="riftstrata",value=Dist.CLIENT)
public final class EyeProbe {
    static final double[][] VIEWS={{0,0,5},{6,0,1},{0,0,-8},{0,5,.3},{0,-5,.3},{5,3,6}};
    static final String[] NAMES={"front","side","back","above","below","angle"};
    static volatile int t;
    static volatile String label="";
    static int shot;
    static String mode;
    static CthulhuEye eye;
    static CthulhuEye find(ServerLevel w) {
        return w.getEntitiesOfClass(CthulhuEye.class,RayProbe.AREA,a->!a.servant()).stream().findFirst().orElse(null);
    }
    static void use(ServerPlayer p) {
        var item=new ItemStack(Riftstrata.LENS.get());
        p.setItemInHand(InteractionHand.MAIN_HAND,item);
        var result=item.getItem().use(p.level(),p,InteractionHand.MAIN_HAND);
        System.out.println("USE "+t+" "+result.getResult()+" left="+item.getCount());
    }
    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent ev) throws Exception {
        var s=ev.getServer();
        if (ev.phase!=TickEvent.Phase.END || !s.isSingleplayer() || s.getPlayerCount()==0) return;
        var marker=s.getWorldPath(LevelResource.ROOT).resolve("eye.probe");
        if (t==0) {
            if (!Files.exists(marker)) return;
            mode=Files.readString(marker).trim();
            if (!Set.of("gallery","reload","hard").contains(mode)) return;
        }
        t++;
        var w=s.overworld();
        var p=s.getPlayerList().getPlayers().get(0);
        if (t==1 && !mode.equals("reload")) {
            p.setGameMode(GameType.CREATIVE);
            RayProbe.clear(w);
            for (var a:w.getEntitiesOfClass(CthulhuEye.class,RayProbe.AREA)) a.discard();
            RayProbe.cmd(s,"difficulty "+(mode.equals("hard")?"hard":"normal"));
            RayProbe.cmd(s,"time set noon");
            RayProbe.cmd(s,"weather clear");
            RayProbe.cmd(s,"gamerule doDaylightCycle false");
            RayProbe.cmd(s,"gamerule doMobSpawning false");
            RayProbe.cmd(s,"gamerule naturalRegeneration false");
            RayProbe.cmd(s,"fill -40 63 -40 40 63 40 smooth_stone");
            p.getInventory().clearContent();
            p.setHealth(20);
            RayProbe.place(p,.5,10.5);
        }
        if (mode.equals("reload")) {
            if (t==1) eye=find(w);
            if (t==90) p.setGameMode(GameType.CREATIVE);
            if (t==105 && eye!=null) eye.hurt(p.damageSources().playerAttack(p),500);
            if (t==140) Minecraft.getInstance().execute(Minecraft.getInstance()::stop);
        } else if (mode.equals("gallery")) {
            if (t==65 || t==197) {
                if (eye!=null) eye.discard();
                RayProbe.cmd(s,"summon riftstrata:eye_of_cthulhu 0.5 76 0.5 {NoAI:1b,Transformed:"+(t==65?0:1)+"b}");
                eye=find(w);
            }
            if (t>=65 && t<329 && (t-65)%22==0) {
                int i=(t-65)/22%6;
                double[] xyz=VIEWS[i];
                label=(t<197?"iris_":"jaw_")+NAMES[i];
                p.getAbilities().flying=true;
                p.onUpdateAbilities();
                p.teleportTo(w,.5+xyz[0],75.65+xyz[1],.5+xyz[2],0,0);
                p.setDeltaMovement(Vec3.ZERO);
            }
            if (t==330) {
                eye.discard();
                label="battle";
                RayProbe.place(p,.5,10.5);
                p.setGameMode(GameType.SURVIVAL);
                use(p);
                RayProbe.cmd(s,"time set midnight");
            }
            if (t==345) {
                use(p);
                use(p);
                eye=find(w);
            }
            if (t==440 && eye!=null) eye.setHealth(78);
            if (t>460 && eye!=null && eye.teeth() && eye.clip().equals("rush") && eye.age()==1) {
                Files.writeString(marker,"reload");
                Minecraft.getInstance().execute(Minecraft.getInstance()::stop);
            }
            if (t>=680) Minecraft.getInstance().execute(Minecraft.getInstance()::stop);
        } else {
            if (t==60) {
                p.setGameMode(GameType.SURVIVAL);
                RayProbe.cmd(s,"summon riftstrata:eye_of_cthulhu 0.5 68 0.5 {Health:101f}");
                eye=find(w);
            }
            if (t==115) eye.setHealth(28);
            if (t==90) RayProbe.cmd(s,"effect give @p resistance 20 3 true");
            if (t==480) Minecraft.getInstance().execute(Minecraft.getInstance()::stop);
        }
        if (eye!=null) System.out.printf(Locale.ROOT,"EYE %s %d %s %d %s %b %d %.2f %.2f %.2f %.2f %.2f %b%n",
            mode,t,eye.clip(),eye.age(),eye.getUUID(),eye.teeth(),eye.pass(),eye.getX(),eye.getY(),eye.getZ(),p.getHealth(),eye.getHealth(),eye.isRemoved());
    }
    @SubscribeEvent public static void view(TickEvent.ClientTickEvent ev) {
        var mc=Minecraft.getInstance();
        if (ev.phase!=TickEvent.Phase.END || mc.player==null || eye==null || mc.level==null) return;
        if (!(mc.level.getEntity(eye.getId()) instanceof CthulhuEye a)) return;
        boolean studio=mode.equals("gallery") && t<329;
        mc.options.hideGui=studio;
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        RayProbe.aim(mc.player,a.getBoundingBox().getCenter().subtract(mc.player.getEyePosition()));
        if (shot==t || !(studio?(t-65)%22==17:t%4==0)) return;
        shot=t;
        Screenshot.grab(mc.gameDirectory,"eye_"+(studio?label:mode+"_"+t)+".png",mc.getMainRenderTarget(),m->{});
    }
}
