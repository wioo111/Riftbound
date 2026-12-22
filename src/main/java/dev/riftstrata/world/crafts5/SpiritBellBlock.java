package dev.riftstrata.world.crafts5;

import dev.riftstrata.Riftstrata;
import dev.riftstrata.world.wildlife.LongNightCreatures;
import dev.riftstrata.world.wildlife.WildCreatureTraits;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

final class SpiritBellBlock extends Block {
    private static final BooleanProperty COOLING = BooleanProperty.create("cooling");
    private static final TagKey<net.minecraft.world.entity.EntityType<?>> SPIRITS =
        TagKey.create(Registries.ENTITY_TYPE, new ResourceLocation(Riftstrata.ID, "night_spirits"));

    SpiritBellBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.POWERED,false).setValue(COOLING,false));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(BlockStateProperties.POWERED, COOLING);
    }
    @Override public void onPlace(BlockState s, Level level, BlockPos pos, BlockState old, boolean moved) {
        super.onPlace(s,level,pos,old,moved);
        if (level instanceof ServerLevel server && !old.is(this)) redstone(s,server,pos);
    }
    @Override public void neighborChanged(BlockState s, Level level, BlockPos pos, Block block, BlockPos neighbor, boolean moved) {
        if (level instanceof ServerLevel server) redstone(s,server,pos);
    }
    private void redstone(BlockState s, ServerLevel level, BlockPos pos) {
        boolean now = level.hasNeighborSignal(pos);
        if (s.getValue(BlockStateProperties.POWERED) == now) return;
        boolean ring = now && !s.getValue(COOLING);
        BlockState updated = s.setValue(BlockStateProperties.POWERED, now);
        level.setBlock(pos, ring ? updated.setValue(COOLING,true) : updated, Block.UPDATE_CLIENTS);
        if (ring) {
            level.scheduleTick(pos,this,600);
            pulse(level,pos);
        }
    }
    @Override public void tick(BlockState s, ServerLevel level, BlockPos pos, RandomSource random) {
        if (s.getValue(COOLING)) level.setBlock(pos,s.setValue(COOLING,false),Block.UPDATE_CLIENTS);
    }
    private static void pulse(ServerLevel level, BlockPos pos) {
        Vec3 bell = Vec3.atCenterOf(pos);
        Vec3 from = bell.add(0,.52,0); // cast from above the bell's own collision, never through a wall
        var mobs = level.getEntitiesOfClass(Mob.class, new AABB(bell,bell).inflate(8),
            mob -> mob.isAlive() && !mob.isInvulnerable() && mob instanceof Enemy && !(mob instanceof OwnableEntity)
                && (mob.getType().is(SPIRITS) || WildCreatureTraits.isSpectral(mob)) && mob.distanceToSqr(bell) <= 64);
        int affected = 0;
        for (var mob : mobs) {
            if (level.clip(new ClipContext(from,mob.getBoundingBox().getCenter(), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, mob)).getType() != HitResult.Type.MISS) continue;
            if (!LongNightCreatures.disperseSpectral(mob,bell)) WildCreatureTraits.disperseSpectral(mob,75);
            mob.setTarget(null);
            var away = mob.position().subtract(bell).multiply(1,0,1).normalize();
            mob.push(away.x*.65,.18,away.z*.65);
            if (++affected >= 8) break;
        }
        level.playSound(null,pos,SoundEvents.BELL_BLOCK,SoundSource.BLOCKS,.85f,.8f);
        level.sendParticles(ParticleTypes.END_ROD,bell.x,bell.y+.6,bell.z,8,.34,.15,.34,.022);
    }
}
