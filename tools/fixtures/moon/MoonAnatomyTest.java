import dev.riftstrata.moon.MoonAnatomy;

public final class MoonAnatomyTest {
    private static int assertions;
    private static void check(boolean actual, String detail) {
        if (!actual) throw new AssertionError(detail);
        assertions++;
    }
    public static void main(String[] args) {
        int[][] orders = {{0,1,2},{0,2,1},{1,0,2},{1,2,0},{2,0,1},{2,1,0}};
        check(!MoonAnatomy.vulnerable(-1,7,0,0), "negative organ");
        check(!MoonAnatomy.vulnerable(4,7,0,0), "unknown organ");
        check(MoonAnatomy.damage(5,0)==5 && MoonAnatomy.damage(5,-1)==5, "zero/negative rejected");
        check(MoonAnatomy.damage(5,Float.POSITIVE_INFINITY)==5 && MoonAnatomy.damage(5,Float.NaN)==5, "nonfinite invalid");
        check(MoonAnatomy.sanitize(0,Float.NaN)==84 && MoonAnatomy.sanitize(1,900)==64
            && MoonAnatomy.sanitize(2,-11)==0, "load clamps");
        for (int mask=0;mask<=7;mask++) for(int index=-1;index<=4;index++) {
            boolean expected = index >= 0 && index < 3 && (mask & (1 << index)) != 0;
            check(MoonAnatomy.brokenEyeSlot(index,mask)==expected,"each true eye must match its own broken slot");
        }
        int absent = 0;
        for (int i=0;i<500;i++) absent=MoonAnatomy.absenceTicks(absent,false);
        check(absent==0,"loaded eye/unloaded parent must not time out");
        for (int i=0;i<99;i++) absent=MoonAnatomy.absenceTicks(absent,true);
        check(absent==99, "pre-threshold");
        check(MoonAnatomy.absenceTicks(absent,false)==0, "load-strip transition restarts absence count");
        check(MoonAnatomy.absenceTicks(absent,true)==MoonAnatomy.ORPHAN_GRACE, "confirmed orphan timeout");
        for (int[] order : orders) {
            float[] hp = {84,64,64};
            int releases = 0;
            check(!MoonAnatomy.vulnerable(3,7,0,0),"core starts locked");
            for (int eye : order) {
                int before = MoonAnatomy.broken(hp);
                check(!MoonAnatomy.vulnerable(eye,0,before,0),"closed eye");
                check(MoonAnatomy.vulnerable(eye,7,before,0),"open eye");
                hp[eye] = MoonAnatomy.damage(hp[eye],999.9f);
                check(hp[eye]==0,"overkill stops at this organ");
                int after = MoonAnatomy.broken(hp);
                check((after ^ before)==MoonAnatomy.bit(eye),"one destruction");
                check(!MoonAnatomy.vulnerable(eye,7,after,0),"same-tick repeat cannot release again");
                releases++;
                check(!MoonAnatomy.vulnerable(3,7,after,MoonAnatomy.CORE_GRACE),"same-tick core locked");
                if (releases < 3) check(!MoonAnatomy.vulnerable(3,7,after,0),"partially broken core locked even at grace zero");
            }
            int mask = MoonAnatomy.broken(hp);
            check(mask==7 && releases==3,"three distinct one-time releases");
            check(!MoonAnatomy.vulnerable(3,7,mask,1),"grace remains locked until zero");
            check(MoonAnatomy.vulnerable(3,0,mask,0),"only all eyes + grace expose core");
        }
        System.out.println("PASS Moon anatomy: "+assertions+" assertions, all six break orders and orphan grace");
    }
}
