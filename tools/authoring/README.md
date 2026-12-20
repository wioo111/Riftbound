# Warehouse #95 source-only authoring witness

The attached works module regenerates from the room geometry authored in [Riftstrata PR #95](https://github.com/wioo111/Riftstrata/pull/95), exact head `cdd3f95d86129fc22fbae5db60569737be4cf1a7926c968a41a73a8690f5d4c3`. The reference binary below describes the old unmounted draft, and must remain under `tools/authoring`. It is never copied into `src/main/resources`, registered or put into the mod JAR.

- `warehouse95_original.nbt`: exact upstream Git blob `9aa0bae8edb9833451e7a043acc08590f8371222ce6d2b4986c9e73490d8b9a7`; file SHA-256 `458257e0ea385cbe078bcb4ff28e0d5fcb4bf932adc7b89310cb54fa8e24f347`.
- `warehouse95_room.py`: original #95 room, verification and encoder (upstream Git blob `fbbdd88a0ec9e5c4e4f6c2bce7f5c5e13780598571f6f9d8e510a19a4005a23d`). Removed the former standalone command that wrote the unmounted room into production resources.

From the repo root with Python 3 and standard library only:

    python -I -B tools/generate_facility_warehouse_works.py

The default verifies exact committed `facility_warehouse_works.nbt` and `ancient/works.json`, without writes. In a disposable checkout use `--write` to recreate a missing mounted NBT and/or append the reviewed Warehouse entry to the exact three-entry works pool. Existing files must match reviewed bytes; no suspicious paths, symlinks, unrelated pool mutations, or different generation families are accepted. The four weights remain unchanged at 1. These are deterministic source-generation checks, not evidence of a new natural start or a player's repair.
