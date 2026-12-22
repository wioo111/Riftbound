import unittest

from scout_landforms import AIR, AMETHYST, CALCITE, CLUSTER, LAMP, TUFF, WATER, classify


def fixture(profile, y=-30):
    b = {}
    for x in (7,8):
        for dy in (1,2):
            b[x,y+dy,11] = "minecraft:cave_air"
    for x in (3,12):
        for z in (3,6,9):
            height = 2 if profile == "fan" and ((z == 6) == (x == 3)) else 1
            for dy in range(1,height+1):
                b[x,y+dy,z] = AMETHYST
            b[x,y+height+1,z] = CLUSTER
    for z in (4,9):
        if profile in ("legacy","historic_lake"):
            b[8,y+4,z] = LAMP
        else:
            x = 2 if profile == "vault" or z == 4 else 13
            for dy, block in enumerate((CALCITE,CALCITE,LAMP,TUFF)):
                b[x,y+dy,z] = block
    if profile == "historic_lake":
        for x in range(5,11):
            for z in range(4,9):
                if (x,z)!=(8,8):
                    b[x,y-1,z] = WATER
    return b


class LandformSignatures(unittest.TestCase):
    def test_all_intended_legacy_and_current_signatures(self):
        for profile, expected in [
            ("legacy",("crystal_cavern","legacy")),
            ("historic_lake",("underground_lake","legacy")),
            ("vault",("crystal_cavern","vault")),
            ("fan",("crystal_cavern","fan")),
        ]:
            with self.subTest(profile=profile):
                b=fixture(profile)
                self.assertEqual(classify(lambda *p:b.get(p),-30),expected)

    def test_broken_entrance_is_not_a_candidate(self):
        for profile in ("legacy","historic_lake","vault","fan"):
            b=fixture(profile)
            del b[7,-29,11]
            self.assertIsNone(classify(lambda *p:b.get(p),-30))

    def test_missing_sidewall_mount_is_not_a_candidate(self):
        for profile in ("vault","fan"):
            b=fixture(profile)
            del b[2,-27,4]
            self.assertIsNone(classify(lambda *p:b.get(p),-30))

    def test_fixture_with_one_changed_cluster_is_not_a_candidate(self):
        for profile in ("legacy","vault","fan"):
            b=fixture(profile)
            del b[3,-28,3]
            self.assertIsNone(classify(lambda *p:b.get(p),-30))


if __name__ == "__main__":
    unittest.main()
