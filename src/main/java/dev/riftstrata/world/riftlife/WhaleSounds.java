package dev.riftstrata.world.riftlife;

import dev.riftstrata.Riftstrata;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Independent ordinary-whale voice, never shared with the Sky Whale boss. */
public final class WhaleSounds {
    private static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, Riftstrata.ID);
    public static final RegistryObject<SoundEvent> CALL = event("floating_whale_call");
    public static final RegistryObject<SoundEvent> HURT = event("floating_whale_hurt");
    public static final RegistryObject<SoundEvent> DEATH = event("floating_whale_death");
    private static RegistryObject<SoundEvent> event(String key) {
        return SOUNDS.register(key, () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(Riftstrata.ID,key)));
    }
    public static void register(IEventBus bus) { SOUNDS.register(bus); }
    private WhaleSounds() {}
}
