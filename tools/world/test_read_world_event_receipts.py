"""Exact typed gzip NBT fixtures for the world-event lifecycle reader."""
import gzip
import io
import unittest

import nbtlib as nbt

from read_world_event_receipts import decode, verify


class Receipts(unittest.TestCase):
    def frames(self, kind):
        delay, duration = {3: (60, 400), 4: (200, 1400), 5: (60, 400), 6: (60, 400)}[kind]
        warning = dict(Owner=nbt.IntArray([1, -2, 3, -4]),
                       WorldEventKind=nbt.Int(kind), WorldEventDayTime=nbt.Long(13500),
                       Due=nbt.Long(1000+delay), Expires=nbt.Long(1000+delay+duration),
                       Next=nbt.Long(0))
        if kind != 4:
            warning["Site"] = nbt.Long(-987654321)
        if kind == 5:
            warning["TideChest"] = nbt.Long(0)  # zero is a valid packed position
        active = dict(warning, Due=nbt.Long(0))
        terminal = dict(Due=nbt.Long(0), Expires=nbt.Long(0), Next=nbt.Long(48000+1201+delay))
        return [warning, active, terminal], [1000, 1000+delay, 1202+delay]

    def encode(self, row):
        raw = io.BytesIO()
        nbt.File({"data": nbt.Compound(row)}).write(raw)
        return gzip.compress(raw.getvalue(), mtime=0)

    def receipt(self, frames, ticks):
        return verify(*(decode(self.encode(row), tick) for row, tick in zip(frames, ticks)))

    def test_actual_kind_shapes(self):
        for kind, label in ((3, "tide"), (4, "blood"), (5, "trench_tide"), (6, "vanilla_tide")):
            with self.subTest(kind=kind):
                self.assertEqual(self.receipt(*self.frames(kind)), label)

    def test_wrong_phase_timing(self):
        frames, ticks = self.frames(5)
        ticks[1] -= 1
        with self.assertRaises(AssertionError):
            self.receipt(frames, ticks)

    def test_mixed_kinds_and_chest_presence(self):
        for phase, key, bad in (
            (1, "WorldEventKind", nbt.Int(6)),
            (0, "TideChest", None),
            (1, "TideChest", nbt.Long(1)),
            (2, "TideChest", nbt.Long(0)),
        ):
            with self.subTest(phase=phase, key=key):
                frames, ticks = self.frames(5)
                if bad is None:
                    del frames[phase][key]
                else:
                    frames[phase][key] = bad
                with self.assertRaises(AssertionError):
                    self.receipt(frames, ticks)
        frames, ticks = self.frames(6)
        for row in frames[:2]:
            row["TideChest"] = nbt.Long(0)
        with self.assertRaises(AssertionError):
            self.receipt(frames, ticks)

    def test_wrong_tag_types_and_corruption(self):
        for key, value in (
            ("Owner", nbt.List[nbt.Int]([1, -2, 3, -4])),
            ("WorldEventKind", nbt.String("5")),
            ("Site", nbt.Int(0)),
            ("TideChest", nbt.Int(0)),
            ("Due", nbt.Double(1060)),
        ):
            with self.subTest(key=key):
                frames, ticks = self.frames(5)
                frames[0][key] = value
                with self.assertRaisesRegex(ValueError, key):
                    self.receipt(frames, ticks)
        with self.assertRaises(gzip.BadGzipFile):
            decode(b'NOT NBT', 0)


if __name__ == "__main__":
    unittest.main()
