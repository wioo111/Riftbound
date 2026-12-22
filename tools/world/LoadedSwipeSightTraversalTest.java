package dev.riftstrata;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;

final class LoadedSwipeSightTraversalTest {
    static Set<String> crossed(double start,double end){
        var got=new HashSet<String>();
        BlockGetter.traverseBlocks(new Vec3(start,1.45,start),new Vec3(end,1.12,end),got,
            (s,p)->{s.add(LoadedSwipeSight.chunk(p.getX())+","+LoadedSwipeSight.chunk(p.getZ()));return null;},s->null);
        return got;
    }
    public static void main(String[] a) {
        var pos=crossed(15.25,16.75);
        if(!pos.containsAll(Set.of("0,0","1,1"))||pos.size()!=3)throw new AssertionError(pos);
        if(Set.of("0,0","1,1").containsAll(pos))throw new AssertionError("missed diagonal side chunk");
        var neg=crossed(-16.75,-15.25);
        if(!neg.containsAll(Set.of("-2,-2","-1,-1"))||neg.size()!=3)throw new AssertionError(neg);
        if(Set.of("-2,-2","-1,-1").containsAll(neg))throw new AssertionError("missed negative diagonal side chunk");
        if(LoadedSwipeSight.chunk(-16)!=-1||LoadedSwipeSight.chunk(-17)!=-2||LoadedSwipeSight.chunk(-1)!=-1)throw new AssertionError();
        var endpoint=crossed(-16,-14.1);
        if(!endpoint.contains("-2,-2")||!endpoint.contains("-1,-1"))throw new AssertionError(endpoint);
        int soundCases=0;
        for (float absorbed : new float[]{2, 0, -2, Float.NaN, Float.POSITIVE_INFINITY})
            for (boolean canceled : new boolean[]{false,true})
                for (boolean swipe : new boolean[]{false,true}) {
                    boolean expected=absorbed==2 && !canceled && swipe;
                    if (DeerSwipeFeedback.audible(canceled,absorbed,swipe)!=expected)
                        throw new AssertionError("incorrect sound");
                    soundCases++;
                }
        System.out.println("PASS native BlockGetter DDA edge cases and "+soundCases+" shield sound predicate cases.");
    }
}
