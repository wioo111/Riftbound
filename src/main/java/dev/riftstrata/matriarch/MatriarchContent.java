package dev.riftstrata.matriarch;

import dev.riftstrata.Riftstrata;
import dev.riftstrata.encounter.EncounterScheduler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.*;

@Mod.EventBusSubscriber(modid=Riftstrata.ID)
public final class MatriarchContent {
    private static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES,Riftstrata.ID);
    public static final RegistryObject<EntityType<CrystalMatriarch>> MATRIARCH = TYPES.register("crystal_matriarch",
            () -> EntityType.Builder.of(CrystalMatriarch::new,MobCategory.MONSTER).sized(2.75F,2.85F)
                    .clientTrackingRange(12).build("riftstrata:crystal_matriarch"));
    private static final DeferredRegister<SoundEvent> SOUNDS=DeferredRegister.create(ForgeRegistries.SOUND_EVENTS,Riftstrata.ID);
    static final RegistryObject<SoundEvent> WARN=sound("matriarch_warning");
    static final RegistryObject<SoundEvent> RELEASE=sound("matriarch_release");
    static final RegistryObject<SoundEvent> SHATTER=sound("matriarch_shatter");
    private static final EncounterScheduler SCHEDULER = new EncounterScheduler("riftstrata_crystal_matriarch",new Rite(),400);

    private MatriarchContent() {}

    private static RegistryObject<SoundEvent> sound(String key) {
        return SOUNDS.register(key,() -> SoundEvent.createVariableRangeEvent(new ResourceLocation(Riftstrata.ID,key)));
    }
    public static void register(IEventBus bus) { TYPES.register(bus); SOUNDS.register(bus); }

    @Mod.EventBusSubscriber(modid=Riftstrata.ID,bus=Mod.EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        @SubscribeEvent public static void attributes(EntityAttributeCreationEvent e) {
            e.put(MATRIARCH.get(),CrystalMatriarch.attributes().build());
        }
    }

    @SubscribeEvent public static void trigger(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getLevel() instanceof ServerLevel world) || e.getHand()!=InteractionHand.MAIN_HAND
                || !e.getItemStack().is(Items.AMETHYST_SHARD) || !world.dimension().equals(Level.OVERWORLD)
                || !world.getBlockState(e.getPos()).is(Blocks.AMETHYST_CLUSTER)) return;
        if (!eligible(world,e.getEntity())) {
            if (match(world,e.getPos())!=null)
                message(e.getEntity(),world.getDifficulty()==Difficulty.PEACEFUL?"peaceful":"player");
            return;
        }
        // Synthetic lookalikes can qualify if they reproduce the full cavern layout; an ordinary geode does not.
        BlockPos nest=match(world,e.getPos());
        if (nest==null) return; // Ordinary interactions with non-ritual clusters stay quiet.
        // Both cavern variants share the same decoration; the lake's original center has no dry support.
        boolean dry=fits(world,nest);
        boolean activated=dry && SCHEDULER.requestAt(world,e.getEntity(),nest);
        if (!activated) message(e.getEntity(),dry?"busy":"nest_clearance");
        e.setCancellationResult(InteractionResult.SUCCESS);
        e.setCanceled(true);
    }

    @SubscribeEvent public static void tick(TickEvent.LevelTickEvent e) {
        if (e.phase==TickEvent.Phase.END && e.level instanceof ServerLevel level && level.dimension().equals(Level.OVERWORLD))
            SCHEDULER.tick(level);
    }

    @SubscribeEvent public static void onRemoval(EntityLeaveLevelEvent e) {
        if (e.getEntity() instanceof CrystalMatriarch mob && e.getLevel() instanceof ServerLevel world
                && (mob.getRemovalReason()==Entity.RemovalReason.KILLED || mob.getRemovalReason()==Entity.RemovalReason.DISCARDED))
            SCHEDULER.finish(world,mob.getUUID());
    }

    private static boolean eligible(ServerLevel world,Player p) {
        return world.dimension().equals(Level.OVERWORLD) && world.getDifficulty()!=Difficulty.PEACEFUL
                && p.isAlive() && !p.isSpectator();
    }

    private static BlockPos match(ServerLevel w,BlockPos clicked) {
        CavernRitualSite.Pos center=CavernRitualSite.match(coords(clicked),p -> marker(w,p));
        return center==null?null:block(center);
    }

    private static boolean matchingNest(ServerLevel w,BlockPos site) {
        return CavernRitualSite.matchesCenter(coords(site),p -> marker(w,p));
    }

    private static CavernRitualSite.Marker marker(ServerLevel w,CavernRitualSite.Pos p) {
        BlockPos block=block(p);
        if (p.y()<w.getMinBuildHeight() || p.y()>=w.getMaxBuildHeight() || !w.hasChunkAt(block))
            return CavernRitualSite.Marker.OTHER;
        var state=w.getBlockState(block);
        if (state.is(Blocks.SHROOMLIGHT)) return CavernRitualSite.Marker.LIGHT;
        if (state.is(Blocks.CALCITE)) return CavernRitualSite.Marker.CALCITE;
        if (state.is(Blocks.TUFF)) return CavernRitualSite.Marker.TUFF;
        if (state.is(Blocks.AMETHYST_BLOCK)) return CavernRitualSite.Marker.AMETHYST;
        if (state.is(Blocks.AMETHYST_CLUSTER) && state.getValue(AmethystClusterBlock.FACING)==Direction.UP)
            return CavernRitualSite.Marker.CLUSTER_UP;
        return CavernRitualSite.Marker.OTHER;
    }

    private static CavernRitualSite.Pos coords(BlockPos p) {
        return new CavernRitualSite.Pos(p.getX(),p.getY(),p.getZ());
    }

    private static BlockPos block(CavernRitualSite.Pos p) { return new BlockPos(p.x(),p.y(),p.z()); }

    private static boolean fits(ServerLevel w,BlockPos site) {
        return CavernRitualSite.fits(coords(site),w.getMinBuildHeight(),w.getMaxBuildHeight(),new CavernRitualSite.Clearance() {
            @Override public boolean loaded(CavernRitualSite.Pos p) { return w.hasChunkAt(block(p)); }

            @Override public boolean validVolume(CavernRitualSite.Space s) {
                AABB b=new AABB(s.x0(),s.y0(),s.z0(),s.x1(),s.y1(),s.z1());
                return w.getWorldBorder().isWithinBounds(b) && w.noCollision(b) && !w.containsAnyLiquid(b);
            }

            @Override public boolean supported(CavernRitualSite.Pos p) {
                BlockPos b=block(p);
                return w.getBlockState(b).isFaceSturdy(w,b,Direction.UP);
            }
        });
    }

    private static void message(Player p,String suffix) {
        p.displayClientMessage(Component.translatable("riftstrata.matriarch."+suffix),true);
    }

    private static final class Rite implements EncounterScheduler.Rules {
        @Override public boolean canStart(ServerLevel world,Player p,boolean manual) { return manual && eligible(world,p); }
        @Override public BlockPos findSite(ServerLevel world,Player p) { return null; }
        @Override public void warn(ServerLevel world,Player p,BlockPos site) {
            message(p,"warning");
            world.sendParticles(ParticleTypes.END_ROD,site.getX()+.5,site.getY()+.15,site.getZ()+.5,32,1.2,.08,1.2,0);
            world.playSound(null,site,WARN.get(),SoundSource.HOSTILE,2,.6F);
        }
        @Override public CrystalMatriarch spawn(ServerLevel world,Player p,BlockPos site) {
            if (site==null || !site.closerToCenterThan(p.position(),15) || !fits(world,site) || !matchingNest(world,site)) return null;
            CrystalMatriarch boss=MATRIARCH.get().create(world);
            if (boss!=null) {
                boss.bindNest(site);
                boss.moveTo(site.getX()+.5,site.getY(),site.getZ()+.5,p.getYRot()+180,0);
            }
            return boss;
        }
        @Override public void started(ServerLevel world,Player p,BlockPos site) {
            world.playSound(null,site,RELEASE.get(),SoundSource.HOSTILE,2,.65F);
        }
        @Override public boolean needsOfflineRefund() { return false; }
        @Override public void refund(Player p) { message(p,"interrupted"); }
    }
}
