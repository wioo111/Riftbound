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
    private static Mob danger, visible, hidden, neither;
    private static double frontArmor, rearArmor;
    private static long tickStart;
    private static net.minecraft.server.level.ServerPlayer observerPlayer;
    private static io.netty.channel.embedded.EmbeddedChannel wire;
    private static final Set<Integer> actualWallHits=new HashSet<>();
    @SubscribeEvent
    public static void impact(net.minecraftforge.event.entity.ProjectileImpactEvent event) {
        if(world==null || (stage!=8 && stage!=10 && stage!=12) || event.getProjectile().level()!=world
            || !"riftstrata:wild_bottle".equals(String.valueOf(ForgeRegistries.ENTITY_TYPES.getKey(event.getProjectile().getType())))) return;
        var hit=event.getRayTraceResult();
        if(hit instanceof net.minecraft.world.phys.BlockHitResult b && b.getBlockPos().getX()==shot.getX()+4)
            actualWallHits.add(stage);
        System.out.println("CRAFTS5_NATIVE_IMPACT stage="+stage+" contact="+hit.getType()+" position="+hit.getLocation()
            +" age="+event.getProjectile().tickCount+" ownerless="+(event.getProjectile().getOwner()==null));
    }
    private static void connectObserverPlayer() {
        var server=world.getServer();
        observerPlayer=new net.minecraft.server.level.ServerPlayer(server,world,new com.mojang.authlib.GameProfile(
            UUID.fromString("83da7361-274a-4cf3-a503-b6303ca72f28"),"Craft285Observer"));
        var link=new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        wire=new io.netty.channel.embedded.EmbeddedChannel(link);
        link.setProtocol(net.minecraft.network.ConnectionProtocol.PLAY);
        wire.runPendingTasks();
        server.getPlayerList().placeNewPlayer(link,observerPlayer);
        observerPlayer.setNoGravity(true);
        observerPlayer.teleportTo(world,origin.getX()+.5,origin.getY()+6,origin.getZ()+.5,0,0);
        world.getChunkSource().move(observerPlayer);
    }
    private static void collectObserverPackets() {
        if(wire==null) return;
        wire.runPendingTasks();
        for(Object message;(message=wire.readOutbound())!=null;) {
            if(message instanceof net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket packet)
                observerPlayer.connection.handleAcceptTeleportPacket(new net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket(packet.getId()));
            if(message instanceof net.minecraft.network.protocol.game.ClientboundKeepAlivePacket packet)
                observerPlayer.connection.handleKeepAlive(new net.minecraft.network.protocol.game.ServerboundKeepAlivePacket(packet.getId()));
            io.netty.util.ReferenceCountUtil.release(message);
        }
    }
    private static int initialLoaded=-1, maxLoaded, finalLoaded;
    private static final long[] ACTIVE=new long[1400];
    private static int samples;
    @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.HIGHEST)
    public static void tickBegin(TickEvent.ServerTickEvent e) {
        if(world!=null && e.phase==TickEvent.Phase.START) tickStart=System.nanoTime();
    }
    private static void sample() {
        if(tickStart!=0 && samples<ACTIVE.length) ACTIVE[samples++]=System.nanoTime()-tickStart;
        tickStart=0;
        int count=world.getChunkSource().getLoadedChunksCount();
        if(initialLoaded<0)initialLoaded=count;
        maxLoaded=Math.max(maxLoaded,count);
        finalLoaded=count;
    }
    private static void reportPerformance() {
        var rows=Arrays.copyOf(ACTIVE,samples);Arrays.sort(rows);
        if(samples==0) return;
        double max=rows[samples-1]/1_000_000d,p95=rows[(int)Math.ceil(samples*.95)-1]/1_000_000d;
        double mean=Arrays.stream(rows).average().orElse(0)/1_000_000d;
        System.out.printf(Locale.ROOT,"CRAFTS5_NATIVE_WINDOW n=%d mean_ms=%.4f p95_ms=%.4f max_ms=%.4f chunks_start=%d chunks_max=%d chunks_end=%d fixture=actual_bottles_with_embedded_player_no_human_client%n",
            samples,mean,p95,max,initialLoaded,maxLoaded,finalLoaded);
    }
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
    @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.LOWEST) public static void everyTick(TickEvent.ServerTickEvent e) {
        if(world==null||e.phase!=TickEvent.Phase.END)return;
        try {
            sample(); tick++;sub++;collectObserverPackets();
            if(tick>1400) throw new AssertionError("timeout at stage "+stage+" sub="+sub);
            switch(stage) {
            case 0 -> {
                connectObserverPlayer();
                shot=origin.offset(6,0,13);
                stage=7;sub=5;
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
                world.setBlockAndUpdate(shot,Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING,Direction.EAST));
                for(int z=-1;z<=1;z++) for(int y=0;y<=1;y++) put(shot.offset(4,y,z),Blocks.STONE);
                visible=spawn("riftstrata:wraith",shot.offset(3,0,1));
                hidden=spawn("riftstrata:wraith",shot.offset(5,0,0));
                neither=spawn("riftstrata:wraith",shot.offset(7,0,4));
                var slow=net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN;
                check(!visible.hasEffect(slow)&&!hidden.hasEffect(slow)&&!neither.hasEffect(slow),
                    "same native Wraith states before impact; no injected invisibility/effect");
                var actual=(DispenserBlockEntity)world.getBlockEntity(shot);
                actual.setItem(0,item("riftstrata:holy_salt_bottle"));
                emitAt(shot,true);stage=8;sub=0;
            }}
            case 8 -> { if(sub==16) {
                var slow=net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN;
                System.out.println("CRAFTS5_NATIVE_SALT_STATES wallHit="+actualWallHits.contains(8)
                    +" nearInvisible="+visible.isInvisible()+" nearSlowed="+visible.hasEffect(slow)
                    +" farInvisible="+hidden.isInvisible()+" farSlowed="+hidden.hasEffect(slow)
                    +" actualPlayer="+(world.players().contains(observerPlayer)));
                check(actualWallHits.contains(8) && !visible.isInvisible() && visible.hasEffect(slow)
                    && !hidden.hasEffect(slow) && !neither.hasEffect(slow),
                    "launched salt actually shatters against solid wall, reveals nearby Wraith but never reaches behind");
                emitAt(shot,false);visible.discard();hidden.discard();neither.discard();
                visible=spawn("minecraft:zombie",shot.offset(3,0,1));
                hidden=spawn("minecraft:zombie",shot.offset(5,0,0));
                visible.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST,new ItemStack(Items.IRON_CHESTPLATE));
                hidden.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST,new ItemStack(Items.IRON_CHESTPLATE));
                stage=9;sub=0;
            }}
            case 9 -> { if(sub==5) {
                // Vanilla synchronizes equipment attributes on the normal entity tick after setItemSlot.
                var armor=net.minecraft.world.entity.ai.attributes.Attributes.ARMOR;
                frontArmor=visible.getAttributeValue(armor);rearArmor=hidden.getAttributeValue(armor);
                check(frontArmor>=8 && rearArmor>=8 && Math.abs(frontArmor-rearArmor)<.01,
                    "both control zombies have matching real vanilla armor after normal entity ticks: "+frontArmor+"/"+rearArmor);
                var actual=(DispenserBlockEntity)world.getBlockEntity(shot);
                actual.setItem(0,item("riftstrata:corrosion_bottle"));
                emitAt(shot,true);stage=10;sub=0;
            }}
            case 10 -> { if(sub==16) {
                var armor=net.minecraft.world.entity.ai.attributes.Attributes.ARMOR;
                var effect=ForgeRegistries.MOB_EFFECTS.getValue(new ResourceLocation("riftstrata","armor_corrosion"));
                double once=visible.getAttributeValue(armor);
                System.out.println("CRAFTS5_NATIVE_CORROSION_STATES wallHit="+actualWallHits.contains(10)
                    +" frontBefore="+frontArmor+" frontNow="+once+" rearBefore="+rearArmor+" rearNow="+hidden.getAttributeValue(armor));
                check(actualWallHits.contains(10) && effect!=null && visible.hasEffect(effect) && !hidden.hasEffect(effect) &&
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
                check(actualWallHits.contains(12) && Math.abs(twice-frontArmor*.8)<.01,"two real wall contacts do not stack armor corrosion");
                emitAt(shot,false);visible.discard();hidden.discard();
                reportPerformance();
                System.out.println("CRAFTS5_NATIVE_PASS count="+count);world=null;
            }}
            default -> throw new AssertionError("unknown stage "+stage);
            }
        } catch(Throwable error) {
            reportPerformance();
            System.out.println("CRAFTS5_NATIVE_HOLD tick="+tick+" stage="+stage+" "+error);
            error.printStackTrace(System.out);world=null;
        }
    }
}
