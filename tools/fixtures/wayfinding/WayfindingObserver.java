package dev.riftstrata.qa.wayfinding;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.logging.LogUtils;
import dev.riftstrata.world.wayfinding.Wayfinding;
import java.util.Arrays;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.common.Mod;

/** Private headless QA only; never package alongside the production source. */
@Mod("riftwayfindingqa")
public final class WayfindingObserver {
    private static final org.slf4j.Logger LOG = LogUtils.getLogger();
    private record Probe(ServerLevel level,BlockPos origin,ResourceLocation target,long start,int chunks) {}
    private Probe test;
    private final long[] tickSamples = new long[384];
    private int samples, maxChunks;
    private long tickStart;

    public WayfindingObserver() {
        MinecraftForge.EVENT_BUS.addListener(this::commands);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST,this::startTick);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST,this::finishTick);
    }

    private void commands(RegisterCommandsEvent event) {
        var target = Commands.argument("id",StringArgumentType.word());
        event.getDispatcher().register(Commands.literal("wayfindingprobe").requires(s -> s.hasPermission(4))
            .then(target.executes(ctx -> {
                if (test != null) return 0;
                var source = ctx.getSource();
                var level = source.getLevel();
                var origin = BlockPos.containing(source.getPosition());
                var id = new ResourceLocation("riftstrata",StringArgumentType.getString(ctx,"id"));
                var passive = Wayfinding.resolve(level,origin,id);
                var requested = Wayfinding.request(level,origin,id);
                int chunks = level.getChunkSource().getLoadedChunksCount();
                test = new Probe(level,origin,id,level.getGameTime(),chunks);
                samples = 0; maxChunks = chunks;
                LOG.info("N1 START origin={} target={} passive={} request={} chunks={}",origin,id,passive,requested,chunks);
                return 1;
            })));
    }

    private void startTick(TickEvent.LevelTickEvent event) {
        if (test != null && event.phase == TickEvent.Phase.END && event.level == test.level())
            tickStart = System.nanoTime();
    }

    private void finishTick(TickEvent.LevelTickEvent event) {
        if (test == null || event.phase != TickEvent.Phase.END || event.level != test.level()) return;
        if (samples < tickSamples.length) tickSamples[samples++] = System.nanoTime() - tickStart;
        var l = test.level();
        maxChunks = Math.max(maxChunks,l.getChunkSource().getLoadedChunksCount());
        long elapsed = l.getGameTime() - test.start();
        var result = Wayfinding.resolve(l,test.origin(),test.target());
        if ("pending".equals(result.evidence()) && elapsed < 1200) return;
        var actionTimes = new long[1024];
        for (int i = 0; i < actionTimes.length; i++) {
            long before = System.nanoTime();
            if (!result.equals(Wayfinding.resolve(l,test.origin(),test.target())))
                throw new AssertionError("Passive cache is unstable on the same tick");
            actionTimes[i] = System.nanoTime() - before;
        }
        Arrays.sort(actionTimes);
        Arrays.sort(tickSamples,0,samples);
        LOG.info("N1 RESULT origin={} target={} phase={} evidence={} anchor={} dimension={} ticks={} loaded_first={} loaded_max={} passive_p95_ns={} passive_max_ns={} end_listener_p95_ns={} end_listener_max_ns={}",
            test.origin(),test.target(),result.status(),result.evidence(),result.position(),result.dimension().location(),
            elapsed,test.chunks(),maxChunks,actionTimes[972],actionTimes[1023],tickSamples[Math.max(0,(samples*95/100)-1)],tickSamples[samples-1]);
        test = null;
    }
}
