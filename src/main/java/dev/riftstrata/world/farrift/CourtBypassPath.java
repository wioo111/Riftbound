package dev.riftstrata.world.farrift;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** An optional outward route between the eastern pad lip and the existing southern approach. */
final class CourtBypassPath {
    private CourtBypassPath() {}
    record Step(int x,int y,int z) {}
    enum Cell { FLOOR, AIR, BLOCKED }
    interface Query { Cell get(int x,int y,int z); }

    static List<Step> find(Query q) {
        // Verify access from the existing combat pad to either proposed departure.
        for(int x=7;x<=10;x++) if(!stand(q,new Step(x,1,9)))return List.of();
        // A player must actually be able to walk back toward the main entrance.
        var returnPad=new Step(8,1,12);
        if(!stand(q,returnPad)||!stand(q,new Step(8,1,11)))return List.of();
        var start=new Step(11,1,9);
        if(!stand(q,start))return List.of();

        var open=new ArrayDeque<Step>();
        Map<Step,Step> parents=new HashMap<>();
        parents.put(start,null);open.add(start);
        while(!open.isEmpty()){
            var a=open.remove();
            // A natural terrace can meet the pad one normal step higher or lower.
            if(a.x()==8&&a.z()==13&&Math.abs(a.y()-returnPad.y())<=1&&reversible(q,a,returnPad)){
                var steps=new ArrayList<Step>();
                for(Step s=a;s!=null;s=parents.get(s))steps.add(s);
                Collections.reverse(steps);return List.copyOf(steps);
            }
            for(int d=0;d<4;d++){
                int x=a.x()+(d==0?1:d==1?-1:0);
                int z=a.z()+(d==2?1:d==3?-1:0);
                if(!allowed(x,z))continue;
                for(int dy=0;dy<3;dy++){
                    int y=a.y()+(dy==0?0:dy==1?-1:1);
                    if(y<0||y>3)continue;
                    var b=new Step(x,y,z);
                    if(parents.containsKey(b)||!stand(q,b)||!reversible(q,a,b))continue;
                    parents.put(b,a);open.add(b);
                }
            }
        }
        return List.of();
    }

    private static boolean allowed(int x,int z) {
        // Do not just walk across the arena. This loop goes outside the east lip,
        // swings around the southeast wall and rejoins beyond the old south lip.
        return (x==11&&z==9) || (x>=12&&x<=15&&z>=9&&z<=16)
            || (x>=8&&x<=11&&z>=14&&z<=16) || (x==8&&z==13);
    }

    private static boolean stand(Query q,Step s){
        return q.get(s.x(),s.y()-1,s.z())==Cell.FLOOR
            &&q.get(s.x(),s.y(),s.z())==Cell.AIR && q.get(s.x(),s.y()+1,s.z())==Cell.AIR;
    }

    private static boolean reversible(Query q,Step a,Step b){
        if(a.y()==b.y())return true;
        var low=a.y()<b.y()?a:b;
        return q.get(low.x(),low.y()+2,low.z())==Cell.AIR;
    }
}
