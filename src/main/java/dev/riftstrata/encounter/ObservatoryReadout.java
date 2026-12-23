package dev.riftstrata.encounter;

import dev.riftstrata.Riftstrata;
import dev.riftstrata.world.farrift.StarlitObservatoryStructure;
import java.util.LinkedHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Inspect public sky conditions from the stock observatory lens. Never reads an owner or mutates weather. */
@Mod.EventBusSubscriber(modid=Riftstrata.ID)
public final class ObservatoryReadout {
    private static final ResourceLocation REALM = new ResourceLocation(Riftstrata.ID,"far_rift");
    private static final ResourceLocation SITE = new ResourceLocation(Riftstrata.ID,"far_rift/sites/starlit_observatory");
    private static final BlockPos LENS = new BlockPos(8,4,6);
    private static final String LANG = "riftstrata.observatory.";

    private ObservatoryReadout() {}

    @SubscribeEvent public static void inspect(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer player) || player instanceof FakePlayer
                || !(player.level() instanceof ServerLevel level) || !REALM.equals(level.dimension().location())
                || !player.isAlive() || player.isSpectator() || !player.isShiftKeyDown()
                || e.getHand()!=InteractionHand.MAIN_HAND || !e.getItemStack().isEmpty()
                || player.distanceToSqr(Vec3.atCenterOf(e.getPos()))>25) return;
        if (!isLens(level,e.getPos())) return;
        var over = level.getServer().overworld();
        boolean advancing = over.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT);
        boolean thunder = over.isThundering();
        boolean star = advancing && !thunder && StarfallClock.mayWarn(over.getDayTime());
        boolean blood = advancing && BloodNight.mayWarn(over);
        player.displayClientMessage(Component.translatable(LANG+"sky",
            Component.translatable(weatherKey(thunder,over.isRaining())),over.getMoonPhase()+1,
            Component.translatable(conditionKey(star)),Component.translatable(conditionKey(blood))),true);
        e.setCancellationResult(InteractionResult.CONSUME);
        e.setCanceled(true);
    }

    static String weatherKey(boolean thunder, boolean rain) {
        return LANG+(thunder?"thunder":rain?"rain":"clear");
    }

    static String conditionKey(boolean eligible) {
        return LANG+(eligible?"fitting":"not_fitting");
    }

    // The original unwaxed supports naturally age; wax/axe maintenance may change their state.
    static boolean stockCopper(BlockState s) {
        return s.is(Blocks.COPPER_BLOCK) || s.is(Blocks.EXPOSED_COPPER)
            || s.is(Blocks.WEATHERED_COPPER) || s.is(Blocks.OXIDIZED_COPPER)
            || s.is(Blocks.WAXED_COPPER_BLOCK) || s.is(Blocks.WAXED_EXPOSED_COPPER)
            || s.is(Blocks.WAXED_WEATHERED_COPPER) || s.is(Blocks.WAXED_OXIDIZED_COPPER);
    }

    public static boolean isLens(ServerLevel level,BlockPos pos) {
        if (level.isOutsideBuildHeight(pos) || !level.getWorldBorder().isWithinBounds(pos)) return false;
        var store=level.getChunkSource();
        var local=store.getChunkNow(pos.getX()>>4,pos.getZ()>>4);
        if (local==null || !local.getBlockState(pos).is(Blocks.TINTED_GLASS)
            || !stockCopper(local.getBlockState(pos.below()))
            || !stockCopper(local.getBlockState(pos.below(2)))
            || !local.getBlockState(pos.below(3)).is(Blocks.POLISHED_BASALT)) return false;
        var s=level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(SITE);
        if (!(s instanceof StarlitObservatoryStructure site)||!site.isCanonicalPool()) return false;
        var refs=local.getReferencesForStructure(s);
        if (refs.size()>4) return false;
        var candidates=new LinkedHashSet<Long>();
        candidates.add(local.getPos().toLong());
        for (var i=refs.iterator();i.hasNext();) candidates.add(i.nextLong());
        int matching=0;
        for (long key:candidates) {
            var startChunk=store.getChunkNow(ChunkPos.getX(key),ChunkPos.getZ(key));
            if (startChunk==null) continue;
            var start=startChunk.getStartForStructure(s);
            if (start==null || !start.isValid() || start.getStructure()!=s || start.getChunkPos().toLong()!=key
                    || start.getPieces().size()!=1 || !(start.getPieces().get(0) instanceof PoolElementStructurePiece part)
                    || !part.getBoundingBox().isInside(pos)
                    || !part.getPosition().offset(StructureTemplate.transform(LENS,Mirror.NONE,part.getRotation(),BlockPos.ZERO)).equals(pos)
                    || !StarlitObservatoryStructure.canonicalPiece(part,level.registryAccess())) continue;
            matching++;
        }
        return matching==1;
    }
}
