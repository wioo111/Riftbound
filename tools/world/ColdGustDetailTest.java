package dev.riftbound.encounter;

public final class ColdGustDetailTest {
    public static void main(String[] args) {
        var cue = ColdGustDetail.GLIMPSES;
        if (cue.size()!=2 || cue.get(0).distance() >= cue.get(1).distance()
                || cue.get(1).distance()>2.5 || cue.get(0).taper() <= cue.get(1).taper()
                || cue.stream().mapToInt(ColdGustDetail.Glimpse::flakes).sum()>7)
            throw new AssertionError("Two near-to-far groups within the previous seven-particle budget");
        check(15.8,17,0,1); check(-16.2,-15,-2,-1); check(-.3,0,-1,0);
        check(16,16,0,1); check(23,21,1,1); check(-31,-32,-3,-2);
        System.out.println("PASS two-glimpse budget and six padded chunk-boundary checks");
    }

    private static void check(double a, double b, int first, int last) {
        if (ColdGustDetail.firstChunk(a,b)!=first || ColdGustDetail.lastChunk(a,b)!=last)
            throw new AssertionError("Must preflight both sides of a chunk boundary");
    }
}
