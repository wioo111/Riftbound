# 0.13 local-biome short generation comparison

This is a scoped paired measurement, not a general performance benchmark.
It compares the established 0.12 standalone production JAR
550f3859f6db4a38d826381342d8c3fe06a012dbcdf1e730588dd984aeb3de8f
against candidate 33c808ddf5206f1c5aa8f2f6a801915b8543e3a4d1c1d22cfb7f8adf7fec6c7e.
Both use Forge 47.3.0 and the same GeckoLib 4.8.6 in isolated normal seed
12001 worlds. The existing standalone 0.12 jar is used here to match
the dependency layout, not to repeat the public single-file migration.

Each server ran in a separate process and the processes ran sequentially
(0.12 then candidate). Both completed the same three discarded 3×3 chunk
warmups at (-3072,-3072), (3072,-3072), and (-3072,3072). Scored timing
starts at the console force-load command and stops at the first actual
loaded response for all nine chunks (250 ms polling). Startup, saving,
unloading and client rendering are outside the clock. QA used bounded
temporary chunk tickets; production code does not install these tickets.

| Window center, block X/Z | 0.12 | Candidate | Paired change |
|---|---:|---:|---:|
| -224,272 | 3.059 s | 3.234 s | +0.175 s |
| -512,48 | 3.942 s | 3.907 s | -0.035 s |
| 4096,4096 | 3.835 s | 4.146 s | +0.311 s |

Median of paired differences: +0.175 s. Each process exited normally and
saved all dimensions. Reopening the Anvil regions independently confirmed
that each version saved 27/27 measured and 27/27 warmup chunks as FULL.

The median difference is smaller than one polling interval. This single
ordered pair of processes cannot isolate OS file-cache or other host load,
or support claims about whole-world slowdowns, steady-state ticks, or
FPS. Warmups reduce, but do not eliminate, JIT drift. If greater
precision matters, reverse the run order across fresh pairs and collect
server-side generation/tick timings rather than polling readiness.
