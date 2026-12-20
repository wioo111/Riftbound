package dev.riftstrata.world.farrift;

public final class FarRiftUpdraftTest {
    private static void check(boolean condition){if(!condition)throw new AssertionError();}
    public static void main(String[] args) {
        double v=-1.0, y=1.0, peak=1.0, last=1.0;
        boolean wentPastColumn=false, fellBack=false;
        int impulses=0;
        for(int t=0;t<200;t++) {
            boolean inColumn=(int)Math.floor(y) <= FarRiftUpdraft.PROBE_DEPTH;
            if (FarRiftUpdraft.pulse(t) && inColumn) {v=FarRiftUpdraft.raise(v);impulses++;}
            y+=v; v=(v-.08)*.98; // simplified native airborne gravity + drag
            peak=Math.max(peak,y);
            if(y>7.)wentPastColumn=true;
            if(wentPastColumn&&y<last)fellBack=true;
            last=y;
            if(t==5)check(y>1.5); // useful gain over one whole pulse, not momentary lift
        }
        check(peak>6.5 && peak<8.0 && wentPastColumn && fellBack);
        check(impulses>5 && impulses<34); // no impulses beyond the bounded source
        check(FarRiftUpdraft.raise(.6)==.6);
        for(int tick=1;tick<26;tick++) check(FarRiftUpdraft.pulse(tick)==(tick==6||tick==12||tick==18||tick==24));
        System.out.printf("200 airborne steps, %d bounded pulses, peak %.3f blocks%n",impulses,peak);
    }
}
