package dev.riftbound.client;

import dev.riftbound.FroststoneGuardian;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.HashSet;
import java.util.Set;
import java.util.Locale;

/** Development client only. Observe real rendered bones, never change combat. */
@Mod.EventBusSubscriber(modid="riftbound", value=Dist.CLIENT)
public final class EncounterProbe {
    private static final Set<String> captured = new HashSet<>();
    private static int idle;
    private static boolean seen;
    private static int elapsed;

    // Only the disposable local fixture marked by the test runner is eligible.
    @SubscribeEvent
    public static void local(TickEvent.ServerTickEvent event) {
        var server = event.getServer();
        if (event.phase != TickEvent.Phase.END || !server.isSingleplayer() ||
            server.getPlayerCount() == 0 || !java.nio.file.Files.exists(server.getWorldPath(
                net.minecraft.world.level.storage.LevelResource.ROOT).resolve("riftbound.probe"))) return;
        var world = server.overworld();
        var player = server.getPlayerList().getPlayers().get(0);
        var source = server.createCommandSourceStack().withSuppressedOutput();
        java.util.function.Consumer<String> cmd = c -> server.getCommands().performPrefixedCommand(source, c);
        elapsed++;
        if (elapsed == 1) {
            cmd.accept("gamemode creative @a");
            cmd.accept("tp @a 0.5 64 14.5 180 -3");
            cmd.accept("effect give @a instant_health 1 5");
        }
        if (elapsed == 80) {
            for (var e : world.getAllEntities()) if (e instanceof FroststoneGuardian boss)
                System.out.println("RIFT_RELOAD " + net.minecraft.nbt.NbtUtils.createUUID(boss.getUUID()) +
                    " HP=" + boss.getHealth() + " SlamNext=" + boss.serializeNBT().getBoolean("SlamNext"));
        }
        if (elapsed == 190) cmd.accept("gamemode survival @a");
        if (elapsed >= 190 && elapsed < 325) {
            for (var e : world.getAllEntities()) if (e instanceof FroststoneGuardian boss)
                System.out.println("RIFT_SERVER " + world.getGameTime() + " " + boss.frame() + " " + player.getHealth());
        }
        if (elapsed == 325) {
            cmd.accept("gamemode creative @a");
            cmd.accept("tp @a 0.5 64 18.5 180 -3");
            cmd.accept("damage @e[type=riftbound:froststone_guardian,limit=1] 135 minecraft:generic");
        }
        if (elapsed == 370) {
            var stack = new net.minecraft.world.item.ItemStack(dev.riftbound.Riftbound.EGG.get());
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack);
            var pos = new net.minecraft.core.BlockPos(0,63,11);
            var click = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos),
                net.minecraft.core.Direction.UP, pos, false);
            var result = stack.getItem().useOn(new net.minecraft.world.item.context.UseOnContext(player,
                net.minecraft.world.InteractionHand.MAIN_HAND, click));
            System.out.println("RIFT_EGG " + result + " count=" + world.getEntitiesOfClass(FroststoneGuardian.class,
                new net.minecraft.world.phys.AABB(pos).inflate(3)).size());
        }
    }

    @SubscribeEvent
    public static void observe(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || mc.player == null || mc.level == null) return;
        var bosses = mc.level.getEntitiesOfClass(FroststoneGuardian.class, mc.player.getBoundingBox().inflate(40));
        if (bosses.isEmpty()) {
            if (seen) System.out.println("RIFT_REMOVED " + mc.level.getGameTime());
            seen = false;
            return;
        }
        seen = true;
        var boss = bosses.get(0);
        var renderer = (GuardianRenderer)mc.getEntityRenderDispatcher().getRenderer(boss);
        var model = renderer.getGeoModel();
        var arm = model.getBone("right_arm").orElse(null);
        if (arm == null) return;
        int f = boss.frame();
        float d = boss.distanceTo(mc.player);
        System.out.printf(Locale.ROOT, "RIFT_DATA %d %s %.2f %.1f %.1f %d %d %d %.3f %.3f %.3f %.3f %.3f%n",
            mc.level.getGameTime(), mc.gameMode.getPlayerMode(), d, mc.player.getHealth(), boss.getHealth(),
            f, boss.hurtTime, boss.deathTime, arm.getRotX(), model.getBone("torso").get().getRotX(),
            model.getBone("torso").get().getPosY(), model.getBone("right_leg").get().getRotX(),
            model.getBone("root").get().getRotX());
        String shot = null;
        if (boss.deathTime >= 12) shot = "death";
        else if (boss.hurtTime >= 4 && boss.hurtTime <= 7) shot = "hurt";
        else if (f >= 11 && f <= 13) shot = "swing";
        else if (f <= -14 && f >= -17) shot = "windup";
        else if (f <= -21 && f >= -25) shot = "slam";
        else if (!mc.player.isCreative() && d > 5 && d < 7) shot = "walk";
        else if (mc.player.isCreative() && ++idle > 110) shot = "idle";
        if (shot != null && captured.add(shot))
            Screenshot.grab(mc.gameDirectory, shot+".png", mc.getMainRenderTarget(),
                message -> System.out.println("RIFT_SHOT " + message.getString()));
    }
}

