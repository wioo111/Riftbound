package dev.riftstrata.world.riftlife;
import dev.riftstrata.Riftstrata;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

/** Only the authored guard cues. The keeper bell remains its own registered source. */
final class CourtGuardSounds {
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, Riftstrata.ID);
    static {
        for (String cue : new String[]{"armor_rise","shield_set","step","strike","hurt","death"}) {
            String id = "court_guard." + cue;
            SOUNDS.register(id, () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(Riftstrata.ID,id)));
        }
    }
    static void register(IEventBus bus) { SOUNDS.register(bus); }
    private CourtGuardSounds() {}
}
