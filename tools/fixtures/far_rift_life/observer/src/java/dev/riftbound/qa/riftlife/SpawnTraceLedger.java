package dev.riftbound.qa.riftlife;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.UUID;

/** World-level bounded event correlation. No reference to Minecraft world/chunk objects. */
final class SpawnTraceLedger {
    static final int LIMIT=192, MAX_RETRIES=8;
    static final long ATTEMPT_TTL_NANOS=120_000_000_000L;
    private record Attempt(String species,String type,long started,Object identity) {}
    record Join(UUID id,String species,String type,boolean fromDisk,Object identity,int retries) {
        Join retry() { return new Join(id,species,type,fromDisk,identity,retries+1); }
        String attribution() {
            if (type==null) return fromDisk?"DISK_RELOAD":"UNATTRIBUTED";
            return switch(type) {
                case "NATURAL","CHUNK_GENERATION","COMMAND" -> type;
                default -> "OTHER_FINALIZE";
            };
        }
    }
    private final LinkedHashMap<UUID,Attempt> attempts=new LinkedHashMap<>();
    private final LinkedHashMap<UUID,Join> joins=new LinkedHashMap<>();
    private int expired,evicted,unconfirmed;

    synchronized void finalized(UUID id,String species,String type,Object identity,long now) {
        prune(now);
        attempts.remove(id);
        if (attempts.size()>=LIMIT) {
            attempts.remove(attempts.keySet().iterator().next());
            evicted++;
        }
        attempts.put(id,new Attempt(species,type,now,identity));
    }

    synchronized void joining(UUID id,String species,boolean disk,Object identity,long now) {
        prune(now);
        var at=attempts.remove(id);
        // Normal spawn must keep the identical object; only a same-process CHUNK_GENERATION
        // proposal is allowed to reappear as a deserialized object with the same UUID/type.
        String type=at!=null && at.species.equals(species)
                && (at.identity==identity || disk && at.type.equals("CHUNK_GENERATION"))?at.type:null;
        if (joins.containsKey(id)) return;
        if (joins.size()==LIMIT) {
            joins.remove(joins.keySet().iterator().next());
            evicted++;
        }
        joins.put(id,new Join(id,species,type,disk,identity,0));
    }

    synchronized List<Join> drain(int limit,long now) {
        prune(now);
        if (joins.isEmpty()) return List.of();
        List<Join> batch=new ArrayList<>(Math.min(limit,joins.size()));
        var it=joins.values().iterator();
        while (it.hasNext() && batch.size()<limit) {
            batch.add(it.next());
            it.remove();
        }
        return batch;
    }

    synchronized void retry(Join j) {
        if (j.retries()+1>=MAX_RETRIES) { unconfirmed++; return; }
        if (joins.size()==LIMIT) { evicted++; return; }
        joins.putIfAbsent(j.id(),j.retry());
    }

    synchronized String clear() {
        String result="pending_finalize="+attempts.size()+" pending_join="+joins.size()+" expired="+expired
                +" evicted="+evicted+" unconfirmed="+unconfirmed;
        attempts.clear();
        joins.clear();
        return result;
    }

    private void prune(long now) {
        var iter=attempts.entrySet().iterator();
        while (iter.hasNext()) {
            var entry=iter.next();
            if (now-entry.getValue().started<ATTEMPT_TTL_NANOS) break;
            iter.remove();
            expired++;
        }
    }
}
