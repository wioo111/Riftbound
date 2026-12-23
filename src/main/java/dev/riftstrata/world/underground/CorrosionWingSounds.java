package dev.riftstrata.world.underground;

import dev.riftstrata.Riftstrata;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Independent original audio for the actual roost/release timeline. */
public final class CorrosionWingSounds {
    private static final DeferredRegister<SoundEvent> SOUNDS=DeferredRegister.create(ForgeRegistries.SOUND_EVENTS,Riftstrata.ID);
    public static final RegistryObject<SoundEvent> MEMBRANE=cue("membrane");
    public static final RegistryObject<SoundEvent> DRIP=cue("drip");
    private CorrosionWingSounds(){}
    private static RegistryObject<SoundEvent> cue(String name){
        String id="wild.corrosion_wing."+name;
        return SOUNDS.register(id,()->SoundEvent.createVariableRangeEvent(new ResourceLocation(Riftstrata.ID,id)));
    }
    public static void register(IEventBus bus){SOUNDS.register(bus);}
}
