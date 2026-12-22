package dev.riftstrata.qa.performance;

import java.util.Arrays;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod("private_long_night_perf")
public final class PerfProbe {
    private long start;
    private int ticks, count;
    private final long[] duration=new long[400];
    private long heapPeak;
    private boolean armed;
    private static final boolean ENABLED=Boolean.getBoolean("riftstrata.qa.longnight.perf");
    public PerfProbe(){if(ENABLED)MinecraftForge.EVENT_BUS.register(this);}
    @SubscribeEvent public void tick(TickEvent.ServerTickEvent e){
        if(e.phase==TickEvent.Phase.START){start=System.nanoTime();return;}
        if(!armed) {
            armed=java.nio.file.Files.exists(java.nio.file.Path.of("QA_ARM_PERF"));
            if(armed)System.out.println("LN_PERF_ARMED");
            return;
        }
        if(++ticks<=160||count>=duration.length)return;
        duration[count++]=System.nanoTime()-start;
        Runtime r=Runtime.getRuntime();
        heapPeak=Math.max(heapPeak,r.totalMemory()-r.freeMemory());
        if(count==duration.length){
            long[] sorted=duration.clone();Arrays.sort(sorted);
            long sum=Arrays.stream(duration).sum();
            System.out.printf(java.util.Locale.ROOT,
              "LN_PERF_SAMPLE count=%d mean_ms=%.4f p95_ms=%.4f max_ms=%.4f used_heap_peak_mib=%.2f overworld_loaded=%d avg_ms_from_server=%.4f%n",
              count,sum/count/1e6,sorted[(int)Math.ceil(.95*count)-1]/1e6,sorted[count-1]/1e6,
              heapPeak/1048576.0,e.getServer().overworld().getChunkSource().getLoadedChunksCount(),
              e.getServer().getAverageTickTime());
        }
    }
}
