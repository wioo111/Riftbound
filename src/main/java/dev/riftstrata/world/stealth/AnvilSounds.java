package dev.riftstrata.world.stealth;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.player.AnvilRepairEvent;
import net.minecraftforge.event.entity.player.PlayerContainerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** The stock anvil uses a level sound packet, not GameEvent. Bridge its committed output only. */
@Mod.EventBusSubscriber(modid = "riftstrata")
public final class AnvilSounds {
    private record Anchor(ResourceKey<Level> dimension, BlockPos pos, long click, int menuId) {}
    private static final Map<ServerPlayer, Anchor> ANVILS = Collections.synchronizedMap(new WeakHashMap<>());
    private AnvilSounds() {}

    @SubscribeEvent public static void captureAnvil(PlayerInteractEvent.RightClickBlock event) {
        if (event.getEntity() instanceof ServerPlayer p && !p.isCreative() && !p.isSpectator()
                && p.serverLevel().getBlockState(event.getPos()).is(BlockTags.ANVIL)) {
            ANVILS.put(p, new Anchor(p.serverLevel().dimension(), event.getPos().immutable(), p.serverLevel().getGameTime(), -1));
        }
    }

    @SubscribeEvent public static void open(PlayerContainerEvent.Open event) {
        if (event.getEntity() instanceof ServerPlayer p && event.getContainer() instanceof AnvilMenu) {
            Anchor anchor = ANVILS.get(p);
            if (anchor != null && anchor.menuId() == -1 && anchor.dimension().equals(p.serverLevel().dimension())
                    && p.serverLevel().getGameTime() - anchor.click() <= 2) {
                ANVILS.put(p, new Anchor(anchor.dimension(), anchor.pos(), anchor.click(), event.getContainer().containerId));
            }
        }
    }

    @SubscribeEvent public static void close(PlayerContainerEvent.Close event) {
        if (event.getEntity() instanceof ServerPlayer p && event.getContainer() instanceof AnvilMenu) {
            Anchor anchor = ANVILS.get(p);
            if (anchor != null && anchor.menuId() == event.getContainer().containerId) ANVILS.remove(p);
        }
    }

    @SubscribeEvent public static void repaired(AnvilRepairEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.isCreative() || p.isSpectator()
                || !(p.containerMenu instanceof AnvilMenu)) return;
        Anchor anchor = ANVILS.get(p);
        var level = p.serverLevel();
        if (anchor == null || anchor.menuId() != p.containerMenu.containerId || !anchor.dimension().equals(level.dimension())
                || !level.hasChunkAt(anchor.pos()) || anchor.pos().distToCenterSqr(p.getX(), p.getY(), p.getZ()) > 64
                || !level.getBlockState(anchor.pos()).is(BlockTags.ANVIL)) return;
        level.gameEvent(LocalSound.ANVIL.get(), Vec3.atCenterOf(anchor.pos()), GameEvent.Context.of(p));
    }
}
