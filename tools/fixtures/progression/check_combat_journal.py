"""Offline assertions for durably resuming the actual combat driver; no game run."""
import csv
import tempfile
from pathlib import Path
import unittest
from combat_journal import INSTANCE_LOCK, Journal, exclusive, write_json
from combat_identity import FORGE_MARK, LAUNCH_MARK, load_identity, validate_fresh_seed

class ResumeTests(unittest.TestCase):
    def test_resume_stop_invalid_and_duplicate(self):
        work = Path(__file__).resolve().parents[3]/".local"
        work.mkdir(exist_ok=True)
        with tempfile.TemporaryDirectory(dir=work) as folder:
            root = Path(folder)
            (root/"old.log").write_text("raw source", encoding="utf-8")
            field = ("seed","boss","kit","status","attempt","log_file","note","log_end_bytes")
            csv_path = root/"real.csv"
            j = Journal(csv_path, field)
            j.bind(dict(seed=12001, packages={"mod.jar":"checked"}))
            with exclusive(j.root/"driver.lock"):
                row = dict(seed=12001, boss="king_slime", kit="iron", log_file="old.log")
                key = j.key(row)
                j.start(row)   # Durable running marker; simulate physical interruption.
                self.assertEqual(j.progress([key])["remaining"], 1)
                j.recover("host_offline_confirmed")
                self.assertFalse(j.valid())
                row["status"] = "invalid_fixture"
                begun = j.start(row)
                row["status"] = "invalid_fixture"
                j.finish(begun, row)
                begun = j.start(row)
                row["status"] = "policy_timeout"
                j.finish(begun, row)
                self.assertEqual(j.valid(), {key})
                self.assertEqual(j.progress([key])["remaining"],0)
                row["status"] = "invalid_fixture"
                with self.assertRaises(ValueError):
                    j.finish(begun, row)
                self.assertEqual(j.valid(), {key})
                begun = j.start(row)
                row["status"] = "victory"
                with self.assertRaises(ValueError):
                    j.finish(begun, row)
                j.recover("interrupted_unknown")
            with csv_path.open(encoding="utf-8", newline="") as f:
                rows=list(csv.DictReader(f))
            self.assertEqual([r["status"] for r in rows], [
                "host_offline_confirmed", "invalid_fixture", "policy_timeout", "interrupted_unknown"])
            self.assertEqual(rows[0]["log_end_bytes"], "10")
            with self.assertRaises(ValueError):
                j.bind(dict(seed=12001, packages={"mod.jar":"different"}))

    def test_different_receipts_cannot_share_client_input(self):
        with tempfile.TemporaryDirectory(dir=Path(__file__).resolve().parents[3]/".local") as folder:
            root = Path(folder)
            pilot = Journal(root/"pilot.csv", ())
            official = Journal(root/"official.csv", ())
            self.assertNotEqual(pilot.root, official.root)
            lock = pilot.csv.parent.resolve()/INSTANCE_LOCK
            with exclusive(lock):
                with self.assertRaises(OSError):
                    with exclusive(official.csv.parent.resolve()/INSTANCE_LOCK):
                        self.fail("Second driver acquired one isolated client's input")
            with exclusive(official.csv.parent.resolve()/INSTANCE_LOCK):
                pass

    def test_driver_agent_and_session_binding(self):
        with tempfile.TemporaryDirectory(dir=Path(__file__).resolve().parents[3]/".local") as folder:
            folder = Path(folder)
            receipt = folder/"fresh.launch.json"
            scripts = {"combat_matrix.py":"driver-bytes"}
            packages = {"mod.jar":"verified-mod"}
            runtime = {key:"1"*64 for key in (
                "java_sha256","java_modules_sha256","forge_sha256","forge_client_sha256","mc_runtime_sha256",
                "agent_sha256","launcher_sha256")}
            runtime.update(mc="1.20.1", forge="47.3.0", java_version="17.0.21")
            run="a"*32
            data=dict(schema=1,pid=1234,seed=-50119,log="fresh.log",run_id=run,
                      drivers=scripts,mods=packages,runtime=runtime)
            write_json(receipt,data)
            log = f"{LAUNCH_MARK}{run}\n{FORGE_MARK}"
            identity=load_identity(receipt,log,"fresh.log",-50119,packages,scripts)
            journal=Journal(folder/"run.csv",())
            journal.bind(identity)
            with self.assertRaises(ValueError):
                load_identity(receipt,log,"fresh.log",-50119,packages,{"combat_matrix.py":"different"})
            with self.assertRaises(ValueError):
                load_identity(receipt,log,"other.log",-50119,packages,scripts)
            with self.assertRaises(ValueError):
                load_identity(receipt,FORGE_MARK,"fresh.log",-50119,packages,scripts)
            data["runtime"]["agent_sha256"]="2"*64
            write_json(receipt,data)
            with self.assertRaises(ValueError):
                journal.bind(load_identity(receipt,log,"fresh.log",-50119,packages,scripts))
            validate_fresh_seed(-50119,-50119,"[Server] Seed: [-50119]")
            with self.assertRaises(ValueError):
                validate_fresh_seed(-50119,12001,"old marker Seed: [-50119]")
            with self.assertRaises(ValueError):
                validate_fresh_seed(-50119,-50119,"old marker excluded from fresh log")

if __name__=="__main__":
    (Path(__file__).resolve().parents[3]/".local").mkdir(exist_ok=True)
    unittest.main()
