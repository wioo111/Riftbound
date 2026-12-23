package dev.riftstrata.world.ancient;
import dev.riftstrata.Riftstrata;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
final class AncientImmersionSounds {
    private static final DeferredRegister<SoundEvent> SOUNDS=DeferredRegister.create(ForgeRegistries.SOUND_EVENTS,Riftstrata.ID);
    static {
        for(String cue:new String[]{"sniff","rootle","rattle","grip","hurt","death"}){
            String key="ruin_scavenger."+cue;
            SOUNDS.register(key,()->SoundEvent.createVariableRangeEvent(new ResourceLocation(Riftstrata.ID,key)));
        }
        for(String cue:new String[]{"ratchet","lock","step","strike","hurt","death"}){
            String key="copper_sentinel."+cue;
            SOUNDS.register(key,()->SoundEvent.createVariableRangeEvent(new ResourceLocation(Riftstrata.ID,key)));
        }
    }
    static void register(IEventBus bus){SOUNDS.register(bus);}
    private AncientImmersionSounds(){}
}
