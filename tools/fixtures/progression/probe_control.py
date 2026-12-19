"""Reusable host driver for the repository's opt-in ProgressionProbe."""
import re
from pathlib import Path
from time import sleep, monotonic

class Probe:
    def __init__(self, path, log_name="probe-console.log"):
        self.path = Path(path)
        if not (self.path / "riftbound-progression-test").is_file():
            raise ValueError(f"Not an opt-in QA instance: {path}")
        self.log = self.path / log_name
        if self.log.resolve().parent != self.path.resolve():
            raise ValueError("Probe log must be inside the isolated instance")

    @staticmethod
    def pause(seconds):
        sleep(seconds)

    def _text(self):
        if not self.log.exists():
            return ""
        data = self.log.read_bytes()
        encoding = "utf-16" if data.startswith(b"\xff\xfe") else "utf-8"
        return data.decode(encoding, errors="replace")

    def _wait(self, predicate, seconds):
        deadline = monotonic() + seconds
        while monotonic() < deadline:
            if (answer := predicate()) is not None and answer is not False:
                return answer
            sleep(.08)
        raise TimeoutError(self.log)

    def wait_for_pattern(self, pattern, seconds):
        return self._wait(lambda: re.search(pattern, self._text()), seconds)

    def wait_for_login(self):
        self.wait_for_pattern(r"Dev(?:\[[^\r\n]+?\])? logged in with entity id", 190)

    def input(self, *lines):
        pending = self.path / "progression.input"
        self._wait(lambda: not pending.exists(), 15)
        stage = pending.with_suffix(".pending")
        stage.write_text("\n".join(lines) + "\n", encoding="ascii")
        stage.replace(pending)
        self._wait(lambda: not pending.exists(), 15)

    def command(self, *commands):
        self.input(*("cmd " + cmd for cmd in commands))
        sleep(.35)

    def result(self, command):
        pattern = re.compile(r"PROGRESSION_PROBE command=(-?\d+) " + re.escape(command) + r"\s*$", re.M)
        old = len(pattern.findall(self._text()))
        self.command(command)
        def value():
            hits = pattern.findall(self._text())
            return int(hits[-1]) if len(hits) > old else None
        return self._wait(value, 10)

    def expect(self, command, expected):
        actual = self.result(command)
        if actual != expected:
            raise AssertionError(f"{command}: expected {expected}, got {actual}")

    def eventually(self, command, expected, seconds=10):
        deadline = monotonic() + seconds
        while monotonic() < deadline:
            if self.result(command) == expected:
                return
            sleep(.25)
        raise AssertionError(f"{command}: did not reach {expected}")
