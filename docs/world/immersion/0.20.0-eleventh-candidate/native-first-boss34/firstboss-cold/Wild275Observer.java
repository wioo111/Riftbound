package privateqa.wild275;
import net.minecraft.world.inventory.*;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.HitResult;
import java.util.*;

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

@Mod("riftwild275qa")
@Mod.EventBusSubscriber(modid="riftwild275qa")
public final class Wild275Observer {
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
        
        var wire=new Connection(PacketFlow.SERVERBOUND);
        var ch=new EmbeddedChannel(wire);
        wire.setProtocol(ConnectionProtocol.PLAY);
        ch.runPendingTasks();
        server.getPlayerList().placeNewPlayer(wire,p);
        LOCAL_CLIENTS.put(profile.getId(),new LocalClient(p,ch));
        server.getConnection().getConnections().add(wire); // native packet-listener and player tick scheduling
        return p;
    }




    static ServerLevel w; static ServerPlayer p; static dev.riftstrata.brain.CthulhuBrain brain;
    static final BlockPos ORIGIN=new BlockPos(-273,-41,1327);
    static final BlockPos ENTRY=new BlockPos(-280,-41,1323), CACHE=new BlockPos(-282,-41,1325), TABLE=new BlockPos(-279,-41,1325);
    static final BlockPos[] APPROACH={new BlockPos(-280,-41,1324),new BlockPos(-280,-41,1325),new BlockPos(-281,-41,1325)};
    static final BlockPos[] ARENA_PATH={new BlockPos(-281,-41,1326),new BlockPos(-280,-41,1326),new BlockPos(-279,-41,1326),new BlockPos(-278,-41,1326),new BlockPos(-277,-41,1326),new BlockPos(-276,-41,1326),new BlockPos(-275,-41,1326),new BlockPos(-274,-41,1326),new BlockPos(-273,-41,1326),ORIGIN};
    static int approachIndex,arenaIndex,setupPhase;static boolean opened,staffUsed;static float beforeCast;
    static int stage,ticks,shots,guardLoot,brainDrops,bodyDamage,openingAt=-1,phase=-1,phaseTime,deadAt,potions;
    static int heldTicks; static float startHP; static boolean shieldProof, sawEcho, sawLanding, sawRecall, liveFocus;
    static Vec3 priorBrain; static final java.util.Set<UUID> guards=new java.util.HashSet<>(), killed=new java.util.HashSet<>();
    static final java.util.Set<Integer> phases=new java.util.HashSet<>();
    static Item item(String id){return net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation("riftstrata",id));}
    static void say(String x){System.out.println("WILD275_NATIVE FIRSTBOSS34_"+x);}
    static void check(boolean b,String x){if(!b)throw new IllegalStateException(x);}
    @SubscribeEvent public static void startup(net.minecraftforge.event.server.ServerStartedEvent e){
      if(!Boolean.getBoolean("riftwild275qa"))return;var server=e.getServer();check(server.getWorldPath(LevelResource.ROOT).toString().contains("Synthetic"),"private save only");w=server.overworld();check(w.getSeed()==948123,"exact saved natural seed");
      p=join(w,new GameProfile(UUID.fromString("34123400-0000-4000-8000-000000000053"),"FirstBossNaturalQA"),ENTRY);
      check(!p.isCreative()&&!p.isSpectator()&&p.position().distanceTo(new Vec3(-277.5635813202815,-41,1325.8374694711056))<.03,"same original actual saved actor/position no teleport");
      check(p.getInventory().countItem(item("neural_tissue"))==3&&p.getInventory().countItem(item("misdirection_focus"))==0&&p.getInventory().countItem(Items.AMETHYST_SHARD)==1&&p.getInventory().countItem(Items.ENDER_PEARL)==1&&p.getInventory().countItem(Items.STICK)==2&&p.getInventory().countItem(item("amethyst_staff"))==1&&Math.abs(p.getHealth()-14.760001)<.01,"exact real saved loot and auxiliary inputs no replenishment");
      stage=5;w.getChunkSource().move(p);say("COLD_REWARD originalActor="+p.getUUID()+" actualPos="+p.position()+" exactTissue=3 originalHP="+p.getHealth()+" noPositioningNoInventoryWrites=true");
    }
    static void select(Item i){for(int j=0;j<36;j++){if(p.getInventory().items.get(j).is(i)){if(j>=9){p.inventoryMenu.clicked(j,0,ClickType.SWAP,p);p.getInventory().selected=0;}else p.getInventory().selected=j;return;}}throw new IllegalStateException("missing item "+i);}
    static int findMenu(Item i){for(int j=0;j<p.containerMenu.slots.size();j++){var s=p.containerMenu.slots.get(j);if(s.container==p.getInventory()&&s.getItem().is(i))return j;}throw new IllegalStateException("missing crafting input "+i);}
    static void lay(Item i,int... grid){var m=p.containerMenu;int slot=findMenu(i);m.clicked(slot,0,ClickType.PICKUP,p);for(int k:grid)m.clicked(k,1,ClickType.PICKUP,p);m.clicked(slot,0,ClickType.PICKUP,p);}
    static void craft(Item expected){var m=p.containerMenu;var out=m.slots.get(0).getItem();check(out.is(expected),"native recipe result expected="+expected+" actual="+out);m.clicked(0,0,ClickType.QUICK_MOVE,p);check(p.getInventory().countItem(expected)>0,"actual native quickmove result");say("CRAFT_RESULT "+expected+" actualCraftingMenu=true playerCount="+p.getInventory().countItem(expected));}
    static boolean stepTo(BlockPos at){Vec3 delta=Vec3.atBottomCenterOf(at).subtract(p.position());if(delta.horizontalDistance()<.1&&Math.abs(delta.y)<.2)return true;var to=p.position().add(delta.multiply(1,0,1).normalize().scale(Math.min(.15,delta.horizontalDistance())));p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(to.x,to.y,to.z,true));return false;}
    static BlockHitResult ray(BlockPos at){return w.clip(new ClipContext(p.getEyePosition(),Vec3.atCenterOf(at),ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));}
    static void openTable(){var r=ray(TABLE);check(r.getBlockPos().equals(TABLE)&&p.getEyePosition().distanceTo(Vec3.atCenterOf(TABLE))<=4.5,"native real crafting table line");p.gameMode.useItemOn(p,w,ItemStack.EMPTY,InteractionHand.MAIN_HAND,r);check(p.containerMenu instanceof CraftingMenu,"real CraftingMenu");}
    static void finish(String text){stage=-1;say(text);if(p!=null){w.getServer().getConnection().getConnections().remove(p.connection.connection);w.getServer().getPlayerList().remove(p);var lc=LOCAL_CLIENTS.remove(p.getUUID());if(lc!=null)lc.channel.finishAndReleaseAll();}System.out.println("WILD275_NATIVE COMPLETE_FOR_STOP");}
    static boolean guard(net.minecraft.world.entity.Entity e){return e instanceof dev.riftstrata.brain.BrainGuard && e.level()==w;}
    @SubscribeEvent public static void joined(net.minecraftforge.event.entity.EntityJoinLevelEvent e){if(stage>=2&&guard(e.getEntity()))guards.add(e.getEntity().getUUID());}
    @SubscribeEvent public static void death(net.minecraftforge.event.entity.living.LivingDeathEvent e){
      if(brain==null||e.getSource().getEntity()!=p)return;
      if(guard(e.getEntity()))killed.add(e.getEntity().getUUID());
      if(e.getEntity()==brain){deadAt=ticks;say("DEATH actual root "+brain.getUUID()+" guards="+killed.size());}
    }
    @SubscribeEvent public static void drops(net.minecraftforge.event.entity.living.LivingDropsEvent e){
      if(guard(e.getEntity()))guardLoot+=e.getDrops().size();
      if(e.getEntity()==brain)for(var x:e.getDrops())if(x.getItem().is(item("neural_tissue")))brainDrops+=x.getItem().getCount();
    }
    @SubscribeEvent public static void hit(net.minecraftforge.event.entity.living.LivingDamageEvent e){
      if(e.getEntity()==brain&&e.getSource().getEntity()==p)bodyDamage++;
    }
    @SubscribeEvent public static void drive(TickEvent.ServerTickEvent e){
      if(e.phase!=TickEvent.Phase.END||stage!=5)return;
      try{check(++ticks<500&&p.isAlive()&&w.getForcedChunks().isEmpty(),"bounded actual cold continuation no force");if(ticks%20==0){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));w.getChunkSource().move(p);}if(ticks<40||!w.isPositionEntityTicking(p.blockPosition()))return;
      check(w.getBlockState(TABLE).is(Blocks.CRAFTING_TABLE),"original placed actual table intact");BlockPos approach=TABLE.east();if(!stepTo(approach))return;
      openTable();lay(item("neural_tissue"),1);lay(Items.AMETHYST_SHARD,2);lay(Items.ENDER_PEARL,5);lay(Items.STICK,6,8);craft(item("misdirection_focus"));p.closeContainer();check(p.getInventory().countItem(item("neural_tissue"))==2,"one actual earned tissue consumed");select(item("misdirection_focus"));p.setYRot(180);p.setXRot(0);float mp=dev.riftstrata.progression.PlayerProgression.getMana(p);var pos=p.position();var result=p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);var after=dev.riftstrata.progression.PlayerProgression.getMana(p);
      say("REWARD_USE actualRecipe=true rightClick="+result+" mana="+mp+"->"+after+" moved="+p.position().distanceTo(pos)+" wear="+p.getMainHandItem().getDamageValue()+" remainingTissue="+p.getInventory().countItem(item("neural_tissue")));check(result.consumesAction()&&Math.abs(mp-after-8)<.01&&p.position().distanceTo(pos)>=1&&p.getMainHandItem().getDamageValue()==1,"actual focus 8MP/displacement/wear");finish("END PASS original cold earned reward craft and actual use hp="+p.getHealth());
    }catch(Throwable x){x.printStackTrace();finish("END HOLD "+x);}}
}
