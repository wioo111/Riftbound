import argparse
from pathlib import Path
import re,subprocess,tempfile
p=argparse.ArgumentParser(description="Replay production authored-footprint admission with Java 17 and typed Forge NBT")
p.add_argument('--source',required=True,type=Path)
p.add_argument('--old-fixture',required=True,type=Path)
p.add_argument('--new-fixture',required=True,type=Path)
p.add_argument('--classpath',required=True)
p.add_argument('--java',default='java')
args=p.parse_args()
src=args.source.read_text(encoding='utf8')
def method(name):
 m=re.search(r"(?:private )?static boolean "+name+r"\(",src)
 start=src.index("{",m.end());depth=1
 for i in range(start+1,len(src)):
  depth+=(src[i]=='{')-(src[i]=='}')
  if depth==0:return src[m.start():i+1]
 raise ValueError(name)
constants=re.search(r"private static final Set<String> NORTH_RUBBLE=Set.of\(.*?;",src,re.S).group(0)
java='''import java.io.File;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
class Probe {
'''+constants+'\n'+'\n'.join(method(x) for x in ['sidePassage','authoredFootprint'])+'''
 static int n;
 static void check(boolean b){n++;if(!b)throw new AssertionError("Case "+n);}
 public static void main(String[] x)throws Exception {
  var old=NbtIo.readCompressed(new File(x[0]));var now=NbtIo.readCompressed(new File(x[1]));
  check(!authoredFootprint(old));check(authoredFootprint(now));
  int floors=0,route=0;
  var list=now.getList("blocks",Tag.TAG_COMPOUND);
  var loot=now.copy();var l=loot.getList("blocks",Tag.TAG_COMPOUND);
  for(int i=0;i<list.size();i++){
   var pos=list.getCompound(i).getList("pos",Tag.TAG_INT);
   int a=pos.getInt(0),b=pos.getInt(1),c=pos.getInt(2);
   if(b==0)floors++;
   if(sidePassage(a,c)){check(b==0&&Math.max(Math.abs(a-8),Math.abs(c-9))>=3);route++;}
   if(a==5&&b==1&&c==12)l.getCompound(i).getCompound("nbt").putString("LootTable","minecraft:empty");
  }
  check(floors==49);check(route==10);check(!authoredFootprint(loot));
  var missing=now.copy();var m=missing.getList("blocks",Tag.TAG_COMPOUND);
  for(int i=0;i<m.size();i++){
   if(m.getCompound(i).getList("pos",Tag.TAG_INT).getInt(1)==0){m.remove(i);break;}
  }
  check(!authoredFootprint(missing));
  System.out.println(n+" production court typed NBT cases pass");
 }
}'''
with tempfile.TemporaryDirectory(prefix='riftstrata-court-r3-') as tmp:
 f=Path(tmp)/'Probe.java';f.write_text(java,encoding='utf8')
 subprocess.run([args.java,'--class-path',args.classpath,str(f),str(args.old_fixture),str(args.new_fixture)],timeout=65,check=True)

