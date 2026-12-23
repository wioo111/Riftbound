package privateqa.brush;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.arguments.BoolArgumentType;
import java.util.*;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BrushableBlockEntity;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

@Mod("brushclosureqa")
public final class BrushClosure {
  ServerLevel l;ServerPlayer p;EmbeddedChannel wire;BlockPos target,approach;String site;boolean cold,partial,full;long start;int phase;ItemStack expected=ItemStack.EMPTY;
  Set<UUID> prior=new HashSet<>();int priorInventory;
  static final UUID USER=UUID.fromString("6e91f55d-4c2f-47ad-a877-000000000288");
  public BrushClosure(){MinecraftForge.EVENT_BUS.addListener(this::commands);MinecraftForge.EVENT_BUS.addListener(this::tick);}
  void commands(RegisterCommandsEvent e){
    if(!Boolean.getBoolean("riftstrata.brush.closure"))return;
    e.getDispatcher().register(Commands.literal("brushclosure").requires(c->c.hasPermission(4))
      .then(Commands.argument("site",StringArgumentType.word())
      .then(Commands.argument("x",IntegerArgumentType.integer())
      .then(Commands.argument("y",IntegerArgumentType.integer())
      .then(Commands.argument("z",IntegerArgumentType.integer())
      .then(Commands.argument("mode",StringArgumentType.word()).executes(c->begin(c.getSource().getLevel(),
        StringArgumentType.getString(c,"site"),new BlockPos(IntegerArgumentType.getInteger(c,"x"),IntegerArgumentType.getInteger(c,"y"),IntegerArgumentType.getInteger(c,"z")),StringArgumentType.getString(c,"mode")))))))));
  }
  static final Map<String,String> STRUCTURES=Map.of("village","long_night/lost_village","mine","expansion_mine","ancient","ancient_waystation","wreck","abyss_trench","ice","shallow_ice_temple");
  void check(String label,boolean b){if(!b)throw new AssertionError(label);System.out.println("BRUSH288_ASSERT "+site+" "+label);}
  int begin(ServerLevel level,String s,BlockPos pos,String mode){
    if(!level.getServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().endsWith("CloseBrushSynthetic"))throw new IllegalArgumentException("private QA world only");
    if(phase!=0)throw new IllegalStateException("running prior");
    try{
      l=level;site=s;target=pos;cold=mode.equals("cold");partial=mode.equals("partial");breaking=mode.equals("break");full=mode.equals("full")||partial||cold;
      var reg=level.registryAccess().registryOrThrow(Registries.STRUCTURE);
      boolean structureFound=false;int loaded=0;
      for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++){
        var chunk=l.getChunkSource().getChunkNow((pos.getX()>>4)+dx,(pos.getZ()>>4)+dz);if(chunk==null)continue;loaded++;
        for(var ent:chunk.getAllStarts().entrySet()){
          var key=reg.getKey(ent.getKey());
          if(key!=null&&key.getNamespace().equals("riftstrata")&&ent.getValue().isValid()&&key.getPath().contains(STRUCTURES.get(site))){
            structureFound=true;System.out.println("BRUSH288_NATURAL_START "+key+" chunk="+chunk.getPos());
          }
        }
      }
      check("genuine original natural structureStart in "+loaded+" loaded chunks",structureFound);
      var tile=(BrushableBlockEntity)l.getBlockEntity(target);
      var nbt=tile.saveWithFullMetadata();
      if(cold){
        expected=tile.getItem().copy();check("cold saved native partial item retained, original loot table consumed before reload",!expected.isEmpty()&&!nbt.contains("LootTable"));
        System.out.println("BRUSH288_COLD_EXPECTED "+expected.save(new net.minecraft.nbt.CompoundTag()));
      }else{
        check("original natural unopened loot table",nbt.getString("LootTable").equals("riftstrata:archaeology/"+site)&&tile.getItem().isEmpty());
        System.out.println("BRUSH288_NBT "+nbt);
        expected=ItemStack.EMPTY;
      }
      var adj=new ArrayList<BlockPos>();
      for(var side:Direction.Plane.HORIZONTAL)for(int dy=0;dy<=1;dy++){
        var q=target.relative(side).above(dy);
        if(l.getBlockState(q).getCollisionShape(l,q).isEmpty()&&l.getBlockState(q.above()).getCollisionShape(l,q.above()).isEmpty())adj.add(q);
      }
      check("accessible adjacent native air/water",!adj.isEmpty());
      p=new ServerPlayer(l.getServer(),l,new GameProfile(USER,"BrushClosureSynthetic"));
      var conn=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(conn);conn.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();l.getServer().getPlayerList().placeNewPlayer(conn,p);p.setGameMode(GameType.SURVIVAL);p.setNoGravity(true);
      // Find ray-visible adjacent spot and aim from true eye position.
      BlockHitResult hit=null;
      for(var q:adj){
        p.teleportTo(l,q.getX()+.5,q.getY(),q.getZ()+.5,0,0);
        var d=Vec3.atCenterOf(target).subtract(p.getEyePosition());float yaw=(float)(Math.atan2(-d.x,d.z)*180/Math.PI),pitch=(float)(-Math.atan2(d.y,Math.sqrt(d.x*d.x+d.z*d.z))*180/Math.PI);
        p.setYRot(yaw);p.setXRot(pitch);p.setYHeadRot(yaw);p.yRotO=yaw;p.xRotO=pitch;p.yHeadRotO=yaw;
        var actual=net.minecraft.world.entity.projectile.ProjectileUtil.getHitResultOnViewVector(p,e->!e.isSpectator()&&e.isPickable(),Math.sqrt(net.minecraft.server.network.ServerGamePacketListenerImpl.MAX_INTERACTION_DISTANCE)-1);
        if(actual instanceof BlockHitResult bh&&bh.getBlockPos().equals(target)){approach=q;hit=bh;break;}
      }
      check("native look ray intersects original target",hit!=null);
      if(!cold){
        p.getInventory().clearContent();
        if(full)for(int i=0;i<36;i++)p.getInventory().setItem(i,new ItemStack(Items.COBBLESTONE,64));
        p.getInventory().selected=0;p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.BRUSH));
      }
      check("native brush in hand",p.getMainHandItem().is(Items.BRUSH));
      prior.clear();for(var i:l.getEntitiesOfClass(ItemEntity.class,new AABB(target).inflate(4)))prior.add(i.getUUID());
      var use=p.gameMode.useItemOn(p,l,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
      check("actual native use starts held brushing "+use,p.isUsingItem());
      start=l.getGameTime();phase=1;return 1;
    }catch(Throwable e){fail(e);return 0;}
  }
  void tick(TickEvent.ServerTickEvent e){
    if(phase==0||e.phase!=TickEvent.Phase.END)return;
    try{
      p.doTick();Object m;while((m=wire.readOutbound())!=null)ReferenceCountUtil.release(m);
      long age=l.getGameTime()-start;
      if(phase==2){if(l.getGameTime()-brokenAt>=20)finishBreak();return;}
      if(l.getBlockEntity(target) instanceof BrushableBlockEntity tile){
        if(expected.isEmpty()&&!tile.getItem().isEmpty()){
          expected=tile.getItem().copy();
          check("original loot native brush unpack exactly one",expected.getCount()==1);
          System.out.println("BRUSH288_UNPACK "+site+" "+expected.save(new net.minecraft.nbt.CompoundTag()));
          if(breaking){
            p.releaseUsingItem();p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(site.equals("wreck")?Items.DIAMOND_SHOVEL:Items.DIAMOND_PICKAXE));
            check("native survival destroyBlock accepted",p.gameMode.destroyBlock(target));
            brokenAt=l.getGameTime();phase=2;return;
          }
          if(partial){
            System.out.println("BRUSH288_PARTIAL_PASS "+site+" "+expected.save(new net.minecraft.nbt.CompoundTag()));done();return;
          }
        }
        if(cold&&!expected.isEmpty())checkOnce(tile);
        if(age>180)throw new AssertionError("native brush did not finish, use="+p.isUsingItem()+" age="+age+" state="+l.getBlockState(target));
      }else{
        check("original suspicious block vanished into native gravel/sand",l.getBlockState(target).is(site.equals("wreck")?Blocks.SAND:Blocks.GRAVEL));
        check("native held brush durability consumed",p.getMainHandItem().getDamageValue()==1);
        check("single expected loot recorded",!expected.isEmpty());
        var found=l.getEntitiesOfClass(ItemEntity.class,new AABB(target).inflate(4),i->!prior.contains(i.getUUID())&&ItemStack.isSameItemSameTags(i.getItem(),expected)).stream().mapToInt(i->i.getItem().getCount()).sum();
        int inventory=p.getInventory().countItem(expected.getItem());
        check("actual single reward conserved drop+inventory",found+inventory==1);
        if(full)check("full bag no reward lost/dup",found==1&&inventory==0);
        System.out.println("BRUSH288_NATIVE_PASS "+site+" mode="+(cold?"cold":full?"full":"normal")+" loot="+expected.save(new net.minecraft.nbt.CompoundTag())+" drop="+found+" inventory="+inventory+" age="+age);
        done();
      }
    }catch(Throwable x){fail(x);}
  }
  boolean breaking;long brokenAt;
  void finishBreak(){
    check("native destroyed block stays air",l.getBlockState(target).isAir()&&l.getBlockEntity(target)==null);
    int reward=l.getEntitiesOfClass(ItemEntity.class,new AABB(target).inflate(4),i->!prior.contains(i.getUUID())&&ItemStack.isSameItemSameTags(i.getItem(),expected)).stream().mapToInt(i->i.getItem().getCount()).sum();
    check("partly brushed item lost on native destruction, never awarded or duplicated",reward==0&&p.getInventory().countItem(expected.getItem())==0);
    System.out.println("BRUSH288_BREAK_PASS "+site+" originalUnpacked="+expected.save(new net.minecraft.nbt.CompoundTag())+" drops="+reward+" inventory="+p.getInventory().countItem(expected.getItem())+" elapsed="+(l.getGameTime()-brokenAt));done();
  }
  boolean compared;
  void checkOnce(BrushableBlockEntity tile){if(!compared){compared=true;check("cold original item same after resumed real brush",ItemStack.matches(tile.getItem(),expected));}}
  void done(){phase=0;compared=false;if(p!=null){l.getServer().getPlayerList().remove(p);p=null;}if(wire!=null){wire.finishAndReleaseAll();wire=null;}}
  void fail(Throwable ex){ex.printStackTrace();System.out.println("BRUSH288_FAIL "+site+" "+ex);done();}
}
