package dev.riftstrata.world.riftlife;

final class VoidEelAnchor {
    private VoidEelAnchor() {}

    static boolean storageAllowed(boolean server, boolean farRift) {
        return server && farRift;
    }

    static boolean local(double distanceSquared, boolean buildHeight, boolean border) {
        // An ordinary charge is .32 * 10 = 3.2 blocks. Allow the pre-strike
        // displacement and block quantization, but reject foreign stale data.
        return buildHeight && border && distanceSquared >= 0 && distanceSquared <= 64;
    }
}
