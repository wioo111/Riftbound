"""Release-independent identity for a real, isolated combat session."""
from hashlib import file_digest
import json
from pathlib import Path
import re

DRIVER_FILES = ("combat_matrix.py", "combat_journal.py", "probe_control.py", "combat_identity.py", "combat_terminal.py")
SHA = re.compile(r"[0-9a-f]{64}\Z")
LAUNCH_MARK = "RIFTBOUND_QA_LAUNCH id="
FORGE_MARK = "Forge mod loading, version 47.3.0, for MC 1.20.1"

def sha(path):
    with path.open("rb") as stream:
        return file_digest(stream, "sha256").hexdigest()

def drivers(path):
    return {name: sha(path / name) for name in DRIVER_FILES}

def launch_receipt(log):
    return log.with_suffix(".launch.json")

def load_identity(receipt, log_start, log_name, seed, mods, scripts):
    if not receipt.is_file():
        raise ValueError("Missing pinned launch receipt; use the isolated benchmark launcher")
    data = json.loads(receipt.read_text("utf-8"))
    if data.get("schema") != 1 or data.get("seed") != seed or data.get("log") != log_name:
        raise ValueError("Launch receipt does not identify this seed and session log")
    if not isinstance(data.get("pid"), int) or data["pid"] <= 0:
        raise ValueError("Launch receipt has no started client process")
    run = data.get("run_id", "")
    if not re.fullmatch(r"[0-9a-f]{32}", run) or f"{LAUNCH_MARK}{run}" not in log_start:
        raise ValueError("Launch receipt and raw client header do not match")
    if FORGE_MARK not in log_start:
        raise ValueError("Client log does not confirm the configured Forge / MC runtime")
    runtime = data.get("runtime", {})
    if set(runtime) != {"mc", "forge", "java_version", "java_sha256", "java_modules_sha256",
                         "forge_sha256", "forge_client_sha256", "mc_runtime_sha256", "agent_sha256", "launcher_sha256"}:
        raise ValueError("Launch runtime identity is incomplete")
    if runtime["mc"] != "1.20.1" or runtime["forge"] != "47.3.0" or not runtime["java_version"].startswith("17."):
        raise ValueError("Unexpected Minecraft / Forge / Java version")
    if not all(isinstance(runtime[k], str) and SHA.fullmatch(runtime[k])
               for k in runtime if k.endswith("_sha256")):
        raise ValueError("Launch identity contains invalid artifact hashes")
    if data.get("mods") != mods or data.get("drivers") != scripts:
        raise ValueError("Installed mod or driver bytes differ from what the launcher verified")
    return dict(seed=seed, packages=mods, drivers=scripts, runtime=runtime, protocol="survival-matrix-v5")


def validate_fresh_seed(expected, actual, fresh_log):
    if actual != expected or not re.search(r"Seed: \[" + str(expected) + r"\]", fresh_log):
        raise ValueError(f"Fresh seed response {actual} did not validate expected {expected}.")
