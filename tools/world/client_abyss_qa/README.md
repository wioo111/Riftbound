# Abyss survival route client fixture

QA-only. Never attach this agent to a personal world, production process, multiplayer server, or normal account. Coordinate one Forge client at a time. Work in a disposable repo-local `.local/` tree with a fresh world per run. There is one test-only initialization teleport; later movement uses native Minecraft movement keys. The controller knows coordinates. This does not certify unguided play.

Prerequisites: Minecraft 1.20.1, Forge 47.3.0 installed with its normal libraries and assets, Java 17, GeckoLib Forge 4.8.6, Python 3.11+, and optionally Windows ffmpeg.exe for --capture. The fixture args.txt must contain the toolchain's JVM prefix through the Forge BootstrapLauncher line; the launcher reads only that prefix, checks the library paths, and constructs fresh offline QA login arguments. Use your own disposable source world generated with the same candidate (see ../probe_abyss_v013.py --help), normal difficulty and seed 12001, and the corresponding receipt.json. Never copy profile, login, or personal world data.

From the repository root (PowerShell):

    New-Item -ItemType Directory -Force .local/abyss-qa/classes
    javac --release 17 -d .local/abyss-qa/classes tools/world/client_abyss_qa/ProgressionProbe.java tools/world/client_abyss_qa/ProgressionRecording.java
    jar cfm .local/abyss-qa/input-probe.jar tools/world/client_abyss_qa/manifest.mf -C .local/abyss-qa/classes .

Use actual locally installed Forge fixture, Java, assets, and GeckoLib paths in the following launcher command. These are shell variables which must be set by the operator. The last positional argument is the verified candidate Riftstrata JAR. Run the launcher in one terminal and the driver in another.

    python -B tools/world/client_abyss_qa/launch_abyss.py --forge-fixture $ForgeFixture --assets $Assets --java $Java --geckolib $Gecko --instance .local/abyss-qa/client --world-source $DisposableWorld --agent .local/abyss-qa/input-probe.jar $Candidate --launch
    python -u -B tools/world/client_abyss_qa/drive_abyss_survival.py --world $DisposableWorld --anchor $NaturalReceipt --client .local/abyss-qa/client --capture

The launcher uses an empty test player and copies the world without login/player files. Keep probe-console.log and survival-receipt.json. The driver stops and closes the client at validation end or if the safety threshold is reached. Run without --capture when no ffmpeg.exe is available. All reported movement and loot claims must come from the native client receipt; geometric feasibility alone is insufficient. Never deploy the probe JAR with the mod.
