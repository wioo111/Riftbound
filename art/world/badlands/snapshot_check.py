"""Read-only validation of the exact hand-off (Python 3.11+). No game or network."""
import hashlib
from pathlib import Path

ROOT = Path(__file__).resolve().parent


def check():
    records = {}
    for line in (ROOT / 'SNAPSHOT.sha256').read_text(encoding='utf-8').splitlines():
        wanted, name = line.split('  ', 1)
        path = (ROOT / name).resolve()
        if name in records or not path.is_relative_to(ROOT) or not path.is_file():
            raise ValueError(f'Invalid, missing or duplicate path {name!r}')
        with path.open('rb') as f:
            if hashlib.file_digest(f, 'sha256').hexdigest() != wanted:
                raise ValueError(f'Different content in {name}')
        records[name] = path.stat().st_size
    if len(records) != 961 or sum(records.values()) != 223332190:
        raise ValueError('Incomplete frozen reference')
    print('Verified 961 files, 223332190 bytes. Snapshot integrity only.')


if __name__ == '__main__':
    check()
