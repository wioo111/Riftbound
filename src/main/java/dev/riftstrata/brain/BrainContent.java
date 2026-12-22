package dev.riftstrata.brain;

import dev.riftstrata.HintedItem;

import dev.riftstrata.Riftstrata;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.*;

import dev.riftstrata.progression.PlayerProgression;

public final class BrainContent {
    private static final DeferredRegister<EntityType<?>> ENTITIES=DeferredRegister.create(ForgeRegistries.ENTITY_TYPES,Riftstrata.ID);
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(ForgeRegistries.ITEMS,Riftstrata.ID);
    public static final RegistryObject<EntityType<CthulhuBrain>> BRAIN=ENTITIES.register("brain_of_cthulhu",
        ()->EntityType.Builder.of(CthulhuBrain::new,MobCategory.MONSTER).sized(2.08f,1.8f)
            .clientTrackingRange(10).updateInterval(2).build("riftstrata:brain_of_cthulhu"));
    public static final RegistryObject<EntityType<BrainGuard>> GUARD=ENTITIES.register("brain_guard",
        ()->EntityType.Builder.of(BrainGuard::new,MobCategory.MONSTER).sized(.55f,.55f)
            .clientTrackingRange(8).updateInterval(2).build("riftstrata:brain_guard"));
    private static final RegistryObject<Item> EGG=ITEMS.register("brain_of_cthulhu_spawn_egg",
        ()->new ForgeSpawnEggItem(BRAIN,0x6e2136,0xdf8790,new Item.Properties()));
    private static final RegistryObject<Item> SPINE=ITEMS.register("bloody_spine",Spine::new);
    private static final RegistryObject<Item> SAMPLE=ITEMS.register("neural_tissue",()->new HintedItem(new Item.Properties().rarity(Rarity.UNCOMMON)));
    private static final RegistryObject<Item> RELIC=ITEMS.register("misdirection_focus",Focus::new);
    public static void register(IEventBus bus) {
        ENTITIES.register(bus);
        ITEMS.register(bus);
        bus.addListener(BrainContent::attributes);
        bus.addListener(BrainContent::creative);
    }
    private static void attributes(EntityAttributeCreationEvent e) {
        e.put(BRAIN.get(),CthulhuBrain.attributes().build());
        e.put(GUARD.get(),BrainGuard.attributes().build());
    }
    private static void creative(BuildCreativeModeTabContentsEvent e) {
        if(e.getTabKey()==CreativeModeTabs.SPAWN_EGGS) e.accept(EGG.get());
        if(e.getTabKey()==CreativeModeTabs.INGREDIENTS) e.accept(SAMPLE.get());
        if(e.getTabKey()==CreativeModeTabs.TOOLS_AND_UTILITIES) { e.accept(SPINE.get()); e.accept(RELIC.get()); }
    }
    private static InteractionResultHolder<ItemStack> fail(Player p,ItemStack stack,String error) {
        p.displayClientMessage(Component.translatable("riftstrata.brain."+error),true);
        return InteractionResultHolder.fail(stack);
    }
    private static final class Spine extends dev.riftstrata.world.ResonantItem {
        Spine() { super(new Properties().stacksTo(16).rarity(Rarity.UNCOMMON),
            "crimson_nest",net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK,
            net.minecraft.world.effect.MobEffects.REGENERATION,20); }
        @Override public InteractionResultHolder<ItemStack> use(Level level,Player p,InteractionHand hand) {
            ItemStack stack=p.getItemInHand(hand);
            if(!(level instanceof ServerLevel w))return InteractionResultHolder.success(stack);
            if(w.dimension()!=Level.OVERWORLD) return fail(p,stack,"dimension");
            if(p.getY()>35) return fail(p,stack,"depth");
            if(!w.getBiome(p.blockPosition()).is(new net.minecraft.resources.ResourceLocation("riftstrata","crimson")))
                return fail(p,stack,"crimson");
            if(!w.getFluidState(p.blockPosition()).isEmpty()) return fail(p,stack,"dry");
            if(w.canSeeSky(p.blockPosition())) return fail(p,stack,"shelter");
            if(w.getDifficulty()==Difficulty.PEACEFUL) return fail(p,stack,"peaceful");
            if(!w.getEntitiesOfClass(CthulhuBrain.class,p.getBoundingBox().inflate(48),Entity::isAlive).isEmpty())
                return fail(p,stack,"near");
            var brain=BRAIN.get().create(w);
            if(brain==null)return fail(p,stack,"retry");
            boolean insertionRejected=false;
            for(int a=0;a<8;a++) {
                Vec3 dir=Vec3.directionFromRotation(0,p.getYRot()+45*a);
                Vec3 dest=p.position().add(dir.scale(4.5)).add(0,.4,0);
                brain.moveTo(dest.x,dest.y,dest.z,p.getYRot()+180,0);
                var box=brain.getBoundingBox();
                if(!CthulhuBrain.loaded(w,box)||!w.getWorldBorder().isWithinBounds(box)||!w.noCollision(brain,box)
                    ||w.containsAnyLiquid(box)||!brain.hasLineOfSight(p))continue;
                // Reserve room around the brain for the opening guard ring.
                if(!CthulhuBrain.loaded(w,box.inflate(1.3,.35,1.3))||!w.noCollision(brain,box.inflate(1.25,.3,1.25)))continue;
                if(w.addFreshEntity(brain)){
                    commit(p,stack);
                    brain.beginArrival();
                    brain.playSound(SoundEvents.WARDEN_HEARTBEAT,1,.8f);
                    return InteractionResultHolder.consume(stack);
                }
                insertionRejected=true;
            }
            return fail(p,stack,insertionRejected?"retry":"space");
        }
    }
    private static final class Focus extends Item {
        Focus() { super(new Properties().durability(128).rarity(Rarity.RARE)); }
        @Override public InteractionResultHolder<ItemStack> use(Level level,Player p,InteractionHand hand) {
            var stack=p.getItemInHand(hand);
            if(!(level instanceof ServerLevel w))return InteractionResultHolder.success(stack);
            if(!(p instanceof ServerPlayer player)||p.isPassenger()||p.isSleeping()||p.isFallFlying())return fail(p,stack,"blink");
            Vec3 start=p.position();
            Vec3 direction=Vec3.directionFromRotation(0,p.getYRot()).scale(p.isShiftKeyDown()?-1:1);
            Vec3 dest=null;
            for(int i=1;i<=8;i++) {
                Vec3 test=start.add(direction.scale(i*.5));
                var box=p.getBoundingBox().move(test.subtract(start));
                if(!CthulhuBrain.loaded(w,box)||!w.getWorldBorder().isWithinBounds(box)||!w.noCollision(p,box)
                    ||w.containsAnyLiquid(box))break;
                var below=BlockPos.containing(test.x,test.y-.1,test.z);
                if(w.getBlockState(below).isFaceSturdy(w,below,net.minecraft.core.Direction.UP)
                    && !w.getFluidState(BlockPos.containing(test)).is(FluidTags.LAVA))dest=test;
            }
            if(dest==null||dest.distanceToSqr(start)<1) return fail(p,stack,"blink");
            Vec3 accepted=dest;
            if(!PlayerProgression.cast(player,stack,8,80)) return InteractionResultHolder.fail(stack);
            p.teleportTo(accepted.x,accepted.y,accepted.z);
            w.sendParticles(ParticleTypes.PORTAL,start.x,start.y+1,start.z,22,.25,.5,.25,.05);
            w.sendParticles(ParticleTypes.REVERSE_PORTAL,accepted.x,accepted.y+1,accepted.z,12,.2,.3,.2,.02);
            p.playSound(SoundEvents.ENDERMAN_TELEPORT,.7f,1.35f);
            stack.hurtAndBreak(1,p,x->x.broadcastBreakEvent(hand));
            return InteractionResultHolder.consume(stack);
        }
    }
}
