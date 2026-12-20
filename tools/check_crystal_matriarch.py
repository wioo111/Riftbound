"""Inspect assets, Java parser, and actual stand-alone PrismMath source. No Forge tests."""
import json
from pathlib import Path
import os
import shutil
import subprocess
import tempfile
from PIL import Image

ROOT=Path(__file__).resolve().parents[1]
R=ROOT/'src/main/resources'
A=R/'assets/riftstrata'
PKG=ROOT/'src/main/java/dev/riftstrata/matriarch'
ID='crystal_matriarch'


def read(path):
    return json.loads(path.read_text())


def geometry():
    tex=Image.open(A/f'textures/entity/{ID}.png')
    glow=Image.open(A/f'textures/entity/{ID}_glowmask.png')
    assert tex.size==glow.size and glow.getbbox()
    all_names=None
    cubes=[]
    for suffix in ('','_broken'):
        g=read(A/f'geo/{ID}{suffix}.geo.json')['minecraft:geometry'][0]
        assert tex.size==(g['description']['texture_width'],g['description']['texture_height'])
        names=set()
        area=set()
        for b in g['bones']:
            assert b['name'] not in names and ('parent' not in b or b['parent'] in names)
            names.add(b['name'])
            for c in b['cubes']:
                x,y=c['uv']; w,h,d=c['size']
                assert x+2*(w+d)<=tex.width and y+h+d<=tex.height
                pixels={(u,v) for u in range(x,x+2*(w+d)) for v in range(y,y+h+d)}
                assert not pixels&area
                area.update(pixels)
        cubes.append(sum(len(b['cubes']) for b in g['bones']))
        if all_names is not None: assert names==all_names
        all_names=names
    assert cubes[0]>cubes[1]>0 and len(all_names)>=15
    anim=read(A/f'animations/{ID}.animation.json')['animations']
    for branch,ticks in {'pulse':24,'reflect':34,'sweep':18,'broken':28,'death':20}.items():
        assert abs(anim[branch]['animation_length']*20-ticks)<1e-6
    assert set(anim)=={'idle','pulse','reflect','sweep','open','broken','death'}
    for a in anim.values():
        assert set(a['bones']) <= all_names
        for channels in a['bones'].values():
            for frames in channels.values():
                keys=sorted(frames,key=float)
                assert float(keys[0])==0 and float(keys[-1])==a['animation_length']
                if a['loop']: assert frames[keys[0]]==frames[keys[-1]]
    sounds=read(ROOT/'docs/bosses/crystal_matriarch/sounds-integration.json')
    for event in sounds.values():
        for cue in event['sounds']:
            assert (A/f'sounds/{cue.split(":")[1]}.ogg').read_bytes().startswith(b'OggS')
    loot=read(R/f'data/riftstrata/loot_tables/entities/{ID}.json')
    assert all(pool['conditions']==[{'condition':'minecraft:killed_by_player'}] for pool in loot['pools'])
    assert {item['name'] for p in loot['pools'] for item in p['entries']}=={'minecraft:amethyst_shard','minecraft:echo_shard'}
    path=R/f'data/riftstrata/advancements/defeat_{ID}.json'
    assert read(path)['criteria']['kill']['conditions']['entity']['type']==f'riftstrata:{ID}'
    print(f'asset schema: {len(all_names)} bones, {cubes[0]} intact/{cubes[1]} damaged cubes, 7 clips, 3 sounds, loot/advancement PASS')


def jvm():
    home=os.environ.get('JAVA_HOME')
    java=str(Path(home)/'bin/java') if home else shutil.which('java')
    javac=str(Path(home)/'bin/javac') if home else shutil.which('javac')
    assert java and javac, 'Use JAVA_HOME=<Java 17 JDK>'
    parser='''
import javax.tools.*;
import com.sun.source.util.JavacTask;
import java.util.List;
import java.util.Arrays;
public class ParseOnly {
  public static void main(String[] a) throws Exception {
    var javac=ToolProvider.getSystemJavaCompiler();
    var diagnostics=new DiagnosticCollector<JavaFileObject>();
    try(var files=javac.getStandardFileManager(diagnostics,null,null)){
      var task=(JavacTask) javac.getTask(null,files,diagnostics,List.of("-proc:none"),null,
            files.getJavaFileObjectsFromStrings(Arrays.asList(a)));
      for(var unit:task.parse()) if(unit==null) throw new IllegalStateException("missing unit");
      for(var d:diagnostics.getDiagnostics()) if(d.getKind()==Diagnostic.Kind.ERROR) throw new IllegalStateException(d.toString());
    }
    System.out.println("Java syntax only: "+a.length+" source files PASS");
  }
}
'''
    checks='''
package dev.riftstrata.matriarch;
import static dev.riftstrata.matriarch.PrismMath.*;
public final class PrismProbe {
    public static void main(String[] args) {
        var east=new Point(1,0,0);
        var up=new Point(0,1,0);
        var zero=new Point(0,0,0);
        assert reflected(new Point(1,-1,0),up).sub(new Point(1,1,0)).lengthSq()<1e-9;
        for(int i=-45;i<=45;i++) {
            var facet=new Point(i*.01,1,2);
            var target=new Point(3,0,i*.02);
            var ray=outgoing(zero,facet,target);
            assert ray.sub(target.sub(facet).unit()).lengthSq()<1e-9;
        }
        assert Math.abs(segmentDistanceSq(new Point(0,1,0),zero,east)-1)<1e-9;
        assert segmentDistanceSq(new Point(.5,.3,0),zero,east)<.66*.66;
        assert segmentDistanceSq(new Point(.5,.8,0),zero,east)>.66*.66;
        assert segmentDistanceSq(new Point(2,0,0),zero,east)==1;
        assert segmentDistanceSq(east,zero,zero)==1;
        assert nearestOnSegment(new Point(2,0,0),zero,east).equals(east);
        assert nearestOnSegment(new Point(-2,0,0),zero,east).equals(zero);
        assert nearestOnSegment(new Point(.5,1,0),zero,east).equals(new Point(.5,0,0));
        // A pane occupies x=1 to 1.0625. Mock only 1D intersection here; Minecraft's voxel clip is tested separately.
        var clipped=new Point(1,0,0);
        var behind=new Point(1.22,.2,0);
        var front=new Point(.80,.2,0);
        var behindSample=incidentSample(behind,zero,clipped,.66);
        var frontSample=incidentSample(front,zero,clipped,.66);
        assert behindSample!=null && behindSample.x()<1 && behind.x()>1.0625;
        assert frontSample!=null && frontSample.x()<1 && front.x()<1;
        assert incidentSample(new Point(1,.68,0),zero,clipped,.66)==null;
        assert incidentSample(new Point(1,.65,0),zero,clipped,.66).x()<1;
        System.out.println("PrismMath JVM: 91 aims, reflection angle, 5 distances, 3 nearest points, 4 thin-pane/radius cases PASS (model, not Forge)");
    }
}
'''
    with tempfile.TemporaryDirectory(prefix='matriarch-check-') as tmp:
        t=Path(tmp); (t/'ParseOnly.java').write_text(parser); (t/'PrismProbe.java').write_text(checks)
        subprocess.run([java,str(t/'ParseOnly.java'),*map(str,sorted(PKG.glob('*.java')))],check=True)
        subprocess.run([javac,'-d',tmp,str(PKG/'PrismMath.java'),str(t/'PrismProbe.java'),
                        str(PKG/'CavernRitualSite.java'),str(ROOT/'tools/fixtures/matriarch/CavernProbe.java')],check=True)
        subprocess.run([java,'-ea','-cp',tmp,'dev.riftstrata.matriarch.PrismProbe'],check=True)
        subprocess.run([java,'-ea','-cp',tmp,'dev.riftstrata.matriarch.CavernProbe'],check=True)


if __name__=='__main__':
    geometry()
    jvm()
