package dev.riftstrata.combat;

import java.util.List;
import static dev.riftstrata.combat.Strike.Shape.*;

/** Cooldowns start on cast. Recovery starts when the animation ends. All times in ticks. */
public enum Action {
    NONE("idle", 0,0,0, 1,0,0),
    SWING("swing", 22,48,18, 1,0,3.1, new Strike(10,ARC,3.5,130,6)),
    SLAM("slam", 36,95,32, 1,0,4.4, new Strike(20,DISK,5,0,10)),
    SPIKE("spike", 38,105,22, 1,3,12, new Strike(23,LINE,13,1.25,8)),
    CHARGE("charge", 42,130,26, 1,5,10, contacts()),
    WAVE("wave", 44,112,24, 2,2,9, new Strike(18,RING,3,1,6),
        new Strike(24,RING,6,3,7), new Strike(30,RING,10,6,8)),
    ARMOR("armor", 34,330,16, 1,0,14),
    COMBO("combo", 60,124,26, 2,0,3.5, new Strike(12,ARC,4,145,5),
        new Strike(26,ARC,4.4,155,5), new Strike(45,DISK,5,0,9)),
    AWAKEN("awaken", 48,0,10, 1,0,0);

    public final String clip;
    public final int duration, cooldown, recovery, phase;
    public final double min, max;
    public final List<Strike> events;

    Action(String clip, int duration, int cooldown, int recovery, int phase, double min, double max, Strike... events) {
        this.clip = clip;
        this.duration = duration;
        this.cooldown = cooldown;
        this.recovery = recovery;
        this.phase = phase;
        this.min = min;
        this.max = max;
        this.events = List.of(events);
        for (Strike hit : events) if (hit.tick() >= duration) throw new IllegalArgumentException(clip);
    }

    public static final double STEP = .83;
    public static final int DASH_START = 18, DASH_END = 28, ARMOR_TICK = 19, PHASE_TICK = 24;

    private static Strike[] contacts() {
        Strike[] hits = new Strike[DASH_END-DASH_START+1];
        for (int i=0; i<hits.length; i++) hits[i] = new Strike(DASH_START+i,CONTACT,1.65,0,9);
        return hits;
    }

    public static Action fromId(String id) {
        for (Action a : values()) if (a.clip.equals(id)) return a;
        return NONE;
    }
}
