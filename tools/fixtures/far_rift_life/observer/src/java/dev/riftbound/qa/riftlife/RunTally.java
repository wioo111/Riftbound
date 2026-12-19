package dev.riftbound.qa.riftlife;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** One loaded birth/insertion and one separate disk observation per UUID, per fresh server run. */
final class RunTally {
    enum Result { ACCEPT, DUPLICATE, FULL }
    private final Set<UUID> insertions=new HashSet<>(), disk=new HashSet<>();
    private final int limit;
    private int duplicates;

    RunTally(int limit) { this.limit=limit; }

    synchronized boolean full() { return insertions.size()+disk.size()>=limit; }

    synchronized Result add(UUID id,boolean diskReplay) {
        Set<UUID> bucket=diskReplay?disk:insertions;
        if (bucket.contains(id)) {
            duplicates++;
            return Result.DUPLICATE;
        }
        if (full()) return Result.FULL;
        bucket.add(id);
        return Result.ACCEPT;
    }

    synchronized String clear() {
        String s="first_insertions="+insertions.size()+" first_disk_replays="+disk.size()+" duplicate_suppressed="+duplicates;
        insertions.clear();
        disk.clear();
        duplicates=0;
        return s;
    }
}
