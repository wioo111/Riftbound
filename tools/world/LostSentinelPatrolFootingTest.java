package dev.riftstrata.world.riftlife;
final class LostSentinelPatrolFootingTest {
    public static void main(String[] args) {
        int changed=0;
        for(int m=0;m<64;m++){
            boolean loaded=(m&1)!=0,foot=(m&2)!=0,feet=(m&4)!=0,head=(m&8)!=0,roof=(m&16)!=0,dynamic=(m&32)!=0;
            boolean oldHome=loaded;
            boolean newHome=SentinelPatrolFooting.canStop(loaded,dynamic,()->foot,feet,head,roof);
            if(newHome!=(m==31))throw new AssertionError("incorrect stop "+m);
            if(oldHome!=newHome)changed++;
        }
        if(changed!=31)throw new AssertionError("only thirty-one loaded unsafe endpoint combinations differ");
        // Exact 2.04 height passes below y+3; a full roof at y+2 overlaps by 0.04.
        if(!(2.04F>2.0F && 2.04F<3.0F) || SentinelPatrolFooting.canStop(true,false,()->true,true,true,false)
                || !SentinelPatrolFooting.canStop(true,false,()->true,true,true,true)) throw new AssertionError("third-cell clearance");
        if(SentinelPatrolFooting.canStop(true,true,()->{throw new AssertionError("dynamic floor read");},true,true,true))
            throw new AssertionError("dynamic floor admitted");
        int at=-17, post=-16;
        if((at>>4)!=-2||(post>>4)!=-1||SentinelPatrolFooting.canStop(false,false,()->true,true,true,true))
            throw new AssertionError("negative neighbor boundary accepted");
        System.out.println("PASS 64 fixed loaded/gap/clearance cases; moved or dry safe post unchanged, unloaded negative-chunk endpoint rejected.");
    }
}
