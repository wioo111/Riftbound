"""Synthetic footprint/proxy boundary checks; does not generate a chunk or certify a real crater."""
import unittest
from read_starfall_crater_site import GUARD,HOLLOW,SCAR,eligible_snapshot,packed_at,matches_native_shape,same_old_footprint


class SavedShapeTests(unittest.TestCase):
    def setUp(self):
        self.baseline={k:("minecraft:dirt","minecraft:grass_block","minecraft:air","minecraft:air") for k in GUARD}
        self.new=self.baseline.copy()
        for k in SCAR-HOLLOW:
            self.new[k]=("minecraft:dirt","minecraft:coarse_dirt","minecraft:air","minecraft:air")
        for k in HOLLOW:
            self.new[k]=("minecraft:cobbled_deepslate","minecraft:air","minecraft:air","minecraft:air")

    def test_native_geometry_and_wrong_shape(self):
        self.assertTrue(eligible_snapshot(self.baseline))
        self.assertTrue(matches_native_shape(self.baseline,self.new))
        self.assertEqual(sum(sum(a!=b for a,b in zip(self.baseline[k],self.new[k])) for k in GUARD),18)
        for k,invalid in [((3,0),("minecraft:dirt","minecraft:coarse_dirt","minecraft:air","minecraft:air")),
                          ((1,0),self.baseline[1,0]), ((1,1),self.new[1,0])]:
            with self.subTest(k=k):
                self.assertFalse(matches_native_shape(self.baseline,self.new|{k:invalid}))

    def test_wet_or_guard_blocked_and_old_no_write(self):
        k=(3,0)
        wet=self.baseline|{k:("minecraft:dirt","minecraft:water","minecraft:air","minecraft:air")}
        shelter=self.baseline|{k:("minecraft:dirt","minecraft:grass_block","minecraft:stone","minecraft:air")}
        self.assertFalse(eligible_snapshot(wet))
        self.assertFalse(eligible_snapshot(shelter))
        self.assertTrue(same_old_footprint(self.baseline,self.baseline.copy()))
        self.assertFalse(same_old_footprint(self.baseline,self.new))
        self.assertFalse(same_old_footprint(self.baseline,self.baseline|{k:(None,)*4}))
        old={k:({"Name":"minecraft:grass_block","Properties":{"snowy":"false"}},)*4 for k in GUARD}
        self.assertFalse(same_old_footprint(old,old|{k:({"Name":"minecraft:grass_block","Properties":{"snowy":"true"}},)*4}))

    def test_vanilla_padded_height_map_packing(self):
        v=(281<<54)|(87<<45)|132
        raw=[v,404]
        self.assertEqual([packed_at(raw,9,i) for i in (0,5,6,7)],[132,87,281,404])


if __name__=="__main__":
    unittest.main()
