"""Offline race tests for controller death/root/kill evidence."""
import unittest
from combat_terminal import disappearance_result

def event(body, thread="Server thread"):
    return f"[15:07:08] [{thread}/INFO] [minecraft/MinecraftServer]: {body}\n"

class FakeProbe:
    def __init__(self, ticks, counts, log_before="", fresh_on=None, fresh=""):
        self.ticks = iter(ticks)
        self.counts = counts
        self.log = log_before
        self.fresh_on, self.fresh = fresh_on, fresh
        self.sample = -1

    def result(self, command):
        if command.endswith("time query gametime"):
            self.sample += 1
            if self.sample == self.fresh_on:
                self.log += self.fresh
            return next(self.ticks)
        return self.counts[self.sample][int(command.endswith("bkill"))]

    def _text(self):
        return self.log

class TerminalRaceTests(unittest.TestCase):
    def test_confirmed_late_boss_death(self):
        p=FakeProbe([4377,4414,4423], [(0,0),(1,0),(1,0)], fresh_on=1,
                    fresh=event("Dev was slain by Moon Lord"))
        status, note=disappearance_result(p,"",2608,0,"Moon Lord")
        self.assertEqual(status,"player_death")
        self.assertIn("4414, 1, 0",note)

    def test_stale_other_boss_other_victim_and_chat_do_not_qualify(self):
        old=event("Dev was slain by Moon Lord")
        for wrong in (event("Dev was slain by King Slime"), event("Other was slain by Moon Lord"),
                      event("Dev was slain by Moon Lord", "Render thread")):
            p=FakeProbe([4377,4414,4423],[(0,0),(1,0),(1,0)],old,1,wrong)
            self.assertEqual(disappearance_result(p,"",2608,len(old),"Moon Lord")[0],
                             "death_unattributed")

    def test_no_result_requires_distinct_ticks_and_real_kill(self):
        for counts, answer in (
            ([(0,0)]*3,"root_absent"),
            ([(0,1)]*3,"victory"),
            ([(1,1)]*3,"mutual_or_ambiguous"),
        ):
            p=FakeProbe([4,5,6],counts)
            self.assertEqual(disappearance_result(p,"",3,0,"Moon Lord")[0],answer)
        p=FakeProbe([4]*6,[(0,0)]*6)
        self.assertEqual(disappearance_result(p,"",3,0,"Moon Lord")[0],"invalid_watchdog")

if __name__ == "__main__":
    unittest.main()
