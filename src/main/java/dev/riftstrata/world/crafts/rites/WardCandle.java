package dev.riftstrata.world.crafts.rites;

import dev.riftstrata.world.longnight.NightImplements;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.AbstractCandleBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;

/** Vanilla candle placement, four physical candles per block, flame and projectile behavior. */
final class WardCandle extends CandleBlock {
    private static final int PERIOD=100, BURN=1200, REST=1200, MAX_STATES=192;
    private record Flame(long begin,long until,long ready){}
    WardCandle(Properties p){super(p);}
    static void register(){MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGH,WardCandle::ignite);}
    private static final class Record extends SavedData {
        final Map<BlockPos,Flame> active=new LinkedHashMap<>();
        static Record get(ServerLevel l){return l.getDataStorage().computeIfAbsent(Record::load,Record::new,"riftstrata_ward_candle");}
        static Record existing(ServerLevel l){return l.getDataStorage().get(Record::load,"riftstrata_ward_candle");}
        static Record load(CompoundTag data){
            var result=new Record();
            var entries=data.getList("candles",Tag.TAG_COMPOUND);
            for(int i=0;i<Math.min(entries.size(),MAX_STATES);i++){
                var x=entries.getCompound(i);long start=x.getLong("begin"),until=x.getLong("until"),ready=x.getLong("ready");
                if(start<0||until<start||ready<until||ready-start>2L*(BURN+REST))continue;
                result.active.put(BlockPos.of(x.getLong("pos")),new Flame(start,until,ready));
            }
            return result;
        }
        @Override public CompoundTag save(CompoundTag into){
            var rows=new ListTag();
            active.forEach((p,f)->{
                var t=new CompoundTag();t.putLong("pos",p.asLong());t.putLong("begin",f.begin());
                t.putLong("until",f.until());t.putLong("ready",f.ready());rows.add(t);
            });
            into.put("candles",rows);return into;
        }
    }
    static boolean nearby(ServerLevel l,BlockPos p){
        var r=Record.existing(l);if(r==null)return false;
        long now=l.getGameTime();
        for(var entry:r.active.entrySet()){
            if(entry.getKey().distSqr(p)>64||now>=entry.getValue().until())continue;
            var q=entry.getKey();
            if(l.getChunkSource().getChunkNow(q.getX()>>4,q.getZ()>>4)!=null){
                var state=l.getBlockState(q);
                if(state.getBlock() instanceof WardCandle&&state.getValue(LIT))return true;
            }
        }
        return false;
    }
    private static boolean reserve(ServerLevel l,BlockPos p){
        var r=Record.get(l);long now=l.getGameTime();
        var old=r.active.get(p);
        if(old!=null&&old.ready()>now)return false;
        r.active.entrySet().removeIf(x->x.getValue().ready()<=now);
        if(r.active.size()>=MAX_STATES||nearby(l,p)||NightImplements.hasNormalWardNearby(l,p))return false;
        r.active.put(p.immutable(),new Flame(now,now+BURN,now+BURN+REST));r.setDirty();
        l.scheduleTick(p,CovenantItems.WARD_BLOCK.get(),1);
        return true;
    }
    private static void markCool(ServerLevel l,BlockPos p,boolean verified){
        var r=Record.existing(l);if(r==null)return;
        var f=r.active.get(p);if(f==null)return;
        long now=l.getGameTime();
        if(verified&&now<f.until())r.active.put(p.immutable(),new Flame(f.begin(),now,now+REST));
        else if(!verified&&now<=f.begin()+1)r.active.remove(p);
        r.setDirty();
    }
    private static void ignite(PlayerInteractEvent.RightClickBlock e){
        if(!(e.getEntity() instanceof ServerPlayer p)||e.getHand()==null||p.isSpectator())return;
        var level=p.serverLevel();var pos=e.getPos();
        if(level.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4)==null)return;
        var state=level.getBlockState(pos);
        if(!(state.getBlock() instanceof WardCandle)||state.getValue(LIT)||state.getValue(WATERLOGGED)
                ||(!e.getItemStack().is(Items.FLINT_AND_STEEL)&&!e.getItemStack().is(Items.FIRE_CHARGE)))return;
        if(reserve(level,pos))return;
        e.setCanceled(true);e.setCancellationResult(InteractionResult.CONSUME);
        p.displayClientMessage(Component.translatable("riftstrata.ward_candle.resting"),true);
    }
    @Override public void onProjectileHit(Level l,BlockState state,BlockHitResult hit,Projectile projectile){
        if(l instanceof ServerLevel server&&!state.getValue(LIT)&&projectile.isOnFire()
                &&!state.getValue(WATERLOGGED)&&!reserve(server,hit.getBlockPos()))return;
        super.onProjectileHit(l,state,hit,projectile);
    }
    @Override public InteractionResult use(BlockState state,Level l,BlockPos pos,Player p,InteractionHand hand,BlockHitResult hit){
        var result=super.use(state,l,pos,p,hand,hit);
        if(l instanceof ServerLevel server&&state.getValue(LIT)){
            var after=l.getBlockState(pos);
            if(!(after.getBlock() instanceof WardCandle)||!after.getValue(LIT))markCool(server,pos,true);
        }
        return result;
    }
    @Override public boolean placeLiquid(LevelAccessor l,BlockPos pos,BlockState state,FluidState fluid){
        boolean placed=super.placeLiquid(l,pos,state,fluid);
        if(placed&&l instanceof ServerLevel server&&state.getValue(LIT))markCool(server,pos,true);
        return placed;
    }
    @Override public void onPlace(BlockState state,Level l,BlockPos pos,BlockState prior,boolean moved){
        super.onPlace(state,l,pos,prior,moved);
        if(l instanceof ServerLevel server&&state.getValue(LIT)&&!prior.is(state.getBlock())&&!reserve(server,pos))
            AbstractCandleBlock.extinguish(null,state,server,pos);
    }
    @Override public void onRemove(BlockState state,Level l,BlockPos pos,BlockState next,boolean moved){
        if(l instanceof ServerLevel server&&state.getValue(LIT)&&!next.is(state.getBlock()))markCool(server,pos,true);
        super.onRemove(state,l,pos,next,moved);
    }
    @Override public void tick(BlockState state,ServerLevel l,BlockPos pos,RandomSource random){
        var record=Record.existing(l);var f=record==null?null:record.active.get(pos);
        if(f==null)return;
        long now=l.getGameTime();
        if(!state.getValue(LIT)){markCool(l,pos,now>f.begin()+1);return;}
        if(now>=f.until()){
            AbstractCandleBlock.extinguish(null,state,l,pos);return;
        }
        long age=now-f.begin();
        if(age>=PERIOD){
            Vec3 at=Vec3.atCenterOf(pos);int hits=0;
            for(Mob mob:l.getEntitiesOfClass(Mob.class,new AABB(pos).inflate(4),
                    m->m.isAlive()&&m instanceof Enemy&&m.getType().is(NightImplements.SPIRITS)
                        &&m.distanceToSqr(at)<=16&&l.getChunkSource().getChunkNow(m.blockPosition().getX()>>4,m.blockPosition().getZ()>>4)!=null)){
                if(l.clip(new ClipContext(at,mob.getEyePosition(),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,mob))
                        .getType()!=HitResult.Type.MISS)continue;
                NightImplements.disperseForWard(mob,at);
                if(++hits>=8)break;
            }
        }
        int wait=(int)Math.max(1,Math.min(f.until()-now,PERIOD-Math.floorMod(age,PERIOD)));
        l.scheduleTick(pos,this,wait);
    }
}
