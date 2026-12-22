package dev.riftstrata.world.crafts5;

import dev.riftstrata.Riftstrata;
import dev.riftstrata.encounter.BloodNight;
import dev.riftstrata.encounter.RiftResonance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Known local block ticks, never a central coordinate index or force-loading. */
final class CircuitBlock extends Block {
    @FunctionalInterface private interface SignalReader { int read(ServerLevel level, BlockPos pos); }
    private final SignalReader probe;
    private final int period;
    private static final net.minecraft.tags.TagKey<net.minecraft.world.entity.EntityType<?>> ANOMALIES =
        TagKey.create(Registries.ENTITY_TYPE, new ResourceLocation(Riftstrata.ID, "crafts_anomalies"));

    static CircuitBlock bloodMoon(Properties p) {
        return new CircuitBlock(p, 20, (level, pos) -> switch (BloodNight.phase(level)) {
            case OMEN -> 7;
            case RISING, DEEP -> 15;
            default -> 0;
        });
    }
    static CircuitBlock rift(Properties p) { return new CircuitBlock(p, 20, RiftResonance::signalAt); }
    static CircuitBlock anomaly(Properties p) {
        return new CircuitBlock(p, 40, (level, pos) -> {
            var center = Vec3.atCenterOf(pos);
            return level.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(12),
                e -> e.isAlive() && !e.isInvulnerable() && e instanceof Enemy && !(e instanceof OwnableEntity)
                    && e.getType().is(ANOMALIES) && e.distanceToSqr(center) <= 144).isEmpty() ? 0 : 15;
        });
    }
    private CircuitBlock(Properties p, int period, SignalReader probe) {
        super(p);
        this.period = period;
        this.probe = probe;
        registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.POWER, 0));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(BlockStateProperties.POWER); }
    @Override public boolean isSignalSource(BlockState s) { return true; }
    @Override public int getSignal(BlockState s, BlockGetter level, BlockPos pos, Direction d) { return s.getValue(BlockStateProperties.POWER); }
    @Override public void onPlace(BlockState s, Level level, BlockPos pos, BlockState old, boolean moved) {
        super.onPlace(s, level, pos, old, moved);
        if (level instanceof ServerLevel server && !old.is(this))
            server.scheduleTick(pos, this, 1 + Math.floorMod(Long.hashCode(pos.asLong()), period));
    }
    @Override public void tick(BlockState s, ServerLevel level, BlockPos pos, RandomSource random) {
        int next = probe.read(level, pos);
        if (s.getValue(BlockStateProperties.POWER) != next)
            level.setBlock(pos, s.setValue(BlockStateProperties.POWER, next), Block.UPDATE_ALL);
        level.scheduleTick(pos, this, period);
    }
}
