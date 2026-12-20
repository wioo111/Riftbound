package dev.riftstrata.client;

import dev.riftstrata.Riftstrata;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterDimensionSpecialEffectsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Client-only sky profile. No world state, shader replacement, render hooks, or recurring tasks. */
@Mod.EventBusSubscriber(modid=Riftstrata.ID,bus=Mod.EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class FarRiftSkyEffects extends DimensionSpecialEffects {
    private FarRiftSkyEffects() {
        // Preserve ordinary stars and sky brightness while avoiding the standard cloud deck and horizon lid.
        super(Float.NaN,false,SkyType.NORMAL,false,false);
    }

    @SubscribeEvent public static void register(RegisterDimensionSpecialEffectsEvent event) {
        event.register(new ResourceLocation(Riftstrata.ID,"far_rift"),new FarRiftSkyEffects());
    }

    @Override public Vec3 getBrightnessDependentFogColor(Vec3 biomeColor,float daylight) {
        double scale=FarRiftSkyTone.brightness(daylight);
        return new Vec3(FarRiftSkyTone.channel(biomeColor.x,FarRiftSkyTone.RED,scale),
            FarRiftSkyTone.channel(biomeColor.y,FarRiftSkyTone.GREEN,scale),
            FarRiftSkyTone.channel(biomeColor.z,FarRiftSkyTone.BLUE,scale));
    }

    @Override public boolean isFoggyAt(int x,int z) { return false; }

    /** The fixed twilight has no animated sunrise sheet. */
    @Override public float[] getSunriseColor(float timeOfDay,float partialTick) { return null; }
}
