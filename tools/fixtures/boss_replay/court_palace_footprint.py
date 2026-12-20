"""Validate the production Court footprint predicate using Java 17 and mapped Forge dependencies.

Set the project's mapped Forge runtime classpath and pass the old failing and new passing
structure files. No game process is started.
"""
import argparse
from pathlib import Path
import re
import subprocess
import tempfile

p=argparse.ArgumentParser(description=__doc__)
p.add_argument("--source",required=True,type=Path)
p.add_argument("--old-fixture",required=True,type=Path)
p.add_argument("--new-fixture",required=True,type=Path)
p.add_argument("--classpath",required=True)
p.add_argument("--java",default="java")
args=p.parse_args()
src=args.source.read_text(encoding="utf-8")

def method(name):
    m=re.search(r"(?:private )?static boolean "+name+r"\(",src)
    start=src.index("{",m.end())
    depth=1
    for i in range(start+1,len(src)):
        depth += (src[i]=="{")-(src[i]=="}")
        if depth==0:
            return src[m.start():i+1]
    raise ValueError(name)

java=("""
import java.io.File;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
class Probe {
"""+ (
re.search(r"private static final Set<String> NORTH_RUBBLE=Set.of\(.*?;",src,re.S).group(0)+"\n"+
"\n".join(method(n) for n in ("padFloor","bypassFloor","authoredFootprint")))+r"""
    static int n;
    static void check(boolean b){n++;if(!b)throw new AssertionError("Case "+n);}
    public static void main(String[] xs) throws Exception {
        CompoundTag before=NbtIo.readCompressed(new File(xs[0]));
        CompoundTag after=NbtIo.readCompressed(new File(xs[1]));
        check(!authoredFootprint(before));
        check(authoredFootprint(after));
        int floor=0; for(int x=-1;x<=17;x++)for(int z=-1;z<=19;z++) if(padFloor(x,z)||bypassFloor(x,z))floor++;
        check(floor==67);
        var missing=after.copy();missing.getList("blocks",Tag.TAG_COMPOUND).remove(79);
        check(!authoredFootprint(missing));
        var wrongPrize=after.copy(); var list=wrongPrize.getList("blocks",Tag.TAG_COMPOUND);
        for(int i=0;i<list.size();i++) {
            var item=list.getCompound(i);var pos=item.getList("pos",Tag.TAG_INT);
            if(pos.getInt(0)==10&&pos.getInt(1)==1&&pos.getInt(2)==12)
                item.getCompound("nbt").putString("LootTable","minecraft:empty");
        }
        check(!authoredFootprint(wrongPrize));
        System.out.println(n+" production footprint cases on typed Forge NBT passed");
    }
}
""")
with tempfile.TemporaryDirectory(prefix="riftstrata-palace-java-") as d:
    check=Path(d)/"Probe.java"
    check.write_text(java,encoding="utf-8")
    res=subprocess.run([args.java,"--class-path",args.classpath,str(check),str(args.old_fixture),str(args.new_fixture)],timeout=55)
    if res.returncode: raise SystemExit(res.returncode)
