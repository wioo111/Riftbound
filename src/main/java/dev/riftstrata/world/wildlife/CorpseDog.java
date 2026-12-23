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
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.DynamicGameEventListener;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.core.animation.RawAnimation;

public final class CorpseDog extends WildMonster {
    private final SoundMemory memory = new SoundMemory(this, SoundMemory.Category.FIGHT, SoundMemory.Category.BELL);
    private final DynamicGameEventListener<SoundMemory> ears = new DynamicGameEventListener<>(memory);
    public CorpseDog(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        goalSelector.addGoal(3, new InvestigateSoundGoal(this, memory, 1.04, phase -> {
            if (phase == InvestigateSoundGoal.Phase.LISTEN) { cue("alert", .65F); triggerAnim("body", "listen"); }
        }));
        goalSelector.addGoal(4, new Carrion());
    }
    @Override public net.minecraft.world.entity.MobType getMobType() { return net.minecraft.world.entity.MobType.UNDEAD; }
    static AttributeSupplier.Builder attributes() { return basic(14, .29, 3, 10); }
    @Override protected void registerGoals() { commonGoals(true); visibleTargets(); addMelee(); }
    @Override protected PathNavigation createNavigation(Level level) {
        return new GroundPathNavigation(this, level) {
            @Override protected void followThePath() {
                var route = getPath();
                int index = route == null ? -1 : route.getNextNodeIndex();
                super.followThePath();
                // Forge 1.20.1 uses a fractional width offset to judge waypoint arrival,
                // while vanilla MoveControl targets the integer-rounded entity center.
                // For this 0.91F-wide mob the former can miss by float rounding even
                // when the original movement controller has reached the exact center.
                // Let normal navigation (including stuck detection) run first. Correct
                // only an unchanged, genuinely reached waypoint in its native dead zone.
                if (route == null || getPath() != route || route.isDone()
                        || route.getNextNodeIndex() != index || !CorpseDog.this.onGround()) return;
                Vec3 waypoint = route.getNextEntityPos(CorpseDog.this);
                if (CorpseDog.this.position().distanceToSqr(waypoint) > 1.0e-6
                        || !level.noCollision(CorpseDog.this, CorpseDog.this.getBoundingBox())) return;
                route.advance(); // At the final node this is vanilla Path.isDone().
            }
        };
    }
    @Override public void updateDynamicGameEventListener(BiConsumer<DynamicGameEventListener<?>, ServerLevel> change) {
        if (ears != null && level() instanceof ServerLevel server) change.accept(ears, server);
    }
    private final class Carrion extends Goal {
        private net.minecraft.world.phys.Vec3 carrion;
        private long check, sniffUntil;
        Carrion() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() {
            long now = level().getGameTime();
            if (getTarget() != null || now < check) return false;
            check = now + 50 + random.nextInt(20);
            var nearby = level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    getBoundingBox().inflate(6, 2.5, 6), item -> item.getItem().is(net.minecraft.world.item.Items.ROTTEN_FLESH));
            return nearby.stream().min(java.util.Comparator.comparingDouble(CorpseDog.this::distanceToSqr)).map(item -> {
                carrion = item.position(); return true;
            }).orElse(false);
        }
        @Override public void start() {
            sniffUntil = level().getGameTime() + 45;
            if (!getNavigation().moveTo(carrion.x, carrion.y, carrion.z, .9)) sniffUntil = 0;
        }
        @Override public boolean canContinueToUse() {
            return getTarget() == null && carrion != null && level().getGameTime() < sniffUntil;
        }
        @Override public void tick() {
            getLookControl().setLookAt(carrion.x, carrion.y, carrion.z);
            if (getNavigation().isDone()) {
                triggerAnim("body", "action"); cue("action", .42F); sniffUntil = 0;
            }
        }
        @Override public void stop() { getNavigation().stop(); carrion = null; }
    }
}
