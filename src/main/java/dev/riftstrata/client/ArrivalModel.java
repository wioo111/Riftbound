package dev.riftstrata.client;

import dev.riftstrata.Riftstrata;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.core.animation.Animation;
import software.bernie.geckolib.model.GeoModel;

/** The entrance atlas is baked by the same resource reload as the combat clips. */
abstract class ArrivalModel<T extends GeoEntity> extends GeoModel<T> {
    private static final ResourceLocation ATLAS=new ResourceLocation(Riftstrata.ID,"animations/arrivals.animation.json");
    @Override public Animation getAnimation(T entity,String name) {
        if (!name.startsWith("arrival.")) return super.getAnimation(entity,name);
        com.mojang.logging.LogUtils.getLogger().debug("Starting entrance clip {}",name);
        return GeckoLibCache.getBakedAnimations().get(ATLAS).getAnimation(name);
    }
}
