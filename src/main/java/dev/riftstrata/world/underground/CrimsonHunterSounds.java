package dev.riftstrata.world.underground;
import dev.riftstrata.Riftstrata;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
public final class CrimsonHunterSounds {
    private static final DeferredRegister<SoundEvent> SOUNDS=DeferredRegister.create(ForgeRegistries.SOUND_EVENTS,Riftstrata.ID);
    public static final RegistryObject<SoundEvent> SCRAPE=event("scrape"), PUSH=event("push"), RECOVER=event("recover"),
        HURT=event("hurt"), DEATH=event("death"), STEP=event("step");
    private static RegistryObject<SoundEvent> event(String cue){
        String key="crimson_hunter."+cue;
        return SOUNDS.register(key,()->SoundEvent.createVariableRangeEvent(new ResourceLocation(Riftstrata.ID,key)));
    }
    public static void register(IEventBus bus){SOUNDS.register(bus);}
    private CrimsonHunterSounds(){}
}
