package privateqa.summon;

import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.*;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;

/** Call on the owning server thread after native login, teleport acknowledgement and fixture setup. */
public final class NativeSummonProbe {
    public record Case(String id, InteractionHand hand, BlockHitResult block, String expectedOverlay, boolean vanillaConsumesAction) {}
    public record Receipt(String id, String result, List<String> overlays, int stackSize, int activeBosses) {}

    public static Receipt rejection(ServerPlayer p, EmbeddedChannel wire, Case c,
            java.util.function.Supplier<?> encounterSnapshot) {
        if (!p.serverLevel().getServer().isSameThread()) throw new IllegalStateException("Wrong server thread");
        overlays(wire); // discard only traffic already emitted by this dedicated test actor
        var before = p.getItemInHand(c.hand()).copy();
        var state = encounterSnapshot.get();
        Set<UUID> entities = identities(p);
        InteractionResult result = c.block() == null
            ? p.gameMode.useItem(p, p.serverLevel(), p.getItemInHand(c.hand()), c.hand())
            : p.gameMode.useItemOn(p, p.serverLevel(), p.getItemInHand(c.hand()), c.hand(), c.block());
        List<String> seen = overlays(wire);
        List<String> expected = c.expectedOverlay() == null ? List.of() : List.of(c.expectedOverlay());
        if (!seen.equals(expected) || !ItemStack.matches(before, p.getItemInHand(c.hand()))
            || !Objects.equals(state, encounterSnapshot.get()) || !entities.equals(identities(p))
            || (!c.vanillaConsumesAction() && result.consumesAction()))
            throw new AssertionError(c.id()+" result="+result+" overlays="+seen+" expected="+expected+
                " itemSame="+ItemStack.matches(before,p.getItemInHand(c.hand()))+
                " stateSame="+Objects.equals(state,encounterSnapshot.get())+
                " entitiesSame="+entities.equals(identities(p)));
        return new Receipt(c.id(),result.name(),seen,before.getCount(),entities.size());
    }

    private static Set<UUID> identities(ServerPlayer p) {
        Set<UUID> ids = new HashSet<>();
        for (var entity : p.serverLevel().getAllEntities()) {
            var name=net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
            if (name.getNamespace().equals("riftstrata")) ids.add(entity.getUUID());
        }
        return ids;
    }
    static List<String> overlays(EmbeddedChannel wire) {
        wire.runPendingTasks();
        List<String> seen = new ArrayList<>();
        Object packet;
        while ((packet=wire.readOutbound())!=null) {
            try {
                if (packet instanceof ClientboundSystemChatPacket msg && msg.overlay()) {
                    seen.add(msg.content().getContents() instanceof TranslatableContents tr
                        ? tr.getKey() : "literal:"+msg.content().getString());
                } else if (packet instanceof net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket msg) {
                    seen.add(msg.getText().getContents() instanceof TranslatableContents tr
                        ? tr.getKey() : "literal:"+msg.getText().getString());
                }
            } finally { ReferenceCountUtil.release(packet); }
        }
        return List.copyOf(seen);
    }
}
