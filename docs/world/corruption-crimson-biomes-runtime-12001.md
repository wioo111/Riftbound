# 0.13 underground biome pilot: seed 12001

This is the **first experimental candidate**, production Forge JAR SHA-256
`1ef0aac404cf035fa00763a0c0914a0a6af4665ae848d1b73e6c33cbe73d57be`
(local candidate `851c910`, identical source tree to its Draft PR commit).
Build, reobfuscation, history and scoped fixture exited 0. Used existing Forge
47.3.0 and GeckoLib 4.8.6 in a fresh dedicated normal world, with no /place.

| Check | Corruption | Crimson |
|---|---|---|
| Natural saved structure start, block X/Z | -224, 272 | -512, 48 |
| Actual /locate biome result, X/Y/Z | -224, 0, 272 | -512, 0, 48 |
| Actual saved target quart cells (49 FULL chunks each) | 2169 | 3387 |
| Y=0 coverage inside that fixed sample window | 137/784 (17.5%) | 223/784 (28.4%) |
| Saved X/Y/Z footprint (quart-cell bounds in blocks) | -236…-193 / -52…43 / 252…311 | -536…-469 / -48…43 / 24…91 |
| Bounded 7×7 command-to-ready pilot | 6.305 s | 7.055 s |

The Nether command did not find Corruption; the End command did not find Crimson.
Depth negative controls in the saved Overworld included forest at
(-224,48,272) and jungle just beyond the Crimson footprint at (-540,0,56).
These are server source and saved quart checks; the actual F3 client run remains pending.

Both placed features ran: compared to a separately generated, pre-0.13 QA world
of the same seed with known original versions of both structures, at 12 points
per biome we saw stone substrates replaced outside saved structure bounding boxes
and a two-block margin (e.g. blackstone at -228,-23,261 and red terracotta at
-534,-18,53). The custom quart palettes coincided with these deposits. This is a
feature-generation control, **not** a load-and-upgrade test of the public combined
0.12 release. The two readiness times are running-server observations, not compared
to a matched baseline and not client frame time/server tick time.

The old Corruption seal is physically retained at (-211,49,257), inside forest
above this seed's real Corruption pocket. The new Crimson hall's marker was
(-527,-31,33), with a clear Y=-30 standing point; both ladders and its supplies
were present. **This first candidate's hall stood in vanilla jungle.** A subsequent
source change shifts only the Crimson envelope's horizontal origin to the Jigsaw
chunk minimum; the original warm-family classification anchor, radius and height
are unchanged. Geometry predicts that (-527,-30,33) moves inside the bounded
ellipsoid, and verifies standing-Y ranges across all four rotations; only a new
production run and saved biome check can confirm the fix.

Still pending: retest the new hall palette; seeds 948123 and -50119; flat negative,
exact public 0.12 copy upgrade, client F3, actual boss interactions and reboot;
matched expansion performance. The experiment remains Draft.
