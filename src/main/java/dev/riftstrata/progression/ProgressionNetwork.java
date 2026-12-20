package dev.riftstrata.progression;

import dev.riftstrata.Riftstrata;
import dev.riftstrata.client.ManaOverlay;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class ProgressionNetwork {
    private static final String VERSION = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
        new ResourceLocation(Riftstrata.ID, "progression"), () -> VERSION, VERSION::equals, VERSION::equals);

    public record View(int playerId, int lifeCrystals, int manaCrystals, int mana, int maximum) {}

    static void register() {
        CHANNEL.messageBuilder(View.class, 0, NetworkDirection.PLAY_TO_CLIENT)
            .encoder((view, buffer) -> {
                buffer.writeVarInt(view.playerId()).writeVarInt(view.lifeCrystals()).writeVarInt(view.manaCrystals())
                    .writeVarInt(view.mana()).writeVarInt(view.maximum());
            })
            .decoder(buffer -> new View(buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(),
                buffer.readVarInt(), buffer.readVarInt()))
            .consumerMainThread((view, context) ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ManaOverlay.accept(view)))
            .add();
    }

    static void send(ServerPlayer player, View view) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), view);
    }
}
