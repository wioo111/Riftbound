import dev.riftstrata.kingslime.KingSlimeRules;

public class KingSlimeRulesCheck {
    private static int checks;

    private static void check(boolean condition,String label) {
        if (!condition) throw new AssertionError(label);
        ++checks;
    }

    public static void main(String[] ignored) {
        for(int turn=0;turn<16;turn++) {
            check(KingSlimeRules.heavy(turn)==(turn%4==3),"heavy only every fourth jump");
            for (boolean water:new boolean[]{false,true}) {
                double factor=KingSlimeRules.expectedRangeFactor(turn,water,.6);
                double desired=KingSlimeRules.expectedRange(turn,water,.6,40);
                check(desired<10&&desired>0,"range bound");
                check(KingSlimeRules.expectedRange(turn,water,.6,3)<=3,"no overshoot on plane");
                check(Math.abs(desired/factor-(turn%4==3?.85:.73))<.0001,"impulse cap");
            }
        }
        for (double friction:new double[]{.6,.8,.98}) for(int leap=0;leap<4;leap++) {
            double x=0, y=0, dx=.72, dy=KingSlimeRules.yImpulse(leap,false);
            int t=0;
            do {
                x+=dx; y+=dy; ++t;
                dx*=t==1?friction*.91:.91;
                dy=(dy-.08)*.98;
            } while(y>0&&t<100);
            check(t==KingSlimeRules.flatFlightTicks(KingSlimeRules.yImpulse(leap,false)),"flat flight duration");
            check(Math.abs(x-.72*KingSlimeRules.expectedRangeFactor(leap,false,friction))<1e-8,"initial ground drag");
        }
        check(KingSlimeRules.preparation(3,false)==24&&KingSlimeRules.preparation(3,true)==24,"heavy cue never shortened");
        check(KingSlimeRules.preparation(0,true)==8&&KingSlimeRules.preparation(1,false)==14,"distinct jump warning");
        check(KingSlimeRules.recovery(true,true)==30,"heavy counterattack window");
        check(KingSlimeRules.width(1)==4.2f&&KingSlimeRules.width(0)==1.8f,"hitbox endpoints");
        float last=0;
        for(int hp=0;hp<=140;hp++) {
            float width=KingSlimeRules.width(hp/140.0);
            check(width>last,"width grows with HP");
            last=width;
        }
        int wave=1;
        for(double ratio:new double[]{.87,.86,.73,.60,.19,.15,0}) {
            while(KingSlimeRules.releases(wave,ratio)) ++wave;
        }
        check(wave==7,"maximum six waves with threshold skipping");
        check(!KingSlimeRules.releases(7,0),"renewed damage never releases a seventh wave");
        check(!KingSlimeRules.releases(1,.87),"no wave before threshold");
        System.out.println("King Slime rules: "+checks+" deterministic checks OK");
    }
}
