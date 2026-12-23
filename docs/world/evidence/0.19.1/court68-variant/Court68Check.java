package dev.riftstrata.world.farrift;
import java.io.File;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
public final class Court68Check {
 public static void main(String[] args)throws Exception{
  net.minecraft.SharedConstants.tryDetectVersion();
  net.minecraft.server.Bootstrap.bootStrap();
  var a=NbtIo.readCompressed(new File(args[0]));var b=NbtIo.readCompressed(new File(args[1]));
  expect(CollapsedPalaceStructure.authoredFootprint(a));
  expect(CollapsedPalaceStructure.authoredFootprint(b,true));
  expect(!CollapsedPalaceStructure.authoredFootprint(a,true));
  expect(!CollapsedPalaceStructure.authoredFootprint(b));
  var c=b.copy();
  var list=c.getList("blocks",Tag.TAG_COMPOUND);
  list.set(0,list.getCompound(1).copy());
  expect(!CollapsedPalaceStructure.authoredFootprint(c,true));
  c=b.copy();
  var rows=c.getList("blocks",Tag.TAG_COMPOUND);
  rows.remove(rows.size()-1);
  expect(!CollapsedPalaceStructure.authoredFootprint(c,true));
  System.out.println("COURT68_MAPPED_NBT_PASS both_layouts=2 mismatched_or_tampered_rejected=4");
 }
 static void expect(boolean q){if(!q)throw new AssertionError();}
}
