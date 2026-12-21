package dev.riftstrata;

import net.minecraft.world.entity.Entity.RemovalReason;
import net.minecraft.world.phys.Vec3;

/** Run against the mapped production classpath; does not start Minecraft or edit a save. */
public final class EaterChainSaveChecks {
    private static final Vec3 POSE = new Vec3(-220.51, 45.25, 255.99);

    private static void expect(boolean wanted, boolean owned, boolean originalSlot, boolean alive,
                               RemovalReason reason, float hp, Vec3 pose, String label) {
        if (Eater.savesChainSlot(owned, originalSlot, alive, reason, hp, pose) != wanted) {
            throw new AssertionError(label);
        }
    }

    public static void main(String[] args) {
        expect(true, true, true, true, null, 6, POSE, "ongoing attached segment");
        expect(true, true, true, false, RemovalReason.UNLOADED_TO_CHUNK, 6, POSE, "normal logout full HP tail");
        expect(true, true, true, false, RemovalReason.UNLOADED_TO_CHUNK, 2.25f, POSE, "retain real partial HP, no healing");
        expect(false, true, true, false, null, 6, POSE, "dead or merely untracked with unknown reason");
        expect(false, true, true, false, RemovalReason.UNLOADED_TO_CHUNK, 0, POSE, "zero HP cannot return");
        expect(false, true, true, false, RemovalReason.UNLOADED_TO_CHUNK, Float.NaN, POSE, "invalid HP");
        expect(false, true, true, false, RemovalReason.UNLOADED_TO_CHUNK, 6,
            new Vec3(Double.POSITIVE_INFINITY, 49, 257), "invalid saved coordinate");
        expect(false, false, true, false, RemovalReason.UNLOADED_TO_CHUNK, 6, POSE, "another owner or detached");
        expect(false, true, false, false, RemovalReason.UNLOADED_TO_CHUNK, 6, POSE, "slot is not the original");
        for (var reason : RemovalReason.values()) {
            if (reason != RemovalReason.UNLOADED_TO_CHUNK) {
                expect(false, true, true, false, reason, 6, POSE, "do not restore " + reason);
            }
        }
        System.out.println("PASS Eater chain persistence: live and unloaded tails, actual removals, owner and slot, invalid state");
    }
}
