package dev.riftbound.client;

import dev.riftbound.*;
import dev.riftbound.combat.*;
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
import static dev.riftbound.combat.RayAction.*;

@Mod.EventBusSubscriber(modid="riftbound",value=Dist.CLIENT)
public final class RayProbe {
    static volatile int time;
    static volatile String mode="";
    static int shot=-1;
    static final AABB AREA=new AABB(-44,40,-44,44,110,44);
    static RiftRay ray;
    static void cmd(MinecraftServer s,String c) {
        s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(),c);
    }
    static void place(ServerPlayer p,double x,double z) {
        p.teleportTo(p.serverLevel(),x,64,z,180,-18);
        p.setDeltaMovement(Vec3.ZERO);
    }
    static void track(ServerPlayer p) {
        if (ray==null) return;
        var v=ray.position().subtract(ray.xo,ray.yo,ray.zo);
        var l=ray.lock();
        System.out.printf(Locale.ROOT,"RAY %s %d %s %d %b %d %.2f %.2f %.2f %.2f %.2f %.2f %.2f %.2f %.2f %.2f %.2f %.2f %b %b%n",
            mode,time,ray.action(),ray.age(),ray.second(),ray.segment(),ray.getX(),ray.getY(),ray.getZ(),
            l.x,l.y,l.z,v.x,v.y,v.z,p.getHealth(),ray.getHealth(),p.distanceTo(ray),ray.horizontalCollision,ray.isRemoved());
    }
    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent event) throws Exception {
        var s=event.getServer();
        if (event.phase!=TickEvent.Phase.END || !s.isSingleplayer() || s.getPlayerCount()==0) return;
        var marker=s.getWorldPath(LevelResource.ROOT).resolve("ray.probe");
        if (time==0) {
            if (!Files.isRegularFile(marker)) return;
            mode=Files.readString(marker).trim();
            if (!Set.of("m1","arc","trials","before","after","finish").contains(mode)) return;
        }
        var p=s.getPlayerList().getPlayers().get(0);
        var w=s.overworld();
        time++;
        if (Set.of("before","after","finish").contains(mode)) { restore(p,w,marker); return; }
        if (time==1) {
            p.setGameMode(GameType.CREATIVE);
            place(p,.5,10.5);
            cmd(s,"difficulty normal");
            cmd(s,"gamerule doMobSpawning false");
            cmd(s,"gamerule naturalRegeneration false");
            cmd(s,"time set noon");
            cmd(s,"weather clear");
            cmd(s,"fill -35 63 -35 35 63 35 minecraft:smooth_stone");
            cmd(s,"kill @e[type=riftbound:froststone_guardian]");
            cmd(s,"kill @e[type=riftbound:rift_ray]");
            p.getInventory().clearContent();
            p.setHealth(20);
            p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_SWORD));
        }
        if (mode.equals("trials") || mode.equals("arc")) { trials(s,p,w,marker); return; }
        if (time==85) {
            p.setGameMode(GameType.SURVIVAL);
            cmd(s,"summon riftbound:rift_ray 0.5 69 0.5");
            ray=w.getEntitiesOfClass(RiftRay.class,AREA).get(0);
        }
        if (ray!=null) {
            if (ray.action()==WINDUP && ray.age()==15 && time>200) {
                Vec3 side=ray.position().subtract(p.position()).multiply(1,0,1).normalize().yRot(1.57f).scale(3);
                place(p,p.getX()+side.x,p.getZ()+side.z);
            }
            if (ray.action()==BRAKE && ray.age()==6 && p.distanceTo(ray)<4) p.attack(ray);
            if (time==326) ray.hurt(p.damageSources().playerAttack(p),500);
            track(p);
        }
        if (time==360) Minecraft.getInstance().execute(Minecraft.getInstance()::stop);
    }
    static volatile String label="ready";
    static final String[] CASES={"flat","side","back","shield","wall","trees","hill","roof","creative",
        "both","pair","triple","lure","kill","playerdeath","save"};
    static int start,trial,previous;
    static float lastHp;
    static void notice(String s) { System.out.println("NOTE "+label+" "+time+" "+s); }
    static void clear(ServerLevel w) {
        for (var e:w.getEntitiesOfClass(RiftRay.class,AREA)) e.discard();
        for (var e:w.getEntitiesOfClass(FroststoneGuardian.class,AREA)) e.discard();
    }
    static RiftRay parent(ServerLevel w) {
        return w.getEntitiesOfClass(RiftRay.class,AREA,r->!(r instanceof RayPup)).stream().findFirst().orElse(null);
    }
    static void next(Path marker,String next) throws Exception {
        Files.writeString(marker,next);
        Minecraft.getInstance().execute(Minecraft.getInstance()::stop);
    }
    static void use(ServerPlayer p) {
        var stack=new ItemStack(Riftbound.LURE.get());
        p.setItemInHand(InteractionHand.MAIN_HAND,stack);
        var pos=new BlockPos(0,63,7);
        var click=new BlockHitResult(Vec3.atCenterOf(pos),Direction.UP,pos,false);
        var result=stack.getItem().useOn(new net.minecraft.world.item.context.UseOnContext(p,InteractionHand.MAIN_HAND,click));
        notice("lure "+result+" left="+stack.getCount());
    }
    static void report(ServerPlayer p) {
        if (ray==null) return;
        track(p);
        int count=p.serverLevel().getEntitiesOfClass(RayPup.class,AREA).size();
        if (count!=previous) { previous=count; notice("pups="+count); }
        if (lastHp!=p.getHealth()) { notice("hp="+p.getHealth()+" action="+ray.action()+" age="+ray.age()+" segment="+ray.segment()); lastHp=p.getHealth(); }
        if (label.equals("wall") && ray.action()==BRAKE && ray.age()==0) notice("wallStop="+ray.getBoundingBox().maxZ);
        if (ray.age()==0) notice(ray.action()+" stage="+ray.second()+" segment="+ray.segment());
        if (ray.action()==WINDUP && ray.age()==(ray.second()?8:14)) notice("lock="+ray.lock());
        if (ray.action()==MOLT && ray.age()==25) notice("changed="+ray.second());
        if (p.serverLevel().getBlockCollisions(ray,ray.getBoundingBox().deflate(.002)).iterator().hasNext())
            notice("OVERLAP "+ray.position());
    }
    static void trials(MinecraftServer s,ServerPlayer p,ServerLevel w,Path marker) throws Exception {
        if (time<85) return;
        if (time==85) {
            start=time;
            if (mode.equals("arc")) trial=10;
            cmd(s,"gamerule doImmediateRespawn true");
            cmd(s,"advancement revoke @a only riftbound:break_dive");
            var hull=new AABB(-1.4,0,-1.4,1.4,1.5,1.4);
            var step=new Vec3(8,-3,8);
            for (var point:List.of(new Vec3(4,-1,4),new Vec3(1,-1,7),new Vec3(4,0,1.69),new Vec3(4,0,1.71)))
                notice("sweep "+point+" "+RayFlight.intersects(hull,point.y==0?new Vec3(8,0,0):step,
                    new AABB(point.x-.3,point.y,point.z-.3,point.x+.3,point.y+1.8,point.z+.3)));
        }
        int t=time-start;
        if (t==0) {
            label=CASES[trial];
            clear(w);
            ray=null;
            cmd(s,"fill -13 64 -12 13 79 19 air");
            place(p,.5,10.5);
            p.setGameMode(GameType.SURVIVAL);
            p.stopUsingItem();
            p.getInventory().clearContent();
            p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_SWORD));
            p.setHealth(20);
            p.invulnerableTime=0;
            lastHp=20;
            if (label.equals("trees")) for (int x:new int[]{-4,1,6}) {
                cmd(s,"fill "+x+" 64 5 "+x+" 69 5 oak_log");
                cmd(s,"fill "+(x-1)+" 69 4 "+(x+1)+" 71 6 oak_leaves[persistent=true]");
            }
            if (label.equals("hill")) for (int z=1;z<=7;z++)
                cmd(s,"fill -9 64 "+z+" 9 "+(64+(7-z)/2)+" "+z+" stone");
            if (label.equals("roof")) cmd(s,"fill -13 67 -12 13 67 19 stone");
            if (label.equals("lure")) {
                cmd(s,"fill -4 68 3 4 68 11 stone");
                use(p);
                cmd(s,"fill -4 68 3 4 68 11 air");
                cmd(s,"difficulty peaceful");
                use(p);
                cmd(s,"difficulty normal");
                use(p); use(p);
            } else {
                int hp=label.equals("pair")?88:label.equals("triple")?33:180;
                cmd(s,"summon riftbound:rift_ray 0.5 "+(label.equals("roof")?65:69)+" 0.5 {Health:"+hp+"f}");
            }
            ray=parent(w);
            if (ray==null) throw new IllegalStateException("No ray in "+label);
            if (label.equals("both")) {
                cmd(s,"summon riftbound:froststone_guardian 0.5 64 7.8 {SlamNext:0b}");
                cmd(s,"effect give @a resistance 30 4 true");
            } else p.removeAllEffects();
            if (label.equals("shield")) {
                p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.SHIELD));
                p.startUsingItem(InteractionHand.OFF_HAND);
            }
            if (label.equals("save")) {
                ray.summon(1);
                notice("uuid="+ray.getUUID());
            }
        }
        if (label.equals("wall") && ray.action()==WINDUP && ray.age()==17)
            cmd(s,"fill -12 64 6 12 78 6 stone");
        if (label.equals("side") && ray.action()==WINDUP && ray.age()==15) {
            Vec3 side=ray.position().subtract(p.position()).multiply(1,0,1).normalize().yRot(1.57f).scale(3);
            place(p,p.getX()+side.x,p.getZ()+side.z);
        }
        if (label.equals("shield") && t==86) notice("shield="+p.getOffhandItem().getDamageValue()+" active="+p.isBlocking());
        if (label.equals("both")) {
            for (var g:w.getEntitiesOfClass(FroststoneGuardian.class,AREA))
                if (g.age()==5) notice("guardian="+g.action()+" ray="+ray.action()+" cooldown="+g.serializeNBT().getCompound("SkillCooldowns"));
        }
        if (label.equals("flat")) {
            if (ray.action()==BRAKE && ray.age()==6 && p.distanceTo(ray)<4) p.attack(ray);
            if (t==185) {
                for(int i=0;i<4;i++) ray.summon(i%2==0?1:-1);
                notice("cap="+ray.pupCount());
            }
            if (t==212) ray.setHealth(89);
        }
        if (label.equals("creative") && t==61) p.setGameMode(GameType.CREATIVE);
        if (label.equals("playerdeath") && t==61) p.kill();
        if (label.equals("kill")) {
            if (t==15) ray.summon(1);
            if (t==35) ray.hurt(p.damageSources().playerAttack(p),500);
            if (t==65) notice("removed="+ray.isRemoved()+" fin="+w.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,AREA,
                e->e.getItem().is(Riftbound.FIN.get())).size()+" adv="+p.getAdvancements().getOrStartProgress(
                s.getAdvancements().getAdvancement(new net.minecraft.resources.ResourceLocation("riftbound:break_dive"))).isDone());
        }
        report(p);
        if (label.equals("save") && ray.action()==DIVE && ray.age()==3) {
            notice("savingDive="+ray.getUUID());
            next(marker,"before");
            return;
        }
        int end=switch(label) {
            case "flat" -> 272;
            case "pair" -> 214;
            case "triple" -> 265;
            case "lure","kill" -> 75;
            case "save" -> 200;
            default -> 116;
        };
        if (t>=end) {
            if (mode.equals("arc") && label.equals("triple")) { next(marker,"done"); return; }
            trial++;
            start=time+1;
            if (trial>=CASES.length) next(marker,"stop");
        }
    }

    static void restore(ServerPlayer p,ServerLevel w,Path marker) throws Exception {
        label=mode;
        if (ray==null) {
            ray=parent(w);
            if (ray==null) return;
            notice("orphanCount="+w.getEntitiesOfClass(RayPup.class,AREA).size());
            notice("loaded="+ray.getUUID()+" "+ray.action()+" age="+ray.age()+" second="+ray.second()+" "+ray.serializeNBT().getInt("Refocus"));
        }
        report(p);
        if (mode.equals("before") && time==32) ray.setHealth(88);
        if (mode.equals("before") && ray.action()==MOLT && ray.age()==16) next(marker,"after");
        if (mode.equals("after") && ray.action()==MOLT && ray.age()==36) next(marker,"finish");
        if (mode.equals("finish") && time==112) next(marker,"complete");
        if (time>200) next(marker,"timeout");
    }

    @SubscribeEvent public static void camera(TickEvent.ClientTickEvent event) {
        var mc=Minecraft.getInstance();
        if (event.phase!=TickEvent.Phase.END || mc.level==null || mc.player==null || time<85) return;
        var list=mc.level.getEntitiesOfClass(RiftRay.class,AREA);
        if (list.isEmpty()) return;
        var b=list.stream().filter(e->!(e instanceof RayPup)).findFirst().orElse(null);
        if (b==null) return;
        var v=b.getBoundingBox().getCenter().subtract(mc.player.getEyePosition());
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        mc.player.setYRot((float)Math.toDegrees(Math.atan2(-v.x,v.z)));
        mc.player.setXRot((float)-Math.toDegrees(Math.atan2(v.y,v.horizontalDistance())));
        if (label.equals("back") && b.action()==WINDUP) mc.player.setYRot(mc.player.getYRot()+160);
        if (label.equals("side") && b.action()==WINDUP) mc.player.setYRot(mc.player.getYRot()-95);
        if (mode.equals("arc") && b.action()==WINDUP && b.segment()==2 && b.age()>=8) mc.player.setXRot(68);
        if (!mode.equals("m1")) {
            if (time==shot) return;
            shot=time;
            if (label.equals("flat") && time%2==0 || label.equals("triple") && time%3==0 ||
                    b.action()==WINDUP && b.age()==19 || b.action()==DIVE && b.age()==5 ||
                    b.action()==BRAKE && b.age()==14 || b.deathTime==10 || label.equals("both") && time%30==0 ||
                    label.equals("roof") && time%60==0 || b.action()==MOLT && b.age()%5==0) {
                Screenshot.grab(mc.gameDirectory,(mode.equals("arc")?"arc":label)+"_"+String.format("%04d",time)+".png",mc.getMainRenderTarget(),m->{});
            }
            return;
        }
        if (time/4!=shot && time<=320) {
            shot=time/4;
            Screenshot.grab(mc.gameDirectory,mode+String.format("%04d",shot)+".png",mc.getMainRenderTarget(),m->{});
        }
    }
}
