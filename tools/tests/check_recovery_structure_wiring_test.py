#!/usr/bin/env python3
"""Portable negative controls for final adaptive dispatch guard."""
from pathlib import Path
import json,shutil,tempfile,unittest,sys
R=Path(__file__).resolve().parents[2];sys.path.insert(0,str(R/'tools'))
from check_recovery_structure_wiring import validate,MANIFEST
class Wiring(unittest.TestCase):
    def test_current_and_legacy_transaction(self):
        self.assertEqual(validate(R,False,True)['rewired'],[])
        m=json.loads(MANIFEST.read_text())
        with tempfile.TemporaryDirectory(prefix='adaptive-dispatch-test-') as t:
            root=Path(t);data=root/'src/main/resources/data/riftstrata';data.parent.mkdir(parents=True)
            shutil.copytree(R/'src/main/resources/data/riftstrata',data)
            for n,s in m['legacy'].items():(data/'worldgen/structure'/f'{n}.json').write_text(json.dumps(s))
            with self.assertRaises(ValueError):validate(root)
            # Fail before ANY write if a foreign native pool changed.
            pool=data/'worldgen/template_pool/ancient/city.json';original=pool.read_bytes();a=json.loads(original);a['elements'][0]['weight']+=1;pool.write_text(json.dumps(a))
            before={n:(data/'worldgen/structure'/f'{n}.json').read_bytes()for n in m['legacy']}
            with self.assertRaises(ValueError):validate(root,True)
            for n,v in before.items():self.assertEqual((data/'worldgen/structure'/f'{n}.json').read_bytes(),v)
            pool.write_bytes(original)
            self.assertEqual(len(validate(root,True,True)['rewired']),5)
            self.assertEqual(validate(root,True,True)['rewired'],[])
            # Arbitrary unrelated field in a known path is not an approved rollback.
            p=data/'worldgen/structure/corruption_rift.json';a=json.loads(p.read_text());a['spawn_overrides']={'monster':{'bounding_box':'full','spawns':[]}};p.write_text(json.dumps(a));before=p.read_bytes()
            with self.assertRaises(ValueError):validate(root,True)
            self.assertEqual(p.read_bytes(),before)
if __name__=='__main__':unittest.main()
