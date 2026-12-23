package dev.riftstrata.world.stealth;

import javax.annotation.Nullable;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/** Local, ephemeral cues; neither event carries an attack target. */
public final class LocalSound {
    private static final DeferredRegister<GameEvent> EVENTS = DeferredRegister.create(Registries.GAME_EVENT, "riftstrata");
    static final RegistryObject<GameEvent> LURE = EVENTS.register("audible_projectile_impact",
            () -> new GameEvent("riftstrata:audible_projectile_impact", 16));
    static final RegistryObject<GameEvent> BELL = EVENTS.register("keeper_bell",
            () -> new GameEvent("riftstrata:keeper_bell", 14));

    static final RegistryObject<GameEvent> ANVIL = EVENTS.register("anvil_work", () -> new GameEvent("riftstrata:anvil_work", 14));
    private LocalSound() {}
    public static void register(IEventBus modBus) { EVENTS.register(modBus); }

    public static void emitLure(ServerLevel level, Vec3 impact, @Nullable Entity projectile) {
        level.gameEvent(LURE.get(), impact, GameEvent.Context.of(projectile));
    }

    /** A keeper calls this once after its genuine warning bell action; never for footsteps. */
    public static void emitKeeperBell(ServerLevel level, Vec3 bell, Entity keeper) {
        level.gameEvent(BELL.get(), bell, GameEvent.Context.of(keeper));
        dev.riftstrata.world.riftlife.CourtBellResponse.dispatch(level, bell, keeper);
    }
}
