package dev.riftstrata.wall;

import java.util.function.BooleanSupplier;

/** Tick-domain rules shared by the real encounter and the standalone tests. */
public final class WallRules {
    public static final int WARNING = 20, RAGE_WARNING = 14, RECOVERY = 31;
    public static final int RAGE_RECOVERY = 24, BLOCKED_LIMIT = 38, ABSENT_LIMIT = 90;
    public static final int INTERMISSION = 17, SECOND_WARNING = 11;
    public static final double MAX_RANGE = 31.0, OPEN_CORE_MULTIPLIER = 1.25;
    public enum Move { WALK, WINDUP, RECOVER, SECOND_WINDUP, RETREAT }
    public record State(Move mode, int age, int blocked, int absent, boolean committedRage) {
        public State(Move mode,int age,int blocked,int absent){this(mode,age,blocked,absent,false);}
    }
    public record Step(State next, boolean eyePulse, boolean secondPulse) {}
    private WallRules(){}
    public static State initial(){return new State(Move.WALK,0,0,0);}
    public static Step step(State state, boolean rage, boolean passage, boolean targetNear, boolean front) {
        if (state.mode == Move.RETREAT) return new Step(state,false,false);
        int blocked=passage ? 0 : Math.min(BLOCKED_LIMIT,state.blocked+1);
        int absent=targetNear ? 0 : Math.min(ABSENT_LIMIT,state.absent+1);
        Move mode=state.mode;
        int age=state.age+1;
        if (blocked>=BLOCKED_LIMIT || absent>=ABSENT_LIMIT)
            return new Step(new State(Move.RETREAT,0,blocked,absent),false,false);
        if (mode==Move.WALK && age>=INTERMISSION && targetNear && front)
            return new Step(new State(Move.WINDUP,0,blocked,absent,rage),false,false);
        if (mode==Move.WINDUP && age>=(state.committedRage?RAGE_WARNING:WARNING))
            return new Step(new State(state.committedRage ? Move.SECOND_WINDUP : Move.RECOVER,0,blocked,absent,state.committedRage),targetNear,false);
        if (mode==Move.SECOND_WINDUP && age>=SECOND_WARNING)
            return new Step(new State(Move.RECOVER,0,blocked,absent,state.committedRage),false,targetNear);
        if (mode==Move.RECOVER && age>=(state.committedRage?RAGE_RECOVERY:RECOVERY))
            return new Step(new State(Move.WALK,0,blocked,absent),false,false);
        return new Step(new State(mode,age,blocked,absent,state.committedRage),false,false);
    }
    public static boolean coreExposed(State state) {return state.mode==Move.RECOVER;}
    public static double advance(State state,boolean rage) {
        return switch(state.mode) {
            case WALK -> rage?.20:.125;
            case WINDUP,SECOND_WINDUP -> rage?.09:.05;
            case RECOVER -> .06;
            case RETREAT -> 0;
        };
    }
    /** Draw the warning to the aim point; the released ray may reach 0.30 past it, within the 22-block cap. */
    public static double traceLength(double distance,boolean release) {
        return Math.min(22, distance + (release ? .30 : 0));
    }

    /** Broad-phase ray tolerance never grants damage through opaque cover beside the ray. */
    public static boolean pulseCanDamage(double ax,double ay,double az,double bx,double by,double bz,
            double radius,BooleanSupplier bodyVisible) {
        return pulseHits(ax,ay,az,bx,by,bz,radius) && bodyVisible.getAsBoolean();
    }

    public static boolean pulseHits(double ax,double ay,double az,double bx,double by,double bz,double radius) {
        // b is test point, a is a vector from origin to a ray end, in a common frame.
        double vv=ax*ax+ay*ay+az*az;
        if (vv<1e-7 || radius<0) return false;
        double t=(ax*bx+ay*by+az*bz)/vv;
        if (t<0 || t>1) return false;
        double dx=bx-ax*t,dy=by-ay*t,dz=bz-az*t;
        return dx*dx+dy*dy+dz*dz<=radius*radius;
    }
}
