package dev.riftstrata;

import dev.riftstrata.combat.Action;
import java.util.EnumMap;
import software.bernie.geckolib.core.animation.*;

final class GuardianAnimations extends AnimationController<FroststoneGuardian> {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
    private static final RawAnimation HIT = RawAnimation.begin().thenPlay("hurt");
    private static final RawAnimation DIE = RawAnimation.begin().thenPlayAndHold("death");
    private static final EnumMap<Action, RawAnimation> CLIPS = new EnumMap<>(Action.class);
    static {
        for (Action a : Action.values()) CLIPS.put(a,RawAnimation.begin().thenPlayAndHold(a.clip));
    }

    GuardianAnimations(FroststoneGuardian boss) {
        super(boss, "body", 0, state -> state.setAndContinue(boss.isDeadOrDying() ? DIE :
            boss.action()!=Action.NONE ? CLIPS.get(boss.action()) :
            boss.hurtTime>0 ? HIT : state.isMoving() ? WALK : IDLE));
    }

    @Override protected double adjustTick(double tick) {
        double normal = super.adjustTick(tick);
        // GeckoLib dequeues each new clip at transition time zero.
        if (getAnimationState()!=State.RUNNING || animatable.isDeadOrDying() || animatable.action()==Action.NONE)
            return normal;
        return animatable.age()+tick-Math.floor(tick);
    }
}
