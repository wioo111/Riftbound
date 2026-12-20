package dev.riftstrata;

public final class PrismCastGateProbe {
    public static void main(String[] unused) {
        int[] calls={0};
        for(int repeat=0; repeat<500; repeat++)
            assert PrismCastGate.attempt(false, () -> { ++calls[0]; return true; })
                == PrismCastGate.Outcome.WAIT_FOR_TERRAIN;
        assert calls[0]==0;
        assert PrismCastGate.attempt(true, () -> { ++calls[0]; return false; })==PrismCastGate.Outcome.REJECTED;
        assert calls[0]==1;
        assert PrismCastGate.attempt(true, () -> { ++calls[0]; return true; })==PrismCastGate.Outcome.FIRED;
        assert calls[0]==2;
        System.out.println("PrismCastGate production Java: 500 chunk rejections never invoke cast, 1 denied and 1 accepted each invoke exactly once PASS.");
    }
}
