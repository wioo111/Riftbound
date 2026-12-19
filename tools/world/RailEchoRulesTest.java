package dev.riftbound.world.echoes;

final class RailEchoRulesTest {
    private static int checked;
    private static void eq(boolean expected, int x, boolean west, boolean rail, boolean powered, boolean on) {
        checked++;
        if (RailEchoRules.canPass(x, west, rail, powered, on) != expected) {
            throw new AssertionError("track x=" + x + " west=" + west + " rail=" + rail + " powered=" + powered + " on=" + on);
        }
    }
    public static void main(String[] args) {
        for (boolean west : new boolean[]{false, true}) {
            int departure = west ? 2 : 22, terminal = west ? 22 : 2;
            for (int x = 2; x <= 22; x++) {
                boolean boost = x == departure || x == 6 || x == 17;
                eq(false, x, west, false, false, false);
                eq(!boost, x, west, true, false, false);
                eq(x == terminal, x, west, false, true, false);
                eq(true, x, west, false, true, true);
            }
            eq(false, 1, west, true, false, false);
            eq(false, 23, west, false, true, true);
        }
        System.out.println("PASS " + checked + " exact rail signal decisions, both directions");
    }
}
