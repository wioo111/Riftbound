package dev.riftstrata.world.farrift;
import java.io.File;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
public final class Observatory68Check {
 public static void main(String[] args)throws Exception{
  net.minecraft.SharedConstants.tryDetectVersion();
  net.minecraft.server.Bootstrap.bootStrap();
  var a=NbtIo.readCompressed(new File(args[0]));var b=NbtIo.readCompressed(new File(args[1]));
  expect(StarlitObservatoryStructure.authoredFootprint(a));
  expect(StarlitObservatoryStructure.authoredFootprint(b,true));
  expect(!StarlitObservatoryStructure.authoredFootprint(a,true));
  expect(!StarlitObservatoryStructure.authoredFootprint(b));
  var c=b.copy();
  var l=c.getList("blocks",Tag.TAG_COMPOUND);
  l.set(0,l.getCompound(1).copy());
  expect(!StarlitObservatoryStructure.authoredFootprint(c,true));
  c=b.copy();
  for(Tag t:c.getList("blocks",Tag.TAG_COMPOUND)){
   var block=(net.minecraft.nbt.CompoundTag)t;
   if(block.contains("nbt"))block.getCompound("nbt").putString("LootTable","minecraft:empty");
  }
  expect(!StarlitObservatoryStructure.authoredFootprint(c,true));
  System.out.println("OBS68_MAPPED_NBT_PASS both_layouts=2 mismatched_or_tampered_rejected=4");
 }
 static void expect(boolean q){if(!q)throw new AssertionError();}
}
