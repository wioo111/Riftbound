package dev.riftstrata.world.landforms;
import java.util.HashSet;
import java.util.Set;
public final class CaveCascadeConnectivityCheck {
    record P(int x,int z) {}
    static void need(boolean b,String s){if(!b)throw new AssertionError(s);}
    static void verify(Set<P> standing,boolean expected,String name){
        CaveCascadeShape.Check dry=(x,y,z)->standing.contains(new P(x,z))&&(y==0||y==1)
            ||(Math.abs(x)+Math.abs(z)==1 && (y==1||y==2))
            ||(x==0&&z==0&&y>=0&&y<=3);
        CaveCascadeShape.Check support=(x,y,z)->y==-1&&standing.contains(new P(x,z));
        need(CaveCascadeShape.ready(dry,support,(x,y,z)->true),name+" old ready");
        need(CaveCascadeShape.preservesFlatThroughRoutes(dry,support)==expected,name+" new verdict");
    }
    public static void main(String[] args){
        Set<P> bad=new HashSet<>();
        for(int x=-4;x<=4;x++)bad.add(new P(x,0));
        for(int x=-2;x<=2;x++)bad.add(new P(x,2));
        verify(bad,false,"isolated supported side with severed through route");
        Set<P> good=new HashSet<>(bad);good.add(new P(-2,1));good.add(new P(2,1));
        verify(good,true,"connected side bypass");
        Set<P> niche=new HashSet<>();niche.add(new P(0,0));for(int x=-2;x<=2;x++)niche.add(new P(x,2));
        verify(niche,true,"single alcove no old through route");
        System.out.println("six exact source assertions PASS");
    }
}
