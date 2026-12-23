import gzip
import io
from pathlib import Path
import subprocess
import tempfile
import unittest
import zipfile
from audit_active_namespace import audit

def jar(entries):
    b=io.BytesIO()
    with zipfile.ZipFile(b,"w",compression=zipfile.ZIP_DEFLATED) as z:
        for name,data in entries.items():z.writestr(name,data)
    return b.getvalue()

class AuditTest(unittest.TestCase):
    def test_decoded_hits_and_historical_exclusion(self):
        with tempfile.TemporaryDirectory() as d:
            p=Path(d); subprocess.run(["git","init","-q",str(p)],check=True)
            (p/"docs/archive").mkdir(parents=True)
            (p/"docs/archive/historical.txt").write_text("oldexample intentionally archived")
            (p/"test.nbt").write_bytes(gzip.compress(b"OLDEXAMPLE:path"))
            (p/"normal.txt").write_text("riftstrata")
            subprocess.run(["git","-C",str(p),"add","docs","test.nbt","normal.txt"],check=True)
            a=p/"current.jar";a.write_bytes(jar({"META-INF/inner.jar":jar({"nested.class":b"Oldexample:boss"})}))
            result=audit(p,a,"oldexample")
            self.assertFalse(result["errors"])
            self.assertEqual(result["hits"],["test.nbt!decoded","current.jar!META-INF/inner.jar!nested.class"])
            self.assertEqual(result["active_files"],2)
            self.assertEqual(result["gzip_members"],1)
            self.assertEqual(result["archive_members"],2)
    def test_current_namespace_is_not_a_retired_identity(self):
        with self.assertRaises(ValueError):audit(Path("."),Path("absent.jar"),"riftstrata")

if __name__=="__main__":unittest.main()
