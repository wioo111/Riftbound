package dev.crafts287qa;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.brewing.BrewingRecipeRegistry;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

@Mod("crafts287qa")
public final class Crafts287Observer {
    private ServerLevel l;
    private ServerPlayer p;
    private EmbeddedChannel wire;
    private BlockPos o;
    private long start;
    private int counts,phase,pairPaused;
    private boolean wasPaused,wasLit,wardChecked,frostChecked;
    private net.minecraft.world.entity.monster.Vex spirit;
    private net.minecraft.world.entity.monster.Zombie frostOpen, frostBlocked;
    public Crafts287Observer(){MinecraftForge.EVENT_BUS.addListener(this::boot);MinecraftForge.EVENT_BUS.addListener(this::tick);}
    private static ResourceLocation key(String id){return new ResourceLocation("riftstrata",id);}
    private static Item item(String id){return Objects.requireNonNull(ForgeRegistries.ITEMS.getValue(key(id)),id);}
    private static Potion potion(String id){return Objects.requireNonNull(ForgeRegistries.POTIONS.getValue(key(id)),id);}
    private static Block block(String id){return Objects.requireNonNull(ForgeRegistries.BLOCKS.getValue(key(id)),id);}
    private void check(String label,boolean b){
        if(!b)throw new AssertionError(label);
        System.out.println("CRAFTS287_ASSERT "+(++counts)+" "+label);
    }
    private BlockPos fire(int i){return o.offset(i*4,0,3);}
    private BlockPos warmStand(){return o.offset(0,0,8);}
    private BlockPos coldStand(){return o.offset(4,0,8);}
    private BlockPos ward(){return o.offset(2,0,-4);}
    private CampfireBlockEntity fireEntity(int i){return (CampfireBlockEntity)l.getBlockEntity(fire(i));}
    private void floor(BlockPos b){l.setBlock(b.below(),Blocks.STONE.defaultBlockState(),3);}
    private void go(BlockPos b){p.teleportTo(l,b.getX()+.5,b.getY(),b.getZ()+.5,0,0);}
    private boolean handClick(BlockPos b,ItemStack s){
        p.setItemInHand(InteractionHand.MAIN_HAND,s);
        go(b.north());
        var hit=new BlockHitResult(Vec3.atCenterOf(b),Direction.UP,b,false);
        return MinecraftForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(p,InteractionHand.MAIN_HAND,b,hit));
    }
    private void makeFire(int i,boolean soul){
        var pos=fire(i);floor(pos);
        for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++){floor(pos.offset(x,0,z));if(x!=0||z!=0)l.setBlock(pos.offset(x,0,z),Blocks.STONE.defaultBlockState(),3);}
        l.setBlockAndUpdate(pos,(soul?Blocks.SOUL_CAMPFIRE:Blocks.CAMPFIRE).defaultBlockState().setValue(CampfireBlock.LIT,true));
    }
    private void setupPlayer(){
        p=new ServerPlayer(l.getServer(),l,new GameProfile(UUID.randomUUID(),"Craft287Synthetic"));
        var c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();
        l.getServer().getPlayerList().placeNewPlayer(c,p);p.setGameMode(GameType.SURVIVAL);p.setNoGravity(true);
        go(o);
    }
    private void boot(ServerStartedEvent e){
        if(!Boolean.getBoolean("riftstrata.qa287"))return;
        if(!e.getServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().endsWith("Crafts287Synthetic"))
            throw new IllegalArgumentException("private #287 test needs synthetic world");
        try{
            l=e.getServer().overworld();var spawn=l.getSharedSpawnPos();
            o=new BlockPos(((spawn.getX()>>4)<<4)+5,220,((spawn.getZ()>>4)<<4)+5);
            setupPlayer();start=l.getGameTime();
            if(Boolean.getBoolean("riftstrata.qa287.cold")){
                check("true restarted campfire still holds uncooked input",fireEntity(7).getItems().get(0).is(Items.ROTTEN_FLESH));
                var be=(BrewingStandBlockEntity)l.getBlockEntity(coldStand());
                check("true restart retains in-process brew inputs",be.getItem(3).is(item("holy_salt_bottle")));
                phase=2;return;
            }
            setupBrewing();
            cauldrons();
            for(int i=0;i<7;i++)makeFire(i,i!=6);
            check("ordinary campfire does not claim ritual materials",!handClick(fire(6),new ItemStack(Items.ROTTEN_FLESH))&&p.getMainHandItem().getCount()==1);
            check("soul input I01 in real slot",handClick(fire(0),new ItemStack(Items.ROTTEN_FLESH))&&fireEntity(0).getItems().get(0).is(Items.ROTTEN_FLESH));
            check("soul input I02 native slot",handClick(fire(1),new ItemStack(Items.PHANTOM_MEMBRANE)));
            check("soul insert first I03 candle",handClick(fire(2),new ItemStack(Items.CANDLE)));
            check("single candle cannot drain salt",!handClick(fire(2),new ItemStack(item("holy_salt_bottle")))&&p.getMainHandItem().getCount()==1);
            check("soul second I03 candle uses separate slot",handClick(fire(2),new ItemStack(Items.CANDLE))&&fireEntity(2).getItems().get(1).is(Items.CANDLE));
            int prior=bottles();
            check("salted pair spends exactly one and returns one bottle",handClick(fire(2),new ItemStack(item("holy_salt_bottle"),2))&&p.getMainHandItem().getCount()==1&&bottles()==prior+1);
            check("already salted pair cannot spend again",!handClick(fire(2),new ItemStack(item("holy_salt_bottle")))&&p.getMainHandItem().getCount()==1&&bottles()==prior+1);
            check("soul input I04 native slot",handClick(fire(3),new ItemStack(Items.AMETHYST_SHARD)));
            check("soul input I05 spends one of three",handClick(fire(4),new ItemStack(item("neural_tissue"),3))&&p.getMainHandItem().getCount()==2);
            handClick(fire(5),new ItemStack(Items.CANDLE));handClick(fire(5),new ItemStack(Items.CANDLE));handClick(fire(5),new ItemStack(item("holy_salt_bottle")));
            // Drop evidence from original CampfireBlock.onRemove, not by synthetic replacement drops.
            l.destroyBlock(fire(5),true);
            check("break returns two pending original candles but no full salt or output",
                  dropped(fire(5),Items.CANDLE)==2&&dropped(fire(5),item("holy_salt_bottle"))==0&&dropped(fire(5),item("ward_candle"))==0);
            setupWard();
            setupFrost();
            start=l.getGameTime();phase=1;
        }catch(Throwable x){fail(x);}
    }
    private int bottles(){return p.getInventory().countItem(Items.GLASS_BOTTLE);}
    private int dropped(BlockPos q,Item item){
        return l.getEntitiesOfClass(ItemEntity.class,new AABB(q).inflate(1.25)).stream()
            .map(ItemEntity::getItem).filter(s->s.is(item)).mapToInt(ItemStack::getCount).sum();
    }
    private void setupBrewing(){
        String[] ids={"spirit_sight","warmth","steadfast","hunter_sight","purity","deep_dive","blood_fury"};
        Item[] reagent={Items.GLOW_INK_SAC,Items.SWEET_BERRIES,item("rock_shell_fragment"),Items.RABBIT,item("holy_salt_bottle"),item("raw_eel"),item("neural_tissue")};
        for(int i=0;i<ids.length;i++){
            var start=PotionUtils.setPotion(new ItemStack(Items.POTION),Potions.AWKWARD);
            var brewed=BrewingRecipeRegistry.getOutput(start,new ItemStack(reagent[i]));
            check("bound native Forge brew #"+(111+i),!brewed.isEmpty()&&PotionUtils.getPotion(brewed)==potion(ids[i]));
            var splash=BrewingRecipeRegistry.getOutput(brewed,new ItemStack(Items.GUNPOWDER));
            check("native splash #"+(111+i),splash.is(Items.SPLASH_POTION)&&PotionUtils.getPotion(splash)==potion(ids[i]));
            var lingering=BrewingRecipeRegistry.getOutput(splash,new ItemStack(Items.DRAGON_BREATH));
            check("native lingering policy #"+(111+i),i==4?lingering.isEmpty():
                    lingering.is(Items.LINGERING_POTION)&&PotionUtils.getPotion(lingering)==potion(ids[i]));
        }
        for(var id:List.of("steadfast","deep_dive","blood_fury")){
            var base=PotionUtils.setPotion(new ItemStack(Items.POTION),potion(id));
            var longer=BrewingRecipeRegistry.getOutput(base,new ItemStack(Items.REDSTONE));
            var stronger=BrewingRecipeRegistry.getOutput(base,new ItemStack(Items.GLOWSTONE_DUST));
            check("redstone/stronger shorter mutually exclusive "+id,
                PotionUtils.getPotion(longer)==potion("long_"+id)&&PotionUtils.getPotion(stronger)==potion("strong_"+id)
                &&BrewingRecipeRegistry.getOutput(longer,new ItemStack(Items.GLOWSTONE_DUST)).isEmpty());
        }
        p.addEffect(new MobEffectInstance(MobEffects.POISON,800));
        p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,800));
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,800));
        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,800));
        var sickness=ForgeRegistries.MOB_EFFECTS.getValue(key("mana_sickness"));
        var corrosion=ForgeRegistries.MOB_EFFECTS.getValue(key("armor_corrosion"));
        p.addEffect(new MobEffectInstance(sickness,800));p.addEffect(new MobEffectInstance(corrosion,800));
        potion("purity").getEffects().get(0).getEffect().applyInstantenousEffect(null,null,p,0,1);
        check("purity only clears four requested effects",!p.hasEffect(MobEffects.POISON)&&!p.hasEffect(MobEffects.WEAKNESS)
             &&!p.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)&&!p.hasEffect(corrosion)&&p.hasEffect(sickness)&&p.hasEffect(MobEffects.DAMAGE_RESISTANCE));
        fillStand(warmStand());
    }
    private void fillStand(BlockPos at){
        floor(at);l.setBlock(at,Blocks.BREWING_STAND.defaultBlockState(),3);
        var be=(BrewingStandBlockEntity)l.getBlockEntity(at);
        for(int j=0;j<3;j++)be.setItem(j,PotionUtils.setPotion(new ItemStack(Items.POTION),Potions.AWKWARD));
        be.setItem(3,new ItemStack(item("holy_salt_bottle")));be.setItem(4,new ItemStack(Items.BLAZE_POWDER));
    }
    private void standCheck(BlockPos at){
        var stand=(BrewingStandBlockEntity)l.getBlockEntity(at);
        boolean all=true;
        for(int i=0;i<3;i++)all &= stand.getItem(i).is(Items.POTION)&&PotionUtils.getPotion(stand.getItem(i))==potion("purity");
        check("true three-bottle native brew paid blaze powder and returned exactly one glass",
            all&&stand.getItem(3).is(Items.GLASS_BOTTLE)&&stand.getItem(3).getCount()==1&&stand.getItem(4).isEmpty());
    }
    private void cauldrons(){
        Item[] input={item("corruption_rock"),item("crimson_rock"),item("rusted_iron_parts"),Items.GLASS_BOTTLE};
        Item[] output={Items.DEEPSLATE,Items.RED_TERRACOTTA,Items.IRON_NUGGET,item("frost_bottle")};
        for(int i=0;i<4;i++){
            var pos=o.offset(i*3,0,-3);floor(pos);
            var state=(i==3?Blocks.POWDER_SNOW_CAULDRON:Blocks.WATER_CAULDRON).defaultBlockState().setValue(LayeredCauldronBlock.LEVEL,2);
            l.setBlock(pos,state,3);
            p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(input[i]));
            var used=state.use(l,p,InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atCenterOf(pos),Direction.UP,pos,false));
            check("native cauldron consumes exactly one level #"+(28+i),
                used.consumesAction()&&p.getMainHandItem().is(output[i])&&p.getMainHandItem().getCount()==1
                   &&l.getBlockState(pos).getValue(LayeredCauldronBlock.LEVEL)==1);
        }
    }
    private boolean ignite(BlockPos pos){
        var stack=new ItemStack(Items.FLINT_AND_STEEL);
        var canceled=handClick(pos,stack);
        if(!canceled)stack.useOn(new UseOnContext(p,InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atCenterOf(pos),Direction.UP,pos,false)));
        return !canceled;
    }
    private void setupWard(){
        floor(ward());l.setBlock(ward(),block("ward_candle").defaultBlockState(),3);
        check("ward uses real compatible native candle ignition",ignite(ward())&&l.getBlockState(ward()).getValue(AbstractCandleBlock.LIT));
        var other=ward().east(2);floor(other);l.setBlock(other,block("ward_candle").defaultBlockState(),3);
        check("nearby ward does not stack",!ignite(other)&&!l.getBlockState(other).getValue(AbstractCandleBlock.LIT));
        spirit=EntityType.VEX.create(l);var q=ward().west(2);
        spirit.moveTo(q.getX()+.5,q.getY()+.6,q.getZ()+.5,0,0);spirit.setNoAi(true);spirit.setNoGravity(true);spirit.setTarget(p);
        check("spawned tagged Vex as live ward witness",l.addFreshEntity(spirit)&&spirit.getTarget()==p);
    }
    private void setupFrost(){
        var center=o.offset(0,0,-9);floor(center);floor(center.east());floor(center.west(2));
        l.setBlock(center.west(),Blocks.STONE.defaultBlockState(),3);
        l.setBlock(center.west().above(),Blocks.STONE.defaultBlockState(),3);
        frostOpen=EntityType.ZOMBIE.create(l);
        frostBlocked=EntityType.ZOMBIE.create(l);
        frostOpen.moveTo(center.getX()+1.65,center.getY(),center.getZ()+.5,0,0);
        frostBlocked.moveTo(center.getX()-1.1,center.getY(),center.getZ()+.5,0,0);
        for(var z:List.of(frostOpen,frostBlocked)){
            z.setNoAi(true);z.setNoGravity(true);l.addFreshEntity(z);
        }
        go(center.south(2));
        var bottle=new ItemStack(item("frost_bottle"),2);p.setItemInHand(InteractionHand.MAIN_HAND,bottle);
        check("new frost item throws one native bottle using existing entity",
            bottle.getItem().use(l,p,InteractionHand.MAIN_HAND).getResult().consumesAction()&&p.getMainHandItem().getCount()==1);
        var proj=l.getEntitiesOfClass(net.minecraft.world.entity.projectile.Projectile.class,p.getBoundingBox().inflate(5),
            x->x.getOwner()==p&&new ResourceLocation("riftstrata","wild_bottle").equals(ForgeRegistries.ENTITY_TYPES.getKey(x.getType())))
            .stream().findFirst().orElseThrow();
        Vec3 c=Vec3.atCenterOf(center);
        proj.moveTo(c.x,c.y+.2,c.z,0,0);proj.setDeltaMovement(0,-.60,0);
        p.setHealth(p.getMaxHealth()/2);
        var effect=ForgeRegistries.MOB_EFFECTS.getValue(key("blood_fury"));
        p.addEffect(new MobEffectInstance(effect,400));
        var attack=new net.minecraftforge.event.entity.living.LivingHurtEvent(frostOpen,l.damageSources().playerAttack(p),10);
        MinecraftForge.EVENT_BUS.post(attack);
        check("exact half health does not amplify",Math.abs(attack.getAmount()-10)<.01);
        p.setHealth(p.getMaxHealth()/2-1);
        var low=new net.minecraftforge.event.entity.living.LivingHurtEvent(frostOpen,l.damageSources().playerAttack(p),10);
        MinecraftForge.EVENT_BUS.post(low);
        check("below half health genuine player damage event gains 20%",Math.abs(low.getAmount()-12)<.01);
        p.setHealth(p.getMaxHealth());
    }
    private void tick(TickEvent.ServerTickEvent e){
        if(phase<=0||e.phase!=TickEvent.Phase.END)return;
        if(wire!=null){Object packet;while((packet=wire.readOutbound())!=null)ReferenceCountUtil.release(packet);}
        long age=l.getGameTime()-start;
        try{
            if(phase==2){
                if(age>=650){standCheck(coldStand());check("cold campfire resumes and yields one",fireEntity(7).getItems().get(0).isEmpty()&&dropped(fire(7),Items.BONE_MEAL)==1);
                    System.out.println("CRAFTS287_COLD_PASS "+counts);phase=0;}
                return;
            }
            if(!frostChecked&&age>=20){
                frostChecked=true;
                var slow=frostOpen.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
                check("frost splash slows only visible target and leaves wall unchanged",slow!=null&&slow.getAmplifier()==0
                    &&slow.getDuration()<=60&&!frostBlocked.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)
                    &&l.getBlockState(o.offset(-1,0,-9)).is(Blocks.STONE));
            }
            if(!wasPaused&&age>=160){
                wasPaused=true;
                var b=fireEntity(2);pairPaused=b.getPersistentData().getCompound("riftstrata_soul_rites").getInt("pair_left");
                CampfireBlock.dowse(p,l,fire(2),l.getBlockState(fire(2)));
                l.setBlockAndUpdate(fire(2),l.getBlockState(fire(2)).setValue(CampfireBlock.LIT,false));
            }
            if(!wasLit&&age>=260){
                wasLit=true;
                check("extinguished campfire did not spend processing ticks",pairPaused>=700&&pairPaused==fireEntity(2).getPersistentData().getCompound("riftstrata_soul_rites").getInt("pair_left"));
                l.setBlockAndUpdate(fire(2),l.getBlockState(fire(2)).setValue(CampfireBlock.LIT,true));
            }
            if(!wardChecked&&age>=130){wardChecked=true;check("ward dispersed a visible tagged enemy",spirit.getTarget()==null);}
            if(age<1240)return;
            standCheck(warmStand());
            check("I01 completed exactly one bone meal",dropped(fire(0),Items.BONE_MEAL)==1);
            check("I02 completed exactly two spectral arrows",dropped(fire(1),Items.SPECTRAL_ARROW)==2);
            check("I03 resumed and completed exactly two ward candles",dropped(fire(2),item("ward_candle"))==2);
            check("I04 completed exactly two soul torches",dropped(fire(3),Items.SOUL_TORCH)==2);
            check("I05 completed exactly three fermented eyes",dropped(fire(4),Items.FERMENTED_SPIDER_EYE)==3);
            check("ward extinguished and rejects early relight",!l.getBlockState(ward()).getValue(AbstractCandleBlock.LIT)&&!ignite(ward()));
            makeFire(7,true);handClick(fire(7),new ItemStack(Items.ROTTEN_FLESH));fillStand(coldStand());
            System.out.println("CRAFTS287_WARM_PASS "+counts);phase=0;
        }catch(Throwable x){fail(x);}
    }
    private void fail(Throwable x){x.printStackTrace();phase=0;System.out.println("CRAFTS287_FAIL "+counts+" "+x);}
}
