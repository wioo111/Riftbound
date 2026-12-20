package dev.riftstrata.boss.courtlord;

import dev.riftstrata.encounter.EncounterScheduler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class CourtLordContent {
    private static final ResourceLocation REALM = new ResourceLocation("riftstrata", "far_rift");
    private static final ResourceLocation PALACE = new ResourceLocation("riftstrata", "far_rift/sites/collapsed_palace");
    private static final BlockPos FOCUS = new BlockPos(8,0,9);
    private static final BlockPos COURT_LAMP = new BlockPos(6,1,8);
    private static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES,"riftstrata");
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS,"riftstrata");
    public static final RegistryObject<EntityType<CourtLord>> LORD = TYPES.register("court_lord",() ->
        EntityType.Builder.<CourtLord>of(CourtLord::new,MobCategory.MONSTER).sized(1.45F,3.2F)
            .clientTrackingRange(9).updateInterval(2).build("riftstrata:court_lord"));
    static final RegistryObject<SoundEvent> CHIME = SOUNDS.register("court_lord.chime", () ->
        SoundEvent.createVariableRangeEvent(new ResourceLocation("riftstrata","court_lord.chime")));
    static final EncounterScheduler ENCOUNTER = new EncounterScheduler("court_lord",new Rules(),1200);
    private CourtLordContent() {}
    public static void register(IEventBus bus) {
        TYPES.register(bus);
        SOUNDS.register(bus);
        bus.addListener(CourtLordContent::attributes);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGH,CourtLordContent::offer);
        MinecraftForge.EVENT_BUS.addListener(CourtLordContent::tick);
        MinecraftForge.EVENT_BUS.addListener(CourtLordContent::leave);
    }
    private static void attributes(EntityAttributeCreationEvent e) { e.put(LORD.get(),CourtLord.attributes().build()); }
    private static boolean inRealm(ServerLevel level) { return REALM.equals(level.dimension().location()); }
    private static void tick(TickEvent.LevelTickEvent e) {
        if(e.phase==TickEvent.Phase.END && e.level instanceof ServerLevel level && inRealm(level)) ENCOUNTER.tick(level);
    }
    private static void leave(EntityLeaveLevelEvent e) {
        if (e.getLevel() instanceof ServerLevel level && inRealm(level) && e.getEntity() instanceof CourtLord lord) {
            Entity.RemovalReason reason=lord.getRemovalReason();
            // Unloaded blocks/worlds keep the serialized owner UUID. Only actual removal expires that UUID.
            if (reason==Entity.RemovalReason.KILLED || reason==Entity.RemovalReason.DISCARDED)
                ENCOUNTER.finish(level,lord.getUUID());
        }
    }
    private static void offer(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getLevel() instanceof ServerLevel level) || !inRealm(level) || !e.getEntity().isShiftKeyDown()
                || !e.getItemStack().is(Items.AMETHYST_SHARD)) return;
        BlockPos floor=e.getPos();
        // Limit feedback to the material that can be the intact royal dais.
        var chunk=level.getChunkSource().getChunkNow(floor.getX()>>4,floor.getZ()>>4);
        if (chunk==null || !chunk.getBlockState(floor).is(Blocks.SMOOTH_BASALT)) return;
        Player p=e.getEntity();
        BlockPos lamp=canonicalLamp(level,floor);
        if (lamp==null) return; // Ordinary amethyst use on non-ritual basalt stays quiet.
        // Canonical interactions belong to the ritual, even if its restrictions reject them.
        // Ordinary rift ground never reaches this branch and retains emergency return.
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.FAIL);
        if (!p.blockPosition().closerThan(floor,4)) { hint(p,"range"); return; }
        if (!arena(level,floor.above(),lamp)) { hint(p,"clearance"); return; }
        if (ENCOUNTER.requestAt(level,p,floor.above())) {
            e.setCancellationResult(InteractionResult.CONSUME);
        } else {
            hint(p,level.getDifficulty()==Difficulty.PEACEFUL?"peaceful":
                !p.isAlive()||p.isCreative()||p.isSpectator()?"player":"busy");
        }
    }
    private static void hint(Player p,String reason) {
        p.displayClientMessage(Component.translatable("riftstrata.court_lord.summon."+reason),true);
    }
    private static BlockPos canonicalLamp(ServerLevel level,BlockPos pos) {
        var structure=level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(PALACE);
        var chunks=level.getChunkSource();
        var local=chunks.getChunkNow(pos.getX()>>4,pos.getZ()>>4);
        if (structure==null || local==null || !local.getBlockState(pos).is(Blocks.SMOOTH_BASALT)) return null;
        var refs=local.getReferencesForStructure(structure);
        if (refs.isEmpty() || refs.size()>4) return null;
        for(var i=refs.iterator();i.hasNext();) {
            long ref=i.nextLong();
            var source=chunks.getChunkNow(ChunkPos.getX(ref),ChunkPos.getZ(ref));
            if(source==null) continue;
            var start=source.getStartForStructure(structure);
            if(start==null || !start.isValid() || start.getPieces().size()!=1
                    || !(start.getPieces().get(0) instanceof PoolElementStructurePiece piece)) continue;
            if(piece.getBoundingBox().isInside(pos) && piece.getPosition().offset(
                    StructureTemplate.transform(FOCUS,Mirror.NONE,piece.getRotation(),BlockPos.ZERO)).equals(pos)) {
                return piece.getPosition().offset(
                    StructureTemplate.transform(COURT_LAMP,Mirror.NONE,piece.getRotation(),BlockPos.ZERO));
            }
        }
        return null;
    }
    private static boolean arena(ServerLevel level,BlockPos site,BlockPos lamp) {
        // Only the central 5x5 is a combat pad. Two outside lanes always remain walk-through.
        for(int x=-2;x<=2;x++) for(int z=-2;z<=2;z++) {
            var at=site.offset(x,0,z);
            if(!level.hasChunkAt(at) || !level.getBlockState(at.below()).is(Blocks.SMOOTH_BASALT)) return false;
            for(int y=0;y<4;y++) {
                var spot=at.above(y);
                var state=level.getBlockState(spot);
                if(!state.isAir() && !(spot.equals(lamp) && state.is(Blocks.SEA_LANTERN))) return false;
            }
        }
        return true;
    }
    static boolean footing(ServerLevel level,Vec3 v) {
        BlockPos at=BlockPos.containing(v);
        if(!level.hasChunkAt(at)) return false;
        var below=at.below();
        return level.getBlockState(below).isFaceSturdy(level,below,Direction.UP);
    }
    private static final class Rules implements EncounterScheduler.Rules {
        @Override public boolean canStart(ServerLevel level,Player p,boolean manual) {
            return manual && inRealm(level) && level.getDifficulty()!=Difficulty.PEACEFUL && p.level()==level
                && p.isAlive() && !p.isCreative() && !p.isSpectator();
        }
        @Override public BlockPos findSite(ServerLevel level,Player p) { return null; }
        @Override public void warn(ServerLevel level,Player p,BlockPos anchor) {
            level.playSound(null,anchor,CHIME.get(),SoundSource.HOSTILE,1.5F,.8F);
            Vec3 p0=Vec3.atBottomCenterOf(anchor);
            level.sendParticles(ParticleTypes.ENCHANT,p0.x,p0.y+1.4,p0.z,20,.8,.5,.8,.08);
        }
        @Override public Mob spawn(ServerLevel level,Player p,BlockPos anchor) {
            BlockPos lamp=canonicalLamp(level,anchor.below());
            if(p.distanceToSqr(Vec3.atBottomCenterOf(anchor))>12*12
                    || lamp==null || !arena(level,anchor,lamp)) return null;
            Vec3 point=Vec3.atBottomCenterOf(anchor);
            var lord=LORD.get().create(level);
            if(lord==null) return null;
            lord.moveTo(point.x,point.y,point.z,p.getYRot()+180,0);
            if(!level.noCollision(lord,lord.getBoundingBox())) return null;
            lord.bind(anchor);
            return lord;
        }
        @Override public void refund(Player p) { hint(p,"interrupted"); } // Existing shard is never consumed.
        @Override public boolean needsOfflineRefund() { return false; }
    }
}
