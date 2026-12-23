package dev.riftstrata.world.abyss;
import dev.riftstrata.Riftstrata;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
public final class WreckHermitSounds {
    private static final DeferredRegister<SoundEvent> SOUNDS=DeferredRegister.create(ForgeRegistries.SOUND_EVENTS,Riftstrata.ID);
    public static final RegistryObject<SoundEvent> WOOD=event("wreck_hermit_wood");
    public static final RegistryObject<SoundEvent> FEET=event("wreck_hermit_feet");
    public static final RegistryObject<SoundEvent> COPPER=event("wreck_hermit_copper");
    public static final RegistryObject<SoundEvent> CORAL=event("wreck_hermit_coral");
    public static final RegistryObject<SoundEvent> HURT=event("wreck_hermit_hurt");
    public static final RegistryObject<SoundEvent> DEATH=event("wreck_hermit_death");
    public static final RegistryObject<SoundEvent> CLAW=event("wreck_hermit_claw");
    private static RegistryObject<SoundEvent> event(String key){return SOUNDS.register(key,()->SoundEvent.createVariableRangeEvent(new ResourceLocation(Riftstrata.ID,key)));}
    public static void register(IEventBus bus){SOUNDS.register(bus);}
    private WreckHermitSounds(){}
}
