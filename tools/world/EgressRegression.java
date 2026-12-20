package dev.riftstrata.world.landforms;
final class EgressRegression {
    public static void main(String[] args) {
        int asserts=0;
        if(!CaveCascadeShape.ready((x,y,z)->true,(x,y,z)->true,(x,y,z)->true))
            throw new AssertionError("open reference");
        asserts++;
        for(int side:new int[]{-1,1}) {
            if(!CaveCascadeShape.ready((x,y,z)->z*side>=-1,(x,y,z)->true,(x,y,z)->true))
                throw new AssertionError("open one-sided route " + side);
            asserts++;
            for(int end:new int[]{-3,4}) for(int lane:new int[]{2,3}) for(int blocked:new int[]{-1,0,1}) {
                int zz=side*lane;
                CaveCascadeShape.Check dry=(x,y,z)->z*side>=-1 && !(x==end&&y==blocked&&z==zz);
                CaveCascadeShape.Check supported=(x,y,z)->!(x==end&&y==blocked&&z==zz);
                if(CaveCascadeShape.ready(dry,supported,(x,y,z)->true))
                    throw new AssertionError("accepted dead endpoint " + side + ":"+end+":"+lane+":"+blocked);
                asserts++;
            }
        }
        for(int end:new int[]{-3,4}) {
            if(!CaveCascadeShape.ready((x,y,z)->true,(x,y,z)->true,(x,y,z)->!(x==end&&Math.abs(z)==2)))
                throw new AssertionError("closed safe routes at a biome border");
            asserts++;
        }
        if(CaveCascadeShape.ready((x,y,z)->true,(x,y,z)->true,(x,y,z)->x!=0||y!=0||z!=0))
            throw new AssertionError("accepted wrong-host centre");
        asserts++;
        for(int x=0;x<16;x++) for(int z=0;z<16;z++) if(CaveCascadeShape.fits(x,z)) {
            if(x-3<0||x+4>=16||z-3<0||z+3>=16) throw new AssertionError("escaped center chunk");
            asserts++;
        }
        System.out.println("PASS "+asserts+" assertions: endpoint air/support, centre host, crossing controls, same-chunk origins");
    }
}
