import java.lang.instrument.Instrumentation;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;

public final class ProgressionProbe {
    private static final Path INPUT = Path.of("progression.input");
    private static Class<?> minecraft, playerType;
    private static long poll;

    public static void premain(String options, Instrumentation instrumentation) {
        if (!Files.isRegularFile(Path.of("riftbound-progression-test"))) return;
        Thread watcher = new Thread(() -> {
            try {
                Class<?> integrated = null;
                while (integrated == null || minecraft == null) {
                    Thread.sleep(400);
                    for (var type : instrumentation.getAllLoadedClasses()) {
                        if (type.getName().equals("net.minecraft.client.Minecraft")) minecraft = type;
                        if (type.getName().equals("net.minecraft.client.server.IntegratedServer")) integrated = type;
                    }
                }
                ClassLoader loader = integrated.getClassLoader();
                playerType = loader.loadClass("net.minecraft.world.entity.player.Player");
                var eventClass = loader.loadClass("net.minecraftforge.event.TickEvent$RenderTickEvent");
                var priority = loader.loadClass("net.minecraftforge.eventbus.api.EventPriority");
                Object bus = loader.loadClass("net.minecraftforge.common.MinecraftForge").getField("EVENT_BUS").get(null);
                loader.loadClass("net.minecraftforge.eventbus.api.IEventBus")
                    .getMethod("addListener", priority, boolean.class, Class.class, Consumer.class)
                    .invoke(bus, priority.getField("LOWEST").get(null), false, eventClass, (Consumer<Object>) ProgressionProbe::frame);
                System.out.println("PROGRESSION_PROBE ready");
            } catch (Throwable error) {
                error.printStackTrace();
            }
        }, "Progression fixture");
        watcher.setDaemon(true);
        watcher.start();
    }

    private static void frame(Object event) {
        try {
            if (!event.getClass().getField("phase").get(event).toString().equals("END")) return;
            if (System.nanoTime() < poll) return;
            poll = System.nanoTime() + 50_000_000;
            if (!Files.exists(INPUT)) return;
            Object client = minecraft.getMethod("m_91087_").invoke(null);
            Object server = minecraft.getMethod("m_91092_").invoke(client);
            if (server == null) return;
            var lines = Files.readAllLines(INPUT);
            Files.delete(INPUT);
            for (String line : lines) {
                if (line.startsWith("cmd ") || line.startsWith("measure ")) {
                    ((java.util.concurrent.Executor) server).execute(() -> serverTask(server, line));
                } else if (line.equals("use")) {
                    Method use = minecraft.getDeclaredMethod("m_91277_");
                    use.setAccessible(true);
                    use.invoke(client);
                } else if (line.equals("respawn")) {
                    Object player = minecraft.getField("f_91074_").get(client);
                    player.getClass().getMethod("m_7583_").invoke(player);
                    var screen = minecraft.getField("f_91080_");
                    screen.set(client, null);
                } else if (line.equals("quit")) {
                    minecraft.getMethod("m_91395_").invoke(client);
                }
            }
        } catch (Throwable error) {
            error.printStackTrace();
        }
    }

    private static Object call(Object target, String method) throws Exception {
        return target.getClass().getMethod(method).invoke(target);
    }

    private static void serverTask(Object server, String input) {
        try {
            if (input.startsWith("cmd ")) {
                Object source = call(server, "m_129893_");
                Object commands = call(server, "m_129892_");
                Object result = commands.getClass().getMethod("m_230957_", source.getClass(), String.class)
                    .invoke(commands, source, input.substring(4));
                System.out.println("PROGRESSION_PROBE command=" + result + " " + input.substring(4));
                return;
            }
            var players = (List<?>) call(call(server, "m_6846_"), "m_11314_");
            if (players.isEmpty()) throw new IllegalStateException("No test player");
            var player = players.get(0);
            var progression = playerType.getClassLoader().loadClass("dev.riftbound.progression.PlayerProgression");
            System.out.printf(java.util.Locale.ROOT, "PROGRESSION_PROBE %s life=%s maxHp=%s hp=%s manaCrystals=%s mana=%.3f maxMana=%s dimension=%s%n",
                input.substring(8), progression.getMethod("getLifeCrystalCount", playerType).invoke(null, player),
                call(player, "m_21233_"), call(player, "m_21223_"),
                progression.getMethod("getManaCrystalCount", playerType).invoke(null, player),
                ((Number) progression.getMethod("getMana", playerType).invoke(null, player)).doubleValue(),
                progression.getMethod("getMaxMana", playerType).invoke(null, player),
                call(call(player, "m_9236_"), "m_46472_"));
        } catch (Throwable error) {
            error.printStackTrace();
        }
    }
}
