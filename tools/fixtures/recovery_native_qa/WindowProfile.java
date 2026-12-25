import java.nio.file.*;import java.util.*;import jdk.jfr.consumer.*;
/** Emits raw sampled stack aggregates for exactly one fixed-root production window; no game instance. */
class WindowProfile{
 public static void main(String[]args)throws Exception{
  if(args.length!=3)throw new IllegalArgumentException("recording startNanos endNanos");long begin=Long.parseLong(args[1]),end=Long.parseLong(args[2]);
  var counts=new HashMap<String,Integer>();long all=0,server=0,noStack=0;
  var early=new HashMap<String,Integer>(); var firstEarly=new HashMap<String,Long>(); var lastEarly=new HashMap<String,Long>();
  try(var file=new RecordingFile(Path.of(args[0]))){while(file.hasMoreEvents()){var e=file.readEvent();String type=e.getEventType().getName();if(!type.equals("jdk.ExecutionSample")&&!type.equals("jdk.NativeMethodSample"))continue;
   var at=e.getStartTime();long ns=Math.addExact(Math.multiplyExact(at.getEpochSecond(),1000000000L),at.getNano());if(ns<begin){var t=e.getThread("sampledThread");var st=e.getStackTrace();if(t!=null&&st!=null){String th=t.getJavaName();var fs=new ArrayList<String>();for(var f:st.getFrames()){var m=f.getMethod();if(m!=null)fs.add(m.getType().getName()+"#"+m.getName());}if(!fs.isEmpty()){String key=th+"\t"+type+"\t"+String.join(";",fs);early.merge(key,1,Integer::sum);firstEarly.merge(key,ns,Math::min);lastEarly.merge(key,ns,Math::max);}}continue;}if(ns>end)continue;all++;
   var thread=e.getThread("sampledThread");if(thread==null||!"Server thread".equals(thread.getJavaName()))continue;server++;var st=e.getStackTrace();if(st==null||st.getFrames().isEmpty()){noStack++;continue;}
   var frames=new ArrayList<String>();for(var f:st.getFrames()){var m=f.getMethod();if(m!=null)frames.add(m.getType().getName()+"#"+m.getName());}
   counts.merge(type+"\t"+String.join(";",frames),1,Integer::sum);
  }}
  var full=Path.of(args[0]).resolveSibling("native-before-first-eligible-allthreads.tsv");try(var out=Files.newBufferedWriter(full,StandardOpenOption.CREATE_NEW)){out.write("count\tfirstNs\tlastNs\tthread\tevent\tstack\n");for(var e:early.entrySet()){out.write(e.getValue()+"\t"+firstEarly.get(e.getKey())+"\t"+lastEarly.get(e.getKey())+"\t"+e.getKey()+"\n");}}
  System.out.printf("WINDOW\t%d\t%d\t%d\n",all,server,noStack);
  counts.entrySet().stream().sorted(Map.Entry.<String,Integer>comparingByValue().reversed()).forEach(e->System.out.println(e.getValue()+"\t"+e.getKey()));
 }
}
