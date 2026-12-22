package dev.riftstrata.world.longnight;

import dev.riftstrata.Riftstrata;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.block.AbstractCandleBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.*;

/** Specific uses of ordinary items, without a new UI, equipment track, or navigator. */
public final class NightImplements {
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(ForgeRegistries.ITEMS,Riftstrata.ID);
    public static final RegistryObject<Item> COPPER=ITEMS.register("dead_copper",()->new Item(new Item.Properties().stacksTo(16)));
    public static final RegistryObject<Item> KEY=ITEMS.register("grave_key",()->new Item(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> FLUTE=ITEMS.register("home_bone_flute",()->new Item(new Item.Properties().stacksTo(1)));
    public static final TagKey<EntityType<?>> SPIRITS=TagKey.create(Registries.ENTITY_TYPE,new ResourceLocation(Riftstrata.ID,"night_spirits"));
    private static final Map<ServerLevel,Map<BlockPos,Ward>> WARDS=new WeakHashMap<>();
    private static final Map<ServerLevel,LinkedHashMap<Long,Long>> REST=new WeakHashMap<>();
    private record Ward(long verifyBy,long expires) {}
    private static Predicate<ServerLevel> omen=level->false;
    private static BiPredicate<ServerPlayer,BlockPos> gate=(p,b)->false;
    private static ToIntFunction<ServerPlayer> rally=p->0;
    private static BiConsumer<Mob,Vec3> dispersal=(mob,point)->{
        mob.setTarget(null);
        Vec3 away=mob.position().subtract(point).normalize().scale(5);
        mob.getNavigation().moveTo(mob.getX()+away.x,mob.getY(),mob.getZ()+away.z,1.15);
    };
    private NightImplements(){}
    public static void setOmenCheck(Predicate<ServerLevel> check){omen=Objects.requireNonNull(check);}
    public static void setGraveGate(BiPredicate<ServerPlayer,BlockPos> check){gate=Objects.requireNonNull(check);}
    public static void setVillageRally(ToIntFunction<ServerPlayer> callback){rally=Objects.requireNonNull(callback);}
    public static void setSpectralDispersal(BiConsumer<Mob,Vec3> callback){dispersal=Objects.requireNonNull(callback);}
    public static void register(IEventBus bus){
        ITEMS.register(bus);MinecraftForge.EVENT_BUS.register(NightImplements.class);
        bus.addListener((BuildCreativeModeTabContentsEvent e)->{
            if(e.getTabKey()==CreativeModeTabs.TOOLS_AND_UTILITIES){e.accept(COPPER.get());e.accept(KEY.get());e.accept(FLUTE.get());}
        });
    }
    public static void disperseForWard(Mob mob,Vec3 origin){dispersal.accept(mob,origin);}
    public static boolean hasNormalWardNearby(ServerLevel level,BlockPos at){
        var wards=WARDS.get(level);
        return wards!=null&&wards.entrySet().stream().anyMatch(x->x.getKey().distSqr(at)<=64
                &&x.getValue().expires()>level.getGameTime()&&lit(level,x.getKey()));
    }
    private static boolean loaded(ServerLevel level,BlockPos pos){
        return level.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4)!=null;
    }
    private static void msg(ServerPlayer p,String key,Object...args){
        p.displayClientMessage(Component.translatable("riftstrata.nighttool."+key,args),true);
    }
    private static void end(PlayerInteractEvent e){
        e.setCanceled(true);
        if(e instanceof PlayerInteractEvent.RightClickBlock b)b.setCancellationResult(InteractionResult.sidedSuccess(e.getLevel().isClientSide));
        if(e instanceof PlayerInteractEvent.RightClickItem b)b.setCancellationResult(InteractionResult.sidedSuccess(e.getLevel().isClientSide));
    }
    @SubscribeEvent public static void block(PlayerInteractEvent.RightClickBlock e){
        if(!(e.getEntity() instanceof ServerPlayer actor)||actor.connection==null||actor.hasDisconnected()||actor.isSpectator())return;
        var held=e.getItemStack();
        if(e.getEntity() instanceof ServerPlayer p && !p.isSpectator()){
            var level=p.serverLevel();var state=level.getBlockState(e.getPos());
            if((held.is(Items.FLINT_AND_STEEL)||held.is(Items.FIRE_CHARGE))&&state.is(BlockTags.CANDLES)
                &&(!dev.riftstrata.world.crafts.rites.CovenantItems.WARD_BLOCK.isPresent()
                    ||!state.is(dev.riftstrata.world.crafts.rites.CovenantItems.WARD_BLOCK.get()))
                &&state.hasProperty(AbstractCandleBlock.LIT)&&!state.getValue(AbstractCandleBlock.LIT)) arm(level,e.getPos());
        }
        if(held.is(COPPER.get())&&e.getLevel().getBlockState(e.getPos()).is(Blocks.SOUL_CAMPFIRE)){
            end(e);
            if(!(e.getEntity() instanceof ServerPlayer p)||p.isSpectator()||p.getCooldowns().isOnCooldown(held.getItem()))return;
            var torch=e.getLevel().getBlockState(e.getPos());
            if(!torch.getValue(net.minecraft.world.level.block.CampfireBlock.LIT)){msg(p,"cold_fire");return;}
            var pos=p.getLastDeathLocation().orElse(null);
            if(pos==null){msg(p,"no_death");return;}
            if(pos.dimension()!=p.level().dimension()){msg(p,"wrong_world");return;}
            int dx=pos.pos().getX()-p.blockPosition().getX(),dz=pos.pos().getZ()-p.blockPosition().getZ();
            if(dx==0&&dz==0)msg(p,"death_here");
            else msg(p,"death_hint",bearing(dx,dz));
            held.shrink(1);p.getCooldowns().addCooldown(COPPER.get(),100);return;
        }
        if(held.is(KEY.get())&&e.getLevel().getBlockState(e.getPos()).is(Blocks.IRON_DOOR)){
            end(e);
            if(e.getEntity() instanceof ServerPlayer p&&!p.isSpectator()&&!p.getCooldowns().isOnCooldown(held.getItem())){
                boolean opened=gate.test(p,e.getPos());
                msg(p,opened?"door_open":"door_plain");
                if(opened)p.getCooldowns().addCooldown(KEY.get(),30);
            }
        }
    }

    @SubscribeEvent public static void item(PlayerInteractEvent.RightClickItem e){
        if(!(e.getEntity() instanceof ServerPlayer actor)||actor.connection==null||actor.hasDisconnected()||actor.isSpectator())return;
        var held=e.getItemStack();
        boolean lamp=held.is(Items.SOUL_LANTERN)&&e.getEntity().isShiftKeyDown();
        boolean clock=held.is(Items.CLOCK)&&e.getEntity().isShiftKeyDown();
        boolean flute=held.is(FLUTE.get());
        if((!lamp&&!clock&&!flute)||((lamp||clock)&&!aimsAtAir(actor)))return;
        end(e);
        if(!(e.getEntity() instanceof ServerPlayer p)||p.isSpectator()||p.getCooldowns().isOnCooldown(held.getItem()))return;
        var level=p.serverLevel();
        if(clock){
            msg(p,omen.test(level)?"omen":"quiet_clock");
            p.getCooldowns().addCooldown(Items.CLOCK,40);
        }else if(lamp){
            int seen=0;
            for(var m:level.getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(10,5,10),x->x.isAlive()
                    &&x.getType().is(SPIRITS)&&x.distanceToSqr(p)<=100&&loaded(level,x.blockPosition()))){
                if(!m.hasEffect(MobEffects.GLOWING))m.addEffect(new MobEffectInstance(MobEffects.GLOWING,55,0,false,false,false));
                if(++seen==6)break;
            }
            msg(p,seen>0?"revealed":"no_spirit",seen);
            p.getCooldowns().addCooldown(Items.SOUL_LANTERN,80);
        }else{
            int n=rally.applyAsInt(p);
            msg(p,n>0?"rally":n<0?"rally_unsafe":"rally_none",n);
            p.getCooldowns().addCooldown(held.getItem(),n>0?180:40);
            if(n>0)level.playSound(null,p.blockPosition(),SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,.7f,.75f);
        }
    }

    private static boolean aimsAtAir(ServerPlayer p){
        double reach=p.getBlockReach();
        if(reach<0||reach>16)return false;
        var from=p.getEyePosition();var to=from.add(p.getLookAngle().scale(reach));
        var a=BlockPos.containing(from);var b=BlockPos.containing(to);
        for(int x=Math.min(a.getX(),b.getX())>>4;x<=Math.max(a.getX(),b.getX())>>4;x++)
            for(int z=Math.min(a.getZ(),b.getZ())>>4;z<=Math.max(a.getZ(),b.getZ())>>4;z++)
                if(p.serverLevel().getChunkSource().getChunkNow(x,z)==null)return false;
        return p.pick(reach,1,false).getType()==HitResult.Type.MISS;
    }

    static Component bearing(int x,int z){
        String[] compass={"south","southwest","west","northwest","north","northeast","east","southeast"};
        int step=Math.floorMod((int)Math.round(Math.atan2(-x,z)*4/Math.PI),8);
        return Component.translatable("riftstrata.nighttool.direction."+compass[step]);
    }

    private static boolean lit(ServerLevel l,BlockPos p){
        if(!loaded(l,p))return false;
        var s=l.getBlockState(p);
        return s.is(BlockTags.CANDLES)&&s.hasProperty(AbstractCandleBlock.LIT)&&s.getValue(AbstractCandleBlock.LIT);
    }
    private static void arm(ServerLevel l,BlockPos at){
        if(dev.riftstrata.world.crafts.rites.CovenantItems.wardNearby(l,at))return;
        long now=l.getGameTime();
        var wards=WARDS.computeIfAbsent(l,k->new HashMap<>());
        var rests=REST.computeIfAbsent(l,k->new LinkedHashMap<>());
        long cell=net.minecraft.world.level.ChunkPos.asLong(at.getX()>>4,at.getZ()>>4);
        if(wards.size()>=24||rests.getOrDefault(cell,0L)>now
                ||wards.keySet().stream().anyMatch(p->p.distSqr(at)<=144))return;
        wards.put(at.immutable(),new Ward(now+4,now+100));
        int cx=at.getX()>>4,cz=at.getZ()>>4;
        // Reserve adjacent chunks too: relighting at a border cannot rotate an overlapping permanent ward.
        for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)
            rests.put(net.minecraft.world.level.ChunkPos.asLong(cx+dx,cz+dz),now+300);
        while(rests.size()>216)rests.remove(rests.keySet().iterator().next());
    }
    @SubscribeEvent public static void ward(TickEvent.LevelTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!(e.level instanceof ServerLevel l))return;
        var wards=WARDS.get(l);if(wards==null||wards.isEmpty())return;
        long now=l.getGameTime();
        for(var it=wards.entrySet().iterator();it.hasNext();){
            var w=it.next();var p=w.getKey();var t=w.getValue();
            if(now>=t.expires()||(!lit(l,p)&&now>=t.verifyBy())){it.remove();continue;}
            if(now%10!=0||!lit(l,p))continue;
            Vec3 origin=Vec3.atCenterOf(p);int repelled=0;
            for(var m:l.getEntitiesOfClass(Mob.class,new net.minecraft.world.phys.AABB(p).inflate(5,3,5),x->x.isAlive()
                &&x.getType().is(SPIRITS)&&x.distanceToSqr(origin)<25&&loaded(l,x.blockPosition()))){
                dispersal.accept(m,origin);
                if(++repelled>=6)break;
            }
        }
    }
}
