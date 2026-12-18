package dev.riftbound.combat;

public enum RayAction {
    CRUISE("hover"), WINDUP("windup"), DIVE("dive"), BRAKE("brake"),
    CALL("call"), MOLT("molt"), REPOSITION("turn");
    public final String clip;
    RayAction(String clip) { this.clip=clip; }
    public static RayAction from(String id) {
        for (var a:values()) if (a.clip.equals(id)) return a;
        return CRUISE;
    }
}
