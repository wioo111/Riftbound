package dev.riftstrata.world.landforms;

/** Three sparse light-bearing shrubs; retain a two-way dry corridor at foot/head height. */
final class FluorescentGladePlan {
    enum Part { LOG, LIGHT, LEAVES }
    @FunctionalInterface interface Cell { boolean test(int x, int y, int z); }
    @FunctionalInterface interface Write { boolean put(int x,int y,int z,Part part); }
    private static final int[][] SHRUBS = {{-3,-3,1},{3,-2,1},{0,3,-1}};
    private FluorescentGladePlan() {}

    static boolean inCenter(int x,int z,int cx,int cz) {
        return x >> 4 == cx && z >> 4 == cz && fits(x & 15,z & 15);
    }
    // The +/-4 block probes also keep the biome zoomer halo in this chunk.
    static boolean fits(int x,int z) { return x >= 6 && x <= 9 && z >= 6 && z <= 9; }
    static boolean fresh(boolean upgrading,boolean starts,boolean references) {
        return !upgrading && !starts && !references;
    }
    static Part part(int x,int y,int z) {
        for (int[] root:SHRUBS) {
            int u=x-root[0], v=z-root[1], face=root[2];
            if(u==0 && v==0 && y>=0 && y<=2) return Part.LOG;
            if(u==0 && v==face && y==1) return Part.LIGHT;
            if(y==3 && Math.abs(u)+Math.abs(v)<=1
                    || y==4 && u==0 && v==0) return Part.LEAVES;
        }
        return null;
    }
    static boolean ready(Cell footing,Cell dryAir) {
        // Walkable orthogonal connectivity in the original fixed 9x2 strip.
        // Each row may switch sides only where both adjacent cells are safe.
        int reached=3;
        for(int x=-4;x<=4;x++) {
            int safe=0;
            for(int z=0;z<=1;z++)
                if(footing.test(x,-1,z)&&dryAir.test(x,0,z)&&dryAir.test(x,1,z))
                    safe|=1<<z;
            reached&=safe;
            if(reached==0)return false;
            if(safe==3)reached=3;
        }
        for(int[] p:SHRUBS) if(!footing.test(p[0],-1,p[1])) return false;
        return visits((x,y,z,k) -> dryAir.test(x,y,z));
    }
    static boolean visits(Write write) {
        for(int x=-4; x<=4; x++) for(int z=-4; z<=4; z++) for(int y=0; y<=4; y++) {
            Part p=part(x,y,z);
            if(p!=null && !write.put(x,y,z,p)) return false;
        }
        return true;
    }
}
