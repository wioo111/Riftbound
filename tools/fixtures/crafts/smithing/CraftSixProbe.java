package privateqa.craftsix;
import java.util.*;
import com.mojang.authlib.GameProfile;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.player.PlayerContainerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

@Mod("riftcraftssixqa")
public final class CraftSixProbe {
  static int ok;
  public CraftSixProbe(){MinecraftForge.EVENT_BUS.register(CraftSixProbe.class);}
  static void check(boolean ok,String what){
    if(!ok)throw new AssertionError(what);
    System.out.println("CRAFT6_NATIVE_ASSERT "+(++CraftSixProbe.ok)+" "+what);
  }
  static final String[][] ROWS={
      {"glacier_heart","diamond_chestplate","packed_ice","blue_ice"},
      {"glacier_heart","diamond_pickaxe","blue_ice","blue_ice"},
      {"night_iris","bow","glow_ink_sac","amethyst_shard"},
      {"rift_fin","diamond_boots","phantom_membrane","amethyst_shard"},
      {"deerclops_eyeball","diamond_helmet","glass","amethyst_shard"},
      {"shadow_scale","diamond_leggings","obsidian","riftstrata:holy_salt_bottle"},
      {"shadow_scale","diamond_sword","riftstrata:corrosion_bottle","riftstrata:holy_salt_bottle"},
      {"neural_tissue","shield","ender_pearl","amethyst_shard"},
      {"destroyer_prism","crossbow","redstone_block","amethyst_shard"},
      {"eidolon_scale","trident","prismarine_crystals","prismarine_crystals"},
      {"eidolon_scale","diamond_chestplate","sponge","prismarine_crystals"},
      {"luminite_shard","netherite_sword","end_crystal","amethyst_shard"}
  };
  static final String[][] REPAIRS={
       {"rimeblade","blue_ice","20","2"},{"prism_lance","redstone_block","20","3"},
       {"amethyst_staff","amethyst_shard","25","1"},{"starlight_staff","riftstrata:fallen_star","30","2"},
       {"nightwatch_crossbow","iron_ingot","20","1"},{"pale_hunter_bow","phantom_membrane","25","2"}
  };
  static ItemStack item(String id){
    var resolved=ForgeRegistries.ITEMS.getValue(new ResourceLocation(id));
    if(resolved==null||resolved==Items.AIR)throw new AssertionError("missing item "+id);
    return new ItemStack(resolved);
  }
  static boolean sameGear(ItemStack a, ItemStack b){return a.getItem()==b.getItem()
       && a.getDamageValue()==b.getDamageValue()&&a.getHoverName().equals(b.getHoverName())
       && Objects.equals(a.getEnchantmentTags(),b.getEnchantmentTags()) && b.getCount()==1;}
  static void opened(FakePlayer p, AbstractContainerMenu m){
    p.containerMenu=m;
    MinecraftForge.EVENT_BUS.post(new PlayerContainerEvent.Open(p,m));
  }
  static int glass(FakePlayer p){return p.getInventory().countItem(Items.GLASS_BOTTLE);}
  static ItemStack take(FakePlayer p,AbstractContainerMenu m,int idx, boolean shift){
    if(shift)return m.quickMoveStack(p,idx);
    var s=m.slots.get(idx);
    if(!s.mayPickup(p))throw new AssertionError("cannot take native result "+idx);
    var out=s.remove(1);
    s.onTake(p,out);
    return out;
  }
  static ItemStack marked(String id,int number){
    var gear=item(id);gear.getOrCreateTag().putInt("RiftstrataSmithing",number);return gear;
  }
  static void effectEvents(ServerLevel w,FakePlayer p,BlockPos at){
    var bus=MinecraftForge.EVENT_BUS;
    p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND,marked("diamond_pickaxe",77));
    for(String id:new String[]{"minecraft:packed_ice","minecraft:snow","riftstrata:frost_rock",
            "riftstrata:polished_frost_rock","riftstrata:frost_rock_bricks","riftstrata:frost_rock_brick_stairs",
            "riftstrata:frost_rock_brick_slab","riftstrata:frost_rock_brick_wall","riftstrata:chiseled_frost_rock","minecraft:stone"}){
       var b=Objects.requireNonNull(ForgeRegistries.BLOCKS.getValue(new ResourceLocation(id)));
       var e=new net.minecraftforge.event.entity.player.PlayerEvent.BreakSpeed(p,b.defaultBlockState(),8,at);
       bus.post(e);
       check(e.getNewSpeed()==(id.equals("minecraft:stone")?8f:12f),"Forge break speed "+id);
    }
    p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET,marked("diamond_boots",79));
    var fall=new net.minecraftforge.event.entity.living.LivingFallEvent(p,10,1);
    bus.post(fall);
    check(fall.getDamageMultiplier()==.75f,"Forge fall event scales damage rather than distance");
    p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD,marked("diamond_helmet",80));
    var freeze=new net.minecraftforge.event.entity.living.LivingAttackEvent(p,p.damageSources().freeze(),1);
    check(bus.post(freeze),"Forge freeze damage cancelled");
    p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS,marked("diamond_leggings",81));
    p.setHealth(8);
    var knockA=new net.minecraftforge.event.entity.living.LivingKnockBackEvent(p,1,0,1);bus.post(knockA);
    p.setHealth(7);
    var knockB=new net.minecraftforge.event.entity.living.LivingKnockBackEvent(p,1,0,1);bus.post(knockB);
    check(knockA.getStrength()==1f&&knockB.getStrength()==.65f,"Forge low-health knockback exactly strict <40 percent");
    p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST,marked("diamond_chestplate",86));
    var breath=new net.minecraftforge.event.entity.living.LivingBreatheEvent(p,false,1,0);
    bus.post(breath);
    check(breath.getConsumeAirAmount()==0,"Forge oxygen consumes no air on first alternating underwater unit");
    var breathing=new net.minecraftforge.event.entity.living.LivingBreatheEvent(p,true,0,0);
    bus.post(breathing);
    check(breathing.canBreathe()&&breathing.getConsumeAirAmount()==0,"Forge chestplate leaves native water breathing alone");
  }
  static net.minecraft.world.entity.monster.Zombie zombie(ServerLevel w,BlockPos at,boolean armor){
    var z=net.minecraft.world.entity.EntityType.ZOMBIE.create(w);
    if(z==null)throw new AssertionError("Zombie fixture not created");
    z.setNoAi(true);z.setSilent(true);z.setNoGravity(true);z.moveTo(at.getX()+.5,at.getY(),at.getZ()+.5,0,0);
    if(armor)z.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST,new ItemStack(Items.DIAMOND_CHESTPLATE));
    if(!w.addFreshEntity(z))throw new AssertionError("Zombie fixture not added");
    return z;
  }
  static void combat(ServerLevel w,FakePlayer p,BlockPos at){
    var bus=MinecraftForge.EVENT_BUS;
    var geom=new net.minecraft.world.phys.AABB(at).inflate(10);
    class Fighter extends FakePlayer {
      Fighter(){super(w,new GameProfile(UUID.randomUUID(),"CraftCombatQA"));}
      @Override public float getAttackStrengthScale(float ignored){return 1;}
      void blockWithTestShield(){
        setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND,marked("shield",83));
        startUsingItem(net.minecraft.world.InteractionHand.OFF_HAND);
        useItemRemaining-=7;
      }
    }
    var actor=new Fighter();
    actor.moveTo(at.getX()+.5,at.getY(),at.getZ()+.5,0,0);actor.setOnGround(true);
    var primary=zombie(w,at.south(2),true);
    var weapon=marked("diamond_sword",82);
    actor.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND,weapon);
    actor.attack(primary);
    var rust=ForgeRegistries.MOB_EFFECTS.getValue(new ResourceLocation("riftstrata:armor_corrosion"));
    check(primary.getHealth()<20&&primary.hasEffect(rust)&&primary.getEffect(rust).getDuration()==60,"actual melee hit triggers existing six-second-gated corrosion for 60 ticks");
    var alternate=zombie(w,at.south(3),true);
    actor.attack(alternate);
    check(!alternate.hasEffect(rust),"same-tick second actual full hit cannot stack corrosion cooldown");
    var sword=marked("netherite_sword",87);
    actor.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND,sword);
    var near=zombie(w,at.south(2).east(2),false);
    var far=zombie(w,at.south(2).east(5),false);
    var targets=new ArrayList<net.minecraft.world.entity.monster.Zombie>();
    for(int i=0;i<3;i++){
      var target=zombie(w,at.south(2).west(2-i),false);targets.add(target);
      actor.attack(target);
      if(i<2)check(near.getHealth()==20,"first two true full attacks have no splash "+i);
    }
    check(near.getHealth()==18&&far.getHealth()==20,"third actual full attack emits two damage nearby only");
    var bow=marked("bow",78);
    actor.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND,bow);
    actor.getInventory().setItem(9,new ItemStack(Items.ARROW,4));
    ((BowItem)bow.getItem()).releaseUsing(bow,w,actor,bow.getUseDuration()-20);
    var arrows=w.getEntitiesOfClass(net.minecraft.world.entity.projectile.AbstractArrow.class,geom,
          projectile->projectile.getOwner()==actor);
    check(arrows.size()==1,"native charged bow released a real shot");
    var hit=zombie(w,at.south(2).east(1),false);
    var arrow=arrows.get(0);
    check(hit.hurt(hit.damageSources().arrow(arrow,actor),4)
          &&hit.getEffect(net.minecraft.world.effect.MobEffects.GLOWING)!=null
          &&hit.getEffect(net.minecraft.world.effect.MobEffects.GLOWING).getDuration()==100,"native arrow damage applies five-second glow");
    actor.blockWithTestShield();
    near.setTarget(actor);far.moveTo(at.getX()+10.5,at.getY(),at.getZ()+.5,0,0);
    far.setTarget(actor);
    check(actor.isBlocking()&&near.getTarget()==actor&&far.getTarget()==actor,"real shield raised and test enemies tracking");
    bus.post(new net.minecraftforge.event.entity.living.ShieldBlockEvent(actor,actor.damageSources().mobAttack(near),4));
    check(near.getTarget()==null&&far.getTarget()==actor,"actual Forge shield block gate clears only six-block target");
    near.setTarget(actor);
    check(near.getTarget()==null,"mirage suppresses immediate native target reacquisition");
    actor.stopUsingItem();
    for(var t:targets)t.discard();
    primary.discard();alternate.discard();near.discard();far.discard();hit.discard();arrow.discard();
  }
  static void run(ServerLevel w,BlockPos at){
    var synthetic=w.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).normalize().getFileName().toString();
    if(!synthetic.contains("Synthetic"))throw new IllegalStateException("Private #286 probe requires Synthetic test world");
    var p=new FakePlayer(w,new GameProfile(UUID.randomUUID(),"CraftSixQA"));
    p.moveTo(at.getX()+.5,at.getY(),at.getZ()+.5,0,0);
    var a=at.offset(1,0,0);var g=at.offset(2,0,0);var n=at.offset(3,0,0);
    w.setBlockAndUpdate(a,Blocks.SMITHING_TABLE.defaultBlockState());
    w.setBlockAndUpdate(g,Blocks.GRINDSTONE.defaultBlockState());
    w.setBlockAndUpdate(n,Blocks.ANVIL.defaultBlockState());
    var smith=ContainerLevelAccess.create(w,a);
    var grind=ContainerLevelAccess.create(w,g);
    var anvil=ContainerLevelAccess.create(w,n);
    for(int i=0;i<ROWS.length;i++){
      int number=i+76;
      var r=ROWS[i];
      p.getInventory().clearContent();
      var base=item(r[1]);base.setDamageValue(base.getMaxDamage()/3);base.setHoverName(Component.literal("Smith no."+number));
      base.enchant(Enchantments.MENDING,1);
      var s=new SmithingMenu(1,p.getInventory(),smith);opened(p,s);
      var reagent=item(r[2]);reagent.setCount(2);
      s.slots.get(0).set(item("riftstrata:"+r[0]));s.slots.get(1).set(base.copy());s.slots.get(2).set(reagent);
      var preview=s.slots.get(3).getItem().copy();
      check(sameGear(base,preview)&&preview.getTag().getInt("RiftstrataSmithing")==number,"native preview identity/name/damage/Mending "+number);
      var taken=take(p,s,3,number%2==0);
      check(sameGear(base,taken)&&s.slots.get(0).getItem().isEmpty()&&s.slots.get(1).getItem().isEmpty()
            &&s.slots.get(2).getItem().getCount()==1,"native manual/shift smith consumes one each "+number);
      check(glass(p)==(number==82?1:0),"exact smith container remainder "+number);
      s.slots.get(0).set(item("riftstrata:"+r[0]));s.slots.get(1).set(taken.copy());
      check(s.slots.get(3).getItem().isEmpty(),"native no double upgrade "+number);
      p.getInventory().clearContent();
      var wheel=new GrindstoneMenu(2,p.getInventory(),grind);opened(p,wheel);
      wheel.slots.get(0).set(taken.copy());
      var wrong=item(r[3].equals("amethyst_shard")?"blue_ice":"amethyst_shard");
      check(!wheel.slots.get(1).mayPlace(wrong),"wrong solvent insertion refused "+number);
      var solvent=item(r[3]);
      check(wheel.slots.get(1).mayPlace(solvent)&&wheel.slots.get(1).getMaxStackSize(solvent)==1,"native second slot correct solvent "+number);
      wheel.slots.get(1).set(solvent);
      check(sameGear(base,wheel.slots.get(2).getItem())&&!wheel.slots.get(2).getItem().getTag().contains("RiftstrataSmithing"),"native grind preview preserves original "+number);
      p.experienceLevel=17;
      var clean=take(p,wheel,2,number%2!=0);
      check(sameGear(base,clean)&&!clean.getTag().contains("RiftstrataSmithing")
        &&wheel.slots.get(0).getItem().isEmpty()&&wheel.slots.get(2).getItem().isEmpty()
        &&(number==81||number==82?wheel.slots.get(1).getItem().is(Items.GLASS_BOTTLE):wheel.slots.get(1).getItem().isEmpty())
        &&p.experienceLevel==17,"native grind take no repeat or refund, preserve Mending "+number);
      if(number==76) {
        var up=new SmithingMenu(3,p.getInventory(),smith);opened(p,up);
        up.slots.get(0).set(item("netherite_upgrade_smithing_template"));
        up.slots.get(1).set(taken.copy());up.slots.get(2).set(item("netherite_ingot"));
        check(up.slots.get(3).getItem().is(Items.NETHERITE_CHESTPLATE)
          &&up.slots.get(3).getItem().getTag().getInt("RiftstrataSmithing")==76,"unmodified vanilla netherite upgrade retains marker");
        up.slots.get(0).set(item("sentry_armor_trim_smithing_template"));up.slots.get(2).set(item("redstone"));
        check(up.slots.get(3).getItem().is(Items.DIAMOND_CHESTPLATE)
          &&up.slots.get(3).getItem().getTag().contains("Trim"),"unmodified vanilla trim works on enhanced armor");
      }
    }
    for(var r:REPAIRS){
       p.getInventory().clearContent();
       var base=item("riftstrata:"+r[0]);base.setDamageValue(base.getMaxDamage()*3/4);
       base.setHoverName(Component.literal("Repair witness"));base.enchant(Enchantments.MENDING,1);
       var m=new AnvilMenu(4,p.getInventory(),anvil);opened(p,m);
       var addition=item(r[1]);addition.setCount(2);
       p.experienceLevel=20;
       m.slots.get(0).set(base.copy());m.slots.get(1).set(addition);
       var out=m.slots.get(2).getItem().copy();
       var expected=base.copy();expected.setDamageValue(base.getDamageValue()-base.getMaxDamage()*Integer.parseInt(r[2])/100);
       check(sameGear(expected,out)&&m.getCost()==Integer.parseInt(r[3]),"native anvil preview durability ratio and level cost "+r[0]);
       take(p,m,2,true);
       check(m.slots.get(1).getItem().getCount()==1&&p.experienceLevel==20-Integer.parseInt(r[3]),"native anvil only consumes one reagent + actual level cost "+r[0]);
       base.setDamageValue(0);m.slots.get(0).set(base);
       check(m.slots.get(2).getItem().isEmpty(),"full anvil item cannot consume materials "+r[0]);
    }
    p.getInventory().clearContent();
    var ordinary=new GrindstoneMenu(5,p.getInventory(),grind);opened(p,ordinary);
    var bow=item("bow");bow.enchant(Enchantments.MENDING,1);
    ordinary.slots.get(0).set(bow);
    check(ordinary.slots.get(2).getItem().is(Items.BOW)&&ordinary.slots.get(2).getItem().getEnchantmentTags().isEmpty(),"ordinary one-slot grind still removes vanilla enchantment");
    effectEvents(w,p,at);
    if(Boolean.getBoolean("riftstrata.crafts6.combat"))combat(w,p,at);
    if(Boolean.getBoolean("riftstrata.crafts6.persist")){
      var pos=at.offset(4,0,0);
      if(Boolean.getBoolean("riftstrata.crafts6.reload")){
        var holder=w.getBlockEntity(pos);
        check(holder instanceof net.minecraft.world.level.block.entity.BarrelBlockEntity,"cold Forge reload preserves block entity");
        var kept=((net.minecraft.world.level.block.entity.BarrelBlockEntity)holder).getItem(0);
        check(kept.is(Items.DIAMOND_SWORD)&&kept.getDamageValue()==71&&kept.getTag().getInt("RiftstrataSmithing")==82
            &&kept.getHoverName().getString().equals("Persistent Smithing")&&!kept.getEnchantmentTags().isEmpty(),
            "cold Forge reload preserves exact native Mark/name/damage/enchantment");
      }else{
        w.setBlockAndUpdate(pos,Blocks.BARREL.defaultBlockState());
        var barrel=(net.minecraft.world.level.block.entity.BarrelBlockEntity)w.getBlockEntity(pos);
        var save=marked("diamond_sword",82);
        save.setDamageValue(71);save.setHoverName(Component.literal("Persistent Smithing"));save.enchant(Enchantments.MENDING,1);
        barrel.setItem(0,save);barrel.setChanged();
        check(barrel.getItem(0).getTag().getInt("RiftstrataSmithing")==82,"mark test gear placed into actual persistence container");
      }
    }
    System.out.println("CRAFT6_NATIVE_PASS total="+ok);
  }
  @SubscribeEvent public static void commands(RegisterCommandsEvent e){
    if(!Boolean.getBoolean("riftstrata.crafts6.qa"))return;
    e.getDispatcher().register(Commands.literal("riftcraft6probe").requires(s->s.hasPermission(4)).executes(c->{
      try{run(c.getSource().getLevel(),BlockPos.containing(c.getSource().getPosition()));}
      catch(Throwable t){t.printStackTrace();System.out.println("CRAFT6_NATIVE_HOLD passed="+ok+" "+t);}
      return 1;
    }));
  }
}
