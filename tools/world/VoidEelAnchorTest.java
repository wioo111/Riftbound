package dev.riftstrata.world.riftlife;
final class VoidEelAnchorTest {
    public static void main(String[] args) {
        // A normal 10-tick run can finish three blocks over the gap from
        // the only solid margin block, while the preferred spawn edge is fixed.
        int oldPost=0, savedFeet=3, originalBlockBelow=0;
        int legacyNextAnchor=savedFeet;
        int newNextAnchor=VoidEelAnchor.local(9,true,true)?oldPost:savedFeet;
        if(legacyNextAnchor==originalBlockBelow||newNextAnchor!=originalBlockBelow)throw new AssertionError("charge save lineage");
        if(!VoidEelAnchor.local(64,true,true)||VoidEelAnchor.local(64.001,true,true)
            ||VoidEelAnchor.local(1,false,true)||VoidEelAnchor.local(1,true,false)
            ||VoidEelAnchor.local(Double.NaN,true,true)||VoidEelAnchor.local(-1,true,true)
            ||VoidEelAnchor.local(Double.POSITIVE_INFINITY,true,true))throw new AssertionError("safe radius/border");
        for(boolean server:new boolean[]{false,true}) for(boolean farRift:new boolean[]{false,true}){
            if(VoidEelAnchor.storageAllowed(server,farRift)!=(server&&farRift))
                throw new AssertionError("wrong actor/dimension");
        }
        // A destination-valid candidate (same or close coordinates) does not
        // gain authority from its new dimension if the source was outside it.
        boolean outsideToInside = VoidEelAnchor.storageAllowed(true,false)
            && VoidEelAnchor.storageAllowed(true,true)&&VoidEelAnchor.local(0,true,true);
        boolean insideToOutside = VoidEelAnchor.storageAllowed(true,true)
            && VoidEelAnchor.storageAllowed(true,false);
        if(outsideToInside||insideToOutside||!VoidEelAnchor.storageAllowed(true,true))
            throw new AssertionError("cross-dimensional anchor transfer");
        System.out.println("PASS natural margin/strike-coordinate reload counterexample; local, invalid, and boundary anchor checks.");
    }
}
