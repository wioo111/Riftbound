package dev.riftbound;

import dev.riftbound.combat.RayAction;
import software.bernie.geckolib.core.animation.*;
import java.util.*;

final class RayAnimations extends AnimationController<RiftRay> {
    private static final RawAnimation HURT=RawAnimation.begin().thenPlay("hurt");
    private static final RawAnimation DEATH=RawAnimation.begin().thenPlayAndHold("death");
    private static final RawAnimation FAST=RawAnimation.begin().thenPlayAndHold("windup_fast");
    private static final Map<RayAction,RawAnimation> MOVES=new EnumMap<>(RayAction.class);
    static {
        for (var a:RayAction.values()) MOVES.put(a,switch(a) {
            case CRUISE, REPOSITION -> RawAnimation.begin().thenLoop(a.clip);
            default -> RawAnimation.begin().thenPlayAndHold(a.clip);
        });
    }

    RayAnimations(RiftRay ray) {
        super(ray,"flight",2,state->state.setAndContinue(ray.isDeadOrDying()?DEATH:
            ray.hurtTime>0 && ray.action()==RayAction.CRUISE ? HURT :
            ray.action()==RayAction.WINDUP && ray.second() ? FAST : MOVES.get(ray.action())));
    }

    @Override protected double adjustTick(double tick) {
        double normal=super.adjustTick(tick);
        if (getAnimationState()!=State.RUNNING || animatable.isDeadOrDying()) return normal;
        return switch (animatable.action()) {
            case CRUISE, REPOSITION -> normal;
            default -> animatable.age()+tick-Math.floor(tick);
        };
    }
}
