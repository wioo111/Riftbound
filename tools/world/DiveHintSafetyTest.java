package dev.riftstrata.encounter;

public final class DiveHintSafetyTest {
    public static void main(String[] args) {
        if (DiveHintSafety.enoughAir(-20) || DiveHintSafety.enoughAir(0) || DiveHintSafety.enoughAir(119)
                || DiveHintSafety.enoughAir(120) || !DiveHintSafety.enoughAir(121) || !DiveHintSafety.enoughAir(300))
            throw new AssertionError("Must stop optional guidance at or below 120 native air ticks");
        System.out.println("PASS: six native air boundary checks");
    }
}
