package dev.riftstrata.world.underground;
import dev.riftstrata.Riftstrata;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
public final class CragBurrowerSounds {
    private static final DeferredRegister<SoundEvent> SOUNDS=DeferredRegister.create(ForgeRegistries.SOUND_EVENTS,Riftstrata.ID);
    public static final RegistryObject<SoundEvent> DIG=event("crag_burrower_dig");
    public static final RegistryObject<SoundEvent> EMERGE=event("crag_burrower_emerge");
    public static final RegistryObject<SoundEvent> WARN=event("crag_burrower_warn");
    public static final RegistryObject<SoundEvent> HURT=event("crag_burrower_hurt");
    public static final RegistryObject<SoundEvent> DEATH=event("crag_burrower_death");
    private static RegistryObject<SoundEvent> event(String key){return SOUNDS.register(key,()->SoundEvent.createVariableRangeEvent(new ResourceLocation(Riftstrata.ID,key)));}
    public static void register(IEventBus bus){SOUNDS.register(bus);}
    private CragBurrowerSounds(){}
}
