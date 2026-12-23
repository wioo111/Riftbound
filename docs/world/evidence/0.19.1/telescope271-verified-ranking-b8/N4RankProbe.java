package dev.riftstrata.world.wayfinding;
import java.lang.reflect.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

public final class N4RankProbe {
    static final Class<?> JOB;
    static final Constructor<?> MAKE;
    static final Method OFFER;
    static final Field BEST;
    static int passed;
    static {
        try {
            JOB=Class.forName("dev.riftstrata.world.wayfinding.Wayfinding$Job");
            MAKE=JOB.getDeclaredConstructor(Wayfinding.Key.class, BlockPos.class, WayfindingTargets.Target.class);
            OFFER=Wayfinding.class.getDeclaredMethod("offer",JOB,Wayfinding.Result.class);
            BEST=JOB.getDeclaredField("best");
            MAKE.setAccessible(true);OFFER.setAccessible(true);BEST.setAccessible(true);
        } catch (Exception e) {throw new ExceptionInInitializerError(e);}
    }
    static Object job(String kind) throws Exception {
        var key=new ResourceLocation("riftstrata",kind);
        return MAKE.newInstance(Wayfinding.Key.forOrigin(key,BlockPos.ZERO),BlockPos.ZERO,null);
    }
    static Wayfinding.Result area(Object j, String evidence, int x) throws Exception {
        // Pure ordering seam: no world/registries loaded or read in this harness.
        return new Wayfinding.Result(Wayfinding.Status.AREA,null,new BlockPos(x,85,0),evidence);
    }
    static void offer(Object j,Wayfinding.Result a)throws Exception { OFFER.invoke(null,j,a); }
    static void check(boolean ok,String label) {
        if(!ok)throw new AssertionError(label);++passed;System.out.println("N4_RANK_PASS "+label);
    }
    static boolean done(Object j,int idx)throws Exception{
        var m=Wayfinding.class.getDeclaredMethod("distantComplete",JOB,int.class);m.setAccessible(true);
        return (boolean)m.invoke(null,j,idx);
    }
    public static void main(String[] args) throws Exception {
        var ids=List.of("far_rift_palace","far_rift_village","far_rift_whale","far_rift_shipyard");
        boolean a=Arrays.asList(args).contains("baseline");
        for(String id:ids){
            var j=job(id);var near=area(j,"placement_candidate",105);var real=area(j,"generated_structure_area",200);
            offer(j,near);offer(j,real);
            check(BEST.get(j)==(a?near:real),id+(a?" baseline_reproduces_masked_actual":" confirmed_over_nearer_prediction"));
            if(a)continue;
            var reverse=job(id);offer(reverse,real);offer(reverse,near);
            check(BEST.get(reverse)==real,id+" prediction_cannot_replace_confirmed");
            var closer=area(j,"generated_structure_area",170);offer(j,closer);
            check(BEST.get(j)==closer,id+" nearest_of_two_actual_roots");
            var none=job(id);offer(none,near);
            check(!done(none,8)&&done(none,24)&&done(j,8),id+" unchanged_hard_cap_full_ring_only_for_prediction");
        }
        if(!a){
            for(String id:List.of("expansion_prison","far_rift_observatory","far_rift_relay")){
                var j=job(id);var near=area(j,"placement_candidate",105);var real=area(j,"generated_structure_area",200);
                offer(j,near);offer(j,real);
                check(BEST.get(j)==near&&done(j,8),id+" ranking_and_first_ring_stop_unchanged");
            }
        }
        System.out.println("N4_RANK_TOTAL "+passed+" JDK_ONLY_SAME_JAVA_CLASSES; no game, chunk or native runtime assertions");
    }
}
