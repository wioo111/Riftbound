package dev.riftstrata.world.riftlife;

/** Runs the exact production timing policy on ordinary JDK 17. Not a Minecraft AI test. */
public final class MossGrazeProbe {
    public static void main(String[] ignored) {
        MossGrazeWindow deer=new MossGrazeWindow();
        assert deer.takeProbe(10,0);
        for (int t=11;t<66;t++) assert !deer.takeProbe(t,0);
        assert deer.takeProbe(66,0);
        deer.begin(66);
        int checks=0;
        for (int t=66;t<96;t++) {
            assert deer.active(t);
            if (deer.dueCheck(t)) checks++;
            assert !deer.takeProbe(t,0);
        }
        assert checks==5 && !deer.active(96) && !deer.dueCheck(96);
        deer.stop();
        assert !deer.takeProbe(213,0);
        assert deer.takeProbe(214,0);
        deer.begin(214);
        deer.stop();
        assert !deer.active(215) && !deer.takeProbe(361,0) && deer.takeProbe(362,0);
        MossGrazeWindow other=new MossGrazeWindow();
        assert other.takeProbe(10,24) && !other.takeProbe(89,24) && other.takeProbe(90,24);
        MossGrazeWindow reloaded=new MossGrazeWindow();
        assert !reloaded.active(1040);
        System.out.println("Production moss-graze policy: bounded probes, 30t posture, 5 spot checks, interrupt/cooldown, stagger and fresh reload PASS.");
    }
}
