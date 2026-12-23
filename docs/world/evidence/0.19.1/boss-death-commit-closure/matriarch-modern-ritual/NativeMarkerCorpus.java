package dev.riftstrata.matriarch;
import java.util.*;
import java.nio.file.*;
import static dev.riftstrata.matriarch.CavernRitualSite.*;
public final class NativeMarkerCorpus {
 public static void main(String[] a)throws Exception {
  boolean fixed=Boolean.parseBoolean(a[1]);var data=new HashMap<Pos,Marker>();
  for(String row:Files.readAllLines(Path.of(a[0]))){
   var s=row.split(" ");
   try {data.put(new Pos(Integer.parseInt(s[0]),Integer.parseInt(s[1]),Integer.parseInt(s[2])),Marker.valueOf(s[3]));}
   catch(IllegalArgumentException oldDoesNotKnowShape) { if(fixed)throw oldDoesNotKnowShape; }
  }
  var center=new Pos(153,-32,136); int keys=0,matched=0;
  for(var e:data.entrySet())if(e.getValue()==Marker.CLUSTER_UP){
    var found=match(e.getKey(),p->data.getOrDefault(p,Marker.OTHER));
    if(center.equals(found))matched++;
    keys++;
  }
  boolean expected=fixed||a[0].contains("legacy");
  if(keys!=6||matched!=(expected?6:0)||matchesCenter(center,p->data.getOrDefault(p,Marker.OTHER))!=expected)
     throw new AssertionError("saved real post-shape geometry: keys="+keys+" match="+matched);
  System.out.println("NATIVE-Anvil-marker replay real saved seed2029: fixed="+fixed+" sixPhysicalClusters="+keys+" matchedActualCenter="+matched);
 }
}
