package dev.riftbound.encounter;

import java.util.List;

/** A bounded near-to-far cue composed at the existing front pulse. */
final class ColdGustDetail {
    private static final double CLIP_PAD = .00001;
    record Glimpse(double distance, int flakes, double taper) {}
    static final List<Glimpse> GLIMPSES = List.of(new Glimpse(.85, 3, .21), new Glimpse(2.35, 4, .12));

    private ColdGustDetail() {}

    static int firstChunk(double a, double b) { return (int)Math.floor((Math.min(a,b) - CLIP_PAD) / 16); }
    static int lastChunk(double a, double b) { return (int)Math.floor((Math.max(a,b) + CLIP_PAD) / 16); }
}
