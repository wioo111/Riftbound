package dev.riftstrata.world.riftlife;
import dev.riftstrata.Riftstrata;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
final class CourtAndDeerSounds {
    private static final DeferredRegister<SoundEvent> SOUNDS=DeferredRegister.create(ForgeRegistries.SOUND_EVENTS,Riftstrata.ID);
    static {
        for(String key:new String[]{"lost_sentinel.plate","lost_sentinel.cloth","lost_sentinel.alert","lost_sentinel.strike","lost_sentinel.hurt","lost_sentinel.death",
                "rift.void_eel.glide","rift.void_eel.open","rift.void_eel.snap","rift.void_eel.rift","rift.void_eel.hurt","rift.void_eel.death",
                "rift.rift_hound.tear","rift.rift_hound.close","rift.rift_hound.claw","rift.rift_hound.bite","rift.rift_hound.hurt","rift.rift_hound.death",
                "rift.star_deer.hoof","rift.star_deer.drink","rift.star_deer.antler","rift.star_deer.hurt","rift.star_deer.death"})
            SOUNDS.register(key,()->SoundEvent.createVariableRangeEvent(new ResourceLocation(Riftstrata.ID,key)));
    }
    static void register(IEventBus bus){SOUNDS.register(bus);}
    private CourtAndDeerSounds(){}
}
