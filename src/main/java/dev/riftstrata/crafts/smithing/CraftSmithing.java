package dev.riftstrata.crafts.smithing;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** An ordinary equipment stack carries one short recipe ID. Vanilla owns its identity and damage. */
public final class CraftSmithing {
    private static final String MARK = "RiftstrataSmithing";
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
        DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS, "riftstrata");
    public static final RegistryObject<RecipeSerializer<ImbueRecipe>> IMBUE =
        SERIALIZERS.register("crafts_imbue", ImbueRecipe.Serializer::new);
    private CraftSmithing() {}

    public enum Mark {
        RIME_COAT(76,Items.DIAMOND_CHESTPLATE,Items.NETHERITE_CHESTPLATE,"minecraft:blue_ice"),
        GLACIER_PICK(77,Items.DIAMOND_PICKAXE,Items.NETHERITE_PICKAXE,"minecraft:blue_ice"),
        GAZE_BOW(78,Items.BOW,null,"minecraft:amethyst_shard"),
        WIND_BOOTS(79,Items.DIAMOND_BOOTS,Items.NETHERITE_BOOTS,"minecraft:amethyst_shard"),
        DEER_HELM(80,Items.DIAMOND_HELMET,Items.NETHERITE_HELMET,"minecraft:amethyst_shard"),
        SHADE_PANTS(81,Items.DIAMOND_LEGGINGS,Items.NETHERITE_LEGGINGS,"riftstrata:holy_salt_bottle"),
        CORROSION_BLADE(82,Items.DIAMOND_SWORD,Items.NETHERITE_SWORD,"riftstrata:holy_salt_bottle"),
        MIRAGE_SHIELD(83,Items.SHIELD,null,"minecraft:amethyst_shard"),
        PRISM_CROSSBOW(84,Items.CROSSBOW,null,"minecraft:amethyst_shard"),
        ABYSS_TRIDENT(85,Items.TRIDENT,null,"minecraft:prismarine_crystals"),
        DIVING_COAT(86,Items.DIAMOND_CHESTPLATE,Items.NETHERITE_CHESTPLATE,"minecraft:prismarine_crystals"),
        LUMINITE_SWORD(87,Items.NETHERITE_SWORD,null,"minecraft:amethyst_shard");
        private static final Mark[] VALUES=values();
        final int number;
        final Item original, vanillaUpgrade;
        final String solvent;
        Mark(int number,Item original,Item vanillaUpgrade,String solvent) {
            this.number=number;this.original=original;this.vanillaUpgrade=vanillaUpgrade;this.solvent=solvent;
        }
        public String languageKey(){return "riftstrata.crafts.smithing."+number;}
        boolean valid(ItemStack item){return item.is(original) || (vanillaUpgrade!=null&&item.is(vanillaUpgrade));}
        static Mark byNumber(int number){return number>=76&&number<=87?VALUES[number-76]:null;}
        boolean requires(ItemStack solventStack) {return CraftSmithing.id(solventStack,solvent);}
    }

    public static void register(IEventBus bus) {
        SERIALIZERS.register(bus);
        MinecraftForge.EVENT_BUS.register(CraftSmithing.class);
        MinecraftForge.EVENT_BUS.register(SmithWorkstations.class);
        MinecraftForge.EVENT_BUS.register(SmithEffects.class);
    }
    static boolean id(ItemStack stack,String name){
        return !stack.isEmpty() && new ResourceLocation(name).equals(ForgeRegistries.ITEMS.getKey(stack.getItem()));
    }
    public static Mark mark(ItemStack stack) {
        if(stack.isEmpty()||!stack.hasTag())return null;
        var mark=Mark.byNumber(stack.getTag().getInt(MARK));
        return mark!=null&&mark.valid(stack)?mark:null;
    }
    static boolean unmarked(ItemStack stack){return !stack.hasTag()||!stack.getTag().contains(MARK);}
    static ItemStack apply(ItemStack source,Mark mark) {
        if(!source.is(mark.original)||!unmarked(source))return ItemStack.EMPTY;
        var result=source.copyWithCount(1);
        result.getOrCreateTag().putInt(MARK,mark.number);
        return result;
    }
    static ItemStack strip(ItemStack source) {
        var copy=source.copyWithCount(1);
        copy.removeTagKey(MARK);
        return copy;
    }
    static Mark[] catalyst(ItemStack stack) {
        var key=ForgeRegistries.ITEMS.getKey(stack.getItem());
        if(key==null||!"riftstrata".equals(key.getNamespace()))return new Mark[0];
        return switch(key.getPath()){
            case "glacier_heart" -> new Mark[]{Mark.RIME_COAT,Mark.GLACIER_PICK};
            case "night_iris" -> new Mark[]{Mark.GAZE_BOW};
            case "rift_fin" -> new Mark[]{Mark.WIND_BOOTS};
            case "deerclops_eyeball" -> new Mark[]{Mark.DEER_HELM};
            case "shadow_scale" -> new Mark[]{Mark.SHADE_PANTS,Mark.CORROSION_BLADE};
            case "neural_tissue" -> new Mark[]{Mark.MIRAGE_SHIELD};
            case "destroyer_prism" -> new Mark[]{Mark.PRISM_CROSSBOW};
            case "eidolon_scale" -> new Mark[]{Mark.ABYSS_TRIDENT,Mark.DIVING_COAT};
            case "luminite_shard" -> new Mark[]{Mark.LUMINITE_SWORD};
            default -> new Mark[0];
        };
    }
    @SubscribeEvent public static void tooltip(ItemTooltipEvent event) {
        var mark=mark(event.getItemStack());
        if(mark==null){
            if(catalyst(event.getItemStack()).length>0)
                event.getToolTip().add(Component.translatable("riftstrata.crafts.smithing.catalyst").withStyle(ChatFormatting.DARK_AQUA));
            return;
        }
        event.getToolTip().add(Component.translatable(mark.languageKey()).withStyle(ChatFormatting.DARK_AQUA));
    }
}
