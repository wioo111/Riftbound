package dev.riftstrata.boss.skywhale;

import dev.riftstrata.encounter.EncounterScheduler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class SkyWhaleContent {
    private static final ResourceLocation REALM = new ResourceLocation("riftstrata", "far_rift");
    private static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES,"riftstrata");
    public static final RegistryObject<EntityType<SkyWhale>> WHALE = TYPES.register("sky_whale", () ->
        EntityType.Builder.<SkyWhale>of(SkyWhale::new, MobCategory.MONSTER).sized(4.2F, 2.55F)
            .clientTrackingRange(10).updateInterval(2).build("riftstrata:sky_whale"));
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS,"riftstrata");
    static final RegistryObject<SoundEvent> CALL = SOUNDS.register("sky_whale.call", () ->
        SoundEvent.createVariableRangeEvent(new ResourceLocation("riftstrata","sky_whale.call")));
    private static final Rules RULES = new Rules();
    static final EncounterScheduler ENCOUNTER = new EncounterScheduler("sky_whale", RULES, 1200);

    private SkyWhaleContent() {}
    public static void register(IEventBus bus) {
        TYPES.register(bus);
        SOUNDS.register(bus);
        bus.addListener(SkyWhaleContent::attributes);
        MinecraftForge.EVENT_BUS.addListener(SkyWhaleContent::interact);
        MinecraftForge.EVENT_BUS.addListener(SkyWhaleContent::tick);
        MinecraftForge.EVENT_BUS.addListener(SkyWhaleContent::leaveLevel);
    }
    private static void attributes(EntityAttributeCreationEvent e) { e.put(WHALE.get(), SkyWhale.attributes().build()); }
    static boolean inRealm(net.minecraft.world.level.Level level) { return REALM.equals(level.dimension().location()); }

    private static void interact(PlayerInteractEvent.RightClickItem e) {
        if (!(e.getLevel() instanceof ServerLevel level) || !e.getItemStack().is(Items.SPYGLASS)) return;
        Player player=e.getEntity();
        if (!inRealm(level)) return; // ordinary spyglass use in other dimensions stays quiet
        if (!RULES.canStart(level,player,true)) {
            if (player.getXRot() < -30) hint(player,level.getDifficulty()==Difficulty.PEACEFUL?"peaceful":"player");
            return;
        }
        BlockPos site=player.blockPosition();
        if (player.getXRot()>=-30) {
            if (e.getHand()==net.minecraft.world.InteractionHand.MAIN_HAND && siteProblem(level,player,site)==null)
                hint(player,"look_up");
            return;
        }
        String reason=siteProblem(level,player,site);
        if (reason!=null) { hint(player,reason); return; }
        if (!ENCOUNTER.requestAt(level,player,site)) hint(player,"busy");
    }

    private static void hint(Player p,String reason) {
        p.displayClientMessage(Component.translatable("riftstrata.sky_whale.summon."+reason),true);
    }

    private static String siteProblem(ServerLevel level,Player p,BlockPos site) {
        if (!p.onGround()) return "land";
        if (!level.canSeeSky(site)) return "sky";
        return groundProblem(level,site);
    }

    private static void leaveLevel(EntityLeaveLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !inRealm(level)
                || !(event.getEntity() instanceof SkyWhale whale)) return;
        var reason=whale.getRemovalReason();
        if (reason==Entity.RemovalReason.KILLED || reason==Entity.RemovalReason.DISCARDED)
            ENCOUNTER.finish(level,whale.getUUID()); // An unload must keep the reservation.
    }

    private static void tick(TickEvent.LevelTickEvent e) {
        if (e.phase == TickEvent.Phase.END && e.level instanceof ServerLevel level && inRealm(level))
            ENCOUNTER.tick(level);
    }

    private static final class Rules implements EncounterScheduler.Rules {
        @Override public boolean canStart(ServerLevel level, Player p, boolean manual) {
            return manual && inRealm(level) && level.getDifficulty()!=Difficulty.PEACEFUL && p.level()==level
                && p.isAlive() && !p.isSpectator() && !p.isCreative();
        }
        @Override public BlockPos findSite(ServerLevel level, Player p) {
            BlockPos site=p.blockPosition();
            return siteProblem(level,p,site)==null ? site : null;
        }
        @Override public void warn(ServerLevel level, Player p, BlockPos site) {
            Vec3 at=Vec3.atBottomCenterOf(site);
            level.playSound(null,site,CALL.get(),SoundSource.HOSTILE,1.3F,.55F);
            level.sendParticles(ParticleTypes.CLOUD,at.x,at.y+5,at.z,20,2,.3,2,.06);
        }
        @Override public Mob spawn(ServerLevel level, Player p, BlockPos site) {
            if (p.distanceToSqr(Vec3.atBottomCenterOf(site))>18*18
                    || !usableGround(level,site) || !level.canSeeSky(site)) return null;
            var whale=WHALE.get().create(level);
            if(whale==null) return null;
            Vec3 start=Vec3.atBottomCenterOf(site).add(0,6,0);
            whale.moveTo(start.x,start.y,start.z,0,0);
            if (!dev.riftstrata.combat.RayFlight.clear(whale,Vec3.ZERO)) return null;
            whale.bind(site);
            return whale;
        }
        @Override public void refund(Player p) { hint(p,"interrupted"); } // Existing spyglass is never consumed.
        @Override public boolean needsOfflineRefund() { return false; }
    }
    static boolean usableGround(ServerLevel level, BlockPos site) { return groundProblem(level,site)==null; }
    private static String groundProblem(ServerLevel level,BlockPos site) {
        if (site.getY() <= level.getMinBuildHeight()) return "floor";
        if (site.getY() >= level.getMaxBuildHeight()-1) return "headroom";
        for(int x=-3;x<=3;x++) for(int z=-3;z<=3;z++) {
            BlockPos floor=site.offset(x,-1,z);
            if (!level.getWorldBorder().isWithinBounds(floor)) return "floor";
            if (!level.hasChunkAt(floor)) return "unloaded";
            var footing=level.getBlockState(floor);
            if (!(footing.is(Blocks.END_STONE) || footing.is(Blocks.MOSS_BLOCK)
                    || footing.is(Blocks.COBBLED_DEEPSLATE) || footing.is(Blocks.SMOOTH_BASALT))) return "floor";
            if (!level.getBlockState(floor.above()).isAir() || !level.getBlockState(floor.above(2)).isAir()) return "headroom";
        }
        return null;
    }
}
