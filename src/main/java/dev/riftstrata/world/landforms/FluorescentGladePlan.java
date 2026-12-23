package dev.riftstrata.world.landforms;

/** Three sparse light-bearing shrubs; retain a two-way dry corridor at foot/head height. */
final class FluorescentGladePlan {
    enum Part { LOG, LIGHT, LEAVES }
    @FunctionalInterface interface Cell { boolean test(int x, int y, int z); }
    @FunctionalInterface interface Write { boolean put(int x,int y,int z,Part part); }
    @FunctionalInterface interface Site<T> { T probe(int x,int z); }
    private static final int[][] FALLBACK = {{6,6},{9,6},{9,9},{6,9}};
    private static final int[][] SHRUBS = {{-3,-3,1},{3,-2,1},{0,3,-1}};
    private FluorescentGladePlan() {}

    static boolean inCenter(int x,int z,int cx,int cz) {
        return x >> 4 == cx && z >> 4 == cz && fits(x & 15,z & 15);
    }
    // The +/-4 block probes also keep the biome zoomer halo in this chunk.
    static boolean fits(int x,int z) { return x >= 6 && x <= 9 && z >= 6 && z <= 9; }
    static <T> T firstSite(int x,int z,int cx,int cz,Site<T> check) {
        if ((x >> 4) != cx || (z >> 4) != cz) return null;
        if (fits(x & 15,z & 15)) {
            var original=check.probe(x,z);
            if(original!=null) return original;
        }
        // Order the four insets from the original quadrant without drawing any new random value.
        int first=(z&8)==0 ? ((x&8)==0?0:1) : ((x&8)==0?3:2);
        for(int i=0;i<FALLBACK.length;i++){
            var corner=FALLBACK[(first+i)&3];
            int u=(cx<<4)+corner[0],v=(cz<<4)+corner[1];
            if(u==x && v==z)continue;
            var candidate=check.probe(u,v);
            if(candidate!=null)return candidate;
        }
        return null;
    }
    static int rotX(int x,int z,int turn) {
        return switch(turn) {case 1 -> -z; case 2 -> -x; case 3 -> z; default -> x;};
    }

    static int rotZ(int x,int z,int turn) {
        return switch(turn) {case 1 -> x; case 2 -> -z; case 3 -> -x; default -> z;};
    }

    static boolean fresh(boolean upgrading,boolean starts,boolean references) {
        return !upgrading && !starts && !references;
    }
    static Part part(int x,int y,int z) { return part(x,y,z,false); }
    private static Part part(int x,int y,int z,boolean low) {
        for (int[] root:SHRUBS) {
            int u=x-root[0], v=z-root[1], face=root[2];
            if(low) {
                if(u==0 && v==0 && y>=0 && y<=1) return Part.LOG;
                if(u==0 && v==face && y==1) return Part.LIGHT;
                if(u==0 && (v==0 || v==face) && y==2) return Part.LEAVES;
                continue;
            }
            if(u==0 && v==0 && y>=0 && y<=2) return Part.LOG;
            if(u==0 && v==face && y==1) return Part.LIGHT;
            if(y==3 && Math.abs(u)+Math.abs(v)<=1
                    || y==4 && u==0 && v==0) return Part.LEAVES;
        }
        return null;
    }
    static boolean ready(Cell footing,Cell dryAir) { return ready(footing,dryAir,false); }
    static boolean ready(Cell footing,Cell dryAir,boolean low) {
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
        return visits(low,(x,y,z,k) -> dryAir.test(x,y,z));
    }
    static boolean visits(Write write) { return visits(false,write); }
    static boolean visits(boolean low,Write write) {
        for(int x=-4; x<=4; x++) for(int z=-4; z<=4; z++) for(int y=0; y<=4; y++) {
            Part p=part(x,y,z,low);
            if(p!=null && !write.put(x,y,z,p)) return false;
        }
        return true;
    }
}
