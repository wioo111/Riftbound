package dev.riftstrata.world.echoes;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

/** A small collection of bounded, expiring local-world changes. No ticking scan. */
final class RespiteWindow {
    static final int TTL = 2400, MAX = 8, RADIUS = 24, VERTICAL_RADIUS = 12;
    record Zone(UUID source, int x, int y, int z, long expiry) {
        boolean active(long now) { return expiry > now && expiry - now <= TTL; }
        /** Exact intersection on the integer block lattice, with no world query or ticking scan. */
        boolean overlaps(int x, int y, int z) {
            long dx = (long)x - this.x, dy = (long)y - this.y, dz = (long)z - this.z;
            long diameter = 2L * RADIUS;
            if (Math.abs(dx) > diameter || Math.abs(dz) > diameter || Math.abs(dy) > 2L * VERTICAL_RADIUS
                    || dx * dx + dz * dz > diameter * diameter) return false;
            // At most 49 columns, once per actual death; test integer intervals of the two discs.
            // Continuous circle intersection alone rejects rare disjoint diagonal lattice areas.
            int deltaX = (int)dx;
            for (int u = Math.max(-RADIUS, deltaX - RADIUS); u <= Math.min(RADIUS, deltaX + RADIUS); u++) {
                int v = u - deltaX;
                int a = (int)Math.sqrt(RADIUS * RADIUS - u * u);
                int b = (int)Math.sqrt(RADIUS * RADIUS - v * v);
                if (Math.abs(dz) <= a + b) return true;
            }
            return false;
        }
        boolean covers(int x, int y, int z) {
            long dx = (long)x - this.x, dy = (long)y - this.y, dz = (long)z - this.z;
            return Math.abs(dx) <= RADIUS && Math.abs(dz) <= RADIUS && Math.abs(dy) <= VERTICAL_RADIUS
                && dx * dx + dz * dz <= RADIUS * RADIUS;
        }
    }
    static boolean suppressCandidate(UUID candidate) {
        // Vanilla assigns a random UUID when constructing each candidate.
        // Ignore its two fixed variant bits; do not draw from Level.random.
        long randomBits = candidate.getLeastSignificantBits() & 0x3fff_ffff_ffff_ffffL;
        return randomBits % 3 == 0;
    }

    private final ArrayList<Zone> zones = new ArrayList<>();

    boolean offer(UUID source, int x, int y, int z, long now) {
        if (zones.stream().anyMatch(zone -> zone.active(now)
            && (zone.source.equals(source) || zone.overlaps(x, y, z)))) return false;
        zones.removeIf(zone -> !zone.active(now));
        if (zones.size() >= MAX) return false;
        zones.add(new Zone(source, x, y, z, now + TTL));
        return true;
    }

    boolean covers(int x, int y, int z, long now) {
        return zones.stream().anyMatch(zone -> zone.active(now) && zone.covers(x, y, z));
    }

    List<Zone> snapshot() { return List.copyOf(zones); }

    void restore(List<Zone> saved) {
        zones.clear();
        var unique = new HashSet<UUID>();
        for (Zone zone : saved) {
            if (zones.size() >= MAX) break;
            if (zone.source != null && zone.expiry > 0 && unique.add(zone.source)) zones.add(zone);
        }
    }
}
