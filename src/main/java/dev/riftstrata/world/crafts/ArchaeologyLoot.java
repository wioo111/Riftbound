package dev.riftstrata.world.crafts;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.google.gson.JsonSerializationContext;
import dev.riftstrata.world.wayfinding.VillageWayfinding;
import dev.riftstrata.world.wayfinding.Wayfinding;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.Serializer;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;

public final class ArchaeologyLoot implements LootItemFunction {
    private static final DeferredRegister<LootItemFunctionType> REGISTER =
            DeferredRegister.create(Registries.LOOT_FUNCTION_TYPE,"riftstrata");
    private static final net.minecraftforge.registries.RegistryObject<LootItemFunctionType> TYPE = REGISTER.register("archaeology_reward", () -> new LootItemFunctionType(new Codec()));
    enum Site {
        village("minecraft:iron_nugget","riftstrata:ringing_arrow",null,"lost_village","record_last_bell",96),
        mine("minecraft:iron_nugget","riftstrata:scrap_copper_parts","riftstrata:rusted_iron_parts","expansion_mine","miners_lamp",64),
        ancient("minecraft:iron_nugget","riftstrata:scrap_copper_parts","riftstrata:rusted_iron_parts","expansion_mine","miners_lamp",64),
        wreck("minecraft:prismarine_shard","minecraft:prismarine_crystals",null,"deep_sea_trench","record_sunken_ship",0),
        ice("minecraft:blue_ice","riftstrata:silverlight_arrow",null,"ice_temple","record_snowline",0);
        final String common,useful,alternateUseful,target,rare; final int exclude;
        Site(String common,String useful,String alternateUseful,String target,String rare,int exclude) {
            this.common=common;this.useful=useful;this.alternateUseful=alternateUseful;this.target=target;this.rare=rare;this.exclude=exclude;
        }
    }

    private final Site site;
    private ArchaeologyLoot(Site site) { this.site=site; }
    public static void register(IEventBus bus) { REGISTER.register(bus); }
    @Override public LootItemFunctionType getType() { return TYPE.get(); }

    static int tier(int roll) {
        if (roll < 0 || roll >= 100) throw new IllegalArgumentException("loot roll");
        return roll < 65 ? 0 : roll < 90 ? 1 : roll < 98 ? 2 : 3;
    }

    private static final StackWalker FRAMES=StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);
    private static final java.lang.invoke.MethodType UNPACK=java.lang.invoke.MethodType.methodType(void.class,net.minecraft.world.entity.player.Player.class);
    private static final java.lang.invoke.MethodType BRUSH=java.lang.invoke.MethodType.methodType(boolean.class,long.class,
            net.minecraft.world.entity.player.Player.class,net.minecraft.core.Direction.class);
    /** A raw loot preview must not create a map-id/SavedData entry. In native brushing the table
     * is still sealed when this loot function executes, and the actual item is attached afterwards. */
    private boolean actualBrushing(LootContext c,BlockPos at){
        var level=c.getLevel();var center=c.getParamOrNull(LootContextParams.ORIGIN);
        if(!level.getServer().isSameThread()||!level.dimension().equals(net.minecraft.world.level.Level.OVERWORLD)
                ||level.isOutsideBuildHeight(at)||!level.getWorldBorder().isWithinBounds(at)
                ||!net.minecraft.world.phys.Vec3.atCenterOf(at).equals(center))return false;
        var actor=c.getParamOrNull(LootContextParams.THIS_ENTITY);
        if(!(actor instanceof net.minecraft.server.level.ServerPlayer p)||!p.isAlive()||p.serverLevel()!=level)return false;
        var chunk=level.getChunkSource().getChunkNow(at.getX()>>4,at.getZ()>>4);if(chunk==null)return false;
        var state=chunk.getBlockState(at);
        if(!state.is(net.minecraft.world.level.block.Blocks.SUSPICIOUS_GRAVEL)&&!state.is(net.minecraft.world.level.block.Blocks.SUSPICIOUS_SAND))return false;
        if(!(chunk.getBlockEntity(at) instanceof net.minecraft.world.level.block.entity.BrushableBlockEntity brush))return false;
        var sealed=brush.saveWithoutMetadata();
        if(!("riftstrata:archaeology/"+site.name()).equals(sealed.getString("LootTable")))return false;
        return FRAMES.walk(frames->{
            boolean unpack=false;var i=frames.limit(48).iterator();
            while(i.hasNext()){
                var f=i.next();if(f.getDeclaringClass()!=net.minecraft.world.level.block.entity.BrushableBlockEntity.class)continue;
                if(f.getMethodType().equals(UNPACK)){unpack=true;continue;}
                if(unpack&&f.getMethodType().equals(BRUSH))return true;
            }
            return false;
        });
    }

    @Override public ItemStack apply(ItemStack stock,LootContext context) {
        var level = context.getLevel();
        int group=tier(context.getRandom().nextInt(100));
        var common = item(site.common,Items.IRON_NUGGET);
        if (group==0) return new ItemStack(common);
        var pos=context.getParamOrNull(LootContextParams.ORIGIN);
        var target=new ResourceLocation("riftstrata",site.target);
        if(group==2&&pos!=null&&Double.isFinite(pos.x)&&Double.isFinite(pos.y)&&Double.isFinite(pos.z)) {
            var source=BlockPos.containing(pos);
            if(actualBrushing(context,source)){
                Optional<Wayfinding.Result> proof=site.exclude>0
                        ?Wayfinding.archaeologyOtherEntrance(level,source,target,site.exclude)
                        :Optional.of(Wayfinding.resolve(level,source,target));
                var map=proof.flatMap(r->VillageWayfinding.issueObserved(level,target,r));
                if(map.isPresent())return map.get();
            }
        }
        String useful=site.alternateUseful!=null && context.getRandom().nextBoolean()
            ? site.alternateUseful : site.useful;
        var practical=item(useful,common);
        return new ItemStack(group==3 ? item("riftstrata:"+site.rare,practical) : practical);
    }

    private static Item item(String key,Item fallback) {
        return BuiltInRegistries.ITEM.getOptional(new ResourceLocation(key)).filter(i -> i!=Items.AIR).orElse(fallback);
    }

    public static final class Codec implements Serializer<ArchaeologyLoot> {
        @Override public void serialize(JsonObject json,ArchaeologyLoot value,JsonSerializationContext ctx) {
            json.addProperty("site",value.site.name());
        }
        @Override public ArchaeologyLoot deserialize(JsonObject json,JsonDeserializationContext ctx) {
            return new ArchaeologyLoot(Site.valueOf(GsonHelper.getAsString(json,"site")));
        }
    }
}
