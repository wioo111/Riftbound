package dev.riftstrata.world.echoes;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
public final class RailwayRepairLampTest {
 public static void main(String[] args){
  SharedConstants.tryDetectVersion();Bootstrap.bootStrap();
  var lamp=Blocks.REDSTONE_LAMP.defaultBlockState();
  // The previous gate accepted every redstone lamp, even the actual dark template state.
  if(!lamp.is(Blocks.REDSTONE_LAMP)||lamp.getValue(BlockStateProperties.LIT))throw new AssertionError("invalid old false positive");
  if(RailwayRepairEcho.repairLampLit(lamp))throw new AssertionError("dark repair marker confirmed");
  if(!RailwayRepairEcho.repairLampLit(lamp.setValue(BlockStateProperties.LIT,true)))throw new AssertionError("lit repair marker rejected");
  if(RailwayRepairEcho.repairLampLit(Blocks.REDSTONE_TORCH.defaultBlockState())||RailwayRepairEcho.repairLampLit(null))throw new AssertionError("foreign marker confirmed");
  System.out.println("RAILWAY_ACTUAL_BLOCKSTATE_PASS dark, active, wrong and missing");
 }
}
