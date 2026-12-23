package dev.riftstrata.world.riftlife;
import dev.riftstrata.Riftstrata;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
/** Local original crystalline wing sounds. */
public final class ButterflySounds {
    private static final DeferredRegister<SoundEvent> SOUNDS=DeferredRegister.create(ForgeRegistries.SOUND_EVENTS,Riftstrata.ID);
    public static final RegistryObject<SoundEvent> WINGS=event("crystal_butterfly_wings");
    public static final RegistryObject<SoundEvent> PERCH=event("crystal_butterfly_perch");
    public static final RegistryObject<SoundEvent> TWINGE=event("crystal_butterfly_hurt");
    public static final RegistryObject<SoundEvent> FADE=event("crystal_butterfly_death");
    private static RegistryObject<SoundEvent> event(String key){return SOUNDS.register(key,()->SoundEvent.createVariableRangeEvent(new ResourceLocation(Riftstrata.ID,key)));}
    public static void register(IEventBus bus){SOUNDS.register(bus);}
    private ButterflySounds(){}
}
