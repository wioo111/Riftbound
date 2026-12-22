package dev.riftstrata.world.storm;

import dev.riftstrata.DestroyerContent;
import dev.riftstrata.Riftstrata;
import dev.riftstrata.encounter.LocalStorm;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.sounds.SoundEvents;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class StormItems {
    public static final String TARGET="RiftstrataStormTarget", LOCK="RiftstrataStormLock";
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(ForgeRegistries.ITEMS,Riftstrata.ID);
    public static final RegistryObject<Item> CHARGED=ITEMS.register("charged_prism", Prism::new);
    public static final RegistryObject<Item> COMPASS=ITEMS.register("storm_compass", Tracker::new);
    private StormItems() {}
    public static void register(IEventBus bus){ITEMS.register(bus);}
    public static void accept(Consumer<Item> out){out.accept(CHARGED.get());out.accept(COMPASS.get());}
    static void say(Player p,String key){p.displayClientMessage(Component.translatable("riftstrata.storm."+key),true);}
    static int repaired(int current){return Math.max(0,current-84);}

    private static final class Prism extends Item {
        private Prism(){super(new Properties().rarity(Rarity.UNCOMMON));}
        @Override public void appendHoverText(ItemStack s,Level l,List<Component> tip,TooltipFlag f){
            tip.add(Component.translatable("riftstrata.storm.prism_tip"));
        }
        @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
            ItemStack item=player.getItemInHand(hand);
            if (hand!=InteractionHand.MAIN_HAND || !player.isShiftKeyDown())return InteractionResultHolder.pass(item);
            if (!(player instanceof ServerPlayer p))return InteractionResultHolder.success(item);
            var lance=p.getOffhandItem();
            if(!lance.is(DestroyerContent.LANCE.get())){say(p,"offhand");return InteractionResultHolder.fail(item);}
            if(!lance.isDamaged()){say(p,"already_full");return InteractionResultHolder.fail(item);}
            lance.setDamageValue(repaired(lance.getDamageValue()));
            if(!p.getAbilities().instabuild)item.shrink(1);
            p.playSound(SoundEvents.AMETHYST_BLOCK_CHIME,.75F,1.24F);
            say(p,"repaired");
            return InteractionResultHolder.consume(item);
        }
    }

    private static final class Tracker extends Item {
        private Tracker(){super(new Properties().stacksTo(1).rarity(Rarity.UNCOMMON));}
        @Override public void appendHoverText(ItemStack s,Level l,List<Component> tip,TooltipFlag f){
            tip.add(Component.translatable("riftstrata.storm.compass_tip"));
            if(s.getTag()==null || !s.getTag().contains(TARGET))tip.add(Component.translatable("riftstrata.storm.distant"));
        }
        @Override public void inventoryTick(ItemStack stack,Level level,Entity entity,int slot,boolean selected){
            if(!(level instanceof ServerLevel server) || !(entity instanceof ServerPlayer p)
                || (p.tickCount+p.getId())%20!=0)return;
            update(stack,server,p);
            if((selected || p.getOffhandItem()==stack) && (p.tickCount+p.getId())%80==0 && stack.hasTag() && stack.getTag().contains(TARGET)){
                var at=BlockPos.of(stack.getTag().getLong(TARGET));
                if(p.blockPosition().distSqr(at)<=24*24){
                    p.playSound(SoundEvents.AMETHYST_BLOCK_CHIME,.3F,1.4F);
                    say(p,"arrived");
                    server.sendParticles(p,ParticleTypes.ELECTRIC_SPARK,false,p.getX(),p.getEyeY()-.3,p.getZ(),
                        3,.21,.09,.21,0);
                }
            }
        }
        @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand) {
            var s=player.getItemInHand(hand);
            if(player instanceof ServerPlayer p && level instanceof ServerLevel server){
                if(update(s,server,p)==null)say(p,"distant");
                else say(p,"humming");
                p.getCooldowns().addCooldown(this,20);
            }
            return InteractionResultHolder.sidedSuccess(s,level.isClientSide);
        }
        private static LocalStorm.Target update(ItemStack stack,ServerLevel level,ServerPlayer p) {
            CompoundTag nbt=stack.getTag();
            var target=LocalStorm.target(level,p.blockPosition(),nbt!=null && nbt.hasUUID(LOCK)?nbt.getUUID(LOCK):null);
            if(target==null){if(nbt!=null){nbt.remove(TARGET);nbt.remove(LOCK);}return null;}
            nbt=stack.getOrCreateTag();
            if(!nbt.hasUUID(LOCK) || !target.id().equals(nbt.getUUID(LOCK)))nbt.putUUID(LOCK,target.id());
            if(!nbt.contains(TARGET) || nbt.getLong(TARGET)!=target.center().asLong())nbt.putLong(TARGET,target.center().asLong());
            return target;
        }
    }
}
