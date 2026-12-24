package dev.riftstrata.world.landforms;

import java.util.ArrayList;
import java.util.List;

/** The old #70 clear spring, with a fully closed two-cell water column. */
final class CaveCascadeShape {
    enum Material { TUFF, CALCITE, GLASS, SOURCE, FALLING }
    record Voxel(int x,int y,int z,Material material) {}
    @FunctionalInterface interface Check { boolean test(int x,int y,int z); }
    private static final List<Voxel> DRY=makeContainment();
    private static final List<Voxel> WET=List.of(
        new Voxel(0,1,0,Material.FALLING),new Voxel(0,2,0,Material.SOURCE));
    private CaveCascadeShape() {}
    static List<Voxel> containment() { return DRY; }
    static List<Voxel> liquid() { return WET; }
    static boolean fits(int x,int z) { return x>=5 && x<=10 && z>=5 && z<=10; }

    private static List<Voxel> makeContainment() {
        var cells=new ArrayList<Voxel>(10);
        cells.add(new Voxel(0,0,0,Material.TUFF));
        for(int y=1;y<=2;y++) for(int d=-1;d<=1;d+=2) {
            cells.add(new Voxel(d,y,0,Material.GLASS));
            cells.add(new Voxel(0,y,d,Material.GLASS));
        }
        cells.add(new Voxel(0,3,0,Material.GLASS));
        return List.copyOf(cells);
    }

    static boolean ready(Check dry,Check supported,Check cave) {
        if (!cave.test(0,0,0)) return false;
        for(var c:DRY) {
            if (!dry.test(c.x,c.y,c.z) || c.y==0 && !supported.test(c.x,-1,c.z)) return false;
        }
        for(var c:WET) if (!dry.test(c.x,c.y,c.z)) return false;
        return side(-1,0,dry,supported) || side(1,0,dry,supported)
            || side(0,-1,dry,supported) || side(0,1,dry,supported);
    }

    private static boolean side(int dx,int dz,Check dry,Check supported) {
        for(int j=-2;j<=2;j++) {
            int x=2*dx+j*dz,z=2*dz+j*dx;
            if (!supported.test(x,-1,z) || !dry.test(x,0,z) || !dry.test(x,1,z)) return false;
        }
        return true;
    }

    /**
     * Preserve already-connected flat dry perimeter approaches before adding the
     * sealed column. Only the center and four cardinal columns lose standing
     * space. A one-sided natural alcove remains valid; no new route is promised.
     */
    static boolean preservesFlatThroughRoutes(Check dry,Check supported) {
        final int width=9, size=width*width;
        boolean[] before=new boolean[size],after=new boolean[size];
        for(int x=-4;x<=4;x++) for(int z=-4;z<=4;z++) {
            int i=(x+4)*width+z+4;
            before[i]=supported.test(x,-1,z) && dry.test(x,0,z) && dry.test(x,1,z);
            after[i]=before[i] && Math.abs(x)+Math.abs(z)>1;
        }
        int[] old=components(before), now=components(after);
        int[] oldToNew=new int[size+1];
        for(int i=0;i<size;i++) {
            int x=i/width,z=i%width;
            if(x!=0 && x!=width-1 && z!=0 && z!=width-1 || old[i]==0) continue;
            if(now[i]==0) return false;
            if(oldToNew[old[i]]==0) oldToNew[old[i]]=now[i];
            else if(oldToNew[old[i]]!=now[i]) return false;
        }
        return true;
    }

    private static int[] components(boolean[] open) {
        final int width=9,size=width*width;
        int[] component=new int[size], queue=new int[size];
        int label=0;
        for(int i=0;i<size;i++) {
            if(!open[i] || component[i]!=0) continue;
            component[i]=++label;
            int read=0,write=0;queue[write++]=i;
            while(read<write) {
                int cell=queue[read++], x=cell/width,z=cell%width;
                for(int d=0;d<4;d++) {
                    int next=switch(d) {
                        case 0 -> x>0?cell-width:-1;
                        case 1 -> x<width-1?cell+width:-1;
                        case 2 -> z>0?cell-1:-1;
                        default -> z<width-1?cell+1:-1;
                    };
                    if(next<0 || !open[next] || component[next]!=0) continue;
                    component[next]=label;
                    queue[write++]=next;
                }
            }
        }
        return component;
    }

    static boolean sealReady(Check seal) {
        for(var c:DRY) if (!seal.test(c.x,c.y,c.z)) return false;
        return true;
    }
}
