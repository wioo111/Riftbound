package dev.riftstrata.combat;

public enum RayAction {
    CRUISE("hover"), WEAVE("weave"), GLIDE("dive"), BRAKE("brake"), MOLT("molt");
    public final String clip;
    RayAction(String clip) { this.clip=clip; }
    public static RayAction from(String id) {
        for (var a:values()) if (a.clip.equals(id)) return a;
        return CRUISE;
    }
}
