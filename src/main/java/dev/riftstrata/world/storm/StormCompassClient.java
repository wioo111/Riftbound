package dev.riftstrata.world.storm;

import net.minecraft.client.renderer.item.CompassItemPropertyFunction;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid="riftstrata",bus=Mod.EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class StormCompassClient {
    private StormCompassClient(){}
    @SubscribeEvent public static void setup(FMLClientSetupEvent e){
        e.enqueueWork(()->{
            var vanillaDial=new CompassItemPropertyFunction((level,stack,holder)->
                GlobalPos.of(Level.OVERWORLD,BlockPos.of(stack.getTag().getLong(StormItems.TARGET))));
            ItemProperties.register(StormItems.COMPASS.get(),new ResourceLocation("angle"),(stack,level,holder,seed)->
                stack.getTag()!=null && stack.getTag().contains(StormItems.TARGET) && level!=null
                    && level.dimension().equals(Level.OVERWORLD) ? vanillaDial.call(stack,level,holder,seed) : 0F);
        });
    }
}
