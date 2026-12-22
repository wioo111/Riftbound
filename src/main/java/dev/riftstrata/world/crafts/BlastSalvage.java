package dev.riftstrata.world.crafts;

import dev.riftstrata.world.wildweapons.WildWeapons;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlastFurnaceBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.EventPriority;

/** A narrowly bounded hand-only path in a vanilla blast furnace for #58 and #59.
 * No vanilla recipe for either weapon: unsupported input via GUI or hopper cannot begin it.
 */
final class BlastSalvage {
    private static final int MAX_ACTIVE_PER_LEVEL=24;
    private static final long CONFIRM_WINDOW=200, COOK_TIME=100;
    private static final Map<ServerLevel,Map<BlockPos,Job>> ACTIVE=new WeakHashMap<>();
    // A datapack reload can be announced off the logical game thread. Advance a
    // stamp alone there; the event never touches furnace stacks or the job map.
    private static final AtomicLong RELOAD_GENERATION=new AtomicLong();

    private record Job(UUID owner, BlastFurnaceBlockEntity furnace,ItemStack inputRef,ItemStack fingerprint,
                       long confirmUntil,long readyAt,long generation,ItemStack fuelRef,ItemStack fuelFingerprint) {
        boolean confirmed(){return readyAt!=0;}
        Job start(ItemStack fuel,long now){return new Job(owner,furnace,inputRef,fingerprint,confirmUntil,
                now+COOK_TIME,generation,fuel,fuel.copy());}
    }
    private BlastSalvage(){}
    static void register(){
        var bus=MinecraftForge.EVENT_BUS;
        bus.addListener(EventPriority.HIGH,BlastSalvage::click);
        bus.addListener(EventPriority.NORMAL,BlastSalvage::tick);
        bus.addListener(EventPriority.NORMAL,BlastSalvage::unload);
        bus.addListener(BlastSalvage::markReload);
    }

    private static void markReload(AddReloadListenerEvent event){
        RELOAD_GENERATION.incrementAndGet();
    }

    /** Completely ordinary, previously damaged tools are the only candidates. */
    static int value(ItemStack stack){
        int output=stack.is(WildWeapons.GRAVEDIGGER.get())?4:stack.is(WildWeapons.FUNERAL_BELL.get())?6:0;
        if(output==0||stack.getCount()!=1||!stack.isDamageableItem()||!stack.isDamaged()
                ||stack.hasCustomHoverName()||stack.isEnchanted())return 0;
        var tag=stack.getTag();
        if(tag==null||tag.getAllKeys().stream().anyMatch(k->!k.equals("Damage"))
                ||!stack.serializeNBT().getCompound("ForgeCaps").isEmpty())return 0;
        int damage=stack.getDamageValue(),max=stack.getMaxDamage();
        return damage>0&&damage<max&&((long)max-damage)*4<max?output:0;
    }

    private static BlastFurnaceBlockEntity at(ServerLevel l,BlockPos p){
        if(l.getChunkSource().getChunkNow(p.getX()>>4,p.getZ()>>4)==null||!l.getBlockState(p).is(Blocks.BLAST_FURNACE))return null;
        return l.getBlockEntity(p) instanceof BlastFurnaceBlockEntity f&&!f.isRemoved()?f:null;
    }

    private static boolean nearby(ServerPlayer p,ServerLevel l,BlockPos pos){
        return p.isAlive()&&!p.isSpectator()&&!p.hasDisconnected()&&p.serverLevel()==l
                &&p.distanceToSqr(Vec3.atCenterOf(pos))<=36;
    }

    private static void click(PlayerInteractEvent.RightClickBlock e){
        if(e.getHand()!=InteractionHand.MAIN_HAND||!(e.getEntity() instanceof ServerPlayer p)
                ||p.getAbilities().instabuild||p.isSpectator())return;
        var l=p.serverLevel();
        var pos=e.getPos().immutable();
        if(!nearby(p,l,pos))return;
        var f=at(l,pos);
        if(f==null)return;
        var map=ACTIVE.get(l);
        var current=map==null?null:map.get(pos);
        var held=e.getItemStack();
        if(p.isShiftKeyDown()&&held.isEmpty()&&p.getOffhandItem().isEmpty()){
            if(current==null||!current.owner().equals(p.getUUID())||current.confirmed())return;
            cancelVanilla(e);
            var input=f.getItem(0);
            int out=value(input);
            if(current.generation()!=RELOAD_GENERATION.get()||!activeInput(current,f,input)||out==0||l.getGameTime()>current.confirmUntil()){
                map.remove(pos);note(p,"expired");return;
            }
            var fuel=f.getItem(1);
            if(!fuelOK(fuel)||!fits(f.getItem(2),out)){note(p,"fuel_or_space");return;}
            map.put(pos,current.start(fuel,l.getGameTime()));
            l.playSound(null,pos,SoundEvents.BLASTFURNACE_FIRE_CRACKLE,SoundSource.BLOCKS,.55f,1f);
            note(p,"started");return;
        }
        if(p.isShiftKeyDown()||!f.getItem(0).isEmpty()
                ||(!held.is(WildWeapons.GRAVEDIGGER.get())&&!held.is(WildWeapons.FUNERAL_BELL.get())))return;
        int out=value(held);
        if(out==0){note(p,"protected");return;}
        if(map==null){map=new HashMap<>();ACTIVE.put(l,map);}
        if(map.size()>=MAX_ACTIVE_PER_LEVEL&&!map.containsKey(pos)){note(p,"busy");return;}
        if(l.getRecipeManager().getRecipeFor(RecipeType.BLASTING,new net.minecraft.world.SimpleContainer(held.copy()),l).isPresent()){
            note(p,"other_recipe");return;
        }
        // The actual native input object is tied to this hand insertion. Inserting an identical
        // stack in the menu or a hopper cannot reuse the job or its owner's confirmation.
        var inserted=held.split(1);
        f.setItem(0,inserted);
        f.setChanged();
        map.put(pos,new Job(p.getUUID(),f,inserted,inserted.copy(),l.getGameTime()+CONFIRM_WINDOW,0,RELOAD_GENERATION.get(),
                ItemStack.EMPTY,ItemStack.EMPTY));
        cancelVanilla(e);
        note(p,"confirm",out);
    }
    private static void cancelVanilla(PlayerInteractEvent.RightClickBlock e){
        e.setCanceled(true);e.setCancellationResult(InteractionResult.CONSUME);
    }
    private static void note(ServerPlayer p,String k,Object... args){
        p.displayClientMessage(Component.translatable("riftstrata.blast_salvage."+k,args),true);
    }
    private static boolean activeInput(Job job,BlastFurnaceBlockEntity f,ItemStack current){
        return f==job.furnace()&&current==job.inputRef()&&ItemStack.matches(current,job.fingerprint());
    }
    private static boolean fuelOK(ItemStack fuel){
        return !fuel.isEmpty()&&ForgeHooks.getBurnTime(fuel,RecipeType.BLASTING)>=COOK_TIME
                &&(!fuel.hasCraftingRemainingItem()||fuel.getCount()==1);
    }
    private static boolean fits(ItemStack current,int output){
        return current.isEmpty()||(ItemStack.isSameItemSameTags(current,new ItemStack(Items.IRON_NUGGET))
                &&current.getCount()+output<=Math.min(64,current.getMaxStackSize()));
    }
    private static void tick(TickEvent.LevelTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!(e.level instanceof ServerLevel l))return;
        var map=ACTIVE.get(l);
        if(map==null)return;
        var it=map.entrySet().iterator();
        long now=l.getGameTime();
        while(it.hasNext()){
            var entry=it.next();var pos=entry.getKey();var job=entry.getValue();
            var f=at(l,pos);
            var p=l.getPlayerByUUID(job.owner());
            if(job.generation()!=RELOAD_GENERATION.get()||f==null||!activeInput(job,f,f.getItem(0))||!(p instanceof ServerPlayer owner)||!nearby(owner,l,pos)
                    ||(!job.confirmed()&&now>job.confirmUntil())){
                it.remove();continue;
            }
            if(!job.confirmed())continue;
            int amount=value(f.getItem(0));
            var fuel=f.getItem(1);
            var out=f.getItem(2);
            if(amount==0||fuel!=job.fuelRef()||!ItemStack.matches(fuel,job.fuelFingerprint())||!fuelOK(fuel)||!fits(out,amount)){
                it.remove();note(owner,"expired");continue;
            }
            if(now<job.readyAt())continue;
            var remainder=fuel.getCraftingRemainingItem();
            if(l.getRecipeManager().getRecipeFor(RecipeType.BLASTING,
                    new net.minecraft.world.SimpleContainer(f.getItem(0).copy()),l).isPresent()){
                it.remove();note(owner,"other_recipe");continue;
            }
            if(job.generation()!=RELOAD_GENERATION.get()){
                it.remove();note(owner,"expired");continue;
            }
            // All conditions are checked on the server thread. Slots are owned by the original furnace;
            // the fuel container stays in slot 1 and output can be extracted with ordinary hoppers.
            f.removeItem(0,1);
            f.removeItem(1,1);
            if(!remainder.isEmpty())f.setItem(1,remainder);
            if(out.isEmpty())f.setItem(2,new ItemStack(Items.IRON_NUGGET,amount));else out.grow(amount);
            f.setChanged();
            it.remove();note(owner,"finished",amount);
        }
        if(map.isEmpty())ACTIVE.remove(l);
    }
    private static void unload(LevelEvent.Unload e){
        if(e.getLevel() instanceof ServerLevel l)ACTIVE.remove(l);
    }
}
