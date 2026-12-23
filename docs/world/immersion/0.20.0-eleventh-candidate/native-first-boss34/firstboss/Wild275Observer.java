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
      if(!Boolean.getBoolean("riftwild275qa"))return;var s=e.getServer();check(s.getWorldPath(LevelResource.ROOT).toString().contains("Synthetic"),"private save only");w=s.overworld();check(w.getSeed()==948123,"exact saved natural seed");
      p=join(w,new GameProfile(UUID.fromString("34123400-0000-4000-8000-000000000053"),"FirstBossNaturalQA"),ENTRY);
      p.setGameMode(GameType.SURVIVAL);p.connection.teleport(ENTRY.getX()+.5,ENTRY.getY(),ENTRY.getZ()+.5,0,0);w.getChunkSource().move(p);stage=1;
      check(p.getInventory().items.stream().allMatch(ItemStack::isEmpty),"fresh unique QA character");
      for(var en:Map.of(net.minecraft.world.entity.EquipmentSlot.HEAD,Items.IRON_HELMET,net.minecraft.world.entity.EquipmentSlot.CHEST,Items.IRON_CHESTPLATE,net.minecraft.world.entity.EquipmentSlot.LEGS,Items.IRON_LEGGINGS,net.minecraft.world.entity.EquipmentSlot.FEET,Items.IRON_BOOTS,net.minecraft.world.entity.EquipmentSlot.OFFHAND,Items.SHIELD).entrySet())p.setItemSlot(en.getKey(),new ItemStack(en.getValue()));
      // Disclosed ordinary gear and later focus auxiliaries only. The natural cache supplies all summoning ingredients.
      p.getInventory().setItem(0,new ItemStack(Items.CRAFTING_TABLE));p.getInventory().setItem(1,new ItemStack(Items.BOW));p.getInventory().setItem(2,new ItemStack(Items.IRON_SWORD));p.getInventory().setItem(3,new ItemStack(Items.GOLDEN_APPLE,8));
      for(int i=9;i<13;i++)p.getInventory().setItem(i,new ItemStack(Items.ARROW,64));p.getInventory().setItem(13,new ItemStack(Items.AMETHYST_SHARD,3));p.getInventory().setItem(14,new ItemStack(Items.STICK,4));p.getInventory().setItem(15,new ItemStack(Items.LAPIS_LAZULI));p.getInventory().setItem(16,new ItemStack(Items.ENDER_PEARL));say("CONTROLLED_INITIAL only ordinary gear+focus/staff auxiliary inputs; NO bone redstone rotten flesh spine tissue focus STAFF injection. True saved native chamber; no world edits except real player table placement; natural spawns unchanged. Inventory "+p.getInventory().items);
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
    static void walk(Vec3 wish){
      Vec3 c=Vec3.atBottomCenterOf(ORIGIN), now=p.position();
      if(now.add(wish).distanceToSqr(c)>8.5*8.5) wish=c.subtract(now).multiply(1,0,1).normalize().scale(.22);
      var v=now.add(wish.x,0,wish.z);
      p.connection.handleMovePlayer(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.Pos(v.x,v.y,v.z,true));
    }
    static void aim(Vec3 target){
      Vec3 a=target.subtract(p.getEyePosition());
      p.setYRot((float)Math.toDegrees(Math.atan2(-a.x,a.z)));p.setXRot((float)-Math.toDegrees(Math.atan2(a.y,a.horizontalDistance())));
    }
    static void fire(Vec3 target){
      aim(target);
      if(!p.isUsingItem())p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);
      else if(p.getTicksUsingItem()>=20){p.releaseUsingItem();shots++;}
    }
    @SubscribeEvent public static void drive(TickEvent.ServerTickEvent e){
      if(e.phase!=TickEvent.Phase.END||stage<=0)return;
      try {
        check(++ticks<8000,"bounded test");
        check(p.isAlive()&&p.getMaxHealth()==20,"20HP Survival remained alive");if(ticks%20==0){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));w.getChunkSource().move(p);}for(var dropped:w.getEntitiesOfClass(ItemEntity.class,p.getBoundingBox().inflate(.6),it->it.isAlive()&&!it.hasPickUpDelay()))if(dropped.getBoundingBox().intersects(p.getBoundingBox().inflate(.5)))dropped.playerTouch(p);
        if(stage==1){
          if(!w.isPositionEntityTicking(p.blockPosition())||ticks<100)return;
          check(w.getBiome(ORIGIN).is(new ResourceLocation("riftstrata:crimson")),"actual native crimson");
          if(setupPhase==0){if(approachIndex<APPROACH.length){if(stepTo(APPROACH[approachIndex]))approachIndex++;return;}var be=w.getBlockEntity(CACHE);check(be!=null&&be.saveWithoutMetadata().getString("LootTable").equals("riftstrata:chests/crimson_spine_supplies"),"true untouched native supplies cache");var h=ray(CACHE);check(h.getBlockPos().equals(CACHE),"native chest line of sight");check(p.getInventory().countItem(Items.BONE)==0&&p.getInventory().countItem(Items.REDSTONE)==0&&p.getInventory().countItem(Items.ROTTEN_FLESH)==0,"no supplied summoning ingredients");p.gameMode.useItemOn(p,w,ItemStack.EMPTY,InteractionHand.MAIN_HAND,h);check(p.containerMenu!=p.inventoryMenu,"actual opened original chest");for(int k=0;k<p.containerMenu.slots.size()-36;k++)if(!p.containerMenu.slots.get(k).getItem().isEmpty())p.containerMenu.quickMoveStack(p,k);p.closeContainer();check(p.getInventory().countItem(Items.BONE)==2&&p.getInventory().countItem(Items.REDSTONE)==2&&p.getInventory().countItem(Items.ROTTEN_FLESH)==1,"actual exact native loot 2bone 2redstone 1flesh");say("NATIVE_CACHE "+CACHE+" materials=2bone/2redstone/1flesh originalLootTable=true");setupPhase=1;return;}
          if(setupPhase==1){select(Items.CRAFTING_TABLE);BlockPos floor=TABLE.below();var r=w.clip(new ClipContext(p.getEyePosition(),Vec3.atCenterOf(floor).add(0,.49,0),ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));check(r.getBlockPos().equals(floor)&&r.getDirection()==Direction.UP,"native table placing ray");p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,r);check(w.getBlockState(TABLE).is(Blocks.CRAFTING_TABLE),"actual survival table placed in chamber");openTable();lay(Items.REDSTONE,2,8);lay(Items.BONE,4,6);lay(Items.ROTTEN_FLESH,5);craft(item("bloody_spine"));check(p.getInventory().countItem(Items.BONE)==0&&p.getInventory().countItem(Items.REDSTONE)==0&&p.getInventory().countItem(Items.ROTTEN_FLESH)==0,"exact real ingredients consumed");lay(Items.AMETHYST_SHARD,2,6);lay(Items.LAPIS_LAZULI,3);lay(Items.STICK,5,7);craft(item("amethyst_staff"));p.closeContainer();setupPhase=2;return;}
          if(setupPhase==2){if(arenaIndex<ARENA_PATH.length){if(stepTo(ARENA_PATH[arenaIndex]))arenaIndex++;return;}select(item("amethyst_staff"));aim(p.position().add(0,1,6));beforeCast=dev.riftstrata.progression.PlayerProgression.getMana(p);var r=p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);var after=dev.riftstrata.progression.PlayerProgression.getMana(p);check(r.consumesAction()&&Math.abs(beforeCast-after-5)<.01,"actual first staff 5MP");say("FIRST_STAFF_USE before="+beforeCast+" after="+after+" actualRightClick="+r);staffUsed=true;select(item("bloody_spine"));stage=2;return;}
        }
        if(stage==2){
          check(!w.canSeeSky(p.blockPosition())&&w.getFluidState(p.blockPosition()).isEmpty()&&p.getY()<=35,"production underground dry location");
          var stack=p.getMainHandItem();
          check(p.gameMode.useItem(p,w,stack,InteractionHand.MAIN_HAND).consumesAction()&&stack.isEmpty(),"native crafted Spine consumed once");
          var all=w.getEntitiesOfClass(dev.riftstrata.brain.CthulhuBrain.class,p.getBoundingBox().inflate(10),x->x.isAlive());
          check(all.size()==1,"exactly one real brain");brain=all.get(0);startHP=brain.getHealth();select(Items.BOW);
          say("SUMMON "+brain.getUUID()+" hp="+startHP+" difficulty="+w.getDifficulty()+" setup=real_natural_crimson_hall,no_spawn_changes");
          stage=3;return;
        }
        if(stage==3&&brain.isAlive()){
          var a=brain.action();phases.add(a);if(a!=phase){phase=a;phaseTime=ticks;say("PHASE "+a+" at="+ticks+" guards="+guards.size()+"/"+killed.size()+" brainHP="+brain.getHealth());}
          var center=brain.getBoundingBox().getCenter(); Vec3 offset=brain.position().subtract(p.position()).multiply(1,0,1);
          Vec3 dir=offset.lengthSqr()<.05?new Vec3(1,0,0):offset.normalize();
          double d=offset.horizontalDistance();
          var step=d<5?dir.scale(-.26):d>9?dir.scale(.23):new Vec3(dir.z,0,-dir.x).scale(.21);
          if(a==3||a==4)step=new Vec3(dir.z,0,-dir.x).scale(.27);
          walk(step);
          if(ticks%100==0)say("TRACE tick="+ticks+" pos="+p.position()+" hp="+p.getHealth()+" shots="+shots+" guards="+guards.size()+"/"+killed.size()+" bodyHits="+bodyDamage);
          if(p.isUsingItem()&&p.getUseItem().is(Items.GOLDEN_APPLE))return;
          if(p.getHealth()<11&&!p.getInventory().getItem(3).isEmpty()){
             p.stopUsingItem();p.getInventory().selected=3;p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);return;
          }
          select(Items.BOW);
          if(a==0){
             if(shots<2){fire(center);return;}
             if(!shieldProof&&guards.size()==16){check(bodyDamage==0&&brain.getHealth()==startHP,"phase1 body protected");shieldProof=true;}
             var list=w.getEntitiesOfClass(dev.riftstrata.brain.BrainGuard.class,p.getBoundingBox().inflate(24),x->x.isAlive()&&guards.contains(x.getUUID())&&p.hasLineOfSight(x));
             list.sort(java.util.Comparator.comparingDouble(p::distanceToSqr));
             if(!list.isEmpty())fire(list.get(0).getBoundingBox().getCenter());return;
          }
          check(killed.size()==16,"all actual guard kills before core phase");
          if(a==1){p.stopUsingItem();return;}
          if(a==3&&!sawEcho){
             var vec=new Vec3(brain.echoX(),0,brain.echoZ());
             if(vec.lengthSqr()>=2){
               int empty=0;
               for(int i=1;i<=3;i++){
                 Vec3 fake=vec.add(vec.scale(-1).yRot(i*(float)(Math.PI/2)));
                 var box=brain.getBoundingBox().move(fake);
                 if(w.noCollision(brain,box)&&!brain.getBoundingBox().intersects(box)&&w.getEntities(brain,box,x->x instanceof dev.riftstrata.brain.CthulhuBrain || x instanceof dev.riftstrata.brain.BrainGuard).isEmpty())empty++;
               }
               if(empty>0){sawEcho=true;say("ECHO_SERVER_ONLY real="+brain.getUUID()+" legalDecoyBoxesWithoutBossOrGuard="+empty);}
             }
          }
          if(a==4&&priorBrain!=null&&brain.position().distanceToSqr(priorBrain)>4)sawLanding=true;
          priorBrain=brain.position();
          
          if(a==4&&p.distanceToSqr(brain)<10){
            aim(center);
            if(!p.isUsingItem()||p.getUsedItemHand()!=InteractionHand.OFF_HAND){p.stopUsingItem();p.gameMode.useItem(p,w,p.getOffhandItem(),InteractionHand.OFF_HAND);}return;
          }
          if(p.isUsingItem()&&p.getUsedItemHand()==InteractionHand.OFF_HAND)p.stopUsingItem();
          fire(center);return;
        }
        if(stage==3){
          check(deadAt>0&&shieldProof&&guards.size()==16&&killed.size()==16&&guardLoot==0&&bodyDamage>0,"real shield/guards/root combat proof");
          check(brainDrops==3,"three neural tissue exact");p.stopUsingItem();stage=4;
        }
        if(stage==4){
          check(ticks-deadAt<400,"pickup bounded");
          var tissue=item("neural_tissue");
          if(p.getInventory().countItem(tissue)==3){stage=5;say("FIRST_KILL_REWARD actualPicked=3 neural_tissue guards="+killed.size()+" phases="+phases+" shots="+shots+" bodyDamageEvents="+bodyDamage+" hp="+p.getHealth());return;}
          var near=w.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,p.getBoundingBox().inflate(30),x->x.getItem().is(tissue));
          if(!near.isEmpty())walk(near.get(0).position().subtract(p.position()).multiply(1,0,1).normalize().scale(.25));
        }
        if(stage==5){BlockPos approach=TABLE.west();if(!stepTo(approach))return;openTable();lay(item("neural_tissue"),1);lay(Items.AMETHYST_SHARD,2);lay(Items.ENDER_PEARL,5);lay(Items.STICK,6,8);craft(item("misdirection_focus"));p.closeContainer();check(p.getInventory().countItem(item("neural_tissue"))==2,"one actual earned tissue consumed");select(item("misdirection_focus"));p.setYRot(180);p.setXRot(0);float mp=dev.riftstrata.progression.PlayerProgression.getMana(p);var pos=p.position();var result=p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);var after=dev.riftstrata.progression.PlayerProgression.getMana(p);check(result.consumesAction()&&Math.abs(mp-after-8)<.01&&p.position().distanceTo(pos)>=1&&p.getMainHandItem().getDamageValue()==1,"actual focus 8MP/displacement/wear");say("REWARD_USE actualFocus=true mana="+mp+"->"+after+" moved="+p.position().distanceTo(pos)+" wear="+p.getMainHandItem().getDamageValue());finish("END PASS naturalCacheCraftedSpineBossKillRewardCraftUse=true staffUsed="+staffUsed+" hp="+p.getHealth());return;}
      }catch(Throwable x){x.printStackTrace();finish("END HOLD "+x);}
    }
}
