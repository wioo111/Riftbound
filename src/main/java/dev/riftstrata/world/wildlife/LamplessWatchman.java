package dev.riftstrata.world.wildlife;

import java.util.EnumSet;
import java.util.function.BiConsumer;
import dev.riftstrata.world.stealth.InvestigateSoundGoal;
import dev.riftstrata.world.stealth.SoundMemory;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.DynamicGameEventListener;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.core.animation.RawAnimation;

public final class LamplessWatchman extends WildMonster {
    private final SoundMemory memory = new SoundMemory(this, SoundMemory.Category.LIGHT, SoundMemory.Category.BELL);
    private final DynamicGameEventListener<SoundMemory> ears = new DynamicGameEventListener<>(memory);
    public LamplessWatchman(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        goalSelector.addGoal(3, new InvestigateSoundGoal(this, memory, .87, phase -> {
            if (phase == InvestigateSoundGoal.Phase.LISTEN) { cue("alert", .65F); triggerAnim("body", "listen"); }
        }));
    }
    @Override public net.minecraft.world.entity.MobType getMobType() { return net.minecraft.world.entity.MobType.UNDEAD; }
    static AttributeSupplier.Builder attributes() { return basic(19, .23, 3, 9); }
    @Override protected void registerGoals() { commonGoals(true); visibleTargets(); addMelee(); }
    @Override public void updateDynamicGameEventListener(BiConsumer<DynamicGameEventListener<?>, ServerLevel> change) {
        if (ears != null && level() instanceof ServerLevel server) change.accept(ears, server);
    }
    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if ((tickCount + getId()) % 5 == 0 && getTarget() != null && !hasLineOfSight(getTarget())) {
            setTarget(null); getNavigation().stop();
        }
    }
}
