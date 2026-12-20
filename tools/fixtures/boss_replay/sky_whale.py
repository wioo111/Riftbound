"""Test exact Java method bodies with deterministic adapters, outside the mod.

Requires Python 3 and a Java 17 'java' executable. From the repository root:
    python tools/fixtures/boss_replay/sky_whale.py
These small tests do not start Forge or Minecraft or test audiovisual output.
"""
import argparse
import re
import subprocess
import tempfile
from pathlib import Path

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("--root", default=".", type=Path)
parser.add_argument("--java", default="java")
args = parser.parse_args()
source = args.root / "src/main/java/dev/riftstrata"

def method(path, signature):
    src = (source / path).read_text(encoding="utf-8")
    found = list(re.finditer(re.escape(signature), src))
    if len(found) != 1:
        raise ValueError(f"{path}: expected exactly one {signature}")
    start = found[0].start()
    opening = src.index("{", start)
    depth = 1
    for i in range(opening+1, len(src)):
        if src[i] == "{":
            depth += 1
        elif src[i] == "}":
            depth -= 1
        if depth == 0:
            return src[start:i+1]
    raise ValueError(f"{path}: could not extract {signature}")

def run(java):
    with tempfile.TemporaryDirectory(prefix="riftstrata-boss-probe-") as tmp:
        path = Path(tmp) / "Probe.java"
        path.write_text(java, encoding="utf-8")
        result = subprocess.run([args.java, "--source", "17", str(path)], check=True, timeout=45)
        assert result.returncode == 0

whale = "boss/skywhale/SkyWhale.java"
ground = method("boss/skywhale/SkyWhaleContent.java", "static boolean usableGround(")
rear = method(whale, "static boolean rearWindow(")
damage = method(whale, "@Override public boolean hurt(")
run(r"""
class Probe {
    record BlockPos(int x, int y, int z) {
        int getY(){return y;}
        BlockPos offset(int dx,int dy,int dz){return new BlockPos(x+dx,y+dy,z+dz);}
        BlockPos above(){return above(1);}
        BlockPos above(int n){return offset(0,n,0);}
    }
    enum Blocks { END_STONE, MOSS_BLOCK, COBBLED_DEEPSLATE, SMOOTH_BASALT, WATER, AIR, BRICK }
    record BlockState(Blocks b){
        boolean is(Blocks block){return b==block;} boolean isAir(){return b==Blocks.AIR;}
    }
    record Vec3(double x,double y,double z) {
        Vec3 multiply(double a,double b,double c){return new Vec3(x*a,y*b,z*c);}
        Vec3 subtract(Vec3 v){return new Vec3(x-v.x,y-v.y,z-v.z);}
        Vec3 add(double a,double b,double c){return new Vec3(x+a,y+b,z+c);}
        Vec3 scale(double a){return multiply(a,a,a);}
        double dot(Vec3 v){return x*v.x+y*v.y+z*v.z;}
        Vec3 normalize(){double n=Math.sqrt(dot(this)); return n==0?this:scale(1/n);}
    }
    static class ParticleTypes { static final Object END_ROD=new Object(); }
    static class SoundEvents { static final Object AMETHYST_BLOCK_CHIME=new Object(); }
    static class ServerLevel {
        Blocks floor=Blocks.END_STONE;
        BlockPos unloaded, outside, blocked;
        int particles;
        class Border { boolean isWithinBounds(BlockPos p){return !p.equals(outside);} }
        Border getWorldBorder(){return new Border();}
        boolean hasChunkAt(BlockPos p){return unloaded==null||p.x()!=unloaded.x()||p.z()!=unloaded.z();}
        int getMinBuildHeight(){return 0;} int getMaxBuildHeight(){return 80;}
        BlockState getBlockState(BlockPos p){
            if(!hasChunkAt(p)) throw new AssertionError("read from unloaded column");
            return new BlockState(p.equals(blocked)?Blocks.BRICK:p.y()==29?floor:Blocks.AIR);
        }
        void sendParticles(Object kind,double x,double y,double z,int n,double dx,double dy,double dz,double speed){particles+=n;}
    }
    static class Entity {
        Vec3 at; Entity(Vec3 a){at=a;} Vec3 position(){return at;}
    }
    static class LivingEntity extends Entity {
        LivingEntity(Vec3 a){super(a);} Vec3 getEyePosition(){return at.add(0,1.6,0);}
    }
    record DamageSource(Entity direct) { Entity getDirectEntity(){return direct;} }
    static class Parent {
        float health=200,amount; boolean accept=true, losing=true; int sounds;
        float getHealth(){return health;}
        public boolean hurt(DamageSource s,float n){amount=n;if(accept&&losing)health-=n;return accept;}
        void playSound(Object s,float volume,float pitch){sounds++;}
    }
    static class Whale extends Parent {
        static final int PHASE=0,CLOUD=4,RECOVER=3;
        static class Data { int state=RECOVER; int get(int key){return state;} }
        Data entityData=new Data(); ServerLevel world=new ServerLevel();
        boolean weakPointOpen(){return entityData.state==RECOVER;}
        Object level(){return world;} Vec3 getLookAngle(){return new Vec3(0,0,1);}
        Vec3 position(){return new Vec3(0,0,0);} float getBbHeight(){return 2.55f;}
""" + rear + damage + r"""
    }
""" + ground + r"""
    static int count;
    static void check(boolean ok){if(!ok)throw new AssertionError("Case "+(count+1));count++;}
    static void hit(Whale w, DamageSource src,float expected,boolean result,int cues){
        check(w.hurt(src,10)==result&&Math.abs(w.amount-expected)<.001f&&w.sounds==cues&&w.world.particles==cues*6);
    }
    public static void main(String[] argv){
        ServerLevel w=new ServerLevel();BlockPos p=new BlockPos(0,30,0),edge=new BlockPos(3,29,3);
        for(Blocks b:new Blocks[]{Blocks.END_STONE,Blocks.MOSS_BLOCK,Blocks.COBBLED_DEEPSLATE,Blocks.SMOOTH_BASALT}){w.floor=b;check(usableGround(w,p));}
        for(Blocks b:new Blocks[]{Blocks.AIR,Blocks.WATER,Blocks.BRICK}){w.floor=b;check(!usableGround(w,p));}
        w.floor=Blocks.END_STONE;
        w.unloaded=edge;check(!usableGround(w,p));w.unloaded=null;
        w.outside=edge;check(!usableGround(w,p));w.outside=null;
        w.blocked=edge.above();check(!usableGround(w,p));w.blocked=edge.above(2);check(!usableGround(w,p));w.blocked=null;
        check(!usableGround(w,new BlockPos(0,0,0)));check(!usableGround(w,new BlockPos(0,79,0)));
        DamageSource rear=new DamageSource(new LivingEntity(new Vec3(0,0,-2))), front=new DamageSource(new LivingEntity(new Vec3(0,0,2)));
        hit(new Whale(),rear,16.5f,true,1);
        hit(new Whale(),front,10,true,0);
        hit(new Whale(),new DamageSource(new Entity(new Vec3(0,.79,-2))),10,true,0);
        hit(new Whale(),new DamageSource(null),10,true,0);
        Whale rejected=new Whale(); rejected.accept=false;hit(rejected,rear,16.5f,false,0);
        Whale noHealthDrop=new Whale();noHealthDrop.losing=false;hit(noHealthDrop,rear,16.5f,true,0);
        Whale cloud=new Whale();cloud.entityData.state=4;hit(cloud,rear,6,true,0);
        System.out.println(count+" Sky Whale method cases passed (no Forge process)");
    }
}
""")
