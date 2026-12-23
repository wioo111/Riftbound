package dev.riftstrata.world.underground;
import dev.riftstrata.Riftstrata;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
public final class BloodSacCrawlerSounds {
    private static final DeferredRegister<SoundEvent> SOUNDS=DeferredRegister.create(ForgeRegistries.SOUND_EVENTS,Riftstrata.ID);
    public static final RegistryObject<SoundEvent> PULSE=event("blood_sac_crawler_pulse");
    public static final RegistryObject<SoundEvent> FEET=event("blood_sac_crawler_feet");
    public static final RegistryObject<SoundEvent> TENSE=event("blood_sac_crawler_tense");
    public static final RegistryObject<SoundEvent> FORAGE=event("blood_sac_crawler_forage");
    public static final RegistryObject<SoundEvent> HURT=event("blood_sac_crawler_hurt");
    public static final RegistryObject<SoundEvent> DEATH=event("blood_sac_crawler_death");
    private static RegistryObject<SoundEvent> event(String key){return SOUNDS.register(key,()->SoundEvent.createVariableRangeEvent(new ResourceLocation(Riftstrata.ID,key)));}
    public static void register(IEventBus bus){SOUNDS.register(bus);}
    private BloodSacCrawlerSounds(){}
}
