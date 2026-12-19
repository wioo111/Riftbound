package dev.riftbound.matriarch;

import dev.riftbound.Riftbound;
import dev.riftbound.encounter.EncounterScheduler;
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

@Mod.EventBusSubscriber(modid=Riftbound.ID)
public final class MatriarchContent {
    private static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES,Riftbound.ID);
    public static final RegistryObject<EntityType<CrystalMatriarch>> MATRIARCH = TYPES.register("crystal_matriarch",
            () -> EntityType.Builder.of(CrystalMatriarch::new,MobCategory.MONSTER).sized(2.75F,2.85F)
                    .clientTrackingRange(12).build("riftbound:crystal_matriarch"));
    private static final DeferredRegister<SoundEvent> SOUNDS=DeferredRegister.create(ForgeRegistries.SOUND_EVENTS,Riftbound.ID);
    static final RegistryObject<SoundEvent> WARN=sound("matriarch_warning");
    static final RegistryObject<SoundEvent> RELEASE=sound("matriarch_release");
    static final RegistryObject<SoundEvent> SHATTER=sound("matriarch_shatter");
    private static final EncounterScheduler SCHEDULER = new EncounterScheduler("riftbound_crystal_matriarch",new Rite(),400);

    private MatriarchContent() {}

    private static RegistryObject<SoundEvent> sound(String key) {
        return SOUNDS.register(key,() -> SoundEvent.createVariableRangeEvent(new ResourceLocation(Riftbound.ID,key)));
    }
    public static void register(IEventBus bus) { TYPES.register(bus); SOUNDS.register(bus); }

    @Mod.EventBusSubscriber(modid=Riftbound.ID,bus=Mod.EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        @SubscribeEvent public static void attributes(EntityAttributeCreationEvent e) {
            e.put(MATRIARCH.get(),CrystalMatriarch.attributes().build());
        }
    }

    @SubscribeEvent public static void trigger(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getLevel() instanceof ServerLevel world) || e.getHand()!=InteractionHand.MAIN_HAND
                || !e.getItemStack().is(Items.AMETHYST_SHARD) || !eligible(world,e.getEntity())
                || !world.getBlockState(e.getPos()).is(Blocks.AMETHYST_CLUSTER)) return;
        // Synthetic lookalikes can qualify if they reproduce the full cavern layout; an ordinary geode does not.
        BlockPos nest=match(world,e.getPos());
        if (nest==null) return;
        // Both cavern variants share the same decoration; the lake's original center has no dry support.
        boolean dry=fits(world,nest);
        boolean activated=dry && SCHEDULER.requestAt(world,e.getEntity(),nest);
        if (!activated) message(e.getEntity(),dry?"busy":"interrupted");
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
        // W03 crystal cavern: symmetric calcite/amethyst/cluster stacks at x=3,12 and z=3,6,9,
        // overhead shroomlights at x=8 and z=4,9; four cardinal orientations.
        for (int facing=0;facing<4;facing++) for (int x:new int[]{3,12}) for (int z:new int[]{3,6,9}) {
            BlockPos base=clicked.subtract(rot(facing,x,2,z));
            if (signature(w,base,facing)) return base.offset(rot(facing,8,1,6));
        }
        return null;
    }

    private static boolean signature(ServerLevel w,BlockPos base,int facing) {
        BlockPos near=base.offset(rot(facing,8,4,4)), far=base.offset(rot(facing,8,4,9));
        if (!w.hasChunkAt(near) || !w.hasChunkAt(far)
                || !w.getBlockState(near).is(Blocks.SHROOMLIGHT) || !w.getBlockState(far).is(Blocks.SHROOMLIGHT)) return false;
        int pairs=0;
        for (int row:new int[]{3,6,9}) {
            if (stack(w,base.offset(rot(facing,3,0,row))) && stack(w,base.offset(rot(facing,12,0,row)))) ++pairs;
        }
        return pairs>=2;
    }

    private static boolean matchingNest(ServerLevel w,BlockPos site) {
        for (int facing=0;facing<4;facing++)
            if (signature(w,site.subtract(rot(facing,8,1,6)),facing)) return true;
        return false;
    }

    private static boolean stack(ServerLevel w,BlockPos bottom) {
        if (!w.hasChunkAt(bottom) || bottom.getY()<w.getMinBuildHeight()
                || bottom.getY()+2>=w.getMaxBuildHeight()) return false;
        var cap=w.getBlockState(bottom.above(2));
        return cap.is(Blocks.AMETHYST_CLUSTER) && cap.getValue(AmethystClusterBlock.FACING)==Direction.UP
                && w.getBlockState(bottom.above()).is(Blocks.AMETHYST_BLOCK) && w.getBlockState(bottom).is(Blocks.CALCITE);
    }

    private static BlockPos rot(int facing,int x,int y,int z) {
        return switch(facing) {
            case 1 -> new BlockPos(15-z,y,x);
            case 2 -> new BlockPos(15-x,y,15-z);
            case 3 -> new BlockPos(z,y,15-x);
            default -> new BlockPos(x,y,z);
        };
    }

    private static boolean fits(ServerLevel w,BlockPos site) {
        if (site.getY()<=w.getMinBuildHeight() || site.getY()+3>=w.getMaxBuildHeight()) return false;
        double x=site.getX()+.5,y=site.getY(),z=site.getZ()+.5;
        AABB space=new AABB(x-1.38,y,z-1.38,x+1.38,y+2.86,z+1.38);
        for (double sx:new double[]{space.minX,space.maxX}) for (double sz:new double[]{space.minZ,space.maxZ})
            if (!w.hasChunkAt(BlockPos.containing(sx,y,sz))) return false;
        return w.getWorldBorder().isWithinBounds(space) && w.noCollision(space) && !w.containsAnyLiquid(space)
                && w.getBlockState(site.below()).isFaceSturdy(w,site.below(),Direction.UP);
    }

    private static void message(Player p,String suffix) {
        p.displayClientMessage(Component.translatable("riftbound.matriarch."+suffix),true);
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
