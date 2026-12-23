package privateqa.closure;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.*;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundCustomPayloadPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.brewing.BrewingRecipeRegistry;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import dev.riftstrata.progression.PlayerProgression;

@Mod("craftsclosureqa")
public final class CraftsClosure {
  static final UUID USER=UUID.fromString("6e91f55d-4c2f-47ad-a877-000000000282");
  static final UUID CONTROL=UUID.fromString("6e91f55d-4c2f-47ad-a877-000000000287");
  static final ResourceLocation VISION=new ResourceLocation("riftstrata","draught_vision");
  ServerLevel level; ServerPlayer p,q; EmbeddedChannel wire,other; BlockPos origin;
  int phase,passed; long start; float manaStart,normalGain,healthBefore; UUID vexId,zombieId;
  final Map<Boolean,Set<UUID>> vision=new HashMap<>();
  boolean otherVision;
  public CraftsClosure(){MinecraftForge.EVENT_BUS.addListener(this::register);MinecraftForge.EVENT_BUS.addListener(this::tick);}
  private void register(RegisterCommandsEvent e){
    if(!Boolean.getBoolean("riftstrata.crafts.closure"))return;
    e.getDispatcher().register(Commands.literal("craftsclosure").requires(c->c.hasPermission(4))
       .executes(c->run(c.getSource().getLevel(),false)));
    e.getDispatcher().register(Commands.literal("craftsclosurecold").requires(c->c.hasPermission(4))
       .executes(c->run(c.getSource().getLevel(),true)));
  }
  static ResourceLocation key(String id){return new ResourceLocation("riftstrata",id);}
  static Item item(String id){return Objects.requireNonNull(ForgeRegistries.ITEMS.getValue(key(id)),id);}
  static MobEffect effect(String id){return Objects.requireNonNull(ForgeRegistries.MOB_EFFECTS.getValue(key(id)),id);}
  static Potion potion(String id){return Objects.requireNonNull(ForgeRegistries.POTIONS.getValue(key(id)),id);}
  void check(String label,boolean result){if(!result)throw new AssertionError(label);System.out.println("CLOSE_CRAFTS_ASSERT "+(++passed)+" "+label);}
  private ServerPlayer player(UUID id,String name,boolean ctrl){
    var a=new ServerPlayer(level.getServer(),level,new GameProfile(id,name));
    var conn=new Connection(PacketFlow.SERVERBOUND);var w=new EmbeddedChannel(conn);conn.setProtocol(ConnectionProtocol.PLAY);w.runPendingTasks();
    level.getServer().getPlayerList().placeNewPlayer(conn,a);
    a.setGameMode(GameType.SURVIVAL);a.setNoGravity(true);
    if(ctrl)other=w;else wire=w;
    return a;
  }
  void go(ServerPlayer a,BlockPos at){a.teleportTo(level,at.getX()+.5,at.getY(),at.getZ()+.5,0,0);}
  void resetFood(int hunger){p.getFoodData().setFoodLevel(hunger);p.getFoodData().setSaturation(0);}
  ItemStack eat(String id,int n){return new ItemStack(item(id),n).finishUsingItem(level,p);}
  void food(String id,int initial,int expected,MobEffect fx,int duration,Item remainder){
    p.removeAllEffects(); resetFood(initial);var left=eat(id,1);
    var active=fx==null?null:p.getEffect(fx);
    check("#282 "+id+" native nutrition/remainder/effect",p.getFoodData().getFoodLevel()==expected
      &&(remainder==null?left.isEmpty():left.is(remainder)&&left.getCount()==1)
      &&(fx==null||active!=null&&active.getDuration()==duration));
  }
  int drops(Item it){return level.getEntitiesOfClass(ItemEntity.class,p.getBoundingBox().inflate(4),e->e.getItem().is(it)).stream().mapToInt(e->e.getItem().getCount()).sum();}
  void fullBag(String id,Item vessel){
    p.getInventory().clearContent();
    for(int i=0;i<36;i++)p.getInventory().setItem(i,new ItemStack(Items.COBBLESTONE,64));
    p.getInventory().selected=0;
    p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(item(id),2));resetFood(1);
    int before=drops(vessel);var food=p.getMainHandItem();var left=food.finishUsingItem(level,p);p.setItemInHand(InteractionHand.MAIN_HAND,left);
    check("#282 full bag stacked "+id+" exactly one returned vessel entity",left.is(item(id))&&left.getCount()==1
      &&p.getInventory().countItem(vessel)==0&&drops(vessel)==before+1);
    p.getInventory().clearContent();
    level.getEntitiesOfClass(ItemEntity.class,p.getBoundingBox().inflate(4),e->e.getItem().is(vessel)).forEach(ItemEntity::discard);
  }
  ItemStack draught(String id){
    var s=PotionUtils.setPotion(new ItemStack(Items.POTION),potion(id));return s.finishUsingItem(level,p);
  }
  void brew(String name,Item reagent){
    var awkward=PotionUtils.setPotion(new ItemStack(Items.POTION),Potions.AWKWARD);
    var output=BrewingRecipeRegistry.getOutput(awkward,new ItemStack(reagent));
    check("#287 native base brewing "+name,!output.isEmpty()&&PotionUtils.getPotion(output)==potion(name));
    var splash=BrewingRecipeRegistry.getOutput(output,new ItemStack(Items.GUNPOWDER));
    check("#287 native splash "+name,splash.is(Items.SPLASH_POTION)&&PotionUtils.getPotion(splash)==potion(name));
  }
  void potionDrink(String id,int duration){
    var remainder=draught(id);
    var fx=effect(id);var active=p.getEffect(fx);
    check("#287 native drink "+id+" and duration/remainder",remainder.is(Items.GLASS_BOTTLE)
      &&active!=null&&active.getDuration()==duration);
  }
  int run(ServerLevel l,boolean cold){
    if(!l.getServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().endsWith("CloseCraftsSynthetic"))
       throw new IllegalArgumentException("private world only");
    try{
      level=l;passed=0;origin=new BlockPos(l.getSharedSpawnPos().getX(),220,l.getSharedSpawnPos().getZ());
      p=player(USER,"CloseCraftsSynthetic",false);go(p,origin);
      if(cold){
        check("#282 cold reload retains food counts",p.getInventory().countItem(item("gel_pudding"))==3&&p.getInventory().countItem(item("abyss_fish_soup"))==2);
        check("#282 cold reload retains food-borne buffs",p.hasEffect(MobEffects.JUMP)&&p.hasEffect(MobEffects.WATER_BREATHING));
        check("#287 cold reload retains potion buffs",p.hasEffect(effect("warmth"))&&p.hasEffect(effect("mana_expansion")));
        check("#287 cold reload max mana retained",PlayerProgression.getMaxMana(p)==60);
        System.out.println("CLOSE_CRAFTS_COLD_PASS "+passed);done();return 1;
      }
      level.getGameRules().getRule(GameRules.RULE_NATURAL_REGENERATION).set(false,level.getServer());
      for(int x=-4;x<=4;x++)for(int z=-4;z<=4;z++)level.setBlockAndUpdate(origin.offset(x,-1,z),Blocks.STONE.defaultBlockState());
      p.getInventory().clearContent();
      food("gel_pudding",4,9,MobEffects.JUMP,400,Items.BOWL);
      food("abyss_fish_soup",4,12,MobEffects.WATER_BREATHING,900,Items.BOWL);
      food("dried_mutton",4,10,null,0,null);
      check("#282 dried mutton saturation exact",Math.abs(p.getFoodData().getSaturationLevel()-10)<.01);
      food("cooked_venison",4,12,null,0,null);food("cooked_shark",4,11,null,0,null);
      food("cooked_eel",4,10,null,0,null);food("cooked_crab",4,10,null,0,null);
      food("smoked_rabbit",4,10,null,0,null);food("smoked_cod",4,9,null,0,null);
      food("smoked_salmon",4,10,null,0,null);food("baked_apple",4,9,null,0,null);
      food("baked_sweet_berries",4,7,null,0,null);food("baked_glow_berries",4,7,MobEffects.NIGHT_VISION,200,null);
      food("baked_carrot",4,8,null,0,null);food("eel_sushi",4,7,null,0,null);
      for(var i:List.of("smoked_rabbit","smoked_cod","smoked_salmon","eel_sushi"))
         check("#282 fast meal duration "+i,item(i).getUseDuration(new ItemStack(item(i)))==16);
      fullBag("gel_pudding",Items.BOWL);fullBag("glowberry_jam",Items.GLASS_BOTTLE);
      p.removeAllEffects();p.setHealth(10);food("crab_chowder",4,13,MobEffects.REGENERATION,100,Items.BOWL);
      check("#282 crab regeneration tier2",p.getEffect(MobEffects.REGENERATION).getAmplifier()==1);
      start=level.getGameTime();phase=1;return 1;
    }catch(Throwable ex){failed(ex);return 0;}
  }
  void startMana(){
    brew("mana",item("fallen_star"));brew("mana_regeneration",Items.AMETHYST_SHARD);brew("mana_expansion",item("mana_crystal"));
    for(String id:List.of("mana_regeneration","mana_expansion")){
      var base=PotionUtils.setPotion(new ItemStack(Items.POTION),potion(id));
      check("#287 legacy redstone + glowstone "+id,
        PotionUtils.getPotion(BrewingRecipeRegistry.getOutput(base,new ItemStack(Items.REDSTONE)))==potion("long_"+id)
        &&PotionUtils.getPotion(BrewingRecipeRegistry.getOutput(base,new ItemStack(Items.GLOWSTONE_DUST)))==potion("strong_"+id));
    }
    p.removeAllEffects(); resetFood(20);
    int base=PlayerProgression.getMaxMana(p);
    check("#287 expansion native actual bottle",draught("mana_expansion").is(Items.GLASS_BOTTLE)
      &&PlayerProgression.getMaxMana(p)==base+40&&p.getEffect(effect("mana_expansion")).getDuration()==2400);
    PlayerProgression.restoreMana(p,1000);PlayerProgression.tryConsumeMana(p,50);
    float before=PlayerProgression.getMana(p);check("#287 base mana actual restore40 + sickness100",
      draught("mana").is(Items.GLASS_BOTTLE)&&Math.abs(PlayerProgression.getMana(p)-before-40)<.01
      &&p.getEffect(effect("mana_sickness")).getDuration()==100);
    p.removeEffect(effect("mana_sickness"));PlayerProgression.restoreMana(p,1000);PlayerProgression.tryConsumeMana(p,50);manaStart=PlayerProgression.getMana(p);
    start=level.getGameTime();phase=2;
  }
  void startNewDraughts(){
    p.removeAllEffects();p.setHealth(20);potionDrink("warmth",3600);
    p.setTicksFrozen(150);int h=(int)p.getHealth();p.hurt(level.damageSources().freeze(),2);
    check("#287 warmth real freeze hit canceled",p.getHealth()==h);
    double resist=p.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE),swim=p.getAttributeValue(ForgeMod.SWIM_SPEED.get());
    potionDrink("steadfast",3600);check("#287 steadfast real applied attribute add .30",Math.abs(p.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE)-resist-.30)<.0001);
    potionDrink("deep_dive",3600);check("#287 deep dive real swim attribute +20%",Math.abs(p.getAttributeValue(ForgeMod.SWIM_SPEED.get())-swim*1.2)<.001);
    var water=origin.east(5);for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)for(int y=0;y<=2;y++)level.setBlockAndUpdate(water.offset(x,y,z),Blocks.WATER.defaultBlockState());
    go(p,water);phase=4;start=level.getGameTime();
  }
  void visionStart(){
    go(p,origin);potionDrink("spirit_sight",2400);potionDrink("hunter_sight",1800);
    q=player(CONTROL,"CraftsVisionControl",true);go(q,origin.north(2));
    var vex=EntityType.VEX.create(level);vex.moveTo(origin.getX()+5.5,origin.getY()+.5,origin.getZ()+.5,0,0);vex.setNoAi(true);vex.setNoGravity(true);level.addFreshEntity(vex);vexId=vex.getUUID();
    var zombie=EntityType.ZOMBIE.create(level);zombie.moveTo(origin.getX()+7.5,origin.getY(),origin.getZ()+.5,0,0);zombie.setNoAi(true);zombie.setNoGravity(true);level.addFreshEntity(zombie);zombieId=zombie.getUUID();
    vision.clear();otherVision=false;start=level.getGameTime();phase=5;
  }
  void drain(EmbeddedChannel w,boolean ctrl){
    if(w==null)return;Object o;
    while((o=w.readOutbound())!=null){
      try{
        if(o instanceof ClientboundCustomPayloadPacket packet && packet.getIdentifier().equals(VISION)){
          if(ctrl)otherVision=true;
          else {
            var bytes=new net.minecraft.network.FriendlyByteBuf(packet.getData().copy());
            try{int type=bytes.readVarInt();boolean spirit=bytes.readBoolean();int n=bytes.readVarInt();
              if(type==0&&n>=0&&n<=24){Set<UUID> ids=new HashSet<>();for(int i=0;i<n;i++){bytes.readVarInt();ids.add(bytes.readUUID());}vision.put(spirit,ids);}
            }finally{bytes.release();}
          }
        }
      }finally{ReferenceCountUtil.release(o);}
    }
  }
  void tick(TickEvent.ServerTickEvent e){
    if(phase<=0||e.phase!=TickEvent.Phase.END)return;
    try{
      if(p!=null)p.doTick();if(q!=null)q.doTick();drain(wire,false);drain(other,true);
      long age=level.getGameTime()-start;
      if(phase==1&&age>=105){System.out.println("CRAB_HP="+p.getHealth());check("#282 actual ticked healing four HP",Math.abs(p.getHealth()-14)<.01);System.out.println("CLOSE_282_WARM_PASS "+passed);startMana();}
      else if(phase==2&&age>=60){normalGain=PlayerProgression.getMana(p)-manaStart;PlayerProgression.restoreMana(p,1000);PlayerProgression.tryConsumeMana(p,50);manaStart=PlayerProgression.getMana(p);potionDrink("mana_regeneration",900);start=level.getGameTime();phase=3;}
      else if(phase==3&&age>=60){float enhanced=PlayerProgression.getMana(p)-manaStart;System.out.println("MANA_REGEN baseline="+normalGain+" withPotion="+enhanced);check("#287 genuine ticked mana regeneration positive differential",enhanced>normalGain+2);startNewDraughts();}
      else if(phase==4&&age>=5){
        check("#287 warmth clears frozen ticks via natural tick",p.getTicksFrozen()==0);
        var state=Blocks.STONE.defaultBlockState();var pos=origin.east(7);
        float faster=p.getDigSpeed(state,pos);p.removeEffect(effect("deep_dive"));float normal=p.getDigSpeed(state,pos);
        System.out.println("DIVE_MINING base="+normal+" boost="+faster+" eyeInWater="+p.isEyeInFluid(net.minecraft.tags.FluidTags.WATER));
        check("#287 actual water break speed +20%",p.isEyeInFluid(net.minecraft.tags.FluidTags.WATER)&&Math.abs(faster-normal*1.2)<.0001);
        visionStart();
      } else if(phase==5&&age>=110){
        System.out.println("VISION="+vision+" control="+otherVision);
        check("#287 spirit sight personalized real packet includes tagged spirit, excludes ordinary zombie",vision.getOrDefault(true,Set.of()).contains(vexId)&&!vision.getOrDefault(true,Set.of()).contains(zombieId));
        check("#287 hunter sight real packet includes both hostiles, not other player",vision.getOrDefault(false,Set.of()).containsAll(Set.of(vexId,zombieId))&&!otherVision);
        p.removeAllEffects();p.getInventory().clearContent();p.getInventory().setItem(1,new ItemStack(item("gel_pudding"),3));p.getInventory().setItem(2,new ItemStack(item("abyss_fish_soup"),2));
        resetFood(1);eat("gel_pudding",1);eat("abyss_fish_soup",1);draught("warmth");draught("mana_expansion");
        System.out.println("CLOSE_287_WARM_PASS "+passed);done();
      }
    }catch(Throwable ex){failed(ex);}
  }
  void done(){
    phase=0;if(q!=null){level.getServer().getPlayerList().remove(q);q=null;}if(p!=null){level.getServer().getPlayerList().remove(p);p=null;}
    if(wire!=null){wire.finishAndReleaseAll();wire=null;}if(other!=null){other.finishAndReleaseAll();other=null;}
  }
  void failed(Throwable ex){ex.printStackTrace();System.out.println("CLOSE_CRAFTS_FAIL "+passed+" "+ex);done();}
}
