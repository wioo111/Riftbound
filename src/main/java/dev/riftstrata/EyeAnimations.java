package dev.riftstrata;

import software.bernie.geckolib.core.animation.*;
import java.util.*;

final class EyeAnimations extends AnimationController<CthulhuEye> {
    private static final Map<String,RawAnimation> MOVES=new HashMap<>();
    static {
        for (String clip:List.of("idle","flight","recover"))
            MOVES.put(clip,RawAnimation.begin().thenLoop(clip));
        for (String clip:List.of("windup","rush","brake","transform","death","hurt"))
            MOVES.put(clip,RawAnimation.begin().thenPlayAndHold(clip));
    }
    private static boolean hurt(CthulhuEye e) {
        return e.hurtTime>0 && (e.clip().equals("flight") || e.clip().equals("recover") || e.clip().equals("idle"));
    }
    EyeAnimations(CthulhuEye eye) {
        super(eye,"eye",2,state->state.setAndContinue(MOVES.get(eye.isDeadOrDying()?"death":hurt(eye)?"hurt":eye.clip())));
    }
    @Override protected double adjustTick(double tick) {
        double normal=super.adjustTick(tick);
        if (getAnimationState()!=State.RUNNING || animatable.isDeadOrDying() || hurt(animatable)) return normal;
        double age=animatable.age()+tick-Math.floor(tick);
        return switch (animatable.clip()) {
            case "windup" -> age*(animatable.frenzy()?1.5:animatable.teeth()?1.2:1);
            case "transform","brake","rush" -> age;
            default -> normal;
        };
    }
}
