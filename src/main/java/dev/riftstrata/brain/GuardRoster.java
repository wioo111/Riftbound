package dev.riftstrata.brain;

import java.util.UUID;

/** Persist both the cleared mask and the identity of each live guard. */
final class GuardRoster {
    private final UUID[] ids;
    private int defeated;
    GuardRoster(int count) {
        if (count < 12 || count > 20) throw new IllegalArgumentException("guard count");
        ids = new UUID[count];
    }
    int size() { return ids.length; }
    boolean valid(int slot) { return slot >= 0 && slot < size(); }
    boolean defeated(int slot) { return valid(slot) && (defeated & 1 << slot) != 0; }
    int mask() { return defeated; }
    UUID id(int slot) { return valid(slot) ? ids[slot] : null; }
    boolean owns(int slot, UUID id) { return !defeated(slot) && id != null && id.equals(id(slot)); }
    void reserve(int slot, UUID id) {
        if (!valid(slot) || defeated(slot) || id == null || ids[slot] != null)
            throw new IllegalStateException("occupied or defeated guard slot");
        ids[slot] = id;
    }
    boolean defeat(int slot, UUID id) {
        if (!owns(slot,id)) return false;
        defeated |= 1 << slot;
        ids[slot] = null;
        return true;
    }
    boolean releaseMissing(int slot, UUID id) {
        if (!owns(slot,id)) return false;
        ids[slot] = null;
        return true;
    }
    void restoreMask(int mask) { defeated = mask & ((1 << size()) - 1); }
    boolean clear() { return remaining() == 0; }
    int remaining() { return size() - Integer.bitCount(defeated); }
}
