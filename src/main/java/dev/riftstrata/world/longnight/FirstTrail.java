package dev.riftstrata.world.longnight;

import dev.riftstrata.Riftstrata;
import dev.riftstrata.world.wildlife.SilentMiner;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** First useful vanilla contact. No tick listeners, spawn gifts, forced loads or block writes. */
@Mod.EventBusSubscriber(modid=Riftstrata.ID)
public final class FirstTrail {
    private static final String PREFIX="riftstrata.long_night.trail.";
    private static final ResourceLocation MINE=id("mine"), WOOD=id("wood");
    private static final Set<ResourceLocation> MINING_SITES=Set.of(
        site("ancient_waystation"),site("expansion_mine"),site("expansion_prison"),
        site("wild_badlands_settlement"),site("shallow_library"));
    private static final Set<ResourceLocation> SURFACE_SITES=Set.of(
        site("ancient_waystation"),site("wild_badlands_settlement"),
        site("long_night/declining_village"),site("long_night/lost_village"),site("long_night/cursed_village"));

    private FirstTrail() {}
    private static ResourceLocation id(String name) { return site("long_night/trail/"+name); }
    private static ResourceLocation site(String name) { return new ResourceLocation(Riftstrata.ID,name); }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void breakBlock(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player) || player instanceof FakePlayer
                || !(event.getLevel() instanceof ServerLevel level) || level.dimension()!=Level.OVERWORLD
                || !player.isAlive() || player.isSpectator() || player.isCreative()) return;
        var p=event.getPos();
        if (event.getState().is(BlockTags.LOGS)
                && completeOnce(level,player,WOOD)) {
            boolean site=hasKnownSite(level,p,SURFACE_SITES);
            player.displayClientMessage(Component.translatable(PREFIX+(site?"wood_site":"wood_local")),true);
        } else if (player.getMainHandItem().getItem() instanceof PickaxeItem
                && (event.getState().is(BlockTags.BASE_STONE_OVERWORLD) || event.getState().is(BlockTags.COAL_ORES)
                    || event.getState().is(BlockTags.IRON_ORES) || event.getState().is(BlockTags.COPPER_ORES))
                && completeOnce(level,player,MINE)) {
            boolean miner=!level.getEntitiesOfClass(SilentMiner.class,new AABB(p).inflate(20,8,20),SilentMiner::isAlive).isEmpty();
            String clue=miner?"miner":hasKnownSite(level,p,MINING_SITES)?"mine_site":"mine_local";
            player.displayClientMessage(Component.translatable(PREFIX+clue),true);
        }
    }

    private static boolean completeOnce(ServerLevel level,ServerPlayer player,ResourceLocation id) {
        var advancement=level.getServer().getAdvancements().getAdvancement(id);
        return advancement!=null && !player.getAdvancements().getOrStartProgress(advancement).isDone()
            && player.getAdvancements().award(advancement,"observed");
    }
    private static boolean hasKnownSite(ServerLevel level,BlockPos p,Set<ResourceLocation> targets) {
        // One look in this already-loaded chunk on each type of first contact.
        var chunks=level.getChunkSource();
        var chunk=chunks.getChunkNow(p.getX()>>4,p.getZ()>>4);
        if (chunk==null) return false;
        var registry=level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        for (var key:targets) {
            var structure=registry.get(key);
            if (structure==null) continue;
            if (near(chunk.getStartForStructure(structure),p)) return true;
            var references=chunk.getReferencesForStructure(structure);
            if (references.size()>8) continue;
            for (var it=references.iterator();it.hasNext();) {
                long ref=it.nextLong();
                if (ref==chunk.getPos().toLong()) continue;
                var startChunk=chunks.getChunkNow(ChunkPos.getX(ref),ChunkPos.getZ(ref));
                if (startChunk!=null && near(startChunk.getStartForStructure(structure),p)) return true;
            }
        }
        return false;
    }
    private static boolean near(net.minecraft.world.level.levelgen.structure.StructureStart start,BlockPos p) {
        if (start==null || !start.isValid()) return false;
        var box=start.getBoundingBox();
        return p.getX()>=box.minX()-18 && p.getX()<=box.maxX()+18
            && p.getZ()>=box.minZ()-18 && p.getZ()<=box.maxZ()+18
            && p.getY()>=box.minY()-12 && p.getY()<=box.maxY()+10;
    }
}
