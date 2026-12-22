package privateqa.crafts5;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

@Mod("riftcraftsfiveqa")
public final class Crafts5Observer {
    private static ServerLevel world;
    private static BlockPos origin, anomaly, lamp, blood, signal, shot, bell, hopper;
    private static int tick, count, stage, weapon, sub;
    private static long runDay;
    private static Mob danger, visible, hidden;
    private static double frontArmor, rearArmor;
    private static final List<String> AMMUNITION=List.of("silverlight_arrow","armor_piercing_arrow","ringing_arrow","holy_salt_bottle","corrosion_bottle");
    private static final String[][] RECIPES={
        {"blood_moon_sensor","daylight_detector","redstone","redstone","spider_eye","copper_ingot","copper_ingot"},
        {"anomaly_detector","sculk_sensor","amethyst_shard","amethyst_shard","bone","bone","copper_ingot","copper_ingot"},
        {"starlight_lamp","redstone_lamp","redstone_lamp","riftstrata:fallen_star","amethyst_shard","amethyst_shard"},
        {"spirit_bell","bell","riftstrata:holy_salt_bottle","iron_ingot","iron_ingot"},
        {"rift_sensor","comparator","ender_eye","amethyst_shard","amethyst_shard","obsidian","obsidian"},
        {"miner_beacon_lamp","lantern","lantern","lantern","lantern","glow_ink_sac","copper_ingot"}
    };
    private static final int[] OUTPUT={1,1,2,1,1,4};
    public Crafts5Observer() { MinecraftForge.EVENT_BUS.register(Crafts5Observer.class); }
    private static void check(boolean truth,String note) {
        if(!truth) throw new AssertionError(note);
        System.out.println("CRAFTS5_NATIVE_ASSERT "+(++count)+" "+note);
    }
    private static Block block(String id) { return ForgeRegistries.BLOCKS.getValue(new ResourceLocation("riftstrata",id)); }
    private static ItemStack item(String id) {
        return new ItemStack(Objects.requireNonNull(ForgeRegistries.ITEMS.getValue(
            new ResourceLocation(id.contains(":")?id:"minecraft:"+id))));
    }
    private static void put(BlockPos at, Block b) { world.setBlockAndUpdate(at,b.defaultBlockState()); }
    private static int power(BlockPos at) { return world.getBlockState(at).getValue(BlockStateProperties.POWER); }
    private static Mob spawn(String id, BlockPos at) {
        var subject=(Mob)Objects.requireNonNull(ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation(id))).create(world);
        subject.setNoAi(true); subject.setNoGravity(true);
        subject.moveTo(at.getX()+.5,at.getY(),at.getZ()+.5,0,0);
        if (!world.addFreshEntity(subject)) throw new AssertionError("cannot add fixture "+id);
        return subject;
    }
    @SubscribeEvent public static void command(RegisterCommandsEvent event) {
        if(!Boolean.getBoolean("riftstrata.crafts5.qa"))return;
        event.getDispatcher().register(net.minecraft.commands.Commands.literal("riftcrafts5probe")
            .requires(s->s.hasPermission(4))
            .executes(c->{
                var level=c.getSource().getLevel();
                if(!level.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT)
                    .normalize().getFileName().toString().contains("Synthetic"))
                    throw new IllegalStateException("private observer only runs on an explicit Synthetic test save");
                origin=BlockPos.containing(c.getSource().getPosition());world=level;return 1;
            }));
    }
    private static void recipes() {
        var abstractMenu=new AbstractContainerMenu(null,0) {
            @Override public ItemStack quickMoveStack(Player p,int i){return ItemStack.EMPTY;}
            @Override public boolean stillValid(Player p){return true;}
        };
        for(int id=0;id<RECIPES.length;id++) {
            var row=RECIPES[id];
            var inv=new TransientCraftingContainer(abstractMenu,3,3);
            for(int i=1;i<row.length;i++)inv.setItem(i-1,item(row[i]));
            @SuppressWarnings("unchecked") var recipe=(Recipe<TransientCraftingContainer>)world.getRecipeManager()
                .byKey(new ResourceLocation("riftstrata",row[0])).orElseThrow();
            check(recipe.matches(inv,world),"native recipe matches "+row[0]);
            var made=recipe.assemble(inv,world.registryAccess());
            check(made.is(block(row[0]).asItem()) && made.getCount()==OUTPUT[id],"native result count "+row[0]+" x"+made.getCount());
            if(row[0].equals("spirit_bell"))check(recipe.getRemainingItems(inv).get(1).is(Items.GLASS_BOTTLE),"vanilla craft returns exactly a bottle");
        }
    }
    private static boolean scheduled(long seed,long day) {
        long x=seed ^ (day*0x9E3779B97F4A7C15L) ^ 0x24BB2E7186C91D37L;
        x=(x^(x>>>30))*0xBF58476D1CE4E5B9L;
        x=(x^(x>>>27))*0x94D049BB133111EBL;
        x^=x>>>31;
        return Math.floorMod(x,6L)==0;
    }
    private static void elapsed(int time, int next) { if (tick>=time) {stage=next;sub=0;} }
    private static void emitAt(BlockPos d, boolean on) { put(d.west(),on?Blocks.REDSTONE_BLOCK:Blocks.AIR); }
    @SubscribeEvent public static void everyTick(TickEvent.ServerTickEvent e) {
        if(world==null||e.phase!=TickEvent.Phase.END)return;
        try {
            tick++;sub++;
            if(tick>1400) throw new AssertionError("timeout at stage "+stage+" sub="+sub);
            switch(stage) {
            case 0 -> {
                recipes();
                anomaly=origin.offset(2,0,1); lamp=origin.offset(6,0,2); blood=origin.offset(1,0,5); bell=origin.offset(2,0,-8);
                shot=origin.offset(6,0,13); hopper=shot.above(); signal=lamp.west();
                put(anomaly,block("anomaly_detector")); put(blood,block("blood_moon_sensor")); put(lamp,block("starlight_lamp"));
                var miner=origin.offset(1,0,2);
                put(miner.below(),Blocks.STONE);put(miner,block("miner_beacon_lamp"));
                check(world.getBlockState(miner).getLightEmission()==14,"miner light emission 14");
                put(miner.above(2),Blocks.STONE);
                world.setBlockAndUpdate(miner.above(),block("miner_beacon_lamp").defaultBlockState().setValue(BlockStateProperties.HANGING,true));
                check(world.getBlockState(miner.above()).getValue(BlockStateProperties.HANGING),"miner lantern on ceiling retains native hanging state");
                put(signal,Blocks.REDSTONE_BLOCK);
                check(world.getBlockState(lamp).getLightEmission()==15,"star lamp receives 15 physical luminance");
                put(signal,Blocks.AIR);
                check(world.getBlockState(lamp).getLightEmission()==0,"star lamp loses input, actual luminance zero");
                danger=spawn("riftstrata:wendigo",anomaly.east(7));
                runDay=Math.floorDiv(world.getDayTime(),24000L)+1;
                while(!scheduled(world.getSeed(),runDay))runDay++;
                world.setDayTime(runDay*24000+11540);
                stage=1;sub=0;
            }
            case 1 -> { if(sub>=82) {
                check(power(anomaly)==15,"anomaly sees actual tagged hostile at 7 blocks");
                check(power(blood)==7,"real BloodNight OMEN gives seven");
                danger.moveTo(anomaly.getX()+15.5,anomaly.getY(),anomaly.getZ()+.5,0,0);
                world.setDayTime(runDay*24000+14000);
                stage=2;sub=0;
            }}
            case 2 -> { if(sub>=82) {
                check(power(anomaly)==0,"target outside 12 does not power detector");
                check(power(blood)==15,"real BloodNight RISING gives fifteen");
                danger.discard();
                world.setDayTime(runDay*24000+22200);
                put(bell,block("spirit_bell"));
                visible=spawn("riftstrata:wraith",bell.east(4));hidden=spawn("riftstrata:wraith",bell.north(5));
                visible.setInvisible(true);hidden.setInvisible(true);
                put(bell.north(2),Blocks.STONE);put(bell.north(2).above(),Blocks.STONE);
                emitAt(bell,true);
                check(!visible.isInvisible()&&hidden.isInvisible(),"rising bell reveals visible Wraith only; solid wall protects control");
                emitAt(bell,false);visible.setInvisible(true);emitAt(bell,true);
                check(visible.isInvisible(),"second rising edge in cooldown suppressed");
                emitAt(bell,false);
                stage=3;sub=0;
            }}
            case 3 -> { if(sub>=48) {
                check(power(blood)==0,"real BloodNight EBB resets the circuit");
                world.setBlockAndUpdate(shot,Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING,Direction.EAST));
                world.setBlockAndUpdate(hopper,Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING,Direction.DOWN));
                var funnel=(HopperBlockEntity)world.getBlockEntity(hopper);
                var stack=item("riftstrata:"+AMMUNITION.get(0));stack.setCount(2);funnel.setItem(0,stack);
                stage=4;sub=0;
            }}
            case 4 -> { if(sub>=32) {
                var slot=(DispenserBlockEntity)world.getBlockEntity(shot);
                check(slot.getItem(0).getCount()==2,"ordinary hopper actually fills vanilla dispenser");
                put(hopper,Blocks.AIR); emitAt(shot,true);
                stage=5;sub=0;
            }}
            case 5 -> { if(sub==6) {
                var slot=(DispenserBlockEntity)world.getBlockEntity(shot);
                var hits=world.getEntitiesOfClass(Projectile.class,new AABB(shot).inflate(17),
                    p->p.getType()==ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation("riftstrata",weapon<3?"wild_arrow":"wild_bottle")));
                check(slot.getItem(0).getCount()==1 && hits.size()==1 && hits.get(0).getOwner()==null,
                    "one actual paid ownerless projectile "+AMMUNITION.get(weapon));
                var serialized=hits.get(0).saveWithoutId(new net.minecraft.nbt.CompoundTag());
                if(weapon<3){
                    int kind=weapon==0?1:weapon==1?2:0;
                    check(serialized.getByte("Kind")==kind && serialized.getBoolean("DispenserShot"),"original arrow kind "+kind);
                }else {
                    var shot=(net.minecraft.world.entity.projectile.ThrowableItemProjectile)hits.get(0);
                    check(shot.getItem().is(item("riftstrata:"+AMMUNITION.get(weapon)).getItem()),"original bottle variant "+AMMUNITION.get(weapon));
                }
                hits.forEach(Projectile::discard);
                emitAt(shot,false);
                if(++weapon>=AMMUNITION.size()){
                    world.setBlockAndUpdate(shot,Blocks.DROPPER.defaultBlockState().setValue(DispenserBlock.FACING,Direction.EAST));
                    var drop=(DispenserBlockEntity)world.getBlockEntity(shot);
                    drop.setItem(0,item("riftstrata:holy_salt_bottle"));emitAt(shot,true);stage=7;sub=0;
                } else { stage=6;sub=0; }
            }}
            case 6 -> { if(sub>=6) {
                var slot=(DispenserBlockEntity)world.getBlockEntity(shot);
                var stack=item("riftstrata:"+AMMUNITION.get(weapon));stack.setCount(2);slot.setItem(0,stack);
                emitAt(shot,true);stage=5;sub=0;
            }}
            case 7 -> { if(sub==6) {
                var drops=world.getEntitiesOfClass(ItemEntity.class,new AABB(shot).inflate(4),i->i.getItem().is(item("riftstrata:holy_salt_bottle").getItem()));
                check(drops.size()==1,"vanilla dropper drops original item, no extra projectile");
                emitAt(shot,false);visible.discard();hidden.discard();
                world.setBlockAndUpdate(shot,Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING,Direction.EAST));
                for(int z=-1;z<=1;z++)for(int y=0;y<=1;y++)put(shot.offset(4,y,z),Blocks.STONE);
                visible=spawn("riftstrata:wraith",shot.offset(3,0,1));
                hidden=spawn("riftstrata:wraith",shot.offset(5,0,0));
                visible.setInvisible(true);hidden.setInvisible(true);
                var actual=(DispenserBlockEntity)world.getBlockEntity(shot);
                actual.setItem(0,item("riftstrata:holy_salt_bottle"));
                emitAt(shot,true);stage=8;sub=0;
            }}
            case 8 -> { if(sub==16) {
                var slow=net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN;
                check(!visible.isInvisible() && visible.hasEffect(slow) && hidden.isInvisible() && !hidden.hasEffect(slow),
                    "launched salt actually shatters against solid wall, reveals nearby Wraith but never reaches behind");
                emitAt(shot,false);visible.discard();hidden.discard();
                visible=spawn("minecraft:zombie",shot.offset(3,0,1));
                hidden=spawn("minecraft:zombie",shot.offset(5,0,0));
                visible.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST,new ItemStack(Items.IRON_CHESTPLATE));
                hidden.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST,new ItemStack(Items.IRON_CHESTPLATE));
                var armor=net.minecraft.world.entity.ai.attributes.Attributes.ARMOR;
                frontArmor=visible.getAttributeValue(armor);rearArmor=hidden.getAttributeValue(armor);
                stage=9;sub=0;
            }}
            case 9 -> { if(sub==5) {
                var actual=(DispenserBlockEntity)world.getBlockEntity(shot);
                actual.setItem(0,item("riftstrata:corrosion_bottle"));
                emitAt(shot,true);stage=10;sub=0;
            }}
            case 10 -> { if(sub==16) {
                var armor=net.minecraft.world.entity.ai.attributes.Attributes.ARMOR;
                var effect=ForgeRegistries.MOB_EFFECTS.getValue(new ResourceLocation("riftstrata","armor_corrosion"));
                double once=visible.getAttributeValue(armor);
                check(effect!=null && visible.hasEffect(effect) && !hidden.hasEffect(effect) &&
                    Math.abs(once-frontArmor*.8)<.01 && Math.abs(hidden.getAttributeValue(armor)-rearArmor)<.01,
                    "launched corrosion changes only visible armored target through the original impact handler");
                emitAt(shot,false);stage=11;sub=0;
            }}
            case 11 -> { if(sub==5) {
                var actual=(DispenserBlockEntity)world.getBlockEntity(shot);
                actual.setItem(0,item("riftstrata:corrosion_bottle"));
                emitAt(shot,true);stage=12;sub=0;
            }}
            case 12 -> { if(sub==16) {
                double twice=visible.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR);
                check(Math.abs(twice-frontArmor*.8)<.01,"two shots do not stack armor corrosion");
                emitAt(shot,false);visible.discard();hidden.discard();
                System.out.println("CRAFTS5_NATIVE_PASS count="+count);world=null;
            }}
            default -> throw new AssertionError("unknown stage "+stage);
            }
        } catch(Throwable error) {
            System.out.println("CRAFTS5_NATIVE_HOLD tick="+tick+" stage="+stage+" "+error);
            error.printStackTrace(System.out);world=null;
        }
    }
}
