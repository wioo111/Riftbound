package dev.riftstrata.qa.wayfinding;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.logging.LogUtils;
import dev.riftstrata.world.wayfinding.Wayfinding;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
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
    private Swim swim;

    private static final class Swim {
        final ServerLevel level;
        final BlockPos from,to;
        final ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        final Map<BlockPos,Integer> distances = new HashMap<>();
        final int initialChunks;
        int maxChunks, unloaded;
        Swim(ServerLevel level,BlockPos from,BlockPos to) {
            this.level=level; this.from=from; this.to=to;
            this.initialChunks=this.maxChunks=level.getChunkSource().getLoadedChunksCount();
            queue.add(from); distances.put(from,0);
        }
    }
    private final long[] tickSamples = new long[384];
    private int samples, maxChunks;
    private long tickStart;

    public WayfindingObserver() {
        MinecraftForge.EVENT_BUS.addListener(this::commands);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST,this::startTick);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST,this::finishTick);
    }

    private void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("wayfindingfluidprobe").requires(s -> s.hasPermission(4))
            .then(Commands.argument("x",IntegerArgumentType.integer()).then(Commands.argument("y",IntegerArgumentType.integer())
                .then(Commands.argument("z",IntegerArgumentType.integer()).executes(ctx -> {
                    if (swim != null) return 0;
                    var source=ctx.getSource();
                    var start=BlockPos.containing(source.getPosition());
                    var end=new BlockPos(IntegerArgumentType.getInteger(ctx,"x"),IntegerArgumentType.getInteger(ctx,"y"),
                            IntegerArgumentType.getInteger(ctx,"z"));
                    if (Math.abs(start.getX()-end.getX())>12 || Math.abs(start.getZ()-end.getZ())>12
                            || Math.abs(start.getY()-end.getY())>24) return 0;
                    var task = new Swim(source.getLevel(),start,end);
                    if (medium(task,start) != 1 || medium(task,end) != 2 || !supported(task,end)) {
                        LOG.info("N1 FLUID_RESULT verdict=HOLD_BAD_ENDPOINTS start={} end={} unloaded={}",start,end,task.unloaded);
                        return 0;
                    }
                    swim=task;
                    return 1;
                })))));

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
        if (swim != null && event.phase == TickEvent.Phase.END && event.level == swim.level) scanSwim();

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
    /** Pure geometry from currently-loaded FULL chunks. Never moves a player or changes a block. */
    private void scanSwim() {
        var task=swim;
        task.maxChunks=Math.max(task.maxChunks,task.level.getChunkSource().getLoadedChunksCount());
        for (int i=0;i<48 && !task.queue.isEmpty();i++) {
            var p=task.queue.removeFirst();
            if (p.equals(task.to)) {
                LOG.info("N1 FLUID_RESULT verdict=GEOMETRY start={} end={} two_height_steps={} expanded={} unloaded={} chunks_initial={} chunks_max={}",
                    task.from,task.to,task.distances.get(p),task.distances.size(),task.unloaded,task.initialChunks,task.maxChunks);
                swim=null;
                return;
            }
            int prior=medium(task,p);
            if (prior==0) continue;
            for (var side : Direction.values()) {
                var next=p.relative(side);
                if (task.distances.containsKey(next) || !inWindow(task,next)) continue;
                int kind=medium(task,next);
                if (kind==0) continue;
                // Air-only steps require footing; do not substitute flight for a return path.
                if (prior == 2 && kind == 2 && (side.getAxis().isVertical() || !supported(task,next))) continue;
                if (kind == 2 && !supported(task,next) && side != Direction.UP) continue;
                task.distances.put(next,task.distances.get(p)+1);
                task.queue.addLast(next);
            }
            if (task.distances.size()>=1800) break;
        }
        if (task.queue.isEmpty() || task.distances.size()>=1800) {
            LOG.info("N1 FLUID_RESULT verdict=HOLD start={} end={} expanded={} unloaded={} chunks_initial={} chunks_max={}",
                task.from,task.to,task.distances.size(),task.unloaded,task.initialChunks,task.maxChunks);
            swim=null;
        }
    }

    private static boolean inWindow(Swim t,BlockPos p) {
        // Diving bells can require passing below the landing and swimming back up beside it.
        return p.getX()>=Math.min(t.from.getX(),t.to.getX())-4 && p.getX()<=Math.max(t.from.getX(),t.to.getX())+4
            && p.getZ()>=Math.min(t.from.getZ(),t.to.getZ())-4 && p.getZ()<=Math.max(t.from.getZ(),t.to.getZ())+4
            && p.getY()>=Math.min(t.from.getY(),t.to.getY())-6 && p.getY()<=Math.max(t.from.getY(),t.to.getY())+2;
    }

    private static BlockState present(Swim t,BlockPos p) {
        if(t.level.isOutsideBuildHeight(p)) return null;
        var full=t.level.getChunkSource().getChunkNow(p.getX()>>4,p.getZ()>>4);
        if(full==null) { t.unloaded++; return null; }
        return full.getBlockState(p);
    }

    private static boolean supported(Swim t,BlockPos p) {
        var s=present(t,p.below());
        return s!=null && s.getFluidState().isEmpty()
            && Block.isShapeFullBlock(s.getCollisionShape(EmptyBlockGetter.INSTANCE,BlockPos.ZERO));
    }

    private static int medium(Swim t,BlockPos p) {
        var feet=present(t,p); var head=present(t,p.above());
        if (feet==null || head==null) return 0;
        if (feet.isAir() && head.isAir()) return 2;
        return freeSwim(feet) && freeSwim(head) ? 1 : 0;
    }

    private static boolean freeSwim(BlockState state) {
        return state.isAir() || state.getFluidState().is(FluidTags.WATER)
            && state.getCollisionShape(EmptyBlockGetter.INSTANCE,BlockPos.ZERO).isEmpty();
    }

}
