package privatemoonqa;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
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
                if(message instanceof net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket part&&local.player()==p&& phase==2
                   &&part.getParticle().getType()==net.minecraft.core.particles.ParticleTypes.SNOWFLAKE){
                   samples.add(part.getZ());
                   say("PACKET x="+part.getX()+" y="+part.getY()+" z="+part.getZ()+" count="+part.getCount());
                }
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






    static ServerLevel w;static ServerPlayer p;static net.minecraft.world.entity.monster.Zombie z;
    static final BlockPos P=new BlockPos(17,144,17);
    static final java.util.ArrayList<Double> samples=new java.util.ArrayList<>();
    static final boolean FIXED=Boolean.getBoolean("riftstrata.qa.rime.trace.fixed");
    static int phase,age,last,which;static float hp;
    static ItemStack sword;static float mana;
    static void ck(boolean ok,String m){if(!ok)throw new AssertionError(m);}
    static void say(String s){System.out.println("RIME65_"+s);}
    @SubscribeEvent public static void cmd(net.minecraftforge.event.RegisterCommandsEvent e){
      e.getDispatcher().register(net.minecraft.commands.Commands.literal("rime65qa").requires(c->c.hasPermission(4)&&Boolean.getBoolean("riftstrata.qa.rime.trace")).executes(c->{
          w=c.getSource().getServer().overworld();ck(w.getSeed()==2029&&w.getForcedChunks().isEmpty(),"synthetic dedicated save input");
          p=join(w,new GameProfile(UUID.fromString("65656500-0000-4000-8000-000000000065"),"Rime65Probe"),P.above());
          p.setGameMode(GameType.SURVIVAL);p.connection.teleport(17.5,145,17.5,0,0);phase=1;return 1;
      }));
    }
    static void handle(boolean blocked){
      for(int sx=-2;sx<=2;sx++)for(int y=1;y<=3;y++)
          w.setBlockAndUpdate(P.offset(sx,y,3),(blocked?Blocks.STONE:Blocks.AIR).defaultBlockState());
      z=net.minecraft.world.entity.EntityType.ZOMBIE.create(w);
      z.setNoAi(true);z.setPersistenceRequired();z.moveTo(17.5,145,22.5,180,0);ck(w.addFreshEntity(z),"real registered target");
      hp=z.getHealth();ck(p.hasLineOfSight(z)==!blocked,"actual line of sight with 5m target");
      sword=new ItemStack(net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation("riftstrata","rimeblade")));
      p.setItemInHand(InteractionHand.MAIN_HAND,sword);p.setYRot(0);p.setXRot(0);p.setShiftKeyDown(false);
      mana=dev.riftstrata.progression.PlayerProgression.getMana(p);
      samples.clear();phase=2;last=age;
      var used=p.gameMode.useItem(p,w,sword,InteractionHand.MAIN_HAND);
      ck(used.consumesAction()&&sword.getDamageValue()==2,"native normal cost/action unchanged");
    }
    @SubscribeEvent public static void test(TickEvent.ServerTickEvent ev){
      if(ev.phase!=TickEvent.Phase.END||phase<=0)return;
      try{
        ck(++age<550&&p.isAlive()&&w.getForcedChunks().isEmpty(),"bounded");
        if(phase==1){
          if(age<40||!w.isPositionEntityTicking(P))return;
          for(var at:BlockPos.betweenClosed(P.offset(-3,0,-3),P.offset(3,5,9)))
              w.setBlockAndUpdate(at,(at.getY()==P.getY()||at.getY()==P.getY()+5?Blocks.STONE:Blocks.AIR).defaultBlockState());
          phase=3;last=age;return;
        }
        if(phase==3){if(age-last<105)return;handle(which==0);return;}
        if(age-last<5)return;
        boolean blocked=which==0;
        long through=samples.stream().filter(x->x>20.0001).count();
        ck(samples.size()==(blocked&&FIXED?2:7),"exact authoritative snowflake packet centers "+samples);
        ck(blocked?(FIXED?through==0:through==5):through==5,"blocker crossing count at z20 "+through);
        ck(blocked?hp==z.getHealth():z.getHealth()<hp&&hp-z.getHealth()<=7f,"actual vanilla target damage unaffected "+(hp-z.getHealth()));
        ck(!blocked||!z.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN),"no debuff through wall");
        ck(blocked||z.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN),"open target has original slowdown");
        ck(p.getCooldowns().isOnCooldown(sword.getItem()),"normal native cooldown remains armed");
        say("CASE blocked="+blocked+" packets="+samples+" centersBeyondWall="+through+" damage="+(hp-z.getHealth())+" wear="+sword.getDamageValue()+" initialMP="+mana);
        z.discard();if(++which==2){say("END PASS exact visual-only "+(FIXED?"candidate":"baseline-reproduces-wall-ghost"));phase=-1;return;}
        phase=3;last=age;
      }catch(Throwable x){phase=-1;say("END HOLD "+x);x.printStackTrace();}
    }
}
