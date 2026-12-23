package dev.riftstrata.world.echoes;
import java.util.UUID;
class RespiteOverlapProbe {
    public static void main(String[] a){
        boolean fixed=a[0].equals("B");int k=0;
        var first=new UUID(1,17);var next=new UUID(1,18);
        var w=new RespiteWindow(); if(!w.offer(first,0,0,0,100))throw new AssertionError();
        boolean opened=w.offer(next,25,0,0,2499);
        if(opened==fixed||w.covers(12,0,0,2500)==fixed)throw new AssertionError("concrete overlap not observed");
        if(!fixed){System.out.println("RESPITE_A_REPRO old expiry2500, overlap at 12 remains active");return;}
        for(int[] t:new int[][]{{48,0,0,0},{49,0,0,1},{0,24,0,0},{0,25,0,1},{33,0,33,0},{35,0,35,1},{33,0,34,1},{7,0,47,1},{0,24,0,0},{0,25,0,1},{Integer.MAX_VALUE,0,Integer.MIN_VALUE,1}}){
           var a0=new RespiteWindow();if(!a0.offer(first,0,0,0,100)||a0.offer(next,t[0],t[1],t[2],2499)!=(t[3]==1))throw new AssertionError("edge "+java.util.Arrays.toString(t));k++;
        }
        if(w.snapshot().size()!=1||w.snapshot().get(0).expiry()!=2500||!w.offer(next,25,0,0,2500))throw new AssertionError("no renewal before deadline");
        var c=new RespiteWindow();c.restore(w.snapshot());if(c.covers(25,0,0,4900))throw new AssertionError("restart expiry");
        System.out.println("RESPITE_B_OVERLAP_PASS 11 geometry edges+3 deadline assertions");
    }
}
