package dev.riftstrata.world.longnight;

import dev.riftstrata.Riftstrata;
import dev.riftstrata.world.wildlife.SilentMiner;
import dev.riftstrata.world.wayfinding.DirectionCue;
import dev.riftstrata.world.wayfinding.Wayfinding;
import java.util.Comparator;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraftforge.registries.ForgeRegistries;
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
import net.minecraft.world.level.levelgen.structure.BoundingBox;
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
        var p=event.getPos().immutable();
        boolean wood=event.getState().is(BlockTags.LOGS);
        boolean mine=!wood && player.getMainHandItem().getItem() instanceof PickaxeItem
                && (event.getState().is(BlockTags.BASE_STONE_OVERWORLD) || event.getState().is(BlockTags.COAL_ORES)
                    || event.getState().is(BlockTags.IRON_ORES) || event.getState().is(BlockTags.COPPER_ORES));
        if (!wood && !mine) return;
        var id=wood?WOOD:MINE;
        var advancement=level.getServer().getAdvancements().getAdvancement(id);
        if (advancement==null || player.getAdvancements().getOrStartProgress(advancement).isDone()) return;
        var original=event.getState().getBlock();
        var mined=net.minecraft.stats.Stats.BLOCK_MINED.get(original);
        int beforeMined=player.getStats().getValue(mined);
        // BreakEvent occurs before the vanilla transaction. The original advancement must not
        // be spent when a later listener cancels the break, vanilla cannot harvest it,
        // or an unrelated piston/replacement removes the block without this player mining it.
        var server=level.getServer();
        server.tell(new net.minecraft.server.TickTask(server.getTickCount(), () -> {
            if (event.isCanceled() || player.level()!=level || !player.isAlive() || player.isSpectator() || player.isCreative()
                    || server.getPlayerList().getPlayer(player.getUUID())!=player) return;
            var chunk=level.getChunkSource().getChunkNow(p.getX()>>4,p.getZ()>>4);
            if (chunk==null || chunk.getBlockState(p).getBlock()==original
                    || player.getStats().getValue(mined)<=beforeMined || !completeOnce(level,player,id)) return;
            if (wood) {
                giveSiteCue(level,player,p,SURFACE_SITES,"wood_site","wood_local");
            } else {
                var miner=level.getEntitiesOfClass(SilentMiner.class,new AABB(p).inflate(20,8,20),
                    m -> m.isAlive() && m.workingWall().isPresent() && m.blockPosition().distSqr(p)<=400.0).stream()
                    .min(Comparator.comparingDouble(m -> m.blockPosition().distSqr(p)));
                if (miner.isPresent()) {
                    DirectionCue.point(player,miner.get().workingWall().orElse(miner.get().blockPosition()),
                        Component.translatable(PREFIX+"miner"),ParticleTypes.ASH);
                } else {
                    giveSiteCue(level,player,p,MINING_SITES,"mine_site","mine_local");
                }
            }
        }));
    }

    private static boolean completeOnce(ServerLevel level,ServerPlayer player,ResourceLocation id) {
        var advancement=level.getServer().getAdvancements().getAdvancement(id);
        return advancement!=null && !player.getAdvancements().getOrStartProgress(advancement).isDone()
            && player.getAdvancements().award(advancement,"observed");
    }
    private record SiteClue(ResourceLocation logicalTarget,BlockPos area,BoundingBox bounds,long nativeRoot) {}
    private static void giveSiteCue(ServerLevel level,ServerPlayer player,BlockPos p,Set<ResourceLocation> targets,
                                    String near,String fallback) {
        var found=nearestKnownSite(level,p,targets);
        if (found.isEmpty()) {
            player.displayClientMessage(Component.translatable(PREFIX+fallback),true);
            return;
        }
        var clue=found.get();
        var verified=Wayfinding.resolve(level,p,clue.logicalTarget());
        boolean same=verified.dimension().equals(level.dimension())&&verified.position()!=null
                && verified.position().distSqr(p)<=48*48&&clue.bounds().isInside(verified.position())
                &&(verified.surveyRoot()==null||verified.surveyRoot()==clue.nativeRoot());
        // The directory answer must still correspond to this exact resident
        // structure root at the physical candidate, not another same-type site.
        var observed=same?Wayfinding.observedOverworldSite(level,clue.logicalTarget(),verified.position(),clue.nativeRoot()):null;
        if (observed!=null&&observed.status()==Wayfinding.Status.ENTRANCE) {
            DirectionCue.point(player,observed.position(),Component.translatable(PREFIX+near),ParticleTypes.ASH);
        } else if(observed!=null&&observed.status()==Wayfinding.Status.AREA&&"generated_structure_area".equals(observed.evidence())) {
            // Only an actual resolver-confirmed generated area gets a horizontal
            // bearing. Native detached predictions and unrelated roots cannot
            // masquerade as nearby ruins just because a start bounds exists.
            DirectionCue.pointArea(player,observed.position(),Component.translatable(PREFIX+near),ParticleTypes.ASH);
        } else player.displayClientMessage(Component.translatable(PREFIX+fallback),true);
    }

    private static Optional<SiteClue> nearestKnownSite(ServerLevel level,BlockPos p,Set<ResourceLocation> targets) {
        // First contact happens only once per wood/mining advancement. Check
        // already-loaded columns in the same 18-block margin used by nearest().
        var chunks=level.getChunkSource();
        var registry=level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        SiteClue best=null;
        for (var key:targets) {
            var structure=registry.get(key);
            if (structure==null) continue;
            var visitedRoots=new java.util.HashSet<Long>();
            for(int cx=(p.getX()-18)>>4;cx<=(p.getX()+18)>>4;cx++)
                for(int cz=(p.getZ()-18)>>4;cz<=(p.getZ()+18)>>4;cz++) {
                    var chunk=chunks.getChunkNow(cx,cz);
                    if(chunk==null)continue;
                    if(visitedRoots.add(chunk.getPos().toLong()))
                        best=nearest(best,key,chunk.getStartForStructure(structure),p);
                    var references=chunk.getReferencesForStructure(structure);
                    if(references.size()>8)continue;
                    for(var it=references.iterator();it.hasNext();) {
                        long ref=it.nextLong();
                        if(!visitedRoots.add(ref))continue;
                        var startChunk=chunks.getChunkNow(ChunkPos.getX(ref),ChunkPos.getZ(ref));
                        if(startChunk!=null)best=nearest(best,key,startChunk.getStartForStructure(structure),p);
                    }
                }
        }
        return Optional.ofNullable(best);
    }
    private static SiteClue nearest(@Nullable SiteClue old,ResourceLocation key,
             @Nullable net.minecraft.world.level.levelgen.structure.StructureStart start,BlockPos p) {
        if (start==null || !start.isValid()) return old;
        var box=start.getBoundingBox();
        if (p.getX()<box.minX()-18 || p.getX()>box.maxX()+18 || p.getZ()<box.minZ()-18 || p.getZ()>box.maxZ()+18
                || p.getY()<box.minY()-12 || p.getY()>box.maxY()+10) return old;
        var at=box.getCenter();
        var canonical=key.getPath().startsWith("long_night/")?site("lost_village"):key;
        return old==null || at.distSqr(p)<old.area().distSqr(p) ? new SiteClue(canonical,at,box,start.getChunkPos().toLong()) : old;
    }
}
