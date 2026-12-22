package privateqa.circuit;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.UUID;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import dev.riftstrata.encounter.BloodNight;

@Mod("circuitclosureqa")
public final class CircuitClosure {
  ServerLevel l; ServerPlayer p; EmbeddedChannel wire; BlockPos o,shot,lamp,bed; long initial,start; int phase,checks;
  static UUID USER=UUID.fromString("6e91f55d-4c2f-47ad-a877-000000000285");
  public CircuitClosure(){MinecraftForge.EVENT_BUS.addListener(this::commands);MinecraftForge.EVENT_BUS.addListener(this::tick);}
  void commands(RegisterCommandsEvent e){
    if(!Boolean.getBoolean("riftstrata.circuit.closure"))return;
    e.getDispatcher().register(Commands.literal("circuitclosure").requires(c->c.hasPermission(4)).executes(c->begin(c.getSource().getLevel(),false)));
    e.getDispatcher().register(Commands.literal("circuitclosurecold").requires(c->c.hasPermission(4)).executes(c->begin(c.getSource().getLevel(),true)));
  }
  void check(String s,boolean b){if(!b)throw new AssertionError(s);System.out.println("CLOSE_285_ASSERT "+(++checks)+" "+s);}
  static Block block(String n){return ForgeRegistries.BLOCKS.getValue(new ResourceLocation("riftstrata",n));}
  static boolean scheduled(long seed,long day) {
    long x=seed ^ (day*0x9E3779B97F4A7C15L) ^ 0x24BB2E7186C91D37L;
    x=(x^(x>>>30))*0xBF58476D1CE4E5B9L;x=(x^(x>>>27))*0x94D049BB133111EBL;x^=x>>>31;
    return Math.floorMod(x,6L)==0;
  }
  int count(){return ((DispenserBlockEntity)l.getBlockEntity(shot)).getItem(0).getCount();}
  int power(BlockPos at){return l.getBlockState(at).getValue(BlockStateProperties.POWER);}
  void put(BlockPos at,Block b){l.setBlockAndUpdate(at,b.defaultBlockState());}
  int begin(ServerLevel level,boolean cold){
    if(!level.getServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().endsWith("CloseCircuitSynthetic"))throw new IllegalArgumentException("private QA world only");
    try{
      l=level;checks=0;var s=l.getSharedSpawnPos();o=new BlockPos((s.getX()>>4<<4)+2,220,(s.getZ()>>4<<4)+2);shot=o.east(10);lamp=o.north();bed=o.south(4);
      p=new ServerPlayer(l.getServer(),l,new GameProfile(USER,"CloseCircuitSynthetic"));
      var c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();l.getServer().getPlayerList().placeNewPlayer(c,p);
      p.setGameMode(GameType.SURVIVAL);p.teleportTo(l,bed.getX()+.5,bed.getY(),bed.getZ()+.5,0,0);p.setNoGravity(false);
      if(cold){
        check("cold restart actual placed circuit retained",l.getBlockState(o).is(block("blood_moon_sensor"))&&l.getBlockState(shot).is(Blocks.DISPENSER)&&l.getBlockState(lamp).is(block("starlight_lamp")));
        check("cold restart no duplicate ammunition",count()==2);
        start=l.getGameTime();phase=3;return 1;
      }
      for(int x=-2;x<=16;x++)for(int z=-3;z<=6;z++){put(o.offset(x,-1,z),Blocks.STONE);if(z>=2)put(o.offset(x,3,z),Blocks.STONE);}
      put(o,block("blood_moon_sensor"));put(lamp,block("starlight_lamp"));
      for(int i=1;i<=9;i++)put(o.east(i),Blocks.REDSTONE_WIRE);
      l.setBlockAndUpdate(shot,Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING,Direction.EAST));
      put(shot.east(5),Blocks.STONE);put(shot.east(5).above(),Blocks.STONE);
      ((DispenserBlockEntity)l.getBlockEntity(shot)).setItem(0,new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation("riftstrata","silverlight_arrow")),3));
      var bs=Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING,Direction.EAST);
      l.setBlockAndUpdate(bed,bs.setValue(BedBlock.PART,BedPart.FOOT));l.setBlockAndUpdate(bed.east(),bs.setValue(BedBlock.PART,BedPart.HEAD));
      put(bed.north(),Blocks.TORCH);put(bed.south(),Blocks.TORCH);
      long day=Math.floorDiv(l.getDayTime(),24000)+1;while(!scheduled(l.getSeed(),day))day++;
      l.setDayTime(day*24000+12900);initial=l.getDayTime();start=l.getGameTime();phase=1;
      return 1;
    }catch(Throwable ex){fail(ex);return 0;}
  }
  void tick(TickEvent.ServerTickEvent e){
    if(phase==0||e.phase!=TickEvent.Phase.END)return;
    try{
      if(p!=null)p.doTick();Object m;while(wire!=null&&(m=wire.readOutbound())!=null)ReferenceCountUtil.release(m);
      long age=l.getGameTime()-start;
      if(phase==1&&age>=50){
        System.out.println("OMEN phase="+BloodNight.phase(l)+" sensor="+power(o)+" lamp="+l.getBlockState(lamp).getLightEmission()+" wire9="+power(o.east(9))+" ammo="+count());
        check("actual scheduled omen powers lamp and not distant defense",BloodNight.phase(l)==BloodNight.Phase.OMEN&&power(o)==7&&l.getBlockState(lamp).getLightEmission()==7&&power(o.east(9))==0&&count()==3);
        phase=2;
      }else if(phase==2&&age>=180){
        System.out.println("RISING phase="+BloodNight.phase(l)+" sensor="+power(o)+" lamp="+l.getBlockState(lamp).getLightEmission()+" wire9="+power(o.east(9))+" ammo="+count());
        check("natural tick transition activates connected defense once",BloodNight.phase(l)==BloodNight.Phase.RISING&&power(o)==15&&l.getBlockState(lamp).getLightEmission()==15&&power(o.east(9))>0&&count()==2);
        System.out.println("CLOSE_285_WARM_PASS "+checks);done();
      }else if(phase==3&&age>=80){
        check("cold active phase retains lit lamp/current signal, no rising duplicate",BloodNight.phase(l)==BloodNight.Phase.RISING&&power(o)==15&&l.getBlockState(lamp).getLightEmission()==15&&count()==2);
        p.teleportTo(l,bed.getX()+.5,bed.getY()+.1,bed.getZ()+.5,0,0);
        var attempted=p.startSleepInBed(bed.east());
        check("real vanilla bed sleep accepted",attempted.right().isPresent());start=l.getGameTime();phase=4;
      }else if(phase==4&&age>=160){
        System.out.println("DAWN phase="+BloodNight.phase(l)+" sensor="+power(o)+" lamp="+l.getBlockState(lamp).getLightEmission()+" wire9="+power(o.east(9))+" ammo="+count());
        check("original sleep causes dawn reset, sensor/lamp/wire zero, no second projectile",BloodNight.phase(l)==BloodNight.Phase.NONE&&power(o)==0&&l.getBlockState(lamp).getLightEmission()==0&&power(o.east(9))==0&&count()==2);
        System.out.println("CLOSE_285_COLD_PASS "+checks);done();
      }
    }catch(Throwable ex){fail(ex);}
  }
  void done(){phase=0;if(p!=null){l.getServer().getPlayerList().remove(p);p=null;}if(wire!=null){wire.finishAndReleaseAll();wire=null;}}
  void fail(Throwable ex){ex.printStackTrace();System.out.println("CLOSE_285_FAIL "+checks+" "+ex);done();}
}
