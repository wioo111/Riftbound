# Immutable synthetic inputs

* Seed948123 input level.dat SHA256 06d18cfc2a3517b9c7ded0e22d43982546056e9e1758f3dbe2577797e3bc4530. The pre/post hash of the full source-file SHA256 list (excluding session.lock) agreed: c7a9a3007f4c3fb433d1f48556f8ac33231c2ea1c84fd3e9e6838b8a0ad86171. See native owner stdout. The output was a separate clone.
* Portal R1 input level.dat SHA256 646a5664884ffcc1103b6817f6e326c22f92f60773835633bb6a0ef1773e352b (preflight). The R1 driver record has no full-source post checksum, so it does not establish pre/post equality for every byte. Portal R5 prospective input is the isolated R1 output; its sealed level.dat SHA256 is 01c52c704c792b7fd3402b6f6da8eef2e616c008ede7b60751c525ac795f8d51. Do not modify that source: copy first, exclude session.lock, compare all input file hashes before and after on next execution.
* All artifacts are synthetic Forge QA. Do not attach world files or test JARs.
