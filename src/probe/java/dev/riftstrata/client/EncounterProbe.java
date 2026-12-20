package dev.riftstrata.client;

import dev.riftstrata.*;
import dev.riftstrata.combat.*;
import net.minecraft.client.*;
import net.minecraft.core.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.nio.file.Files;
import java.util.*;
import static dev.riftstrata.combat.Action.*;

/** Optional local QA fixture, absent from release jars. Requires an explicit world marker. */
@Mod.EventBusSubscriber(modid="riftstrata",value=Dist.CLIENT)
public final class EncounterProbe {
    record Trial(String label,Action action,double distance,boolean dodge) {}
    private static final Trial[] CASES = {
        new Trial("legacy",SLAM,2.7,false), new Trial("swing",SWING,2.7,false),
        new Trial("arc_exit",SWING,2.7,true), new Trial("slam_exit",SLAM,3.8,true),
        new Trial("spike",SPIKE,8,false), new Trial("sidestep",SPIKE,8,true),
        new Trial("charge",CHARGE,8,false), new Trial("charge_exit",CHARGE,8,true),
        new Trial("wave",WAVE,7,false),new Trial("wave_near",WAVE,2.5,false),
        new Trial("wave_middle",WAVE,4.5,false), new Trial("wave_exit",WAVE,5,true),
        new Trial("armor",ARMOR,6,false), new Trial("combo",COMBO,2,false),
        new Trial("combo_exit",COMBO,3,true), new Trial("awaken",AWAKEN,7,false),
        new Trial("wall",CHARGE,8,false)
    };
    private static volatile String label = "start";
    private static int elapsed, start, part, round;
    private static boolean enabled, reload;
    private static FroststoneGuardian boss;
    private static Zombie dummy;
    private static final Set<String> shots = new HashSet<>();
    private static final BlockPos BASE = new BlockPos(0,63,0);
    private static final AABB ARENA = new AABB(BASE).inflate(35);
    private static final ResourceLocation ADV = new ResourceLocation("riftstrata","icebreaker");

    private static void cmd(MinecraftServer s,String command) {
        s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(),command);
    }
    private static void place(ServerPlayer p,double x,double z) {
        p.teleportTo(p.serverLevel(),.5+x,64,.5+z,(float)Math.toDegrees(Math.atan2(x,-z))+0f,-6);
        p.setDeltaMovement(Vec3.ZERO);
    }
    private static void reset(ServerPlayer p,double distance) {
        for (var b:p.serverLevel().getEntitiesOfClass(FroststoneGuardian.class,ARENA)) b.discard();
        p.setGameMode(GameType.SURVIVAL);
        p.setHealth(20);
        p.invulnerableTime=0;
        p.removeAllEffects();
        p.getFoodData().setFoodLevel(20);
        place(p,0,distance);
    }
    private static void spawn(MinecraftServer server,ServerPlayer p,Action a) {
        StringJoiner timers = new StringJoiner(",","{","}");
        for (var other:Action.values()) if (other!=a && a!=NONE && a!=AWAKEN) timers.add(other.clip+":"+other.cooldown);
        int hp = a==AWAKEN ? 119 : a==ARMOR ? 170 : a.phase==2 ? 110 : 240;
        cmd(server,"summon riftstrata:froststone_guardian 0.5 64 0.5 {Health:"+hp+"f,SecondPhase:"+
            (a.phase==2?"1b":"0b")+",SkillCooldowns:"+timers+"}");
        boss=p.serverLevel().getEntitiesOfClass(FroststoneGuardian.class,ARENA).get(0);
        if (a!=NONE) boss.setTarget(p);
    }
    private static void use(ServerPlayer p,Item item) {
        var stack=new ItemStack(item);
        p.setItemInHand(InteractionHand.MAIN_HAND,stack);
        var click=new BlockHitResult(Vec3.atCenterOf(BASE),Direction.UP,BASE,false);
        var result=item.useOn(new UseOnContext(p,InteractionHand.MAIN_HAND,click));
        System.out.println("QA USE "+item+" "+result+" left="+stack.getCount()+" count="+
            p.serverLevel().getEntitiesOfClass(FroststoneGuardian.class,ARENA).size());
    }
    private static void log(ServerPlayer p) {
        if (boss==null) return;
        System.out.printf(Locale.ROOT,"QA T %s %d %s %d %.2f %.2f %.2f %.2f %b %b %d%n",
            label,elapsed,boss.action().clip,boss.age(),p.getHealth(),boss.getHealth(),boss.distanceTo(p),
            boss.getZ(),boss.second(),boss.armored(),boss.deathTime);
    }

    @SubscribeEvent
    public static void local(TickEvent.ServerTickEvent event) throws Exception {
        MinecraftServer server=event.getServer();
        if (event.phase!=TickEvent.Phase.END || !server.isSingleplayer() || server.getPlayerCount()==0) return;
        var marker=server.getWorldPath(LevelResource.ROOT).resolve("riftstrata.probe");
        if (elapsed==0) {
            if (!Files.isRegularFile(marker)) return;
            String mode=Files.readString(marker).trim();
            if (!mode.equals("suite02") && !mode.equals("reload02")) return;
            enabled=true;
            reload=mode.equals("reload02");
        }
        var world=server.overworld();
        var p=server.getPlayerList().getPlayers().get(0);
        elapsed++;
        if (elapsed==1) {
            p.setGameMode(GameType.CREATIVE);
            place(p,0,7);
            cmd(server,"gamerule naturalRegeneration false");
            cmd(server,"gamerule doMobSpawning false");
            cmd(server,"difficulty normal");
            cmd(server,"time set noon");
            cmd(server,"weather clear");
            cmd(server,"fill -14 63 -14 14 63 19 minecraft:smooth_stone");
            System.out.println("QA RECIPES "+server.getRecipeManager().byKey(new ResourceLocation("riftstrata:frost_sigil")).isPresent()
                +" "+server.getRecipeManager().byKey(new ResourceLocation("riftstrata:rimeblade")).isPresent());
        }
        if (elapsed==(reload ? 3 : 60)) {
            boss=world.getEntitiesOfClass(FroststoneGuardian.class,ARENA).get(0);
            System.out.println("QA LOAD "+boss.getUUID()+" "+boss.getHealth()+" "+boss.serializeNBT().getInt("Recovery")+" "+boss.second()+" "+boss.action()+" "+boss.serializeNBT().getCompound("SkillCooldowns"));
        }
        if (reload) {
            if (elapsed==85) {
                System.out.println("QA RELOADED "+boss.getUUID()+" "+boss.getHealth()+" "+boss.second()+" "+boss.action());
                Files.delete(marker);
                Minecraft.getInstance().execute(Minecraft.getInstance()::stop);
            }
            return;
        }
        if (elapsed==85) {
            cmd(server,"advancement revoke @a only riftstrata:icebreaker");
            cmd(server,"gamerule doMobLoot true");
        }
        if (elapsed<105) return;
        if (part<CASES.length) {
            Trial test=CASES[part];
            int t=(elapsed-105)%82;
            if (t==0) {
                label=test.label;
                if (part==0) {
                    place(p,0,boss.getZ()-.5+test.distance);
                    p.setGameMode(GameType.SURVIVAL);
                    p.setHealth(20);
                    p.getInventory().clearContent();
                } else {
                    reset(p,test.distance);
                    if (test.label.equals("wall")) cmd(server,"fill -2 64 4 2 68 4 minecraft:stone");
                    spawn(server,p,test.action);
                }
                start=-1;
            }
            if (boss.action()==test.action && start<0) start=elapsed;
            if (test.dodge && start>=0 && elapsed-start==(test.action==WAVE ? 20 : 5)) {
                if (test.action==SWING) place(p,0,-2.6);
                else if (test.action==WAVE) place(p,0,2.3);
                else place(p,5,6);
            }
            if (test.label.equals("wall") && t==65)
                boss.hurt(boss.damageSources().playerAttack(p),4);
            if (test.action==ARMOR && (t==4 || t==25))
                boss.hurt(boss.damageSources().playerAttack(p),10);
            log(p);
            if (t==81) {
                if (test.label.equals("wall")) cmd(server,"fill -2 64 4 2 68 4 minecraft:air");
                part++;
                if (part==CASES.length) round=elapsed;
            }
            return;
        }
        int t=elapsed-round;
        if (t==1) {
            label="iron";
            reset(p,10);
            for (Item item:List.of(Items.IRON_HELMET,Items.IRON_CHESTPLATE,Items.IRON_LEGGINGS,Items.IRON_BOOTS))
                p.setItemSlot(((ArmorItem)item).getEquipmentSlot(),new ItemStack(item));
            p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_SWORD));
            spawn(server,p,NONE);
        }
        if (t==4) {
            System.out.println("QA KIT "+p.getArmorValue()+" "+p.getMainHandItem());
        }
        if (t<=380) {
            if (p.isAlive() && boss.isAlive() && p.distanceTo(boss)<3 && p.getAttackStrengthScale(0)>=.99f && p.hasLineOfSight(boss))
                p.attack(boss);
            log(p);
            if (p.getHealth()<=6 || !boss.isAlive()) round=elapsed-380;
            return;
        }
        if (t==381) {
            System.out.println("QA KIT_END "+p.getHealth()+" "+boss.getHealth());
            label="loot";
            reset(p,4);
            use(p,Riftstrata.EGG.get());
            reset(p,4);
            use(p,Riftstrata.SIGIL.get());
            use(p,Riftstrata.SIGIL.get());
            boss=world.getEntitiesOfClass(FroststoneGuardian.class,ARENA).get(0);
            boss.setHealth(4);
            p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_SWORD));
        }
        if (t==398) {
            place(p,0,2.5);
            p.attack(boss);
            place(p,0,8);
        }
        if (t<435) log(p);
        if (t==435) {
            boolean done=p.getAdvancements().getOrStartProgress(server.getAdvancements().getAdvancement(ADV)).isDone();
            int hearts=world.getEntitiesOfClass(ItemEntity.class,ARENA,e->e.getItem().is(Riftstrata.CORE.get())).size();
            System.out.println("QA REWARD "+boss.isRemoved()+" "+hearts+" "+done);
            label="blade";
            reset(p,4);
            dummy=EntityType.ZOMBIE.create(world);
            dummy.setNoAi(true);
            dummy.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.IRON_HELMET));
            dummy.moveTo(.5,64,.5);
            world.addFreshEntity(dummy);
            p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Riftstrata.BLADE.get()));
        }
        if (t==446) {
            var blade=Riftstrata.BLADE.get();
            var first=blade.use(world,p,InteractionHand.MAIN_HAND);
            var again=blade.use(world,p,InteractionHand.MAIN_HAND);
            System.out.println("QA BLADE "+first.getResult()+" "+again.getResult()+" "+dummy.getHealth()+" "+dummy.hasEffect(MobEffects.MOVEMENT_SLOWDOWN));
        }
        if (t==463) {
            dummy.discard();
            label="persist";
            reset(p,2.5);
            spawn(server,p,COMBO);
        }
        if (t>=464 && boss.age()==16 && boss.action()==COMBO) {
            p.setGameMode(GameType.CREATIVE);
            System.out.println("QA SAVE "+boss.getUUID()+" "+boss.getHealth()+" "+boss.serializeNBT().getInt("Recovery")+" "+boss.second()+" "+boss.action());
            Files.writeString(marker,"reload02");
            Minecraft.getInstance().execute(Minecraft.getInstance()::stop);
        }
    }

    @SubscribeEvent
    public static void unobstructed(net.minecraftforge.client.event.RenderPlayerEvent.Pre event) {
        // Hide only the camera avatar in pose captures. Keep it in ordinary combat.
        if (enabled && !label.equals("iron") && event.getEntity()==Minecraft.getInstance().player)
            event.setCanceled(true);
    }

    @SubscribeEvent
    public static void sample(TickEvent.ClientTickEvent event) {
        var mc=Minecraft.getInstance();
        if (!enabled || event.phase!=TickEvent.Phase.END || mc.player==null || mc.level==null) return;
        mc.options.setCameraType(label.equals("iron") ? CameraType.FIRST_PERSON : CameraType.THIRD_PERSON_BACK);
        var list=mc.level.getEntitiesOfClass(FroststoneGuardian.class,ARENA);
        if (list.isEmpty()) return;
        var b=list.get(0);
        var model=((GuardianRenderer)mc.getEntityRenderDispatcher().getRenderer(b)).getGeoModel();
        var arm=model.getBone("right_arm").orElse(null);
        if (arm==null) return;
        int age=b.age();
        System.out.printf(Locale.ROOT,"QA C %s %s %d %.3f %.3f %.3f %.3f %.3f %d %d%n",
            label,b.action().clip,age,arm.getRotX(),model.getBone("torso").get().getRotX(),
            model.getBone("torso").get().getPosY(),model.getBone("right_leg").get().getRotX(),
            model.getBone("root").get().getRotX(),b.hurtTime,b.deathTime);
        if (label.equals("iron") && shots.add("guard_"+elapsed/3))
            Screenshot.grab(mc.gameDirectory,"guard_"+elapsed/3+".png",mc.getMainRenderTarget(),m->{});
        String key=null;
        if (b.deathTime>=14) key="death";
        else if (b.hurtTime>=4 && b.hurtTime<=7 && b.action()==NONE) key="hurt";
        else if (label.equals("start") && elapsed>85) key="idle";
        else if (label.equals("iron") && b.action()==NONE && b.distanceTo(mc.player)<9) key="walk";
        else if (b.action()!=NONE && !label.endsWith("exit")) {
            if (age==15 && b.action()==SLAM) key="slam-rise";
            if (age==7 && !label.equals("iron")) key=b.action().clip+"-warn";
            if ((age==21 && b.action()==ARMOR) || (age==31 && b.action()==AWAKEN)) key=b.action().clip;
            for (Strike hit:b.action().events)
                if (age==hit.tick()+1 && (b.action()!=CHARGE || hit.tick()==23)) key=b.action().clip+hit.tick();
        }
        if (key!=null && shots.add(key))
            Screenshot.grab(mc.gameDirectory,key+".png",mc.getMainRenderTarget(),m->{});
    }
}
