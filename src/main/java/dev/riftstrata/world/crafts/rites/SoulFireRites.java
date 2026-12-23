package dev.riftstrata.world.crafts.rites;

import dev.riftstrata.world.wildweapons.WildWeapons;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.registries.ForgeRegistries;

/** Inputs remain physically in vanilla campfire slots, including while their ritual is paused. */
final class SoulFireRites {
    private static final String ROOT="riftstrata_soul_rites";
    private static final int NATIVE_HOLD=2_000_000_000;
    private static final Map<ServerLevel,Map<BlockPos,CampfireBlockEntity>> ACTIVE=new WeakHashMap<>();
    private static final int MAX_COMPLETIONS_PER_TICK=12;
    private record Rite(String id,int ticks,ItemStack output){}
    private SoulFireRites(){}
    static void register(){
        var bus=MinecraftForge.EVENT_BUS;
        bus.addListener(EventPriority.HIGH,SoulFireRites::click);
        bus.addListener(EventPriority.NORMAL,SoulFireRites::tick);
        bus.addListener(EventPriority.NORMAL,SoulFireRites::load);
        bus.addListener(EventPriority.NORMAL,SoulFireRites::unload);
    }

    private static Rite match(ItemStack in){
        if(in.is(Items.ROTTEN_FLESH))return new Rite("bone",600,new ItemStack(Items.BONE_MEAL));
        if(in.is(Items.PHANTOM_MEMBRANE))return new Rite("spectral",600,new ItemStack(Items.SPECTRAL_ARROW,2));
        if(in.is(Items.CANDLE))return new Rite("candle",0,ItemStack.EMPTY);
        if(in.is(Items.AMETHYST_SHARD))return new Rite("light",600,new ItemStack(Items.SOUL_TORCH,2));
        var tissue=ForgeRegistries.ITEMS.getValue(new ResourceLocation("riftstrata","neural_tissue"));
        if(tissue!=null&&in.is(tissue))return new Rite("ferment",1200,new ItemStack(Items.FERMENTED_SPIDER_EYE,3));
        return null;
    }
    private static CompoundTag read(CampfireBlockEntity be){return be.getPersistentData().getCompound(ROOT);}
    private static void save(CampfireBlockEntity be,CompoundTag tags){
        if(tags.isEmpty())be.getPersistentData().remove(ROOT);else be.getPersistentData().put(ROOT,tags);
        be.setChanged();
    }
    private static String slot(int i){return "s"+i;}
    private static void track(ServerLevel level,CampfireBlockEntity be){
        ACTIVE.computeIfAbsent(level,x->new LinkedHashMap<>()).putIfAbsent(be.getBlockPos().immutable(),be);
    }
    private static void click(PlayerInteractEvent.RightClickBlock e){
        if(!(e.getEntity() instanceof ServerPlayer p)||e.getHand()!=InteractionHand.MAIN_HAND||p.isSpectator())return;
        var l=p.serverLevel();var pos=e.getPos();
        if(!p.isAlive()||p.hasDisconnected()||p.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(pos))>36
                ||l.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4)==null
                ||!l.getBlockState(pos).is(Blocks.SOUL_CAMPFIRE)
                ||!(l.getBlockEntity(pos) instanceof CampfireBlockEntity be))return;
        var in=e.getItemStack();var rite=match(in);
        boolean salt=in.is(WildWeapons.HOLY_SALT.get());
        if(rite==null&&!salt)return; // raw normal food remains under the vanilla hook, and the old dead-copper campfire feature is excluded
        var tags=read(be);
        if(salt){
            // This targeted ritual must not fall through to ordinary item throwing.
            cancel(e);
            if(tags.getInt("pair_mask")!=0)return;
            int mask=0;
            for(int i=0;i<4;i++)if(tags.getCompound(slot(i)).getString("rite").equals("candle")&&be.getItems().get(i).is(Items.CANDLE))
                mask|=1<<i;
            if(Integer.bitCount(mask)!=2){hint(p,"candle_ready");return;}
            if(!l.getBlockState(pos).getValue(CampfireBlock.LIT)){hint(p,"unlit");return;}
            tags.putInt("pair_mask",mask);tags.putInt("pair_left",900);tags.putLong("pair_born",l.getGameTime());
            save(be,tags);track(l,be);
            if(!p.getAbilities().instabuild){
                in.shrink(1);p.getInventory().placeItemBackInInventory(new ItemStack(Items.GLASS_BOTTLE));
            }
            hint(p,"salted");return;
        }
        if(l.getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CAMPFIRE_COOKING,
                new net.minecraft.world.SimpleContainer(in.copyWithCount(1)),l).isPresent())return; // datapack recipe wins in a slot it knows how to process
        int empty=-1, candles=0;
        for(int i=0;i<4;i++){
            if(empty<0&&be.getItems().get(i).isEmpty())empty=i;
            if(be.getItems().get(i).is(Items.CANDLE)&&"candle".equals(tags.getCompound(slot(i)).getString("rite")))candles++;
        }
        cancel(e);
        if(empty<0||"candle".equals(rite.id())&&candles>=2){hint(p,"full");return;}
        if(!l.getBlockState(pos).getValue(CampfireBlock.LIT)){hint(p,"unlit");return;}
        var original=in.getItem();
        var inserted=p.getAbilities().instabuild?in.copyWithCount(1):in;
        if(!be.placeFood(p,inserted,NATIVE_HOLD))return;
        if(!be.getItems().get(empty).is(original)){
            // placeFood normally selects the first free slot. Never invent an input on mismatch.
            return;
        }
        var data=new CompoundTag();
        data.putString("rite",rite.id());data.putInt("left",rite.ticks());data.putLong("born",l.getGameTime());
        tags.put(slot(empty),data);
        save(be,tags);track(l,be);hint(p,"candle".equals(rite.id())?"candle_ready":"started");
    }

    private static void load(ChunkEvent.Load e){
        if(!(e.getLevel() instanceof ServerLevel l)||!(e.getChunk() instanceof LevelChunk chunk))return;
        Runnable index=()->{
            for(var be:chunk.getBlockEntities().values())
                if(be instanceof CampfireBlockEntity fire&&fire.getBlockState().is(Blocks.SOUL_CAMPFIRE)&&!read(fire).isEmpty())
                    track(l,fire);
        };
        if(l.getServer().isSameThread())index.run();else l.getServer().execute(index);
    }
    private static void unload(LevelEvent.Unload e){if(e.getLevel() instanceof ServerLevel l)ACTIVE.remove(l);}
    private static void tick(TickEvent.LevelTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!(e.level instanceof ServerLevel l))return;
        var map=ACTIVE.get(l);if(map==null)return;
        Iterator<Map.Entry<BlockPos,CampfireBlockEntity>> it=map.entrySet().iterator();
        int budget=MAX_COMPLETIONS_PER_TICK;
        long now=l.getGameTime();
        while(it.hasNext()){
            var line=it.next();var pos=line.getKey();var be=line.getValue();
            if(l.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4)==null||be.isRemoved()||l.getBlockEntity(pos)!=be){it.remove();continue;}
            var state=l.getBlockState(pos);
            if(!state.is(Blocks.SOUL_CAMPFIRE)){it.remove();continue;}
            var tags=read(be);
            if(tags.isEmpty()){it.remove();continue;}
            if(!state.getValue(CampfireBlock.LIT))continue;
            // Only work on tracked loaded, lit native campfires. Count actual lit ticks, not wall time.
            int mask=tags.getInt("pair_mask");
            if(mask!=0){
                int valid=0;
                for(int i=0;i<4;i++)if((mask&(1<<i))!=0&&be.getItems().get(i).is(Items.CANDLE)
                        &&"candle".equals(tags.getCompound(slot(i)).getString("rite")))valid++;
                if(valid!=2){tags.remove("pair_mask");tags.remove("pair_left");tags.remove("pair_born");mask=0;}
                else{
                    int left=Math.max(0,tags.getInt("pair_left")-(now>tags.getLong("pair_born")?1:0));tags.putInt("pair_left",left);
                    if(left==0&&budget>0){
                        for(int i=0;i<4;i++)if((mask&(1<<i))!=0){
                            be.getItems().set(i,ItemStack.EMPTY);tags.remove(slot(i));
                        }
                        tags.remove("pair_mask");tags.remove("pair_left");tags.remove("pair_born");
                        drop(l,pos,new ItemStack(CovenantItems.WARD_CANDLE.get(),2));budget--;
                    }
                }
            }
            for(int i=0;i<4;i++){
                var key=slot(i);if(!tags.contains(key))continue;
                var tag=tags.getCompound(key);var actual=match(be.getItems().get(i));
                if(actual==null||!actual.id().equals(tag.getString("rite"))){tags.remove(key);continue;}
                if("candle".equals(actual.id()))continue;
                int left=Math.max(0,tag.getInt("left")-(now>tag.getLong("born")?1:0));tag.putInt("left",left);
                if(left!=0||budget==0)continue;
                be.getItems().set(i,ItemStack.EMPTY);tags.remove(key);
                drop(l,pos,actual.output());budget--;
            }
            if(tags.isEmpty())be.getPersistentData().remove(ROOT);else be.getPersistentData().put(ROOT,tags);
            // Persist every progression tick without issuing a comparator refresh every tick.
            var chunk=l.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4);
            if(chunk!=null)chunk.setUnsaved(true);
            if(tags.isEmpty())it.remove();
        }
        if(map.isEmpty())ACTIVE.remove(l);
    }
    private static void drop(ServerLevel l,BlockPos pos,ItemStack out){
        if(out.isEmpty())return;
        Containers.dropItemStack(l,pos.getX()+.5,pos.getY()+.45,pos.getZ()+.5,out);
        var state=l.getBlockState(pos);l.sendBlockUpdated(pos,state,state,3);
        l.sendParticles(ParticleTypes.SOUL,pos.getX()+.5,pos.getY()+.35,pos.getZ()+.5,7,.24,.2,.24,.04);
    }
    private static void cancel(PlayerInteractEvent.RightClickBlock e){e.setCanceled(true);e.setCancellationResult(InteractionResult.CONSUME);}
    private static void hint(ServerPlayer p,String key){p.displayClientMessage(Component.translatable("riftstrata.soul_rite."+key),true);}
}
