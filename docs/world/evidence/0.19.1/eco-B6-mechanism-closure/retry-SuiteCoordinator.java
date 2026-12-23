package privateqa.wild275;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import java.util.*;
import java.util.function.Consumer;
@Mod("riftwild275qa")
public final class SuiteCoordinator {
 static boolean advance; static String finished; static String current;
 final Map<String,Consumer<ServerStartedEvent>> stages=new LinkedHashMap<>();
 final List<String> completed=new ArrayList<>(); Iterator<Map.Entry<String,Consumer<ServerStartedEvent>>> iterator;
 ServerStartedEvent started; int interstage;
 public SuiteCoordinator(){
   if(!Boolean.getBoolean("riftwild275qa"))return;
   stages.put("EcoOrdinary",new EcoOrdinary()::start);
   stages.put("AncientNative",new AncientNative()::start);
   stages.put("FarOrdinary",new FarOrdinary()::start);
   stages.put("EcoCounter",new EcoCounter()::start);
   stages.put("AbyssCounter",new AbyssCounter()::start);
   stages.put("ConduitNative",new ConduitNative()::start);
   stages.put("ConchNative",new ConchNative()::start);
   stages.put("FarCounter",new FarCounter()::start);
   String wanted=System.getProperty("riftwild275qa.suite","");
   if(!wanted.isBlank()){var names=Arrays.asList(wanted.split(","));stages.keySet().removeIf(n->!names.contains(n));}
   var bus=MinecraftForge.EVENT_BUS;bus.addListener(this::boot);bus.addListener(this::afterTick);
 }
 void boot(ServerStartedEvent e){started=e;iterator=stages.entrySet().iterator();advance=true;interstage=1;System.out.println("WILD275_NATIVE SUITE_START "+stages.keySet());}
 static void done(String who){if(!who.equals(current))throw new IllegalStateException("unexpected suite completion "+who+" vs "+current);finished=who;advance=true;}
 void afterTick(TickEvent.ServerTickEvent e){
   if(e.phase!=TickEvent.Phase.END||started==null||!advance)return;
   if(++interstage<20)return;interstage=0;advance=false;
   if(finished!=null){completed.add(finished);System.out.println("WILD275_NATIVE SUITE_STAGE_END "+finished+" completionSignalNotPass=true");finished=null;}
   if(!iterator.hasNext()){
      started.getServer().getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(true,started.getServer());
      started.getServer().setDifficulty(Difficulty.NORMAL,true);
      System.out.println("WILD275_NATIVE SUITE_FINISH stages="+completed+" actualPassRequiresIndividualEvidence=true");
      System.out.println("WILD275_NATIVE COMPLETE_FOR_STOP");started=null;return;
   }
   var q=iterator.next();current=q.getKey();started.getServer().getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(true,started.getServer());started.getServer().setDifficulty(Difficulty.NORMAL,true);
   System.out.println("WILD275_NATIVE SUITE_STAGE_START "+current);
   try{q.getValue().accept(started);}catch(Throwable x){x.printStackTrace();System.out.println("WILD275_NATIVE SUITE_STAGE_HOLD "+current+" "+x);done(current);}
 }
}
