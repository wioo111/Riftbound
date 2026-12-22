package dev.riftstrata.crafts.smithing;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import dev.riftstrata.crafts.smithing.CraftSmithing.Mark;
import dev.riftstrata.world.wildweapons.WildWeapons;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.player.ArrowLooseEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public final class SmithEffects {
    private static final String SHOT="RiftstrataForgedProjectile";
    private static final String MIRAGE_UNTIL="RiftstrataForgedMirageUntil";
    private static final Map<ServerPlayer,Launch> LAUNCH=new WeakHashMap<>();
    private static final Map<ServerPlayer,Strike> STRIKES=new WeakHashMap<>();
    private static final Map<ServerPlayer,Chain> CHAINS=new WeakHashMap<>();
    private static final Map<ServerPlayer,Breath> BREATH=new WeakHashMap<>();
    private record Launch(Mark mark,long tick,ServerLevel level){}
    private record Strike(Mark mark,ItemStack item,long tick,UUID victim){}
    private record Chain(ItemStack item,long until,int hits){}
    private record Breath(long lastTick,long lastConsume,boolean savedPreviousSpend){}
    private SmithEffects() {}

    private static boolean wears(LivingEntity entity,EquipmentSlot slot,Mark mark){
        return CraftSmithing.mark(entity.getItemBySlot(slot))==mark;
    }
    private static boolean ready(ServerPlayer player,String key,int cooldown){
        long now=player.level().getGameTime();
        var tag=player.getPersistentData();
        String id="RiftstrataForgedCooldown_"+key;
        if(tag.getLong(id)>now)return false;
        tag.putLong(id,now+cooldown);
        return true;
    }
    private static boolean hostile(LivingEntity target,LivingEntity owner){
        return target!=owner && target.isAlive() && !target.isInvulnerable() && target instanceof Enemy
            && !target.isMultipartEntity() && !(target instanceof OwnableEntity)
            && !target.isAlliedTo(owner) && !owner.isAlliedTo(target);
    }
    private static boolean ordinary(LivingEntity target,LivingEntity owner){
        return hostile(target,owner)&& !(target instanceof Raider)&& !target.getType().is(WildWeapons.NO_PERKS)
                && target.getType()!=EntityType.WITHER && target.getType()!=EntityType.ELDER_GUARDIAN
                && target.getType()!=EntityType.WARDEN;
    }
    private static final net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block> FROST_MINEABLE=
        net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.BLOCK,
                new net.minecraft.resources.ResourceLocation("riftstrata","crafts/frost_mineable"));
    @SubscribeEvent public static void mining(PlayerEvent.BreakSpeed event){
        if(CraftSmithing.mark(event.getEntity().getMainHandItem())==Mark.GLACIER_PICK
                &&event.getState().is(FROST_MINEABLE))event.setNewSpeed(event.getNewSpeed()*1.5f);
    }
    @SubscribeEvent public static void equip(LivingEquipmentChangeEvent event){
        if(event.getSlot()==EquipmentSlot.MAINHAND && event.getEntity() instanceof ServerPlayer player
                && (CraftSmithing.mark(event.getTo())!=Mark.LUMINITE_SWORD
                    || CraftSmithing.mark(event.getFrom())!=Mark.LUMINITE_SWORD))CHAINS.remove(player);
    }

    private static void arm(ServerPlayer p,Mark mark){
        LAUNCH.put(p,new Launch(mark,p.level().getGameTime(),p.serverLevel()));
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void bow(ArrowLooseEvent e){
        if(!(e.getEntity() instanceof ServerPlayer p))return;
        LAUNCH.remove(p);
        if(e.hasAmmo()&&CraftSmithing.mark(e.getBow())==Mark.GAZE_BOW&&BowItem.getPowerForTime(e.getCharge())>=1)arm(p,Mark.GAZE_BOW);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void crossbow(PlayerInteractEvent.RightClickItem e){
        if(!(e.getEntity() instanceof ServerPlayer p))return;
        LAUNCH.remove(p);
        if(CraftSmithing.mark(e.getItemStack())==Mark.PRISM_CROSSBOW&&CrossbowItem.isCharged(e.getItemStack()))
            arm(p,Mark.PRISM_CROSSBOW);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void trident(LivingEntityUseItemEvent.Stop e){
        if(e.getEntity() instanceof ServerPlayer p && CraftSmithing.mark(e.getItem())==Mark.ABYSS_TRIDENT
                && e.getItem().getUseDuration()-e.getDuration()>=10)arm(p,Mark.ABYSS_TRIDENT);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void projectile(EntityJoinLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel level)||e.loadedFromDisk()
                ||!(e.getEntity() instanceof AbstractArrow arrow)||!(arrow.getOwner() instanceof ServerPlayer p))return;
        var armed=LAUNCH.get(p);
        if(armed==null||armed.tick()!=level.getGameTime()||armed.level()!=level)return;
        boolean present=switch(armed.mark()){
            case GAZE_BOW -> !arrow.shotFromCrossbow()&&!(arrow instanceof ThrownTrident);
            case PRISM_CROSSBOW -> arrow.shotFromCrossbow()&&!(arrow instanceof ThrownTrident);
            case ABYSS_TRIDENT -> arrow instanceof ThrownTrident;
            default -> false;
        };
        if(present){arrow.getPersistentData().putInt(SHOT,armed.mark().number);LAUNCH.remove(p);}
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void swing(AttackEntityEvent e){
        if(!(e.getEntity() instanceof ServerPlayer p))return;
        STRIKES.remove(p);
        var stack=p.getMainHandItem();
        var mark=CraftSmithing.mark(stack);
        if(mark==null)return;
        boolean fully=p.getAttackStrengthScale(.5f)>=.999f;
        if(mark==Mark.ABYSS_TRIDENT || (fully&&(mark==Mark.CORROSION_BLADE||mark==Mark.LUMINITE_SWORD)))
            STRIKES.put(p,new Strike(mark,stack,p.level().getGameTime(),e.getTarget().getUUID()));
    }
    private static Strike consumeStrike(ServerPlayer player,LivingEntity target,net.minecraft.world.damagesource.DamageSource source){
        if(source.getDirectEntity()!=player||!source.is(DamageTypes.PLAYER_ATTACK))return null;
        var strike=STRIKES.get(player);
        if(strike==null||strike.tick()!=player.level().getGameTime()||!strike.victim().equals(target.getUUID())
                ||strike.item()!=player.getMainHandItem()||CraftSmithing.mark(strike.item())!=strike.mark())return null;
        STRIKES.remove(player);return strike;
    }
    private static final String PRISM_TARGET="RiftstrataForgePrismTarget";
    private static final String PRISM_TICK="RiftstrataForgePrismTick";
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void firstPrismImpact(net.minecraftforge.event.entity.ProjectileImpactEvent event){
        if(!(event.getProjectile() instanceof AbstractArrow arrow)||arrow.level().isClientSide()
                ||event.getImpactResult()==net.minecraftforge.event.entity.ProjectileImpactEvent.ImpactResult.SKIP_ENTITY
                ||(!(event.getRayTraceResult() instanceof net.minecraft.world.phys.EntityHitResult hit)))return;
        var data=arrow.getPersistentData();
        if(data.getInt(SHOT)!=Mark.PRISM_CROSSBOW.number)return;
        data.remove(SHOT);
        data.putUUID(PRISM_TARGET,hit.getEntity().getUUID());
        data.putLong(PRISM_TICK,arrow.level().getGameTime());
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void incomingImpact(LivingHurtEvent event){
        var target=event.getEntity();
        if(!(target.level() instanceof ServerLevel)||event.getAmount()<=0)return;
        var source=event.getSource();
        if(source.getDirectEntity() instanceof AbstractArrow arrow
                && source.getEntity() instanceof ServerPlayer owner && !target.isAlliedTo(owner) && !owner.isAlliedTo(target)){
            var data=arrow.getPersistentData();
            var tag=Mark.byNumber(data.getInt(SHOT));
            if(data.hasUUID(PRISM_TARGET)&&data.getUUID(PRISM_TARGET).equals(target.getUUID())
                    &&data.getLong(PRISM_TICK)==arrow.level().getGameTime()){
                data.remove(PRISM_TARGET);
                data.remove(PRISM_TICK);
                if(target.getArmorValue()>0)event.setAmount(event.getAmount()*1.2f);
            }else if(tag==Mark.ABYSS_TRIDENT&&arrow instanceof ThrownTrident
                    &&(target.isInWaterOrBubble()||arrow.isInWaterOrBubble())){
                event.setAmount(event.getAmount()+2f);
            }
        }else if(source.getEntity() instanceof ServerPlayer p && source.getDirectEntity()==p
                && source.is(DamageTypes.PLAYER_ATTACK) && target.isInWaterOrBubble()
                && CraftSmithing.mark(p.getMainHandItem())==Mark.ABYSS_TRIDENT
                && !target.isAlliedTo(p)&& !p.isAlliedTo(target)){
            var marked=STRIKES.get(p);
            if(marked!=null&&marked.mark()==Mark.ABYSS_TRIDENT&&marked.victim().equals(target.getUUID())
                    &&marked.tick()==p.level().getGameTime()&&p.getMainHandItem()==marked.item())
                event.setAmount(event.getAmount()+2f);
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void impact(LivingDamageEvent event){
        var victim=event.getEntity();
        if(!(victim.level() instanceof ServerLevel level)||event.getAmount()<=0)return;
        var source=event.getSource();
        if(victim instanceof ServerPlayer defender && wears(defender,EquipmentSlot.CHEST,Mark.RIME_COAT)
                && source.getDirectEntity() instanceof LivingEntity attacker && attacker!=defender && attacker.isAlive()
                && (source.is(DamageTypes.MOB_ATTACK)||source.is(DamageTypes.PLAYER_ATTACK))
                && !attacker.isAlliedTo(defender) && !defender.isAlliedTo(attacker)
                && defender.getRandom().nextFloat()<.25f && ready(defender,"rime",160))
            attacker.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,40),defender);
        if(!(source.getEntity() instanceof ServerPlayer attacker)||victim.isAlliedTo(attacker)||attacker.isAlliedTo(victim))return;
        if(source.getDirectEntity() instanceof AbstractArrow arrow
                &&arrow.getPersistentData().getInt(SHOT)==Mark.GAZE_BOW.number){
            arrow.getPersistentData().remove(SHOT);
            victim.addEffect(new MobEffectInstance(MobEffects.GLOWING,100),attacker);
            return;
        }
        var hit=consumeStrike(attacker,victim,source);
        if(hit==null)return;
        if(hit.mark()==Mark.CORROSION_BLADE && victim.getArmorValue()>0
                && !victim.hasEffect(WildWeapons.ARMOR_CORROSION.get()) && ready(attacker,"corrosion",120)){
            victim.addEffect(new MobEffectInstance(WildWeapons.ARMOR_CORROSION.get(),60),attacker);
        }else if(hit.mark()==Mark.LUMINITE_SWORD){
            long now=level.getGameTime();
            var old=CHAINS.get(attacker);
            if(old==null||old.item()!=hit.item()||now>old.until()){CHAINS.put(attacker,new Chain(hit.item(),now+160,1));return;}
            if(old.hits()<2){CHAINS.put(attacker,new Chain(hit.item(),old.until(),old.hits()+1));return;}
            CHAINS.remove(attacker);
            event.setAmount(event.getAmount()+2f); // primary is the same hurt transaction, no invulnerability-frame loss
            Vec3 position=victim.getBoundingBox().getCenter();
            int others=0;
            for(var e:level.getEntitiesOfClass(LivingEntity.class,victim.getBoundingBox().inflate(3),
                    target->target!=victim&&hostile(target,attacker)&&target.distanceToSqr(victim)<=9
                            &&victim.hasLineOfSight(target))){
                e.hurt(attacker.damageSources().indirectMagic(attacker,attacker),2);
                if(++others==8)break;
            }
            level.sendParticles(ParticleTypes.END_ROD,position.x,position.y,position.z,14,.6,.32,.6,.016);
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void shield(ShieldBlockEvent event){
        if(!(event.getEntity() instanceof ServerPlayer p)||event.getBlockedDamage()<=0 || !p.isBlocking()
                ||CraftSmithing.mark(p.getUseItem())!=Mark.MIRAGE_SHIELD)return;
        var level=p.serverLevel();int affected=0;
        for(Mob mob:level.getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(6,4,6),
                e->ordinary(e,p)&&e.distanceToSqr(p)<=36&&p.hasLineOfSight(e))){
            if(affected==0&&!ready(p,"mirage",240))return;
            mob.getPersistentData().putLong(MIRAGE_UNTIL,level.getGameTime()+40);
            mob.setTarget(null);
            affected++;
            if(affected>=8)break;
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void suppressTarget(LivingChangeTargetEvent event){
        if(event.getEntity().level().isClientSide()||event.getNewTarget()==null)return;
        var mob=event.getEntity();
        long until=mob.getPersistentData().getLong(MIRAGE_UNTIL);
        if(until>mob.level().getGameTime())event.setNewTarget(null);
        else if(until!=0)mob.getPersistentData().remove(MIRAGE_UNTIL);
    }
    @SubscribeEvent public static void fall(LivingFallEvent e){
        if(wears(e.getEntity(),EquipmentSlot.FEET,Mark.WIND_BOOTS))e.setDamageMultiplier(e.getDamageMultiplier()*.75f);
    }
    @SubscribeEvent public static void knockback(LivingKnockBackEvent e){
        if(wears(e.getEntity(),EquipmentSlot.LEGS,Mark.SHADE_PANTS)&&e.getEntity().getHealth()<e.getEntity().getMaxHealth()*.4f)
            e.setStrength(e.getStrength()*.65f);
    }
    @SubscribeEvent public static void freeze(LivingAttackEvent e){
        if(e.getSource().is(DamageTypes.FREEZE)&&wears(e.getEntity(),EquipmentSlot.HEAD,Mark.DEER_HELM))e.setCanceled(true);
    }
    @SubscribeEvent public static void air(LivingBreatheEvent e){
        if(!(e.getEntity() instanceof ServerPlayer diver))return;
        if(e.canBreathe()||!wears(diver,EquipmentSlot.CHEST,Mark.DIVING_COAT)){BREATH.remove(diver);return;}
        long now=diver.level().getGameTime();
        var last=BREATH.get(diver);
        if(last==null||last.lastTick()+1!=now)last=new Breath(now-1,now,false);
        int nativeCost=e.getConsumeAirAmount();
        boolean forced=now-last.lastConsume()>=8;
        boolean save=nativeCost>0&&!forced&&!last.savedPreviousSpend();
        int paid=forced?Math.max(1,nativeCost):save?0:nativeCost;
        if(paid!=nativeCost)e.setConsumeAirAmount(paid);
        BREATH.put(diver,new Breath(now,paid>0?now:last.lastConsume(),nativeCost>0?save:last.savedPreviousSpend()));
    }
    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e){
        if(e.phase!=TickEvent.Phase.END)return;
        var actor=e.player;
        if(wears(actor,EquipmentSlot.HEAD,Mark.DEER_HELM)){
            if(actor.getTicksFrozen()>0)actor.setTicksFrozen(0);
            var level=actor.level();
            BlockState foot=actor.getFeetBlockState();
            if(foot.is(Blocks.POWDER_SNOW)&&level.isRaining()&&level.canSeeSky(actor.blockPosition())
                    &&level.getBiome(actor.blockPosition()).value().getPrecipitationAt(actor.blockPosition())==Biome.Precipitation.SNOW)
                actor.makeStuckInBlock(foot,Vec3.ZERO);
        }
        if(!(actor instanceof ServerPlayer player))return;
        var chain=CHAINS.get(player);
        if(chain!=null&&(chain.item()!=player.getMainHandItem()||chain.until()<player.level().getGameTime()||!player.isAlive()))
            CHAINS.remove(player);
    }
    @SubscribeEvent public static void death(LivingDeathEvent event){
        if(event.getEntity() instanceof ServerPlayer p){CHAINS.remove(p);STRIKES.remove(p);LAUNCH.remove(p);BREATH.remove(p);}
    }
}
