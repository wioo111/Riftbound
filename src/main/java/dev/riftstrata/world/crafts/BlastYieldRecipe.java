package dev.riftstrata.world.crafts;

import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import dev.riftstrata.Riftstrata;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.BlastingRecipe;
import net.minecraft.world.item.crafting.CookingBookCategory;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraftforge.common.crafting.CraftingHelper;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

/** Vanilla BlastingRecipe behavior and BLASTING type, with stack quantity in JSON. */
final class BlastYieldRecipe extends BlastingRecipe {
    private static final DeferredRegister<RecipeSerializer<?>> REGISTER =
            DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS,Riftstrata.ID);
    private static final RecipeSerializer<BlastYieldRecipe> SERIALIZER=new Serializer();
    static { REGISTER.register("blast_stack",()->SERIALIZER); }
    private BlastYieldRecipe(ResourceLocation id,String group,Ingredient input,ItemStack output,float xp,int ticks){
        super(id,group,CookingBookCategory.MISC,input,output,xp,ticks);
    }
    static void register(IEventBus bus){REGISTER.register(bus);}
    @Override public RecipeSerializer<?> getSerializer(){return SERIALIZER;}

    private static final class Serializer implements RecipeSerializer<BlastYieldRecipe>{
        @Override public BlastYieldRecipe fromJson(ResourceLocation id,JsonObject obj){
            var result=CraftingHelper.getItemStack(GsonHelper.getAsJsonObject(obj,"result"),false);
            if(result.isEmpty()||result.getCount()>result.getMaxStackSize())throw new JsonSyntaxException("Invalid blasting stack");
            var ingredient=Ingredient.fromJson(obj.get("ingredient"));
            int ticks=GsonHelper.getAsInt(obj,"cookingtime",100);
            float xp=GsonHelper.getAsFloat(obj,"experience",0);
            if(ticks<1||!Float.isFinite(xp)||xp<0)throw new JsonSyntaxException("Invalid blasting duration or experience");
            return new BlastYieldRecipe(id,GsonHelper.getAsString(obj,"group",""),ingredient,result,xp,ticks);
        }
        @Override public BlastYieldRecipe fromNetwork(ResourceLocation id,FriendlyByteBuf b){
            return new BlastYieldRecipe(id,b.readUtf(),Ingredient.fromNetwork(b),b.readItem(),b.readFloat(),b.readVarInt());
        }
        @Override public void toNetwork(FriendlyByteBuf b,BlastYieldRecipe recipe){
            b.writeUtf(recipe.getGroup());
            recipe.getIngredients().get(0).toNetwork(b);
            b.writeItem(recipe.getResultItem(RegistryAccess.EMPTY));
            b.writeFloat(recipe.getExperience());
            b.writeVarInt(recipe.getCookingTime());
        }
    }
}
