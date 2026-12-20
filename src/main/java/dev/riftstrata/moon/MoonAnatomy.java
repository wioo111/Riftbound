package dev.riftstrata.moon;

/** Save-stable organ ordering and pure damage rules shared with regression tests. */
public final class MoonAnatomy {
    public static final int FOREHEAD = 0, LEFT = 1, RIGHT = 2, CORE = 3;
    public static final int ALL = 7, CORE_GRACE = 30, ORPHAN_GRACE = 100;
    private static final float[] MAX = {84, 64, 64};
    private MoonAnatomy() {}
    public static float maximum(int eye) { return MAX[eye]; }
    public static int bit(int index) { return 1 << index; }
    public static float sanitize(int eye, float hp) {
        return Float.isFinite(hp) ? Math.max(0, Math.min(maximum(eye), hp)) : maximum(eye);
    }
    public static int broken(float[] health) {
        int mask = 0;
        for (int eye = 0; eye < CORE; eye++) if (health[eye] <= 0) mask |= bit(eye);
        return mask;
    }
    public static boolean vulnerable(int part, int opened, int broken, int coreGrace) {
        if (part == CORE) return broken == ALL && coreGrace == 0;
        return part >= FOREHEAD && part < CORE && (opened & ~broken & bit(part)) != 0;
    }
    public static boolean brokenEyeSlot(int organ, int broken) {
        return organ >= FOREHEAD && organ < CORE && (broken & bit(organ)) != 0;
    }
    public static int absenceTicks(int consecutive, boolean parentAreaActive) {
        return parentAreaActive ? Math.min(ORPHAN_GRACE, consecutive + 1) : 0;
    }
    public static float damage(float hp, float amount) {
        return amount > 0 && Float.isFinite(amount) ? Math.max(0, hp - amount) : hp;
    }
}
