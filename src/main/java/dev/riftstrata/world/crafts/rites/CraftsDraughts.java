package dev.riftstrata.world.crafts.rites;

import dev.riftstrata.Riftstrata;
import dev.riftstrata.world.longnight.NightImplements;
import dev.riftstrata.world.wildweapons.WildWeapons;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.brewing.BrewingRecipeRegistry;
import net.minecraftforge.common.brewing.IBrewingRecipe;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** #287 additions only; the existing MagicBrewing contract is untouched. */
final class CraftsDraughts {
    private static final DeferredRegister<MobEffect> EFFECTS=DeferredRegister.create(ForgeRegistries.MOB_EFFECTS,Riftstrata.ID);
    private static final DeferredRegister<Potion> POTIONS=DeferredRegister.create(ForgeRegistries.POTIONS,Riftstrata.ID);
    enum Kind { SPIRIT_SIGHT, WARMTH, STEADFAST, HUNTER_SIGHT, PURITY, DEEP_DIVE, BLOOD_FURY }
    private record Family(RegistryObject<Potion> normal,RegistryObject<Potion> extended,RegistryObject<Potion> potent,boolean persistent) {}
    private static final RegistryObject<MobEffect> SIGHT=effect("spirit_sight",Kind.SPIRIT_SIGHT,0xafa1f5);
    private static final RegistryObject<MobEffect> WARMTH=effect("warmth",Kind.WARMTH,0xde693c);
    private static final RegistryObject<MobEffect> STEADFAST=effect("steadfast",Kind.STEADFAST,0xa5917a);
    private static final RegistryObject<MobEffect> HUNTER=effect("hunter_sight",Kind.HUNTER_SIGHT,0xc99165);
    private static final RegistryObject<MobEffect> PURITY=effect("purity",Kind.PURITY,0xeae9cf);
    private static final RegistryObject<MobEffect> DIVE=effect("deep_dive",Kind.DEEP_DIVE,0x578fbe);
    private static final RegistryObject<MobEffect> FURY=effect("blood_fury",Kind.BLOOD_FURY,0x9e2336);
    private static final Family SIGHT_P=family("spirit_sight",SIGHT,2400,4800,0);
    private static final Family WARMTH_P=family("warmth",WARMTH,3600,7200,0);
    private static final Family STEADFAST_P=family("steadfast",STEADFAST,3600,7200,1800);
    private static final Family HUNTER_P=family("hunter_sight",HUNTER,1800,3600,0);
    private static final Family PURITY_P=family("purity",PURITY,1,0,0);
    private static final Family DIVE_P=family("deep_dive",DIVE,3600,7200,1800);
    private static final Family FURY_P=family("blood_fury",FURY,2400,4800,1200);

    private CraftsDraughts(){}
    private static RegistryObject<MobEffect> effect(String id,Kind kind,int color){
        return EFFECTS.register(id,()->{
            var e=new DraughtEffect(kind,color);
            if(kind==Kind.STEADFAST)e.addAttributeModifier(Attributes.KNOCKBACK_RESISTANCE,
                    "fbb2d779-8a84-47b0-a778-d7dbd5a03a46",.30,AttributeModifier.Operation.ADDITION);
            if(kind==Kind.DEEP_DIVE)e.addAttributeModifier(ForgeMod.SWIM_SPEED.get(),
                    "0660e169-859e-4362-a213-4cb59d10322a",.20,AttributeModifier.Operation.MULTIPLY_TOTAL);
            return e;
        });
    }
    private static Family family(String name,RegistryObject<MobEffect> effect,int normal,int longer,int stronger){
        var base=POTIONS.register(name,()->new Potion(name,new MobEffectInstance(effect.get(),normal)));
        var longPotion=longer>0?POTIONS.register("long_"+name,()->new Potion(name,new MobEffectInstance(effect.get(),longer))):null;
        var strongPotion=stronger>0?POTIONS.register("strong_"+name,()->new Potion(name,new MobEffectInstance(effect.get(),stronger,1))):null;
        return new Family(base,longPotion,strongPotion,normal>1);
    }
    static void register(IEventBus bus){
        EFFECTS.register(bus);POTIONS.register(bus);
        bus.addListener(CraftsDraughts::setup);
        MinecraftForge.EVENT_BUS.addListener(CraftsDraughts::dig);
        MinecraftForge.EVENT_BUS.addListener(CraftsDraughts::hurt);
        MinecraftForge.EVENT_BUS.addListener(CraftsDraughts::freeze);
    }
    private static void setup(FMLCommonSetupEvent e){
        e.enqueueWork(()->{
            install(Items.GLOW_INK_SAC,SIGHT_P);
            install(Items.SWEET_BERRIES,WARMTH_P);
            install(item("rock_shell_fragment"),STEADFAST_P);
            install(Items.RABBIT,HUNTER_P);
            install(WildWeapons.HOLY_SALT.get(),PURITY_P);
            install(item("raw_eel"),DIVE_P);
            install(item("neural_tissue"),FURY_P);
            DraughtVisionNetwork.register();
        });
    }
    private static Item item(String path){
        // C17 is shared across independent workers. Resolve owned registrations after all registries close.
        return ForgeRegistries.ITEMS.getValue(new ResourceLocation(Riftstrata.ID,path));
    }
    private static void install(Item reagent,Family f){
        if(reagent==null||reagent==Items.AIR)return; // clean standalone source until the material producer has been integrated
        var normal=f.normal.get();
        add(Potions.AWKWARD,reagent,normal,null,null);
        List<Potion> variants=new ArrayList<>();variants.add(normal);
        if(f.extended!=null){var p=f.extended.get();add(normal,Items.REDSTONE,p,null,null);variants.add(p);}
        if(f.potent!=null){var p=f.potent.get();add(normal,Items.GLOWSTONE_DUST,p,null,null);variants.add(p);}
        for(var p:variants){
            add(p,Items.GUNPOWDER,p,Items.POTION,Items.SPLASH_POTION);
            if(f.persistent)add(p,Items.DRAGON_BREATH,p,Items.SPLASH_POTION,Items.LINGERING_POTION);
        }
    }
    private static void add(Potion from,Item ingredient,Potion to,Item input,Item output){
        BrewingRecipeRegistry.addRecipe(new Brewing(from,ingredient,to,input,output));
    }
    private record Brewing(Potion from,Item reagent,Potion to,Item explicitInput,Item explicitOutput) implements IBrewingRecipe{
        @Override public boolean isInput(ItemStack stack){
            return (explicitInput==null?
                    stack.is(Items.POTION)||stack.is(Items.SPLASH_POTION)||stack.is(Items.LINGERING_POTION)
                    :stack.is(explicitInput))&&PotionUtils.getPotion(stack)==from;
        }
        @Override public boolean isIngredient(ItemStack stack){return stack.is(reagent);}
        @Override public ItemStack getOutput(ItemStack in,ItemStack ingredient){
            if(!isInput(in)||!isIngredient(ingredient))return ItemStack.EMPTY;
            return PotionUtils.setPotion(new ItemStack(explicitOutput==null?in.getItem():explicitOutput),to);
        }
    }
    private static void dig(PlayerEvent.BreakSpeed e){
        var p=e.getEntity();
        int amplifier=amplifier(p,DIVE.get());
        if(amplifier>=0&&p.isEyeInFluid(FluidTags.WATER))e.setNewSpeed(e.getNewSpeed()*(1+.2f*(1+amplifier)));
    }
    private static void freeze(LivingAttackEvent e){
        if(!e.getEntity().level().isClientSide()&&e.getSource().is(DamageTypes.FREEZE)&&e.getEntity().hasEffect(WARMTH.get()))e.setCanceled(true);
    }
    private static void hurt(LivingHurtEvent e){
        var source=e.getSource();
        if(!(source.getEntity() instanceof ServerPlayer p)||source.getDirectEntity()!=p
                ||!source.is(DamageTypes.PLAYER_ATTACK)||p.getHealth()>=p.getMaxHealth()*.5f)return;
        int amplifier=amplifier(p,FURY.get());
        if(amplifier>=0)e.setAmount(e.getAmount()*(1+.20f*(1+amplifier)));
    }
    private static int amplifier(LivingEntity e,MobEffect effect){
        var active=e.getEffect(effect);return active==null?-1:Math.min(active.getAmplifier(),1);
    }
    private static final class DraughtEffect extends MobEffect {
        private final Kind kind;
        DraughtEffect(Kind kind,int color){super(MobEffectCategory.BENEFICIAL,color);this.kind=kind;}
        @Override public boolean isInstantenous(){return kind==Kind.PURITY;}
        @Override public boolean isDurationEffectTick(int duration,int amplifier){
            return switch(kind){case PURITY,WARMTH->true;case SPIRIT_SIGHT->duration%20==0;
                case HUNTER_SIGHT->duration%100==0;default->false;};
        }
        @Override public void applyEffectTick(LivingEntity e,int amplifier){
            if(e.level().isClientSide())return;
            switch(kind){
                case WARMTH->{if(e.getTicksFrozen()>0)e.setTicksFrozen(0);}
                case PURITY->clear(e);
                case SPIRIT_SIGHT,HUNTER_SIGHT->{
                    if(e instanceof ServerPlayer p&&p.connection!=null&&!p.hasDisconnected()){
                        boolean spirits=kind==Kind.SPIRIT_SIGHT;int radius=spirits?16:12;
                        var candidates=p.serverLevel().getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(radius),
                            m->m.isAlive()&&m instanceof Enemy&&m.distanceToSqr(p)<=radius*radius
                                &&(p.getTeam()==null||!p.isAlliedTo(m))&&( !spirits||m.getType().is(NightImplements.SPIRITS)));
                        var identities=candidates.stream().sorted(Comparator.comparingDouble(p::distanceToSqr))
                            .limit(24).map(m->new DraughtVisionNetwork.Target(m.getId(),m.getUUID())).toList();
                        DraughtVisionNetwork.send(p,spirits,identities);
                    }
                }
                default->{}
            }
        }
        @Override public void applyInstantenousEffect(Entity source,Entity indirect,LivingEntity target,int amplifier,double factor){
            if(kind==Kind.PURITY&&factor>0&&!target.level().isClientSide())clear(target);
        }
        private static void clear(LivingEntity e){
            e.removeEffect(MobEffects.POISON);e.removeEffect(MobEffects.WEAKNESS);
            e.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);e.removeEffect(WildWeapons.ARMOR_CORROSION.get());
            // Existing mana sickness and other harmful or beneficial effects deliberately remain.
        }
    }
}
