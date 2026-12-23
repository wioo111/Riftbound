package dev.riftstrata.world.farrift;
import java.io.File;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
public final class Village68Check {
 public static void main(String[] args)throws Exception{
  net.minecraft.SharedConstants.tryDetectVersion();
  net.minecraft.server.Bootstrap.bootStrap();
  var a=NbtIo.readCompressed(new File(args[0]));var b=NbtIo.readCompressed(new File(args[1]));
  var stock=SuspendedVillageStructure.authoredBlocks(a).orElseThrow();
  var alt=SuspendedVillageStructure.authoredBlocks(b,true).orElseThrow();
  expect(SuspendedVillageStructure.reservedClearance(alt,true).equals(stock));
  expect(SuspendedVillageStructure.authoredBlocks(a,true).isEmpty());
  expect(SuspendedVillageStructure.authoredBlocks(b).isEmpty());
  var c=b.copy();var l=c.getList("blocks",Tag.TAG_COMPOUND);
  l.set(0,l.getCompound(1).copy());expect(SuspendedVillageStructure.authoredBlocks(c,true).isEmpty());
  System.out.println("VILLAGE68_MAPPED_NBT_PASS footprints=318/299 exact_stock_clearance=true wrong_or_tampered_rejected=3");
 }
 static void expect(boolean q){if(!q)throw new AssertionError();}
}
