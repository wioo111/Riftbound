package dev.riftstrata.world.riftlife;
import dev.riftstrata.Riftstrata;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
/** Original local stone-shell sound events. */
public final class RockShellSounds {
    private static final DeferredRegister<SoundEvent> SOUNDS=DeferredRegister.create(ForgeRegistries.SOUND_EVENTS,Riftstrata.ID);
    public static final RegistryObject<SoundEvent> SCRAPE=event("rock_shell_scrape");
    public static final RegistryObject<SoundEvent> PEBBLES=event("rock_shell_pebbles");
    public static final RegistryObject<SoundEvent> HURT=event("rock_shell_hurt");
    public static final RegistryObject<SoundEvent> DEATH=event("rock_shell_death");
    private static RegistryObject<SoundEvent> event(String key){return SOUNDS.register(key,()->SoundEvent.createVariableRangeEvent(new ResourceLocation(Riftstrata.ID,key)));}
    public static void register(IEventBus bus){SOUNDS.register(bus);}
    private RockShellSounds(){}
}
