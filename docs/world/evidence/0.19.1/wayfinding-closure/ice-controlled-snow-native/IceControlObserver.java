package dev.riftstrata.qa.wayfinding;
import java.lang.reflect.Method;
import com.mojang.logging.LogUtils;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.fml.common.Mod;
import dev.riftstrata.world.wayfinding.Wayfinding;

@Mod("rifticecontrolqa")
public final class IceControlObserver {
  private static final org.slf4j.Logger LOG=LogUtils.getLogger();
  private static final BlockPos FEET=new BlockPos(5435,99,3649), ANCHOR=new BlockPos(5436,99,3649);
  private static final BlockPos[] ALTERNATIVES={FEET,new BlockPos(5436,99,3648),new BlockPos(5436,99,3650)};
  private static final ResourceLocation TARGET=new ResourceLocation("riftstrata","ice_temple");
  public IceControlObserver(){ MinecraftForge.EVENT_BUS.addListener(this::commands); }
  private void commands(RegisterCommandsEvent e){
    e.getDispatcher().register(Commands.literal("riftemporaryicecontrols").requires(p->p.hasPermission(4)).executes(c->{
      var w=c.getSource().getLevel();
      try {
        if (!w.dimension().equals(Level.OVERWORLD) || w.getSeed()!=-50119 ||
            !w.getServer().getWorldPath(LevelResource.ROOT).toString().contains("Route271"))
          throw new IllegalStateException("isolated exact seed only");
        var t=Class.forName("dev.riftstrata.world.wayfinding.WayfindingTargets");
        var get=t.getDeclaredMethod("get",ResourceLocation.class);get.setAccessible(true);
        var spec=get.invoke(null,TARGET);
        var loaded=t.getDeclaredMethod("loaded",ServerLevel.class,spec.getClass(),int.class,int.class,BlockPos.class);
        loaded.setAccessible(true);
        var original=new BlockState[ALTERNATIVES.length];
        var before=w.getBlockState(FEET);
        if (!before.is(Blocks.SNOW)||before.getValue(SnowLayerBlock.LAYERS)!=1 ||
            !w.getBlockState(FEET.above()).isAir()) throw new IllegalStateException("expected exact saved thin snow and headroom");
        for (int i=0;i<original.length;i++) {
          original[i]=w.getBlockState(ALTERNATIVES[i]); 
          if (!before.equals(original[i]) || !w.getBlockState(ALTERNATIVES[i].above()).isAir())
            throw new IllegalStateException("expected all 3 original alternate thin-snow stands");
        }
        String outcome;
        try {
          physical(loaded,w,spec,"natural-single",before,Wayfinding.Status.ENTRANCE);
          physical(loaded,w,spec,"controlled-two",before.setValue(SnowLayerBlock.LAYERS,2),Wayfinding.Status.AREA);
          physical(loaded,w,spec,"controlled-powder",Blocks.POWDER_SNOW.defaultBlockState(),Wayfinding.Status.AREA);
          outcome="PASS";
        } finally {
          for (int i=0;i<original.length;i++) {
            w.setBlock(ALTERNATIVES[i],original[i],Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);
            if (!w.getBlockState(ALTERNATIVES[i]).equals(original[i])) throw new IllegalStateException("restore readback failed");
          }
        }
        physical(loaded,w,spec,"restored-single",before,Wayfinding.Status.ENTRANCE);
        LOG.info("ICE_NATIVE_CONTROL_COMPLETE {} restore={} at={}",outcome,w.getBlockState(FEET),FEET);
        return 1;
      } catch (Exception err) { LOG.error("ICE_NATIVE_CONTROL_COMPLETE HOLD",err);return 0; }
    }));
  }

  private static void physical(Method loaded, ServerLevel w, Object spec, String name,BlockState test,Wayfinding.Status expected) throws Exception{
    for (var p:ALTERNATIVES) {
      if (!w.getBlockState(p).equals(test)) w.setBlock(p,test,Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);
      if (!test.equals(w.getBlockState(p))) throw new IllegalStateException("state did not take "+name+" at "+p);
    }
    var observed=w.getBlockState(FEET);
    int cx=ANCHOR.getX()>>4,cz=ANCHOR.getZ()>>4;
    var result=(Wayfinding.Result)loaded.invoke(null,w,spec,cx,cz,FEET);
    if (result==null || result.status()!=expected ||
         (expected==Wayfinding.Status.ENTRANCE && (!result.position().equals(ANCHOR)||!"verified_ice".equals(result.evidence()))))
       throw new IllegalStateException("unexpected "+name+" expected="+expected+" result="+result);
    LOG.info("ICE_NATIVE_CONTROL {} state={} collisionEmpty={} result={} alternateStands=3 bypassesOuterCache=true noPlayer=true", name,observed,observed.getCollisionShape(EmptyBlockGetter.INSTANCE,BlockPos.ZERO).isEmpty(),result);
  }
}
