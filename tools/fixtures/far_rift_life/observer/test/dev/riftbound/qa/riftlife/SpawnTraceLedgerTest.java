package dev.riftbound.qa.riftlife;

import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import static dev.riftbound.qa.riftlife.SpawnTraceLedger.*;

final class SpawnTraceLedgerTest {
    private static final String SHELL="riftbound:rock_shell", DEER="riftbound:star_deer";
    private static UUID uuid(long n) { return new UUID(0,n); }
    private static void equal(Object x,Object y) { if (!x.equals(y)) throw new AssertionError(x+" != "+y); }
    public static void main(String[] args) throws Exception {
        var old=new SpawnTraceLedger();
        var actor=new Object();
        for (String e:new String[]{"NATURAL","CHUNK_GENERATION","COMMAND","SPAWN_EGG"}) {
            boolean disk=e.equals("CHUNK_GENERATION");
            old.finalized(uuid(1),SHELL,e,disk?new Object():actor,0);
            old.joining(uuid(1),SHELL,disk,actor,1);
            Join j=old.drain(1,2).get(0);
            equal(j.attribution(),e.equals("SPAWN_EGG")?"OTHER_FINALIZE":e);
            equal(j.type(),e);
            equal(j.id(),uuid(1));
            equal(j.identity(),actor);
            equal(j.fromDisk(),disk);
        }
        old.finalized(uuid(2),SHELL,"NATURAL",actor,25);
        old.joining(uuid(7),SHELL,false,actor,26);
        equal(old.drain(1,27).get(0).attribution(),"UNATTRIBUTED");
        old.joining(uuid(2),DEER,false,actor,27);
        equal(old.drain(1,27).get(0).attribution(),"UNATTRIBUTED");
        old.finalized(uuid(3),SHELL,"NATURAL",actor,30);
        old.joining(uuid(3),SHELL,false,actor,30+ATTEMPT_TTL_NANOS);
        equal(old.drain(1,30+ATTEMPT_TTL_NANOS).get(0).attribution(),"UNATTRIBUTED");
        old.finalized(uuid(4),SHELL,"COMMAND",actor,31);
        old.clear();
        var fresh=new SpawnTraceLedger(); // Recreated state for a new process or level.
        fresh.joining(uuid(4),SHELL,true,new Object(),0);
        equal(fresh.drain(1,0).get(0).attribution(),"DISK_RELOAD");

        fresh.finalized(uuid(4),SHELL,"NATURAL",actor,2);
        fresh.joining(uuid(4),SHELL,false,new Object(),3);
        equal(fresh.drain(1,3).get(0).attribution(),"UNATTRIBUTED"); // same UUID alone is insufficient

        var falseJoin=new SpawnTraceLedger();
        falseJoin.joining(uuid(5),DEER,false,actor,0);
        for (int i=0;i<MAX_RETRIES;i++) falseJoin.retry(falseJoin.drain(1,i).get(0));
        equal(falseJoin.drain(1,20).size(),0);
        if (!falseJoin.clear().contains("unconfirmed=1")) throw new AssertionError("bounded verification not counted");

        var many=new SpawnTraceLedger();
        var begin=new CountDownLatch(1);
        Thread finalizeThread=new Thread(()->{
            try {begin.await();}catch(InterruptedException e){throw new RuntimeException(e);}
            for (int i=0;i<300;i++) many.finalized(uuid(i),DEER,"CHUNK_GENERATION",new Object(),0);
        });
        finalizeThread.start();
        begin.countDown();
        finalizeThread.join();
        for (int i=0;i<300;i++) many.joining(uuid(i),DEER,true,actor,1);
        var batch=many.drain(500,1);
        equal(batch.size(),LIMIT);
        equal(batch.get(0).id(),uuid(108));
        if (!batch.stream().allMatch(j->j.attribution().equals("CHUNK_GENERATION"))) throw new AssertionError("bounded window correlations");
        if (!many.clear().contains("evicted=216")) throw new AssertionError("evictions");
        System.out.println("SpawnTraceLedger: NATURAL/CHUNK_GENERATION/COMMAND/OTHER, tagless unknown, identity, expiration, fresh disk reload, failed insertion retry budget and 192-slot overflow PASS.");
    }
}
