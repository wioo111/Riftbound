package dev.riftstrata.client;

/** Small color curve for a clear, violet-blue horizon. Input colors still come from the chosen biome. */
final class FarRiftSkyTone {
    static final double RED=.88, GREEN=.93, BLUE=.98;

    private FarRiftSkyTone() {}

    static double brightness(double sun) {
        return .82 + .18 * Math.max(0,Math.min(1,Double.isFinite(sun)?sun:0));
    }

    static double channel(double color,double gain,double brightness) {
        return Math.max(0,Math.min(1,color*gain*brightness));
    }
}
