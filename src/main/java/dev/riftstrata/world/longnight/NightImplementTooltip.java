package dev.riftstrata.world.longnight;
import dev.riftstrata.Riftstrata;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Items;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
@Mod.EventBusSubscriber(modid=Riftstrata.ID,value=Dist.CLIENT)
public final class NightImplementTooltip {
    @SubscribeEvent public static void hint(ItemTooltipEvent e){
        var s=e.getItemStack();
        String k=s.is(NightImplements.COPPER.get())?"coin":s.is(NightImplements.KEY.get())?"key":
            s.is(NightImplements.FLUTE.get())?"flute":s.is(Items.SOUL_LANTERN)?"lantern":
            s.is(Items.CLOCK)?"clock":s.is(ItemTags.CANDLES)?"candle":s.is(Items.SPYGLASS)?"spyglass":null;
        if(k!=null)e.getToolTip().add(Component.translatable("riftstrata.nighttool.hint."+k).withStyle(ChatFormatting.GRAY));
    }
}
