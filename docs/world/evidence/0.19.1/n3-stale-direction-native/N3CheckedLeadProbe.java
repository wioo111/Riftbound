package dev.riftstrata.world.wayfinding;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.BlockPos;
public final class N3CheckedLeadProbe {
    static int n;
    static Wayfinding.Result point(Wayfinding.Status status, int x, String evidence){
        return new Wayfinding.Result(status, null, new BlockPos(x,20,40),evidence);
    }
    static Wayfinding.Result none(String evidence){
        return new Wayfinding.Result(Wayfinding.Status.UNAVAILABLE,null,null,evidence);
    }
    static void ok(boolean v,String s){if(!v)throw new AssertionError(s);System.out.println("N3_STALE_PASS "+s);n++;}
    record Run(Wayfinding.Result result,int requests,List<BlockPos> checks){}
    static Run check(List<Wayfinding.Result> desired, Set<BlockPos> closed){
        var it=desired.iterator();int[] calls={0};var checks=new ArrayList<BlockPos>();
        var result=SummonSensing.checkedLead(()->{calls[0]++;return it.next();},
            pos->{checks.add(pos);return closed.contains(pos);});
        return new Run(result,calls[0],List.copyOf(checks));
    }
    public static void main(String[] ignored) {
        var e1=point(Wayfinding.Status.ENTRANCE,32,"verified_corruption");
        var e2=point(Wayfinding.Status.ENTRANCE,44,"verified_corruption");
        var area=point(Wayfinding.Status.AREA,65,"placement_candidate");
        var pending=none("pending");var unavailable=none("no_evidence_in_range");
        var a=check(List.of(e1),Set.of());
        ok(a.result()==e1&&a.requests()==1&&a.checks().equals(List.of(e1.position())),"normal_exact_points_same_entrance_one_loaded_check");
        var b=check(List.of(area),Set.of());
        ok(b.result()==area&&b.requests()==1&&b.checks().isEmpty(),"existing_area_is_untouched_and_cannot_oversell");
        var b0=check(List.of(pending),Set.of());
        ok(b0.result()==pending&&b0.requests()==1&&b0.checks().isEmpty(),"ordinary_pending_is_untouched");
        var c=check(List.of(e1,e2),Set.of(e1.position()));
        ok(c.result()==e2&&c.requests()==2&&c.checks().equals(List.of(e1.position(),e2.position())),"stale_replaced_by_other_locally_verified_point");
        var d=check(List.of(e1,area),Set.of(e1.position()));
        ok(d.result()==area&&d.requests()==2&&d.checks().equals(List.of(e1.position())),"stale_retired_only_area_now");
        var f=check(List.of(e1,pending),Set.of(e1.position()));
        ok(f.result()==pending&&f.requests()==2&&f.checks().equals(List.of(e1.position())),"stale_retired_existing_job_queued_once");
        var g=check(List.of(e1,unavailable),Set.of(e1.position()));
        ok(g.result()==unavailable&&g.requests()==2,"stale_no_other_evidence_uses_fallback");
        var h=check(List.of(e1,e2),Set.of(e1.position(),e2.position()));
        ok(h.result().status()==Wayfinding.Status.UNAVAILABLE&&h.result().position()==null&&h.requests()==2
             &&h.checks().size()==2,"two_stale_entries_never_get_exact_echo_or_extra_search");
        var k=check(List.of(e1,e1),Set.of(e1.position()));
        ok(k.result().status()==Wayfinding.Status.UNAVAILABLE&&k.requests()==2,"misbehaving_cached_repeat_never_gets_hint");
        System.out.println("N3_STALE_TOTAL "+n+"; actual JDK helper, no game/particles/packets");
    }
}
