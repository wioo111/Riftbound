package dev.riftstrata.encounter;

import dev.riftstrata.Riftstrata;
import dev.riftstrata.client.BloodNightSky;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** Read-only local sky cue. No client-to-server packet or reward action. */
@Mod.EventBusSubscriber(modid = Riftstrata.ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class BloodNightNetwork {
    private static final String VERSION = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
        new ResourceLocation(Riftstrata.ID, "blood_night"), () -> VERSION, VERSION::equals, VERSION::equals);

    public record View(int playerId, boolean active) {}
    private BloodNightNetwork() {}

    @SubscribeEvent public static void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> CHANNEL.messageBuilder(View.class, 0, NetworkDirection.PLAY_TO_CLIENT)
            .encoder((view, buffer) -> buffer.writeVarInt(view.playerId()).writeBoolean(view.active()))
            .decoder(buffer -> new View(buffer.readVarInt(), buffer.readBoolean()))
            .consumerMainThread((view, context) ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> BloodNightSky.accept(view)))
            .add());
    }

    static void send(ServerPlayer player, boolean active) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new View(player.getId(), active));
    }
}
