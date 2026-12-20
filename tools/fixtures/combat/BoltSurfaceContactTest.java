package dev.riftstrata.progression;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
public class BoltSurfaceContactTest {
  public static void main(String[] args) {
    for (var face:Direction.values()) for(boolean star:new boolean[]{false,true}) {
        var pos=new Vec3(-12.25,33,7.5);
        var sample=BoltSurfaceContact.sample(pos,face,star);
        var n=Vec3.atLowerCornerOf(face.getNormal());
        if(sample.center().subtract(pos).distanceToSqr(n.scale(.07))>1e-24
                || Math.abs(sample.spread().dot(n.multiply(n))) != .012
                || Math.abs(sample.spread().lengthSqr() - (.012*.012+.15*.15*2))>1e-12
                || sample.count()!=(star?7:5)) throw new AssertionError(face+" "+star);
    }
    System.out.println("PASS all six collision faces x two bolt types; outward contact, tight face-normal spread and count");
  }
}
