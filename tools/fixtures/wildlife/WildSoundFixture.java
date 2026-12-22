package dev.riftstrata.world.wildlife;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Opt-in fixture for a disposable real Forge world. Never package into the player JAR. */
@GameTestHolder("riftstrata")
@PrefixGameTestTemplate(false)
public final class WildSoundFixture {
    private static final String TEMPLATE = "wild_sound_fixture";
    private static final BlockPos HOME = new BlockPos(2, 1, 5);
    private static final BlockPos BARRIER = new BlockPos(5, 1, 5);
    private static final BlockPos IMPACT_SIDE = new BlockPos(8, 1, 5);

    private WildSoundFixture() {}

    private static SilentMiner miner(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (int x = 0; x < 12; x++) for (int z = 0; z < 11; z++)
            helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
        SilentMiner miner = WildCreatures.SILENT_MINER.get().create(level);
        helper.assertTrue(miner != null, "silent miner registry creation");
        Vec3 spawn = Vec3.atBottomCenterOf(helper.absolutePos(HOME));
        miner.moveTo(spawn.x, spawn.y, spawn.z, 0, 0);
        miner.setPersistenceRequired();
        helper.assertTrue(level.addFreshEntity(miner), "silent miner admitted to native world");
        return miner;
    }

    private static Vec3 center(GameTestHelper helper, BlockPos pos) {
        return Vec3.atCenterOf(helper.absolutePos(pos));
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 225)
    public static void woolSuppressesImpactThenActualSnowballInterrupts(GameTestHelper helper) {
        SilentMiner miner = miner(helper);
        ServerLevel level = helper.getLevel();
        for (int y = 1; y <= 3; y++) for (int z = 3; z <= 7; z++)
            helper.setBlock(new BlockPos(BARRIER.getX(), y, z), Blocks.WHITE_WOOL);
        helper.runAfterDelay(12, () -> {
            helper.assertTrue(miner.digging(), "before cue miner must work");
            // Inject only the exact game event to isolate wool occlusion; native projectile follows.
            level.gameEvent(GameEvent.PROJECTILE_LAND, center(helper, IMPACT_SIDE),
                    GameEvent.Context.of(Blocks.STONE.defaultBlockState()));
        });
        helper.runAfterDelay(25, () -> {
            helper.assertTrue(miner.digging(), "occluded cue must not interrupt mining");
            helper.assertTrue(miner.getTarget() == null, "the artificial cue never becomes an attack");
            for (int y = 1; y <= 3; y++) for (int z = 3; z <= 7; z++)
                helper.setBlock(new BlockPos(BARRIER.getX(), y, z), Blocks.AIR);
            helper.setBlock(new BlockPos(8, 1, 5), Blocks.STONE);
            helper.setBlock(new BlockPos(8, 2, 5), Blocks.STONE);
            Vec3 start = center(helper, new BlockPos(5, 2, 5));
            Snowball projectile = new Snowball(level, start.x, start.y, start.z);
            projectile.setNoGravity(true);
            // Use local absolute coordinates so the test still works for any GameTest rotation.
            Vec3 travel = center(helper, new BlockPos(8, 2, 5)).subtract(start).normalize();
            projectile.shoot(travel.x, travel.y, travel.z, 1.5F, 0);
            helper.assertTrue(level.addFreshEntity(projectile), "spawn actual snowball");
        });
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(!miner.digging(), "native snowball landing interrupts mining");
            helper.assertTrue(miner.getTarget() == null, "actual projectile does not become a combat target");
        });
        helper.runAfterDelay(211, () -> {
            helper.assertTrue(miner.digging(), "route timeout/return resumes mining");
            miner.discard();
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 205)
    public static void landDuringInitialInvestigationRedirects(GameTestHelper helper) {
        SilentMiner miner = miner(helper);
        ServerLevel level = helper.getLevel();
        Vec3 impact = center(helper, new BlockPos(2, 1, 9));
        helper.runAfterDelay(12, () -> level.gameEvent(GameEvent.BLOCK_DESTROY,
                center(helper, new BlockPos(8, 1, 5)), GameEvent.Context.of(Blocks.STONE.defaultBlockState())));
        helper.runAfterDelay(23, () -> {
            helper.assertTrue(!miner.digging(), "shattering stone should interrupt mining first");
            level.gameEvent(GameEvent.PROJECTILE_LAND, impact, GameEvent.Context.of(Blocks.STONE.defaultBlockState()));
        });
        helper.runAfterDelay(58, () -> {
            helper.assertTrue(miner.position().distanceToSqr(impact) < 9, "active investigation must divert to the new side impact");
            helper.assertTrue(miner.getTarget() == null, "even redirects are position-only");
        });
        helper.runAfterDelay(190, () -> {
            helper.assertTrue(miner.digging(), "redirected searches also expire");
            miner.discard();
            helper.succeed();
        });
    }
}
