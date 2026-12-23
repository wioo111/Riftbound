from pathlib import Path
root=Path(__file__).resolve().parent
dst=root/'eco-merged-suite-src/privateqa/wild275'
dst.mkdir(parents=True,exist_ok=True)
parts=[
 ('eco-ratio-only','EcoOrdinary'),('ancient-native-behavior','AncientNative'),
 ('far-rift-natural','FarOrdinary'),('eco-negative','EcoCounter'),
 ('abyss-refuge','AbyssCounter'),('abyss-conduit','ConduitNative'),('abyss-conch','ConchNative'),
 ('far-rift-behavior','FarCounter')]
for source,name in parts:
 p=root/(source+'-src')/'privateqa/wild275/Wild275Observer.java'
 s=p.read_text()
 s=s.replace('@Mod("riftwild275qa")','').replace('Wild275Observer',name)
 for b in ['bus','b']:
  s=s.replace(b+'.addListener(this::start);','')
 s=s.replace('out("COMPLETE_FOR_STOP")',f'SuiteCoordinator.done("{name}")')
 # Never conflate newly spawned with entities read from prior real save.
 if name in ('EcoOrdinary','FarOrdinary'):
  # Read-only census is distinct from real ordinary Forge NATURAL Finalize+Join.
  marker='void finish(String reason){'
  s=s.replace(marker,'''void census(String phaseName){
     var mobs=w.getEntitiesOfClass(Mob.class,new AABB(anchor).inflate(90),m->ALL.contains(id(m))&&m.isAlive());
     out("SAVED_OR_PRESENT_NATIVE_CENSUS phase="+phaseName+" candidates="+mobs.stream().map(m->id(m)+":"+m.getUUID()+"@"+m.blockPosition()+":spawn="+m.getSpawnType()).toList()+" NOT_NEW_NATURAL_JOIN");
  }
  '''+marker)
  s=s.replace('PHASES[phase].name+"|"+(elapsed<300?"ordinary":elapsed<400?"turnover":"accelerated")','PHASES[phase].name+"|ordinary"')
 if name=='EcoOrdinary':
  s=s.replace('"lantern_jelly","abyss_stalker");','"lantern_jelly","abyss_stalker","wreck_hermit","copper_sentinel","ruin_scavenger");',1)
  s=s.replace('new Phase("crimson",Set.of("blood_sac_crawler","crimson_hunter"),Set.of("crimson"),-28,true)','new Phase("crimson",Set.of("blood_sac_crawler","crimson_hunter"),Set.of("crimson"),-28,true),\n new Phase("abyss",Set.of("lantern_jelly","abyss_stalker","wreck_hermit"),Set.of("deep_ocean","deep_cold_ocean","deep_lukewarm_ocean"),38,false)')
  s=s.replace('if(elapsed>=299){next();return;}','if(elapsed>=450){census(PHASES[phase].name);next();return;}')
 if name=='FarOrdinary':
  # all four biomes were verified FULL in previously saved equal-seed equal-worldgen NBT
  old='if(w.getSeed()==12001&&p.name.equals("starlit"))center=new BlockPos(186,77,-85);'
  s=s.replace(old,old+'\n        else if(w.getSeed()==12001&&p.name.equals("sky"))center=new BlockPos(270,70,-50);\n        else if(w.getSeed()==12001&&p.name.equals("court"))center=new BlockPos(184,73,-40);\n        else if(w.getSeed()==12001&&p.name.equals("void"))center=new BlockPos(218,77,154);')
  # Entire original accelerated/approach part removed. Only normal spawn event listener remains.
  a=s.index('            long elapsed=tick-phaseTick;')
  b=s.index('        }catch(Throwable x)',a)
  s=s[:a]+'''            long elapsed=tick-phaseTick;
            if(elapsed%100==0)out("FARRIFT_PURE_ORDINARY phase="+PHASES[phase].name+" elapsed="+elapsed+" actualNative="+first.keySet()+" placement="+checks);
            if(elapsed>=550){census(PHASES[phase].name);next();return;}
'''+s[b:]
 (dst/(name+'.java')).write_text(s)
# A single event loop: registered test observers start only on handoff and all own separate actual player connections.
(dst/'SuiteCoordinator.java').write_text('''package privateqa.wild275;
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
''')
