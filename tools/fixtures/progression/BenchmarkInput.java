import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;

/** Fixed-policy automated client input. Compiles only into the external test probe. */
final class BenchmarkInput {
    private final Object client, options;
    private final Class<?> mc, entity;
    private final Method attack, use;
    private final Set<String> classNames;
    private final boolean magic, water, moon;
    private long next, strike;
    private Object target;
    private double lastX, lastY, lastZ;
    private int unchanged;
    private int attacks, casts, foodUses, noLegalTargetSamples, moonPartEligibleSamples;

    BenchmarkInput(Class<?> mc, Object client, String command) throws Exception {
        this.mc = mc;
        this.client = client;
        options = mc.getField("f_91066_").get(client);
        entity = mc.getClassLoader().loadClass("net.minecraft.world.entity.Entity");
        attack = mc.getDeclaredMethod("m_202354_");
        use = mc.getDeclaredMethod("m_91277_");
        attack.setAccessible(true);
        use.setAccessible(true);
        String[] args = command.split(" ");
        magic = args[1].equals("magic");
        water = args[2].equals("water");
        moon = args[2].equals("end");
        classNames = new HashSet<>(Set.of(args[3].split(",")));
        select(0);
    }

    private static Object call(Object o, String name) throws Exception {
        return o.getClass().getMethod(name).invoke(o);
    }

    private static double number(Object o, String name) throws Exception {
        return ((Number) call(o, name)).doubleValue();
    }

    private void key(String field, boolean on) throws Exception {
        Object k = options.getClass().getField(field).get(options);
        k.getClass().getMethod("m_7249_", boolean.class).invoke(k, on);
    }

    private void select(int slot) throws Exception {
        Object p = mc.getField("f_91074_").get(client);
        Object inv = call(p, "m_150109_");
        inv.getClass().getField("f_35977_").setInt(inv, slot);
    }

    void stop() throws Exception {
        key("f_92085_", false);
        key("f_92090_", false);
        key("f_92095_", false);
        key("f_92089_", false);
        System.out.printf("RIFTBOUND_SURVIVAL_INPUT attacks=%d castInputs=%d foodInputs=%d noTargetSamples=%d moonPartEligibleSamples=%d%n",
                attacks, casts, foodUses, noLegalTargetSamples, moonPartEligibleSamples);
    }

    void frame() throws Exception {
        long now = System.nanoTime();
        if (now < next) return;
        next = now + 50_000_000L;
        Object player = mc.getField("f_91074_").get(client);
        Object level = mc.getField("f_91073_").get(client);
        if (player == null || level == null || !Boolean.TRUE.equals(call(player, "m_6084_"))) return;
        double x = number(player, "m_20185_"), y = number(player, "m_20186_"), z = number(player, "m_20189_");
        double eye = number(player, "m_20188_");
        var pool = new ArrayList<Object>();
        for (Object e : (Iterable<?>) call(level, "m_104735_")) {
            if (classNames.contains(e.getClass().getSimpleName())) pool.add(e);
            if (e.getClass().getSimpleName().equals("MoonLord") && classNames.contains("MoonPart")) {
                for (Object part : (Object[]) call(e, "getParts")) pool.add(part);
            }
        }
        Object nearest = null;
        double best = 36 * 36;
        for (Object candidate : pool) {
            if (!Boolean.TRUE.equals(call(candidate, "m_6084_")) ||
                    !Boolean.TRUE.equals(call(candidate, "m_6087_"))) continue;
            double dx = number(candidate, "m_20185_") - x;
            double dy = number(candidate, "m_20186_") - y;
            double dz = number(candidate, "m_20189_") - z;
            double d = dx*dx + dy*dy + dz*dz;
            // Re-evaluate coordinates each sample; promote nearer guard/body parts.
            if (d < best) { nearest = candidate; best = d; }
        }
        if (nearest == null) {
            noLegalTargetSamples++;
            key("f_92085_", false);
            key("f_92089_", false);
            key("f_92090_", false);
            return;
        }
        target = nearest;
        if (target.getClass().getSimpleName().equals("MoonPart")) moonPartEligibleSamples++;
        double dx = number(target, "m_20185_") - x;
        double dy = number(target, "m_20186_") + .5 * number(target, "m_20206_") - eye;
        double dz = number(target, "m_20189_") - z;
        double horizontal = Math.hypot(dx, dz);
        entity.getMethod("m_146922_", float.class).invoke(player, (float) Math.toDegrees(Math.atan2(-dx, dz)));
        entity.getMethod("m_146926_", float.class).invoke(player, (float) -Math.toDegrees(Math.atan2(dy, horizontal)));
        double meleeDistance = (moon || water) ? 1.4 : 2.5;
        boolean closing = horizontal > (magic ? 9.0 : meleeDistance);
        double meleeReach = Math.hypot(horizontal, dy);
        key("f_92090_", water && dy < -1.1);
        key("f_92085_", closing);
        if (Math.abs(lastX-x) + Math.abs(lastY-y) + Math.abs(lastZ-z) < .02) unchanged++;
        else unchanged = 0;
        lastX=x; lastY=y; lastZ=z;
        key("f_92089_", (closing && unchanged > 8) || (water && dy > 1.5));
        if (now < strike) return;
        strike = now + (magic ? 450_000_000L : 640_000_000L);
        if (magic && horizontal <= 14) {
            select(0);
            use.invoke(client);
            casts++;
        } else if (!magic && (moon || water ? meleeReach < 3.0 : horizontal < 4.5)) {
            select(0);
            attack.invoke(client);
            attacks++;
        }
    }
}
