package dev.riftstrata.client;

import dev.riftstrata.*;
import dev.riftstrata.combat.*;
import net.minecraft.client.*;
import net.minecraft.core.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.nio.file.*;
import java.util.*;
import static dev.riftstrata.combat.RayAction.*;

@Mod.EventBusSubscriber(modid="riftstrata",value=Dist.CLIENT)
public final class RayProbe {
    static final AABB AREA=new AABB(-60,30,-60,60,110,60);
    static void cmd(MinecraftServer s,String c) {
        s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(),c);
    }
    static void place(ServerPlayer p,double x,double z) {
        p.teleportTo(p.serverLevel(),x,64,z,180,-18);
        p.setDeltaMovement(Vec3.ZERO);
    }
    static void clear(ServerLevel w) {
        for (var e:w.getEntitiesOfClass(RiftRay.class,AREA)) e.discard();
        for (var e:w.getEntitiesOfClass(FroststoneGuardian.class,AREA)) e.discard();
    }
    static RiftRay parent(ServerLevel w) {
        return w.getEntitiesOfClass(RiftRay.class,AREA,r->!(r instanceof RayPup)).stream().findFirst().orElse(null);
    }

    static int tick, index, start, shot;
    static volatile String label="";
    static String[] tests={"danger","walk","marker","double","diagonal","wall","grove","slope","water","both","lost","save"};
    static volatile RiftRay ray;

    static void note(String message) { System.out.println("CASE "+label+" "+tick+" "+message); }
    @SubscribeEvent public static void run(TickEvent.ServerTickEvent event) throws Exception {
        var s=event.getServer();
        if (event.phase!=TickEvent.Phase.END || !s.isSingleplayer() || s.getPlayerCount()==0) return;
        Path marker=s.getWorldPath(LevelResource.ROOT).resolve("ray.probe");
        if (tick==0) {
            if (!Files.isRegularFile(marker)) return;
            label=Files.readString(marker).trim();
            if (label.equals("tune")) tests=new String[]{"diagonal","wall","grove","slope"};
            else if (!Set.of("waves","resume","legacy").contains(label)) return;
        }
        var p=s.getPlayerList().getPlayers().get(0);
        var w=s.overworld();
        tick++;
        if (label.equals("resume") || label.equals("legacy")) {
            var old=parent(w);
            if (old!=null && (tick==1 || tick==30 || tick==60))
                note(old.getUUID()+" "+old.action()+" "+old.age()+" gold="+old.second()+" pups="+old.pupCount()+" hp="+p.getHealth());
            if (tick==70) Minecraft.getInstance().execute(Minecraft.getInstance()::stop);
            return;
        }
        if (tick==1) {
            p.setGameMode(GameType.CREATIVE);
            cmd(s,"difficulty normal");
            cmd(s,"gamerule doMobSpawning false");
            cmd(s,"gamerule naturalRegeneration false");
            cmd(s,"time set noon");
            cmd(s,"weather clear");
            cmd(s,"fill -38 63 -38 38 63 38 smooth_stone");
            p.getInventory().clearContent();
            p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_SWORD));
            start=70;
        }
        if (tick<start) return;
        int t=tick-start;
        if (t==0) {
            clear(w);
            label=tests[index];
            cmd(s,"fill -14 64 -6 14 77 23 air");
            cmd(s,"fill -15 63 -6 15 63 23 smooth_stone");
            place(p,.5,10.5);
            p.setGameMode(GameType.SURVIVAL);
            p.removeAllEffects();
            p.setHealth(20);
            p.invulnerableTime=0;
            switch(label) {
                case "grove" -> {
                    for(int x:new int[]{-5,2,6}) {
                        cmd(s,"fill "+x+" 64 6 "+x+" 69 6 oak_log");
                        cmd(s,"fill "+(x-1)+" 69 5 "+(x+1)+" 70 7 oak_leaves[persistent=true]");
                    }
                }
                case "slope" -> cmd(s,"fill -12 64 -4 12 64 7 stone");
                case "water" -> cmd(s,"fill -14 63 -6 14 63 23 water");
                case "both" -> {
                    cmd(s,"summon riftstrata:froststone_guardian 0.5 64 7");
                    cmd(s,"effect give @a resistance 15 4 true");
                }
            }
            cmd(s,"summon riftstrata:rift_ray 0.5 70 0.5 "+(label.equals("double")||label.equals("diagonal")?"{Health:75f}":"{}"));
            ray=parent(w);
            note("spawn="+ray.getUUID());
        }
        var r=ray;
        var wave=RiftWave.of(r,r.second() && r.age()>=60?1:0);
        if (r.action()==WEAVE) {
            if (r.age()==8 && label.equals("marker")) {
                for (var pup:w.getEntitiesOfClass(RayPup.class,AREA)) if ((wave.lateral(pup.position())-wave.gap())*wave.gap()<0)
                    pup.hurt(p.damageSources().playerAttack(p),20);
            }
            if (r.age()==12 && label.equals("lost")) p.setGameMode(GameType.CREATIVE);
            if (r.age()==14 && label.equals("wall")) {
                var pt=BlockPos.containing(wave.at(0,2.55));
                cmd(s,"fill "+(pt.getX()-1)+" 64 "+(pt.getZ()-1)+" "+(pt.getX()+1)+" 67 "+(pt.getZ()+1)+" stone");
                note("clipped="+!Double.isFinite(wave.ground(w,0,0)));
            }
            if (r.age()==40 && label.equals("save")) {
                note("saving="+r.getUUID());
                Files.writeString(marker,"resume");
                Minecraft.getInstance().execute(Minecraft.getInstance()::stop);
            }
        }
        if (r.action()==BRAKE && r.age()==9 && r.getBoundingBox().distanceToSqr(p.getEyePosition())<9) p.attack(r);
        if (w.getBlockCollisions(r,r.getBoundingBox().deflate(.002)).iterator().hasNext()) note("OVERLAP");
        System.out.printf(Locale.ROOT,"WAVE %s %d %s %d %.2f %.2f %.2f %.2f %.2f %d %d %.2f %.2f %.2f %.2f%n",
            label,tick,r.action(),r.age(),p.getHealth(),r.getHealth(),wave.lateral(p.position()),wave.edge(-1),wave.edge(1),
            r.pupCount(),r.opened(),p.distanceTo(r),r.getX(),r.getY(),r.getZ());
        if (t>=(r.second()||label.equals("diagonal")||label.equals("double")?225:label.equals("grove")?215:147)) {
            start=tick+1;
            if (++index==tests.length) Minecraft.getInstance().execute(Minecraft.getInstance()::stop);
        }
    }

    static void aim(net.minecraft.client.player.LocalPlayer p,Vec3 v) {
        p.setYRot((float)Math.toDegrees(Math.atan2(-v.x,v.z)));
        p.setXRot((float)-Math.toDegrees(Math.atan2(v.y,v.horizontalDistance())));
    }

    static void lane(Minecraft mc,RiftRay b,boolean move) {
        var p=mc.player;
        var w=RiftWave.of(b,b.second() && b.age()>=57?1:0);
        double dx=w.gap()-w.lateral(p.position());
        aim(p,w.forward().add(0,b.age()%36<14?.24:-.36,0));
        mc.options.keyLeft.setDown(move && dx<-.43);
        mc.options.keyRight.setDown(move && dx>.43);
    }

    @SubscribeEvent public static void camera(TickEvent.ClientTickEvent e) {
        var mc=Minecraft.getInstance();
        if (e.phase!=TickEvent.Phase.END || mc.player==null || ray==null || mc.level==null) return;
        mc.options.keyLeft.setDown(false);
        mc.options.keyRight.setDown(false);
        if (!(mc.level.getEntity(ray.getId()) instanceof RiftRay b)) return;
        if (b.action()==WEAVE) lane(mc,b,Set.of("walk","diagonal","slope","grove").contains(label));
        else aim(mc.player,b.getBoundingBox().getCenter().subtract(mc.player.getEyePosition()));
        if (shot!=tick/5) {
            shot=tick/5;
            Screenshot.grab(mc.gameDirectory,"wave_"+label+"_"+tick+".png",mc.getMainRenderTarget(),m->{});
        }
    }
}
