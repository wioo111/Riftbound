package dev.riftstrata.crafts.smithing;

import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SmithingRecipe;
import net.minecraft.world.level.Level;

public record ImbueRecipe(ResourceLocation getId,Ingredient template,Ingredient base,Ingredient addition,
                          CraftSmithing.Mark mark) implements SmithingRecipe {
    @Override public RecipeSerializer<?> getSerializer(){return CraftSmithing.IMBUE.get();}
    @Override public boolean isTemplateIngredient(ItemStack stack){return template.test(stack);}
    @Override public boolean isBaseIngredient(ItemStack stack){return stack.is(mark.original)&&base.test(stack);}
    @Override public boolean isAdditionIngredient(ItemStack stack){return addition.test(stack);}
    @Override public boolean matches(Container slots,Level world){
        return slots.getContainerSize()>=3 && isTemplateIngredient(slots.getItem(0))
                && isBaseIngredient(slots.getItem(1))&&CraftSmithing.unmarked(slots.getItem(1))
                &&isAdditionIngredient(slots.getItem(2));
    }
    @Override public ItemStack assemble(Container slots,RegistryAccess access){
        if(slots.getContainerSize()<3 || !isTemplateIngredient(slots.getItem(0))
                || !isBaseIngredient(slots.getItem(1)) || !isAdditionIngredient(slots.getItem(2)))return ItemStack.EMPTY;
        return CraftSmithing.apply(slots.getItem(1),mark);
    }
    @Override public ItemStack getResultItem(RegistryAccess access){return CraftSmithing.apply(new ItemStack(mark.original),mark);}
    @Override public boolean isIncomplete(){return template.isEmpty()||base.isEmpty()||addition.isEmpty();}
    static final class Serializer implements RecipeSerializer<ImbueRecipe> {
        private static CraftSmithing.Mark number(int value){
            var found=CraftSmithing.Mark.byNumber(value);
            if(found==null)throw new JsonSyntaxException("Unknown Riftstrata smithing recipe: "+value);
            return found;
        }
        @Override public ImbueRecipe fromJson(ResourceLocation id,JsonObject json){
            return new ImbueRecipe(id,Ingredient.fromJson(GsonHelper.getAsJsonObject(json,"template")),
                    Ingredient.fromJson(GsonHelper.getAsJsonObject(json,"base")),
                    Ingredient.fromJson(GsonHelper.getAsJsonObject(json,"addition")),number(GsonHelper.getAsInt(json,"number")));
        }
        @Override public ImbueRecipe fromNetwork(ResourceLocation id,FriendlyByteBuf buf){
            return new ImbueRecipe(id,Ingredient.fromNetwork(buf),Ingredient.fromNetwork(buf),Ingredient.fromNetwork(buf),number(buf.readVarInt()));
        }
        @Override public void toNetwork(FriendlyByteBuf buf,ImbueRecipe data){
            data.template.toNetwork(buf);data.base.toNetwork(buf);data.addition.toNetwork(buf);buf.writeVarInt(data.mark.number);
        }
    }
}
