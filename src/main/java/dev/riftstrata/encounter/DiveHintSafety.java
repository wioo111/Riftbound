package dev.riftstrata.encounter;

/** Optional guidance yields to the player's existing native air meter. */
final class DiveHintSafety {
    static final int MIN_RESERVE = 120;
    private DiveHintSafety() {}
    static boolean enoughAir(int remaining) { return remaining > MIN_RESERVE; }
}
