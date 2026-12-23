package dev.riftstrata.world.abyss;
import dev.riftstrata.Riftstrata;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
public final class AbyssStalkerSounds {
    private static final DeferredRegister<SoundEvent> SOUNDS=DeferredRegister.create(ForgeRegistries.SOUND_EVENTS,Riftstrata.ID);
    public static final RegistryObject<SoundEvent> RUMBLE=event("rumble"),RUSH=event("rush"),BITE=event("bite"),
        TURN=event("turn"),HURT=event("hurt"),DEATH=event("death");
    private static RegistryObject<SoundEvent> event(String cue){
        String key="abyss_stalker."+cue;
        return SOUNDS.register(key,()->SoundEvent.createVariableRangeEvent(new ResourceLocation(Riftstrata.ID,key)));
    }
    public static void register(IEventBus bus){SOUNDS.register(bus);}
    private AbyssStalkerSounds(){}
}
