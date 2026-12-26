package dev.riftstrata.world.landforms;

import dev.riftstrata.Riftstrata;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Compatibility of the existing ordinary ecology modifier lookup used by
 * CragBurrower's native habitat predicate. Ordinary vanilla recruitment
 * itself happens wholly in the biome spawn table before native selection.
 */
public final class OrdinaryHostileAdmission {
    private OrdinaryHostileAdmission(){}
    private static final ResourceLocation MODIFIER=new ResourceLocation(Riftstrata.ID,"ordinary_hostile_weights");

    public static boolean enabled(ServerLevel l){
        // Keep the existing Crag/data-pack contract. No per-spawn handler,
        // admission quota, entity lookup, reservation or player state.
        try{
            return l.registryAccess().registry(ForgeRegistries.Keys.BIOME_MODIFIERS)
                .map(registry->registry.get(MODIFIER) instanceof OrdinaryHostileWeights).orElse(false);
        }catch(RuntimeException unknown){return false;}
    }
}
