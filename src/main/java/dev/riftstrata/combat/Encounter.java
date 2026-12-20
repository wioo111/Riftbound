package dev.riftstrata.combat;

import dev.riftstrata.FroststoneGuardian;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;
import java.util.*;
import static dev.riftstrata.combat.Action.*;

/** Server-owned state, deliberately never serialized halfway through an attack. */
public final class Encounter {
    private final EnumMap<Action,Integer> cooldowns = new EnumMap<>(Action.class);
    private final Set<UUID> contacted = new HashSet<>();
    Action last = NONE, previous = NONE, legacy = NONE;
    private int recovery, protection;
    private boolean blocked;

    int remaining(Action a) { return cooldowns.getOrDefault(a,0); }

    public void tick(FroststoneGuardian boss) {
        cooldowns.replaceAll((a,t) -> Math.max(0,t-1));
        if (protection > 0 && --protection == 0) boss.setArmored(false);
        if (boss.action()!=NONE) {
            execute(boss);
            return;
        }
        if (!boss.second() && boss.getHealth() <= boss.getMaxHealth()*.5f) {
            start(boss,AWAKEN,boss.getYRot());
            return;
        }
        if (recovery > 0) recovery--;
        LivingEntity target = boss.getTarget();
        if (target == null || !target.isAlive()) {
            boss.getNavigation().stop();
            return;
        }
        boss.getLookControl().setLookAt(target,30,25);
        float yaw = (float)(Mth.atan2(target.getZ()-boss.getZ(),target.getX()-boss.getX())*Mth.RAD_TO_DEG)-90;
        Action choice = recovery == 0 ? Decision.choose(boss,target,this) : NONE;
        if (choice != NONE) {
            start(boss,choice,yaw);
        } else if (boss.distanceToSqr(target)>7.84 || !boss.hasLineOfSight(target)) {
            if (boss.getNavigation().isDone() || boss.tickCount%8 == 0)
                boss.getNavigation().moveTo(target,boss.second() ? 1.28 : 1.05);
        } else {
            boss.getNavigation().stop();
            boss.face(yaw);
        }
    }

    private void start(FroststoneGuardian boss, Action a, float yaw) {
        boss.getNavigation().stop();
        boss.setDeltaMovement(boss.getDeltaMovement().multiply(0,1,0));
        boss.face(yaw);
        boss.sync(a,0,yaw);
        contacted.clear();
        blocked = false;
        previous = last;
        last = a;
        legacy = NONE;
        cooldowns.put(a,a.cooldown);
        boss.playSound(a == AWAKEN ? SoundEvents.WARDEN_ROAR : SoundEvents.IRON_GOLEM_REPAIR,
            .9f, a == SWING ? 1.15f : .7f);
    }

    private void execute(FroststoneGuardian boss) {
        Action a = boss.action();
        int age = boss.age()+1;
        float yaw = boss.aim();
        boss.face(yaw);
        if (age >= a.duration) {
            recovery = boss.second() ? a.recovery/2 : a.recovery;
            boss.sync(NONE,0,yaw);
            return;
        }
        boss.sync(a,age,yaw);
        if (a == AWAKEN && age == PHASE_TICK) {
            boss.setSecond(true);
            boss.playSound(SoundEvents.GLASS_BREAK,1,.55f);
        }
        if (a == ARMOR && age == ARMOR_TICK) {
            protection = 120;
            boss.setArmored(true);
            boss.playSound(SoundEvents.AMETHYST_BLOCK_CHIME,1,.65f);
        }
        Vec3 forward = Vec3.directionFromRotation(0,yaw);
        for (Strike strike : a.events) {
            if (strike.tick() != age) continue;
            if (a == CHARGE) {
                Vec3 step = forward.scale(STEP);
                if (blocked || !Decision.clear(boss,step)) { blocked = true; break; }
                boss.move(MoverType.SELF,step);
            }
            strike.resolve(boss,forward,contacted);
            if (a != CHARGE || age == DASH_START)
                boss.playSound(switch (strike.shape()) {
                    case ARC -> SoundEvents.PLAYER_ATTACK_SWEEP;
                    case DISK -> SoundEvents.GENERIC_EXPLODE;
                    case CONTACT -> SoundEvents.RAVAGER_ROAR;
                    default -> SoundEvents.GLASS_BREAK;
                },1.1f,.8f);
        }
    }

    public void save(CompoundTag tag, FroststoneGuardian boss) {
        tag.putBoolean("SecondPhase", boss.second());
        tag.putInt("IceArmor",protection);
        tag.putInt("Recovery",boss.action()==NONE ? recovery : 20);
        tag.putString("LastSkill",last.clip);
        tag.putString("PreviousSkill",previous.clip);
        if (legacy!=NONE) tag.putBoolean("SlamNext",legacy==SLAM);
        CompoundTag timers = new CompoundTag();
        cooldowns.forEach((a,t) -> timers.putInt(a.clip,t));
        tag.put("SkillCooldowns",timers);
    }

    public void load(CompoundTag tag, FroststoneGuardian boss) {
        recovery = Mth.clamp(tag.getInt("Recovery"),0,100);
        protection = Mth.clamp(tag.getInt("IceArmor"),0,120);
        boss.setArmored(protection>0);
        boss.setSecond(tag.getBoolean("SecondPhase"));
        legacy = tag.contains("SlamNext") ? (tag.getBoolean("SlamNext") ? SLAM : SWING) : NONE;
        last = fromId(tag.getString("LastSkill"));
        previous = fromId(tag.getString("PreviousSkill"));
        CompoundTag timers = tag.getCompound("SkillCooldowns");
        for (Action a : Action.values()) cooldowns.put(a,Mth.clamp(timers.getInt(a.clip),0,a.cooldown));
    }
}
