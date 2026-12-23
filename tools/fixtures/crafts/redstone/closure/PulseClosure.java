package privateqa.pulse;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.*;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import dev.riftstrata.encounter.RiftResonance;
import dev.riftstrata.world.farrift.FarRiftPortal;
@Mod("pulseclosureqa")
public class PulseClosure {
 static final String[] IDS={"silverlight_arrow","armor_piercing_arrow","ringing_arrow","holy_salt_bottle","corrosion_bottle"};
 ServerLevel w;ServerPlayer p;EmbeddedChannel wire;BlockPos origin,shot,gate,near,far;long start;int stage,kind,pulse,count,age;boolean beforeTimeout; final Set<UUID> spawned=new HashSet<>();boolean owned;
 public PulseClosure(){MinecraftForge.EVENT_BUS.addListener(this::commands);MinecraftForge.EVENT_BUS.addListener(this::tick);MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST,this::joined);}
 void commands(RegisterCommandsEvent e){if(Boolean.getBoolean("riftstrata.pulse.closure"))e.getDispatcher().register(Commands.literal("pulseclosure").requires(c->c.hasPermission(4)).executes(c->begin(c.getSource().getLevel())));}
 void check(String str,boolean ok){if(!ok)throw new AssertionError(str);System.out.println("PULSE285_ASSERT "+(++count)+" "+str);}
 void put(BlockPos at,Block b){w.setBlockAndUpdate(at,b.defaultBlockState());}
 int power(BlockPos at){return w.getBlockState(at).getValue(BlockStateProperties.POWER);}
 int ammo(){return ((DispenserBlockEntity)w.getBlockEntity(shot)).getItem(0).getCount();}
 void energize(boolean on){put(shot.west(),on?Blocks.REDSTONE_BLOCK:Blocks.AIR);}
 List<Projectile> flights(){return w.getEntitiesOfClass(Projectile.class,new AABB(shot).inflate(28),q->{
    var k=ForgeRegistries.ENTITY_TYPES.getKey(q.getType());return k!=null&&k.getNamespace().equals("riftstrata")&&(k.getPath().equals("wild_arrow")||k.getPath().equals("wild_bottle"));
 });}
 void load(){var slot=(DispenserBlockEntity)w.getBlockEntity(shot);slot.clearContent();slot.setItem(0,new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation("riftstrata",IDS[kind])),3));pulse=0;}
 int begin(ServerLevel level){
   if(!level.getServer().getWorldPath(LevelResource.ROOT).normalize().getFileName().toString().contains("Synthetic"))throw new IllegalStateException("private test world only");
   try {
      w=level;var spawn=w.getSharedSpawnPos();origin=new BlockPos((spawn.getX()>>4<<4)+6,260,(spawn.getZ()>>4<<4)+6);shot=origin.east(3);gate=origin.north(3);near=gate.west(5);far=gate.north(33);
      p=new ServerPlayer(w.getServer(),w,new GameProfile(UUID.randomUUID(),"Pulse285Synthetic"));var c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();w.getServer().getPlayerList().placeNewPlayer(c,p);p.setGameMode(GameType.SURVIVAL);p.setNoGravity(true);p.teleportTo(w,origin.getX()+.5,origin.getY(),origin.getZ()+.5,0,0);
      for(int x=-8;x<=8;x++)for(int z=-7;z<=7;z++)put(origin.offset(x,-1,z),Blocks.STONE);
      w.setBlockAndUpdate(shot,Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING,Direction.EAST));
      put(gate,Blocks.LODESTONE);put(gate.above(3),Blocks.AMETHYST_BLOCK);
      for(int dx:new int[]{-2,2}){put(gate.offset(dx,1,0),Blocks.CUT_COPPER);put(gate.offset(dx,2,0),Blocks.CRYING_OBSIDIAN);}
      var rift=ForgeRegistries.BLOCKS.getValue(new ResourceLocation("riftstrata","rift_sensor"));put(near,rift);put(far,rift);
      check("real repaired gate conforms production finite frame proof",FarRiftPortal.resonanceFrame(w,gate)==FarRiftPortal.ResonanceFrame.REPAIRED);
      // Entry itself is independently proven in C7/C8. For timeout only, invoke production opened event on the valid test frame.
      RiftResonance.opened(w,gate);start=w.getGameTime();kind=0;load();stage=1;return 1;
   }catch(Throwable e){fail(e);return 0;}
 }
 void joined(EntityJoinLevelEvent e){
   if(stage!=3||e.isCanceled()||e.getLevel()!=w||!(e.getEntity() instanceof Projectile p))return;
   var k=ForgeRegistries.ENTITY_TYPES.getKey(p.getType());
   if(k!=null&&k.getNamespace().equals("riftstrata")&&(k.getPath().equals("wild_arrow")||k.getPath().equals("wild_bottle"))&&p.distanceToSqr(shot.getX()+.5,shot.getY()+.5,shot.getZ()+.5)<16){
      spawned.add(p.getUUID());owned|=p.getOwner()!=null;
   }
 }
 void tick(TickEvent.ServerTickEvent e){
   if(stage==0||e.phase!=TickEvent.Phase.END)return;
   try{
     p.doTick();Object m;while((m=wire.readOutbound())!=null)ReferenceCountUtil.release(m);age++;
     long total=w.getGameTime()-start;
     if(stage==1&&age>=30){check("active real sensor 15 near and 0 far",power(near)==15&&power(far)==0);age=0;stage=2;}
     else if(stage==2&&age>=4){spawned.clear();owned=false;stage=3;energize(true);age=0;}
     else if(stage==3&&age>=6){
       var flights=flights();int expected=pulse<3?1:0;int expectedAmmo=Math.max(0,2-pulse);
       check("native repeated pulse "+IDS[kind]+" #"+(pulse+1)+" ammo="+ammo()+" projectiles="+spawned.size(),ammo()==expectedAmmo&&spawned.size()==expected&&!owned);
       flights.forEach(Projectile::discard);energize(false);age=0;pulse++;
       if(pulse==4){kind++;if(kind==IDS.length){stage=4;}else {load();stage=2;}}
       else stage=2;
     }
     if(total>=1199&&!beforeTimeout){beforeTimeout=true;check("production resonance still active before native 1200-tick expiry",total==1199&&RiftResonance.signalAt(w,near)==15);}
     if(total>=1225&&stage==4){check("actual 1200 ticks elapsed and sensor automatically reset",RiftResonance.signalAt(w,near)==0&&power(near)==0&&power(far)==0);System.out.println("PULSE285_PASS "+count+" totalTicks="+total);done();}
   }catch(Throwable x){fail(x);}
 }
 void done(){stage=0;if(p!=null){w.getServer().getPlayerList().remove(p);p=null;}if(wire!=null){wire.finishAndReleaseAll();wire=null;}}
 void fail(Throwable x){x.printStackTrace();System.out.println("PULSE285_FAIL "+count+" "+x);done();}
}
