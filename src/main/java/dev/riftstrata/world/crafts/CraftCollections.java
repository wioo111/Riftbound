package dev.riftstrata.world.crafts;

import dev.riftstrata.Deerclops;
import dev.riftstrata.Eater;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.advancements.Advancement;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BannerPatternItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.RecordItem;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.entity.BannerPattern;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** #289 original loom patterns and records; use actual final boss loot events and per-player advancement. */
@Mod.EventBusSubscriber(modid="riftstrata")
public final class CraftCollections {
    private static final DeferredRegister<BannerPattern> PATTERNS=DeferredRegister.create(Registries.BANNER_PATTERN,"riftstrata");
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(ForgeRegistries.ITEMS,"riftstrata");
    private static final DeferredRegister<SoundEvent> SOUNDS=DeferredRegister.create(ForgeRegistries.SOUND_EVENTS,"riftstrata");
    private record Reward(String motif,RegistryObject<Item> item){}
    private static final Map<String,Reward> BOSSES=new java.util.LinkedHashMap<>();
    private static final List<RegistryObject<Item>> DISCS=new ArrayList<>();
    private static final String LEDGER="riftstrataCraftPatternContribution", SETTLED="riftstrataCraftPatternSettled";
    private static final int LIMIT=32, MAX_RECENT=6000;
    private static void motif(String boss,String pattern,String hash) {
        PATTERNS.register("crafts_"+pattern,()->new BannerPattern("rs_"+hash));
        var tag=TagKey.create(Registries.BANNER_PATTERN,id("crafts/"+pattern));
        RegistryObject<Item> item=ITEMS.register("pattern_"+pattern,()->new BannerPatternItem(tag,new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));
        BOSSES.put(boss,new Reward(pattern,item));
    }
    private static void record(String name,int signal,int seconds) {
        var sound=SOUNDS.register(name,()->SoundEvent.createVariableRangeEvent(id(name)));
        RegistryObject<Item> disc=ITEMS.register(name,()->new RecordItem(signal,sound,new Item.Properties().stacksTo(1).rarity(Rarity.RARE),seconds*20));
        DISCS.add(disc);
    }
    static {
        motif("king_slime","crown","crw");motif("eye_of_cthulhu","gaze","eye");
        motif("deerclops","winter_horn","dhr");motif("eater_of_worlds","ring_serpent","rse");
        motif("brain_of_cthulhu","veins","vei");motif("the_destroyer","gear","ger");
        motif("eidolon_wyrm","deep_tide","tid");motif("moon_lord","moonwheel","mwh");
        record("record_snowline",3,72);record("record_last_bell",5,70);record("record_purple_earth",7,68);
        record("record_sunken_ship",9,76);record("record_stars_fall",11,80);
    }
    public static void register(IEventBus bus) { PATTERNS.register(bus);ITEMS.register(bus);SOUNDS.register(bus);bus.addListener(CraftCollections::creative); }
    private static void creative(BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey()==net.minecraft.world.item.CreativeModeTabs.INGREDIENTS) for(var reward:BOSSES.values())e.accept(reward.item().get());
        if (e.getTabKey()==net.minecraft.world.item.CreativeModeTabs.TOOLS_AND_UTILITIES) for(var disc:DISCS)e.accept(disc.get());
    }
    private static ResourceLocation id(String path){return new ResourceLocation("riftstrata",path);}
    private static Reward reward(LivingEntity boss){
        var id=ForgeRegistries.ENTITY_TYPES.getKey(boss.getType());
        return id!=null && id.getNamespace().equals("riftstrata")?BOSSES.get(id.getPath()):null;
    }
    /** Eater damage belongs to the actual root whose final vanilla loot is committed. */
    private static LivingEntity root(LivingEntity entity){
        if(entity instanceof Eater eater)return eater.craftsContributionRoot();
        return entity;
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void contributed(LivingDamageEvent event){
        if(event.isCanceled()||event.getAmount()<=0)return;
        recordContribution(root(event.getEntity()),event.getSource());
    }

    /** For damage actually accepted by the boss's special, non-LivingDamageEvent hit path. */
    public static void recordContribution(LivingEntity boss,DamageSource source) {
        if(!(source.getEntity() instanceof ServerPlayer player))return;
        if(boss==null||reward(boss)==null||boss.level().isClientSide||player.isSpectator())return;
        long now=boss.level().getGameTime();
        var persistent=boss.getPersistentData();var contributions=persistent.getCompound(LEDGER);
        for(String key:new ArrayList<>(contributions.getAllKeys()))
            if(!contributions.contains(key,Tag.TAG_LONG)||now-contributions.getLong(key)>MAX_RECENT||now<contributions.getLong(key))contributions.remove(key);
        String key=player.getUUID().toString();
        if(!contributions.contains(key)&&contributions.size()>=LIMIT){
            var oldest=contributions.getAllKeys().stream().min(java.util.Comparator.comparingLong(contributions::getLong)).orElse(null);
            if(oldest!=null)contributions.remove(oldest);
        }
        contributions.putLong(key,now);persistent.put(LEDGER,contributions);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void finalLoot(LivingDropsEvent e){
        var boss=e.getEntity();var reward=reward(boss);
        if(e.isCanceled()||reward==null||!e.isRecentlyHit()||boss.level().isClientSide||boss.getPersistentData().getBoolean(SETTLED))return;
        if(!(boss.level() instanceof net.minecraft.server.level.ServerLevel level))return;
        // Forge publishes LivingDropsEvent even when ordinary loot was skipped.
        if(!level.getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT)
                ||boss instanceof Deerclops deer&&!deer.allowsCraftPatternLoot())return;
        var adv=level.getServer().getAdvancements().getAdvancement(id("crafts/patterns/"+reward.motif()));
        if(adv==null)return;
        // The same vanilla killed_by_player eligibility protects all final boss loot; no segment/proxy is eligible.
        boss.getPersistentData().putBoolean(SETTLED,true);
        var contributions=boss.getPersistentData().getCompound(LEDGER);
        if(e.getSource().getEntity() instanceof ServerPlayer last)contributions.putLong(last.getUUID().toString(),level.getGameTime());
        for(String key:contributions.getAllKeys()){
            if(!contributions.contains(key,Tag.TAG_LONG)||level.getGameTime()<contributions.getLong(key)||level.getGameTime()-contributions.getLong(key)>MAX_RECENT)continue;
            ServerPlayer player;
            try{player=level.getServer().getPlayerList().getPlayer(UUID.fromString(key));}catch(IllegalArgumentException ex){continue;}
            if(player==null||player.level()!=level||player.isSpectator()||player.distanceToSqr(boss)>128d*128d)continue;
            boolean first=!player.getAdvancements().getOrStartProgress(adv).isDone();
            if(first&&!player.getAdvancements().award(adv,"claimed"))continue;
            if(!first&&level.random.nextFloat()>=.10f)continue;
            var stack=new ItemStack(reward.item().get());
            if(!player.getInventory().add(stack))player.drop(stack,false);
        }
    }
    private CraftCollections(){}
}
