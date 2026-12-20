import java.nio.file.Path;
import java.util.*;
import jdk.jfr.consumer.*;

public class SummarizeCombat {
    static final class Alloc {
        long first=-1,last,begin,end;
        void add(long time,long bytes) {
            if(first<0){first=bytes; begin=time;}
            end=time; last=bytes;
        }
        double rate(){return (last-first)*1000.0/(end-begin)/1048576;}
    }
    public static void main(String[] args) throws Exception {
        Locale.setDefault(Locale.ROOT);
        boolean raw=Boolean.getBoolean("riftstrata.samples");
        System.out.println(raw ? "run,scene,utc,metric,value" :
            "run,scene,samples,mean_ms,median_ms,p95_ms,render_MiB_s,server_MiB_s");
        for (String file:args) {
            var path=Path.of(file);
            String prefix=path.getParent().getFileName()+","+path.getFileName()+",";
            var times=new ArrayList<Double>();
            Alloc client=new Alloc(),server=new Alloc();
            try(var events=new RecordingFile(Path.of(file))) {
                while(events.hasMoreEvents()){
                    var e=events.readEvent();
                    switch(e.getEventType().getName()){
                        case "minecraft.ServerTickTime" -> {
                            long nanos=e.getDuration("averageTickDuration").toNanos();
                            times.add(nanos/1e6);
                            if(raw) System.out.println(prefix+e.getStartTime()+",tick_average_ns,"+nanos);
                        }
                        case "jdk.ThreadAllocationStatistics" -> {
                            String name=e.getThread("thread").getJavaName();
                            if("Server thread".equals(name)||"Render thread".equals(name)) {
                                ("Server thread".equals(name)?server:client).add(e.getStartTime().toEpochMilli(),e.getLong("allocated"));
                                if(raw) System.out.println(prefix+e.getStartTime()+","+name+"_bytes,"+e.getLong("allocated"));
                            }
                        }
                    }
                }
            }
            if(raw) continue;
            Collections.sort(times);
            int n=times.size();
            var p=Path.of(file);
            System.out.printf("%s,%s,%d,%.3f,%.3f,%.3f,%.2f,%.2f%n",
                p.getParent().getFileName(),p.getFileName(),n,times.stream().mapToDouble(x->x).average().orElseThrow(),
                (times.get((n-1)/2)+times.get(n/2))/2,times.get((int)Math.ceil(n*.95)-1),client.rate(),server.rate());
        }
    }
}
