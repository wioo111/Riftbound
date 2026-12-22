package dev.riftstrata.world.longnight;
import dev.riftstrata.Riftstrata;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
@Mod.EventBusSubscriber(modid=Riftstrata.ID,value=Dist.CLIENT)
public final class RoosterTooltip {
    @SubscribeEvent public static void hint(ItemTooltipEvent e){
        if(e.getItemStack().is(RoosterReturn.HEAD.get()))
            e.getToolTip().add(Component.translatable("riftstrata.rooster.hint").withStyle(ChatFormatting.GRAY));
    }
}
