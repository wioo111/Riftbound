"""Check exact Sky Whale source methods with bounded Java 17 fakes (not a Forge run)."""
import argparse
from pathlib import Path
import subprocess
from tempfile import TemporaryDirectory

ROOT = Path(__file__).resolve().parents[1]
PATH = ROOT / "src/main/java/dev/riftstrata/boss/skywhale"


def method(text, signature):
    i = text.index(signature)
    start = text.index("{", i)
    depth = 1
    end = start + 1
    while depth:
        depth += (text[end] == "{") - (text[end] == "}")
        end += 1
    return text[i:end]


STUBS = """
public class WhaleReplay {
    static int cases;
    static void need(boolean pass,String what) {
        if (!pass) throw new AssertionError(what);
        cases++;
    }
    record BlockPos(int x,int y,int z) {
        int getY(){return y;}
        BlockPos offset(int a,int b,int c){return new BlockPos(x+a,y+b,z+c);}
        BlockPos above(){return offset(0,1,0);}
        BlockPos above(int n){return offset(0,n,0);}
    }
    enum Blocks { END_STONE,MOSS_BLOCK,COBBLED_DEEPSLATE,SMOOTH_BASALT,SAND,AIR }
    record State(Blocks block) {
        boolean is(Blocks want){return block==want;}
        boolean isAir(){return block==Blocks.AIR;}
    }
    static class ServerLevel {
        int boundary=10, min=-64, max=320, floorY=49, reads, particles;
        Blocks surface=Blocks.END_STONE;
        BlockPos unloaded, blocked, hole;
        int getMinBuildHeight(){return min;}
        int getMaxBuildHeight(){return max;}
        ServerLevel getWorldBorder(){return this;}
        boolean isWithinBounds(BlockPos pos){return Math.abs(pos.x)<boundary&&Math.abs(pos.z)<boundary;}
        boolean hasChunkAt(BlockPos pos){return !pos.equals(unloaded);}
        State getBlockState(BlockPos p){
            if(!hasChunkAt(p)||!isWithinBounds(p)||p.y<min||p.y>=max)
                throw new AssertionError("unexpected block read "+p);
            reads++;
            return new State(p.equals(blocked)||p.equals(hole)?p.equals(blocked)?Blocks.SAND:Blocks.AIR:
                p.y==floorY?surface:Blocks.AIR);
        }
        void sendParticles(Object type,double x,double y,double z,int count,double a,double b,double c,double v){
            need(type==ParticleTypes.END_ROD&&count==6,"one six-particle end rod signal");
            need(y>1&&z<0,"cue anchored at rear and above foot");particles++;
        }
    }
    static class Vec3 {
        final double x,y,z;
        Vec3(double x,double y,double z){this.x=x;this.y=y;this.z=z;}
        Vec3 add(double a,double b,double c){return new Vec3(x+a,y+b,z+c);}
        Vec3 subtract(Vec3 o){return add(-o.x,-o.y,-o.z);}
        Vec3 multiply(double a,double b,double c){return new Vec3(x*a,y*b,z*c);}
        Vec3 scale(double a){return multiply(a,a,a);}
        double dot(Vec3 o){return x*o.x+y*o.y+z*o.z;}
        Vec3 normalize(){double d=Math.sqrt(dot(this));return d==0?this:scale(1/d);}
    }
    record DamageSource(Entity direct) {Entity getDirectEntity(){return direct;}}
    static class Entity {
        Vec3 p;
        Entity(Vec3 v){p=v;}
        Vec3 position(){return p;}
    }
    static class LivingEntity extends Entity {
        LivingEntity(Vec3 pos){super(pos);}
        Vec3 getEyePosition(){return p.add(0,1.6,0);}
    }
    static class BaseMob {
        float health=20, raw;
        boolean refuse, absorb;
        Object world=new ServerLevel();
        float getHealth(){return health;}
        Object level(){return world;}
        public boolean hurt(DamageSource damage,float amount){
            raw=amount;
            if(refuse)return false;
            if(!absorb)health-=amount;
            return true;
        }
    }
    static class Data {
        int phase;
        int get(int key){return phase;}
    }
    static class ParticleTypes {static final Object END_ROD=new Object();}
    static class SoundEvents {static final Object AMETHYST_BLOCK_CHIME=new Object();}
    static class Whale extends BaseMob {
        static final int PHASE=1, CLOUD=2;
        boolean open;
        int sounds;
        final Data entityData=new Data();
        boolean weakPointOpen(){return open;}
        Vec3 position(){return new Vec3(0,0,0);}
        Vec3 getLookAngle(){return new Vec3(0,0,1);}
        float getBbHeight(){return 2.55f;}
        void playSound(Object sound,float volume,float pitch) {
            need(sound==SoundEvents.AMETHYST_BLOCK_CHIME,"amethyst chime only"); sounds++;
        }
        REAR_WINDOW
        HURT
    }
    GROUND

    static void land() {
        var g=new ServerLevel(); var site=new BlockPos(0,50,0);
        for (var b:new Blocks[]{Blocks.END_STONE,Blocks.MOSS_BLOCK,Blocks.COBBLED_DEEPSLATE,Blocks.SMOOTH_BASALT}){
            g.surface=b;g.reads=0;
            need(groundProblem(g,site)==null&&g.reads==147,"admit complete "+b);
        }
        g.surface=Blocks.SAND;need("floor".equals(groundProblem(g,site)),"reject sand");
        g.surface=Blocks.MOSS_BLOCK;g.hole=new BlockPos(3,49,3);
        need("floor".equals(groundProblem(g,site)),"corner hole");
        g.hole=null;g.blocked=new BlockPos(3,51,3);
        need("headroom".equals(groundProblem(g,site)),"2nd block obstructed");
        g.blocked=null;g.unloaded=new BlockPos(-3,49,-3);g.reads=0;
        need("unloaded".equals(groundProblem(g,site))&&g.reads==0,"unloaded avoids block reads");
        g.unloaded=null;g.boundary=3;g.reads=0;
        need("floor".equals(groundProblem(g,site))&&g.reads==0,"outside world border avoids block reads");
        g.boundary=10;
        need("floor".equals(groundProblem(g,new BlockPos(0,-64,0)))&&g.reads==0,"lower bound");
        need("headroom".equals(groundProblem(g,new BlockPos(0,319,0)))&&g.reads==0,"top second block outside");
        g.floorY=317;need(groundProblem(g,new BlockPos(0,318,0))==null,"highest usable two-block column");
    }
    static void hit(String what,boolean open,boolean reject,boolean absorb,boolean cloud,Entity direct,
                    float wantRaw,int wantSignal,boolean wantReturn,boolean serverSide) {
        var w=new Whale(); w.open=open;w.refuse=reject;w.absorb=absorb;w.entityData.phase=cloud?Whale.CLOUD:0;
        var s=(ServerLevel)w.world;
        if(!serverSide)w.world=new Object();
        boolean returned=w.hurt(new DamageSource(direct),4f);
        need(Math.abs(w.raw-wantRaw)<.0001f,what+" damage unchanged");
        need(w.sounds==wantSignal&&s.particles==wantSignal,what+" cue count");
        need(returned==wantReturn,what+" vanilla result preserved");
    }
    static void combat() {
        var rear=new LivingEntity(new Vec3(0,0,-2));var front=new LivingEntity(new Vec3(0,0,2));
        var below=new LivingEntity(new Vec3(0,-1,-2));
        hit("rear",true,false,false,false,rear,6.6f,1,true,true);
        hit("front",true,false,false,false,front,4f,0,true,true);
        hit("below eye",true,false,false,false,below,4f,0,true,true);
        hit("closed",false,false,false,false,rear,4f,0,true,true);
        hit("cloud",false,false,false,true,rear,2.4f,0,true,true);
        hit("absorption",true,false,true,false,rear,6.6f,0,true,true);
        hit("rejected",true,true,false,false,rear,6.6f,0,false,true);
        hit("non-server",true,false,false,false,rear,6.6f,0,true,false);
        hit("no attacker",true,false,false,false,null,4f,0,true,true);
        hit("real direct projectile high",true,false,false,false,new Entity(new Vec3(0,.8,-2)),6.6f,1,true,true);
        hit("direct projectile too low",true,false,false,false,new Entity(new Vec3(0,.79,-2)),4f,0,true,true);
    }
    public static void main(String[] argv){
        if(argv.length==0||argv[0].equals("land"))land();
        if(argv.length==0||argv[0].equals("combat"))combat();
        System.out.println("SKY_WHALE_SOURCE_ASSERTIONS="+cases);
    }
}
"""


def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source",type=Path,default=PATH)
    parser.add_argument("--java",default="java")
    parser.add_argument("--case",choices=["land","combat"])
    a=parser.parse_args()
    w=(a.source/"SkyWhale.java").read_text(encoding="utf-8")
    c=(a.source/"SkyWhaleContent.java").read_text(encoding="utf-8")
    full=STUBS.replace("REAR_WINDOW",method(w,"static boolean rearWindow("))
    full=full.replace("HURT",method(w,"@Override public boolean hurt("))
    full=full.replace("GROUND",method(c,"private static String groundProblem("))
    with TemporaryDirectory(prefix="sky-whale-source-",dir=Path.cwd()) as tmp:
        p=Path(tmp); f=p/"WhaleReplay.java";f.write_text(full,encoding="utf-8")
        subprocess.run([a.java,"-Xmx128m","-XX:-UsePerfData","-XX:ActiveProcessorCount=1",
            "-Duser.home="+str(p),"-Djava.io.tmpdir="+str(p),str(f),
            *([a.case] if a.case else [])],check=True,cwd=p)


if __name__=="__main__":
    main()
