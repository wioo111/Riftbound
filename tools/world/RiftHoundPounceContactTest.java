package dev.riftstrata.world.riftlife;

/** Calls the actual primitive production contact predicate. Native swing, movement,
 * collisions and actual iron armor HP remain separate Forge acceptance. */
public final class RiftHoundPounceContactTest {
    private static final float HOUND=1.02f,PLAYER=.6f;
    private static void expect(boolean wanted,double x,double z,double a,double b,double c,double d){
        boolean got=RiftHound.pounceContact(x,z,HOUND,PLAYER,a,b,c,d);
        if(got!=wanted)throw new AssertionError("physical pounce "+x+","+z+","+a+","+b+","+c+","+d+" -> "+got);
    }
    public static void main(String[] args){
        expect(true,2.16,0,0,.92,0,1.8);
        expect(false,2.19,0,0,.92,0,1.8);
        expect(true,1.984,0,1.10,2.02,0,1.8); // real body reaches while foot-distance would fail
        expect(false,2.19,0,1.10,2.02,0,1.8);
        expect(false,1.6,1.6,1.10,2.02,0,1.8);
        expect(true,1.984,0,1.925,2.845,0,1.8); // exact narrow boundary
        expect(false,1.984,0,1.926,2.846,0,1.8);
        expect(true,1.5,0,0,.92,1,2.8); // actual contact within one step
        expect(false,1.5,0,0,.92,2,3.8);
        expect(true,1.5,0,0,.92,-1,.8); // falling target's body intersects
        expect(false,1.5,0,0,.92,-2,-.2);
        expect(false,1.5,0,1.7,2.62,0,1.5); // correctly out of reach of lower crouched body
        expect(false,Double.NaN,0,0,.92,0,1.8);
        System.out.println("PASS primitive actual source predicate 13 cases; no native attack claim");
    }
}
