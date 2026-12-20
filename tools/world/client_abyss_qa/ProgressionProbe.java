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
    private static ProgressionRecording recording;
    private static long[] perf;
    private static long lastPerf;
    private static int perfCount;

    public static void premain(String options, Instrumentation instrumentation) {
        if (!Files.isRegularFile(Path.of("riftstrata-progression-test"))) return;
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
            if (perf != null && perfCount < perf.length) {
                long now = System.nanoTime();
                if (lastPerf != 0) perf[perfCount++] = now - lastPerf;
                lastPerf = now;
            }
            if (recording != null) {
                Object current = minecraft.getMethod("m_91087_").invoke(null);
                recording.frame(call(current, "m_91385_"));
            }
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
                } else if (line.startsWith("walk ") || line.startsWith("look ")) {
                    String[] v = line.split(" ");
                    Object player = minecraft.getField("f_91074_").get(client);
                    player.getClass().getMethod("m_146922_", float.class).invoke(player, Float.parseFloat(v[1]));
                    player.getClass().getMethod("m_146926_", float.class).invoke(player, Float.parseFloat(v[2]));
                    Object opts = minecraft.getField("f_91066_").get(client);
                    Object up = opts.getClass().getField("f_92085_").get(opts);
                    up.getClass().getMethod("m_7249_", boolean.class).invoke(up, line.startsWith("walk "));
                    Object jump = opts.getClass().getField("f_92089_").get(opts);
                    jump.getClass().getMethod("m_7249_", boolean.class).invoke(jump, v.length > 3 && v[3].equals("jump"));
                    System.out.println("ANCIENT_QA native " + line);
                } else if (line.startsWith("swim ")) {
                    String[] v=line.split(" ");
                    Object player=minecraft.getField("f_91074_").get(client);
                    player.getClass().getMethod("m_146922_",float.class).invoke(player,Float.parseFloat(v[1]));
                    player.getClass().getMethod("m_146926_",float.class).invoke(player,Float.parseFloat(v[2]));
                    Object opts=minecraft.getField("f_91066_").get(client);
                    boolean forward=!v[3].equals("stop") && !v[3].startsWith("vertical_");
                    setKey(opts,"f_92085_",forward);
                    setKey(opts,"f_92089_",v[3].endsWith("up"));
                    setKey(opts,"f_92090_",v[3].endsWith("down"));
                    setKey(opts,"f_92091_",v[3].equals("sprint"));
                    System.out.println("ABYSS_QA native "+line);
                } else if (line.startsWith("select ")) {
                    Object player = minecraft.getField("f_91074_").get(client);
                    Object inventory = call(player, "m_150109_");
                    inventory.getClass().getField("f_35977_").setInt(inventory, Integer.parseInt(line.substring(7)));
                } else if (line.startsWith("hold_")) {
                    boolean attack = line.startsWith("hold_attack");
                    boolean sneak = line.startsWith("hold_sneak");
                    Object opts = minecraft.getField("f_91066_").get(client);
                    Object key = opts.getClass().getField(attack ? "f_92096_" : sneak ? "f_92090_" : "f_92095_").get(opts);
                    if (attack && line.endsWith("_on")) {
                        Method begin = minecraft.getDeclaredMethod("m_202354_");
                        begin.setAccessible(true);
                        begin.invoke(client);
                    }
                    if (!attack && !sneak && line.endsWith("_on")) {
                        Method begin = minecraft.getDeclaredMethod("m_91277_");
                        begin.setAccessible(true);
                        begin.invoke(client);
                    }
                    key.getClass().getMethod("m_7249_", boolean.class).invoke(key, line.endsWith("_on"));
                } else if (line.startsWith("craft ") || (line.equals("take") || line.startsWith("take_slot ")) || line.equals("close")) {
                    craft(client, line);
                } else if (line.equals("respawn")) {
                    Object player = minecraft.getField("f_91074_").get(client);
                    player.getClass().getMethod("m_7583_").invoke(player);
                    var screen = minecraft.getField("f_91080_");
                    screen.set(client, null);
                } else if (line.equals("frame_perf_start") && recording == null && perf == null) {
                    perf = new long[9000];
                    lastPerf = 0;
                    perfCount = 0;
                    System.out.println("FRAME_PERF started renderer END events (recording off)");
                } else if (line.equals("frame_perf_stop") && perf != null) {
                    long sum = 0;
                    for (int i = 0; i < perfCount; i++) sum += perf[i];
                    java.util.Arrays.sort(perf,0,perfCount);
                    if (perfCount > 0 && sum > 0)
                        System.out.printf(java.util.Locale.ROOT,
                            "FRAME_PERF intervals=%d seconds=%.3f fps=%.2f p50_ms=%.2f p95_ms=%.2f%n",
                            perfCount,sum/1e9,perfCount*1e9/sum,
                            perf[(int)Math.ceil(perfCount*.50)-1]/1e6,
                            perf[(int)Math.ceil(perfCount*.95)-1]/1e6);
                    perf = null;
                } else if (line.equals("record_start") && recording == null && perf == null) {
                    recording = new ProgressionRecording(call(client, "m_91385_"), minecraft.getClassLoader());
                } else if (line.equals("record_stop") && recording != null) {
                    recording.finish();
                    recording = null;
                } else if (line.equals("quit")) {
                    if (recording != null) {
                        recording.finish();
                        recording = null;
                    }
                    minecraft.getMethod("m_91395_").invoke(client);
                }
            }
        } catch (Throwable error) {
            error.printStackTrace();
        }
    }

    private static void setKey(Object opts, String field, boolean state) throws Exception {
        Object key=opts.getClass().getField(field).get(opts);
        key.getClass().getMethod("m_7249_",boolean.class).invoke(key,state);
    }

    private static void craft(Object client, String operation) throws Exception {
        Object player = minecraft.getField("f_91074_").get(client);
        if (operation.equals("close")) {
            call(player, "m_6915_");
            return;
        }
        Object menu = player.getClass().getField("f_36096_").get(player);
        int id = menu.getClass().getField("f_38840_").getInt(menu);
        if (id <= 0) throw new IllegalStateException("Open a crafting table before placing a recipe");
        Object game = minecraft.getField("f_91072_").get(client);
        ClassLoader loader = minecraft.getClassLoader();
        if (operation.equals("take") || operation.startsWith("take_slot ")) {
            Class<?> click = loader.loadClass("net.minecraft.world.inventory.ClickType");
            game.getClass().getMethod("m_171799_", int.class, int.class, int.class, click, playerType)
                .invoke(game, id, operation.equals("take")?0:Integer.parseInt(operation.substring(10)), 0, click.getField("QUICK_MOVE").get(null), player);
        } else {
            Object manager = call(minecraft.getField("f_91073_").get(client), "m_7465_");
            Class<?> key = loader.loadClass("net.minecraft.resources.ResourceLocation");
            Object recipe = ((java.util.Optional<?>) manager.getClass().getMethod("m_44043_", key)
                .invoke(manager, key.getConstructor(String.class).newInstance("riftstrata:" + operation.substring(6)))).orElseThrow();
            game.getClass().getMethod("m_105217_", int.class, loader.loadClass("net.minecraft.world.item.crafting.Recipe"), boolean.class)
                .invoke(game, id, recipe, false);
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
            var progression = playerType.getClassLoader().loadClass("dev.riftstrata.progression.PlayerProgression");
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
