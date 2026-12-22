package dev.riftstrata.world.wildlife;

import java.util.EnumSet;
import java.util.function.BiConsumer;
import dev.riftstrata.world.stealth.InvestigateSoundGoal;
import dev.riftstrata.world.stealth.SoundMemory;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.DynamicGameEventListener;
import software.bernie.geckolib.core.animation.RawAnimation;

public final class SilentMiner extends WildMonster {
    private static final RawAnimation DIG = RawAnimation.begin().thenLoop("dig");
    private static final RawAnimation WAIT = RawAnimation.begin().thenLoop("idle");
    private final SoundMemory memory = new SoundMemory(this, SoundMemory.Category.STEP, SoundMemory.Category.ACTION,
            SoundMemory.Category.IMPACT, SoundMemory.Category.BELL);
    private final DynamicGameEventListener<SoundMemory> ears = new DynamicGameEventListener<>(memory);
    private static final net.minecraft.network.syncher.EntityDataAccessor<Boolean> DIGGING =
            net.minecraft.network.syncher.SynchedEntityData.defineId(SilentMiner.class,
                    net.minecraft.network.syncher.EntityDataSerializers.BOOLEAN);

    public SilentMiner(EntityType<? extends Monster> type, Level level) { super(type, level); addSoundGoals(); }
    @Override public net.minecraft.world.entity.MobType getMobType() { return net.minecraft.world.entity.MobType.UNDEAD; }
    static AttributeSupplier.Builder attributes() { return basic(18, .24, 3, 10); }

    @Override protected void defineSynchedData() { super.defineSynchedData(); entityData.define(DIGGING, false); }
    boolean digging() { return entityData.get(DIGGING); }
    @Override RawAnimation resting() { return digging() ? DIG : WAIT; }

    @Override public void updateDynamicGameEventListener(BiConsumer<DynamicGameEventListener<?>, ServerLevel> change) {
        if (ears != null && level() instanceof ServerLevel server) change.accept(ears, server);
    }

    @Override protected void registerGoals() {
        super.registerGoals();
        // Mob construction calls this before instance fields are initialized. Install after construction.
        commonGoals(false);
        addMelee();
    }

    void addSoundGoals() {
        goalSelector.addGoal(3, new InvestigateSoundGoal(this, memory, .96, phase -> {
            if (phase == InvestigateSoundGoal.Phase.LISTEN) {
                cue("alert", .58F);
                triggerAnim("body", "listen");
            }
        }));
        goalSelector.addGoal(6, new MiningGoal());
    }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if ((tickCount + getId()) % 5 != 0) return;
        if (getTarget() != null) {
            if (!getTarget().isAlive() || distanceToSqr(getTarget()) > 100 || !hasLineOfSight(getTarget())) {
                setTarget(null);
                getNavigation().stop();
            }
            return;
        }
        // Hearing never targets the emitter. Even an unrelated player must be physically close and seen.
        Player near = level().getNearestPlayer(getX(), getY(), getZ(), 3.2,
                entity -> entity instanceof Player p && validPlayer(p) && !p.isCrouching() && hasLineOfSight(p));
        if (near != null) setTarget(near);
    }

    private final class MiningGoal extends Goal {
        private int swing;
        MiningGoal() { setFlags(EnumSet.of(Flag.MOVE)); }
        @Override public boolean canUse() { return getTarget() == null && onGround(); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void start() { swing = 12; entityData.set(DIGGING, true); }
        @Override public void tick() { if (--swing <= 0) { cue("action", .48F); swing = 28; } }
        @Override public void stop() { entityData.set(DIGGING, false); }
    }
}
