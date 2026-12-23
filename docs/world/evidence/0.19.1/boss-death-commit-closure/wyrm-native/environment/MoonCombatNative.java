package privatemoonqa;

import net.minecraft.core.BlockPos;
import dev.riftstrata.wall.*;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.level.storage.LevelResource;
import java.io.IOException;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.network.protocol.game.ClientboundKeepAlivePacket;
import net.minecraft.network.protocol.game.ServerboundKeepAlivePacket;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import io.netty.util.ReferenceCountUtil;
import java.util.HashMap;
import java.util.Map;
import io.netty.channel.embedded.EmbeddedChannel;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

@Mod("privatemoonqa")
@Mod.EventBusSubscriber(modid="privatemoonqa")
public final class MoonCombatNative {
    private record LocalClient(ServerPlayer player, EmbeddedChannel channel) {}
    private static final Map<UUID,LocalClient> LOCAL_CLIENTS=new HashMap<>();
    /** Consume actual outbound packets and acknowledge the real teleport packet on the owning server thread. */
    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent event) {
        if(event.phase!=TickEvent.Phase.END)return;
        for(var local:LOCAL_CLIENTS.values()) {
            local.channel().runPendingTasks();
            ClientboundPlayerPositionPacket teleport=null;
            ClientboundKeepAlivePacket keepalive=null;
            Object message;
            while((message=local.channel().readOutbound())!=null) {
                if(message instanceof ClientboundPlayerPositionPacket pos)teleport=pos;
                if(message instanceof ClientboundKeepAlivePacket keep)keepalive=keep;
                ReferenceCountUtil.release(message);
            }
            var connection=local.player().connection;
            if(teleport!=null)connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(teleport.getId()));
            if(keepalive!=null)connection.handleKeepAlive(new ServerboundKeepAlivePacket(keepalive.getId()));
        }
    }
    /** In-process server connection: no socket, client authentication or fake teleport implementation. */
    private static ServerPlayer join(ServerLevel spawn, GameProfile profile, BlockPos physicalStand) {
        var server=spawn.getServer();
        var p=new ServerPlayer(server,spawn,profile);
        p.moveTo(physicalStand.getX()+.5,physicalStand.getY(),physicalStand.getZ()+.5,0,0);
        var wire=new Connection(PacketFlow.SERVERBOUND);
        var ch=new EmbeddedChannel(wire);
        wire.setProtocol(ConnectionProtocol.PLAY);
        ch.runPendingTasks();
        server.getPlayerList().placeNewPlayer(wire,p);
        LOCAL_CLIENTS.put(profile.getId(),new LocalClient(p,ch));
        server.getConnection().getConnections().add(wire); // native packet-listener and player tick scheduling
        return p;
    }




 static ServerLevel w; static ServerPlayer p;static dev.riftstrata.wyrm.EidolonWyrm boss;
 static final BlockPos ICE=new BlockPos(520,46,-952), MON=new BlockPos(-407,46,-416);
 static final java.util.Set<net.minecraft.world.level.ChunkPos> held=new java.util.HashSet<>();
 static final java.util.Set<String> seen=new java.util.TreeSet<>();
 static BlockPos site;static int stage,age,since,settled,scales;static boolean monument;
 static void ck(boolean ok,String message){if(!ok)throw new IllegalStateException(message);}
 static void setStage(int n){stage=n;since=age;}
 @SubscribeEvent public static void commands(net.minecraftforge.event.RegisterCommandsEvent e){
   e.getDispatcher().register(net.minecraft.commands.Commands.literal("bosscommitqa").requires(x->x.hasPermission(4)).executes(c->{
    w=c.getSource().getServer().overworld();monument=Boolean.getBoolean("riftstrata.wyrmqa.monument");site=monument?MON:ICE;
    ck(w.getSeed()==12001L&&w.getForcedChunks().isEmpty(),"same fixed seed no external test tickets");
    var origin=new net.minecraft.world.level.ChunkPos(site);
    for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++){var n=new net.minecraft.world.level.ChunkPos(origin.x+x,origin.z+z);if(w.setChunkForced(n.x,n.z,true))held.add(n);}
    if(monument&&w.setChunkForced(-23,-26,true))held.add(new net.minecraft.world.level.ChunkPos(-23,-26));
    setStage(1);return 1;
   }));
 }
 static void finish(boolean pass,String why){
   for(var c:held)w.setChunkForced(c.x,c.z,false);
   stage=-1;System.out.println("BOSSCOMMIT_END "+(pass?"PASS":"HOLD")+" forced="+w.getForcedChunks().size()+" "+why);
 }
 @SubscribeEvent public static void drops(net.minecraftforge.event.entity.living.LivingDropsEvent e){
   if(e.getEntity()!=boss)return;settled++;
   for(var x:e.getDrops()){
    if(x.getItem().is(dev.riftstrata.wyrm.WyrmContent.SCALE.get()))scales+=x.getItem().getCount();
   }
 }
 static void hit(float n){boss.hurt(w.damageSources().playerAttack(p),n);}
 static void swim(){
   var desired=Vec3.atBottomCenterOf(site).subtract(p.position());
   if(desired.lengthSqr()>.065)p.move(net.minecraft.world.entity.MoverType.SELF,desired.normalize().scale(Math.min(.12,desired.length())));
 }
 @SubscribeEvent public static void run(TickEvent.ServerTickEvent event){
   if(event.phase!=TickEvent.Phase.END||stage<=0)return;
   try{
    ck(++age<2400,"bounded phase "+stage+" elapsed "+age);
    if(stage==1){
      for(var c:held)if(w.getChunkSource().getChunkNow(c.x,c.z)==null)return;
      var biome=w.getBiome(site).unwrapKey().orElseThrow().location().toString();
      ck(biome.equals(monument?"minecraft:deep_ocean":"minecraft:deep_frozen_ocean"),"actual full biome "+biome);
      for(int y=0;y<=16;y++)ck(w.getFluidState(site.above(y)).is(net.minecraft.tags.FluidTags.WATER),"actual natural water column y="+(site.getY()+y));
      if(monument){
        var structure=w.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).get(new net.minecraft.resources.ResourceLocation("minecraft","monument"));
        var root=w.getChunkSource().getChunkNow(-23,-26);
        var start=root.getStartForStructure(structure);
        ck(start!=null&&start.isValid()&&start.getBoundingBox().minX()==-397,"actual naturally generated vanilla Monument start and footprint");
        System.out.println("BOSSCOMMIT_MONUMENT_NATIVE "+start.getBoundingBox()+" playerWater="+site);
      }
      p=join(w,new GameProfile(UUID.fromString("79b5dee0-bb7f-4ae2-9d10-575c19ea7bc9"),"WyrmBiomeQA"),site);
      p.setGameMode(GameType.SURVIVAL);p.setNoGravity(true);
      p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.WATER_BREATHING,2400));
      p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(dev.riftstrata.wyrm.WyrmContent.CALL.get(),2));
      p.teleportTo(w,site.getX()+.5,58.0,site.getZ()+.5,0,0);
      System.out.println("BOSSCOMMIT_WYRM_BIOME native="+biome+" site="+site+" boundedFull="+held.size());
      setStage(2);return;
    }
    ck(p.isAlive(),"same living synthetic Survivor");p.setHealth(p.getMaxHealth());
    if(stage==2){
      if(age-since<10)return;
      var no=p.getMainHandItem().use(w,p,InteractionHand.MAIN_HAND);
      ck(!no.getResult().consumesAction()&&p.getMainHandItem().getCount()==2,"actual shallow negative keeps both conches");
      ck(w.getEntitiesOfClass(dev.riftstrata.wyrm.EidolonWyrm.class,p.getBoundingBox().inflate(70)).isEmpty(),"shallow not spawned");
      p.teleportTo(w,site.getX()+.5,site.getY(),site.getZ()+.5,0,0);
      setStage(3);return;
    }
    if(stage==3){
      if(age-since<10||!p.isUnderWater())return;
      var yes=p.getMainHandItem().use(w,p,InteractionHand.MAIN_HAND);
      ck(yes.getResult().consumesAction()&&p.getMainHandItem().getCount()==1,"genuine deep use consumed one conch");
      System.out.println("BOSSCOMMIT_WYRM_NATIVE_CALL spent=1 at="+p.position());setStage(4);return;
    }
    swim();
    if(stage==4){
      if(boss==null){
        var active=w.getEntitiesOfClass(dev.riftstrata.wyrm.EidolonWyrm.class,p.getBoundingBox().inflate(55),q->!q.juvenile());
        if(active.isEmpty())return;
        ck(active.size()==1,"single adult");boss=active.get(0);
      }
      seen.add(boss.action().name());
      if(age-since<85||!boss.isInWater()||!p.isUnderWater())return;
      hit(boss.getMaxHealth()*.45f);setStage(5);return;
    }
    if(stage>=5&&stage<=7)seen.add(boss.phase()+":"+boss.action().name());
    if(stage==5&&boss.phase()==2&&age-since>52){hit(boss.getMaxHealth()*.45f);setStage(6);return;}
    if(stage==6&&boss.phase()==3&&age-since>52){hit(1000);setStage(7);return;}
    if(stage==7&&age-since>18){
      ck(boss.isDeadOrDying()&&settled==1&&scales>=3&&scales<=5,"three phases and one legal 3..5 scale drop");
      ck(seen.contains("2:SHED")&&seen.contains("3:SHED"),"both actual transition actions");
      System.out.println("BOSSCOMMIT_WYRM_ENV_DONE stages="+seen+" rewarded="+scales);
      finish(true,"actual native biome, real conch consumption and three-phase credited combat");
    }
   }catch(Exception x){finish(false,x.toString());}
 }
}
