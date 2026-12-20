import jdk.jfr.consumer.*;
import java.nio.file.Path;
import java.util.*;

public class Allocations {
    public static void main(String[] files) throws Exception {
        for(String s:files){
            var top=new HashMap<String,Long>();
            long sum=0;
            try(var f=new RecordingFile(Path.of(s))) {
                while(f.hasMoreEvents()){
                    var e=f.readEvent();
                    if(!e.getEventType().getName().equals("jdk.ObjectAllocationSample")
                        || !e.getThread().getJavaName().equals("Render thread") || e.getStackTrace()==null) continue;
                    String owner="other";
                    for(var frame:e.getStackTrace().getFrames()){
                        String cl=frame.getMethod().getType().getName();
                        if(cl.startsWith("software.bernie.")||cl.startsWith("dev.riftstrata.")){
                            owner=cl+"."+frame.getMethod().getName();
                            break;
                        }
                    }
                    long bytes=e.getLong("weight");
                    sum+=bytes;
                    top.merge(owner,bytes,Long::sum);
                }
            }
            System.out.println(Path.of(s).getParent().getFileName()+" "+Path.of(s).getFileName()+" weighted bytes "+sum);
            top.entrySet().stream().sorted(Map.Entry.<String,Long>comparingByValue().reversed()).limit(7)
                .forEach(x->System.out.println(x.getKey()+" "+x.getValue()));
        }
    }
}
