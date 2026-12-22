package dev.riftstrata.world.wayfinding;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

public final class BoundsCheck {
    private static int checks;
    private static void require(boolean b) {
        checks++;
        if (!b) throw new AssertionError("check "+checks);
    }
    public static void main(String[] args) {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        Set<String> points = new HashSet<>();
        int prior = 0;
        for (int i=0;i<121;i++) {
            var offset = Wayfinding.ringOffset(i);
            int radius = Math.max(Math.abs(offset[0]),Math.abs(offset[1]));
            require(radius >= prior && radius <= 5);
            require(points.add(offset[0]+","+offset[1]));
            prior=radius;
        }
        var target = new ResourceLocation("riftstrata","corruption_ravine");
        var n = new BlockPos(-1,71,-1);
        var key = Wayfinding.Key.forOrigin(target,n);
        require(key.regionX()==-1 && key.regionZ()==-1);
        require(key.equals(Wayfinding.Key.forOrigin(target,new BlockPos(-128,-64,-128))));
        require(!key.equals(Wayfinding.Key.forOrigin(target,new BlockPos(-129,0,-128))));
        require(Wayfinding.horizontalDistance(n,new BlockPos(-4,-64,-5))==25L);
        boolean rejects=false;
        try { new Wayfinding.Result(Wayfinding.Status.ENTRANCE,Level.OVERWORLD,null,"wrong"); }
        catch (IllegalArgumentException expected) { rejects=true; }
        require(rejects);
        var dir=new WayfindingDirectory();
        var evidence = "verified_corruption";
        for (int i=0;i<16;i++) dir.note(target,new BlockPos(i,55,20),evidence,false);
        for (int i=0;i<8;i++) require(!dir.contains(target,new BlockPos(i,55,20)));
        for (int i=8;i<16;i++) require(dir.contains(target,new BlockPos(i,55,20)));
        var anchor=new BlockPos(12,55,20);
        dir.note(target,anchor,evidence,true);
        require(dir.invalid(target,anchor));
        require(dir.near(target,anchor).size()==8);
        var nbt=dir.save(new net.minecraft.nbt.CompoundTag());
        var roundtrip=WayfindingDirectory.load(nbt);
        require(roundtrip.invalid(target,anchor));
        require(roundtrip.contains(target,new BlockPos(9,55,20)));
        roundtrip.note(target,anchor,evidence,false);
        require(!roundtrip.invalid(target,anchor));
        require(roundtrip.near(target,anchor.above(12)).isEmpty());
        System.out.println("WayfindingBoundsCheck PASS "+checks);
    }
}
