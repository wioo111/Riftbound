import unittest
from gate_analyzer import classify

def e(typ,t=10,d=''):return dict(event=typ,tick=t,details=d)
GOOD='invTime=20 nativeLastHurt=7.0 bypassCooldown=false blocking=false raw=6.0 canceled=false'
class Gate(unittest.TestCase):
    def test_two_same_tick_only_one_gate(self):
        c,x=classify([e('attempt',d=GOOD),e('attempt',d=GOOD.replace('raw=6.0','raw=8.0')),e('pre_armor',d=' amount=1.0 canceled=false'),e('post_armor',d=' amount=0.5')]);self.assertEqual(c,{'native_invulnerability_gate_conditions_observed':1,'positive_postarmor_event_with_separate_actual_hp_measurement':1})
    def test_cancel_not_gate(self):
        c,_=classify([e('attempt',d=GOOD.replace('canceled=false','canceled=true'))]);self.assertEqual(c,{'explicit_cancel':1})
    def test_shield_separate(self):
        c,_=classify([e('attempt',d=GOOD.replace('blocking=false','blocking=true')),e('shield_native',d=' amount=6.0 canceled=false')]);self.assertEqual(c,{'native_shield_no_positive_postarmor':1,'explicit_native_shield_events':1})
    def test_source_no_cooldown_bypass(self):
        c,_=classify([e('attempt',d=GOOD.replace('bypassCooldown=false','bypassCooldown=true'))]);self.assertEqual(c,{'unresolved_no_prearmor':1})
    def test_pre_without_post_and_foreign(self):
        c,_=classify([e('attempt',d=GOOD),e('pre_armor',d=' amount=1.0 canceled=false'),e('post_armor',t=12,d=' amount=1.0')]);self.assertEqual(c,{'prearmor_present_no_final_event':1,'unpaired_native_follower':1})
if __name__=='__main__':unittest.main()
