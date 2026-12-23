Riftstrata #67 living waystation: require actual vanilla redstone lamp LIT when railway repair confirms.
A = previous production class + QA observation, fresh native Forge world seed 12001.
B = single production class replacement + identical observation, private copy of independent, naturally generated and unrepaired seed12001 world.
Natural anchor: (0,88,3056) NONE, living railway, two actual FULL chunks. Rail (11,90,3063), repair torch (11,90,3062), lamp (11,91,3062).
The production event sees actual Forge entity placements by a synthetic original survival ServerPlayer through vanilla useItemOn. No human UI, no account, no pretend successful world generation.
During a private controlled fault, darken only the repair lamp after actual torch placement while the rail remains powered, before the original deferred confirmation. Old A emits one false chime; patched B emits zero. This is a deliberately injected dark-power state, not evidence that dark lamps are common in natural stations.
After genuine removal/replacement of both missing parts, A/B each give one chime; torch-only and the no-actual-placement repeat do not confirm. No added durable mark prevents legitimate future repair.
Both runs explicitly stop the server and cold-read original anchors, rails, lamp, torch and no leftover force-loads. Earlier r1 is an invalid toolchain bootstrap attempt, not a gameplay arm. No release JAR attached to this evidence.
