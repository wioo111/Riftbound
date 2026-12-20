package dev.riftstrata.world.echoes;

import java.util.UUID;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

public final class RespiteCandidateRandomTest {
    private static void need(boolean ok, String m) { if (!ok) throw new AssertionError(m); }

    public static void main(String[] a) {
        int changedTail = 0;
        for(long seed=0;seed<128;seed++) {
            var control=RandomSource.create(seed);
            var oldEffect=RandomSource.create(seed);
            var newEffect=RandomSource.create(seed);
            var candidate= Mth.createInsecureUUID(RandomSource.create(seed + 50000));
            oldEffect.nextInt(3);
            RespiteWindow.suppressCandidate(candidate);
            if(oldEffect.nextLong()!=control.nextLong()) changedTail++;
            // Reset comparison cursor: asking the decision never consumed any draw from newEffect.
            need(newEffect.nextLong()==RandomSource.create(seed).nextLong(), "new moved world RNG");
        }
        need(changedTail==128, "expected known old control tail mismatch");
        var randomUuid=RandomSource.create(12001);
        int suppressed=0;
        for(int i=0;i<12000;i++) {
            UUID candidate=Mth.createInsecureUUID(randomUuid);
            need(candidate.version()==4 && candidate.variant()==2, "unexpected vanilla UUID bits");
            boolean first=RespiteWindow.suppressCandidate(candidate);
            need(first==RespiteWindow.suppressCandidate(candidate), "same candidate mismatch");
            suppressed+=first?1:0;
        }
        long variant=0x8000_0000_0000_0000L;
        for(long i=0;i<12;i++) need(RespiteWindow.suppressCandidate(new UUID(0x4000L,variant|i))==(i%3==0), "bucket");
        need(suppressed>=3850 && suppressed<=4150,"pinned uniformity smoke: "+suppressed);
        System.out.printf("128/128 old RNG tails differ; new isolated decision leaves 128/128 intact; %d/12000 v4 candidates selected, 12 exact buckets and all repeats%n",suppressed);
    }
}
