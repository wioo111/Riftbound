package dev.riftstrata.client;

import dev.riftstrata.*;
import dev.riftstrata.combat.RayAction;
import net.minecraft.client.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.nio.file.*;
import java.util.*;

/** Disposable single-player fixture. Only normal client input after the summon. */
@Mod.EventBusSubscriber(modid="riftstrata",value=Dist.CLIENT)
public final class EyeDuelProbe {
    static volatile int tick, start;
    static int shot, end;
    static CthulhuEye boss;

    @SubscribeEvent public static void damage(LivingDamageEvent e) {
        if (boss==null || e.getEntity().level().isClientSide) return;
        var source=e.getSource().getDirectEntity();
        System.out.println("HIT "+(tick-start+1)+" "+e.getEntity().getClass().getSimpleName()+" "+
            (source==null?"world":source.getClass().getSimpleName())+" "+e.getAmount()+" "+boss.clip()+" "+boss.age());
    }

    @SubscribeEvent public static void run(TickEvent.ServerTickEvent event) throws Exception {
        var s=event.getServer();
        if (event.phase!=TickEvent.Phase.END || !s.isSingleplayer() || s.getPlayerCount()==0) return;
        if (tick==0) {
            var file=s.getWorldPath(LevelResource.ROOT).resolve("eye.probe");
            if (!Files.isRegularFile(file) || !Files.readString(file).trim().equals("duelEye")) return;
        }
        var p=s.getPlayerList().getPlayers().get(0);
        if (++tick==1) {
            RayProbe.clear(s.overworld());
            for (var a:s.overworld().getEntitiesOfClass(CthulhuEye.class,RayProbe.AREA)) a.discard();
            RayProbe.cmd(s,"gamerule doDaylightCycle false");
            RayProbe.cmd(s,"fill -45 63 -45 45 63 60 smooth_stone");
            RayProbe.cmd(s,"difficulty normal");
            RayProbe.cmd(s,"gamerule doMobSpawning false");
            RayProbe.cmd(s,"gamerule naturalRegeneration true");
            RayProbe.cmd(s,"time set midnight");
            RayProbe.cmd(s,"weather clear");
            RayProbe.cmd(s,"advancement revoke @a only riftstrata:end_gaze");
            p.setGameMode(GameType.SURVIVAL);
            p.removeAllEffects();
            p.getInventory().clearContent();
            p.getInventory().selected=0;
            p.getInventory().setItem(0,new ItemStack(Items.IRON_SWORD));
            p.getInventory().setItem(1,new ItemStack(Items.BOW));
            p.getInventory().setItem(2,new ItemStack(Items.ARROW,64));
            p.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.IRON_HELMET));
            p.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.IRON_CHESTPLATE));
            p.setItemSlot(EquipmentSlot.LEGS,new ItemStack(Items.IRON_LEGGINGS));
            p.setItemSlot(EquipmentSlot.FEET,new ItemStack(Items.IRON_BOOTS));
            p.setItemSlot(EquipmentSlot.OFFHAND,new ItemStack(Items.SHIELD));
            p.getFoodData().eat(20,1);
            System.out.println("KIT initial "+p.position()+" hp="+p.getHealth());
        }
        if (start==0 && tick%40==0) p.getFoodData().eat(20,1);
        if (tick>=100 && start==0 && p.getHealth()>=20) {
            System.out.println("KIT ready "+p.position()+" hp="+p.getHealth()+" armor="+p.getArmorValue()+" iron_sword bow 64 shield");
            p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Riftstrata.LENS.get()));
            var use=Riftstrata.LENS.get().use(p.level(),p,InteractionHand.MAIN_HAND);
            System.out.println("SUMMON "+use.getResult()+" remaining="+use.getObject().getCount());
            boss=EyeProbe.find(s.overworld());
            if (boss==null) throw new IllegalStateException("Eye did not spawn");
            p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_SWORD));
            start=tick;
        }
        if (boss!=null) {
            var b=boss;
            var v=b.position().subtract(b.xo,b.yo,b.zo);
            var l=p.getEyePosition().subtract(b.position());
            boolean reach=b.getBoundingBox().distanceToSqr(p.getEyePosition())<9 && p.hasLineOfSight(b);
            System.out.printf(Locale.ROOT,"DUEL %d %s %d %b %d %.2f %.2f %.2f %.2f %.2f %.2f %.2f %.2f %.2f %.2f %.2f %b %.2f %.2f %.2f%n",
                tick-start,b.clip(),b.age(),b.teeth(),b.pass(),b.getX(),b.getY(),b.getZ(),
                l.x,l.y,l.z,v.x,v.y,v.z,p.getHealth(),b.getHealth(),reach,p.getX(),p.getY(),p.getZ());
            if ((!b.isAlive() || !p.isAlive()) && end==0) end=tick+45;
        }
        if (tick==end || tick==2900) {
            System.out.println("RESULT "+(tick-start)+" hp="+p.getHealth()+" arrows="+p.getInventory().countItem(Items.ARROW)+
                " shield="+p.getOffhandItem().getDamageValue()+" removed="+(boss!=null && boss.isRemoved())+
                " adv="+p.getAdvancements().getOrStartProgress(s.getAdvancements().getAdvancement(
                    new net.minecraft.resources.ResourceLocation("riftstrata:end_gaze"))).isDone());
            Minecraft.getInstance().execute(Minecraft.getInstance()::stop);
        }
    }

    @SubscribeEvent public static void play(TickEvent.ClientTickEvent event) {
        var mc=Minecraft.getInstance();
        var p=mc.player;
        if (start==0 || event.phase!=TickEvent.Phase.END || p==null || mc.level==null || mc.gameMode==null) return;
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        mc.options.keyUp.setDown(false);
        mc.options.keyLeft.setDown(false);
        mc.options.keyUse.setDown(false);
        int t=tick-start;
        if (t/4!=shot) {
            shot=t/4;
            Screenshot.grab(mc.gameDirectory,"pursuitEye_"+String.format("%04d",shot)+".png",mc.getMainRenderTarget(),m->{});
        }
        if (!(mc.level.getEntity(boss.getId()) instanceof CthulhuEye b) || !b.isAlive() || !p.isAlive()) return;
        var box=b.getBoundingBox();
        var v=box.getCenter().subtract(p.getEyePosition());
        mc.options.keyRight.setDown(false);
        var prey=mc.level.getEntitiesOfClass(CthulhuEye.class,p.getBoundingBox().inflate(3.2),
            a->a.servant() && a.isAlive() && a.getBoundingBox().distanceToSqr(p.getEyePosition())<8).stream().findFirst();
        boolean guard=b.locked() || b.clip().equals("rush");
        if (guard) {
            RayProbe.aim(p,v);
            if (p.isUsingItem() && p.getInventory().selected!=0) mc.gameMode.releaseUsingItem(p);
            p.getInventory().selected=0;
            if (t<120) mc.options.keyRight.setDown(true);
            else {
                mc.options.keyUse.setDown(true);
                if (!p.isUsingItem()) mc.gameMode.useItem(p,InteractionHand.OFF_HAND);
            }
            return;
        }
        if (prey.isPresent() && !b.clip().equals("recover")) {
            b=prey.get();
            box=b.getBoundingBox();
            v=box.getCenter().subtract(p.getEyePosition());
        }
        boolean slash=b.clip().equals("recover") || box.distanceToSqr(p.getEyePosition())<8;
        if (!slash) {
            var motion=b.position().subtract(b.xo,b.yo,b.zo);
            v=v.add(motion.scale(v.length()/3)).add(0,.003*v.lengthSqr(),0);
        }
        p.setYRot((float)Math.toDegrees(Math.atan2(-v.x,v.z)));
        p.setXRot((float)-Math.toDegrees(Math.atan2(v.y,v.horizontalDistance())));
        int slot=slash ? 0 : 1;
        if (p.isUsingItem() && (slot!=p.getInventory().selected || slash || slot==1 && p.getTicksUsingItem()>=21)) {
            mc.gameMode.releaseUsingItem(p);
            return;
        }
        p.getInventory().selected=slot;
        if (!slash) {
            mc.options.keyUse.setDown(true);
            if (!p.isUsingItem()) mc.gameMode.useItem(p,InteractionHand.MAIN_HAND);
        } else if (box.distanceToSqr(p.getEyePosition())>=8.9) {
            mc.options.keyUp.setDown(true);
        } else if (p.getAttackStrengthScale(0)>=.99f && p.hasLineOfSight(b)) {
            mc.gameMode.attack(p,b);
            p.swing(InteractionHand.MAIN_HAND);
        }
    }
}
