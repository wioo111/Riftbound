package dev.riftstrata.crafts.smithing;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.GrindstoneScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid="riftstrata",value=Dist.CLIENT)
public final class SmithClient {
    private SmithClient(){}
    @SubscribeEvent public static void grindstone(ScreenEvent.Init.Post event){
        if(event.getScreen() instanceof GrindstoneScreen screen)SmithWorkstations.extendGrindstone(screen.getMenu());
    }
    @SubscribeEvent public static void detail(ItemTooltipEvent event){
        var mark=CraftSmithing.mark(event.getItemStack());
        if(!Screen.hasShiftDown())return;
        if(mark!=null){
            event.getToolTip().add(Component.translatable(mark.languageKey()+".detail").withStyle(ChatFormatting.GRAY));
            event.getToolTip().add(Component.translatable("riftstrata.crafts.smithing.remove",
                    Component.translatable(mark.languageKey()+".solvent")).withStyle(ChatFormatting.GRAY));
        }else for(var m:CraftSmithing.catalyst(event.getItemStack()))
            event.getToolTip().add(Component.translatable("riftstrata.crafts.smithing.formula",
                    Component.translatable(m.languageKey()+".recipe")).withStyle(ChatFormatting.GRAY));
    }
    @SubscribeEvent public static void airSteering(TickEvent.PlayerTickEvent event){
        if(event.phase!=TickEvent.Phase.START || event.player!=Minecraft.getInstance().player)return;
        var p=event.player;
        if(p.onGround()||p.isInWaterOrBubble()||p.isPassenger()||p.isFallFlying()||p.isSpectator()
                ||p.getAbilities().flying||p.onClimbable()
                ||CraftSmithing.mark(p.getItemBySlot(EquipmentSlot.FEET))!=CraftSmithing.Mark.WIND_BOOTS)return;
        if(p.xxa*p.xxa+p.zza*p.zza<.01f)return;
        Vec3 before=p.getDeltaMovement();
        Vec3 flat=before.multiply(1,0,1);
        if(flat.horizontalDistanceSqr()<.0016)return;
        Vec3 axis=flat.normalize();
        Vec3 wanted=Vec3.directionFromRotation(0,p.getYRot()).scale(p.zza)
                .add(Vec3.directionFromRotation(0,p.getYRot()-90).scale(p.xxa));
        if(wanted.lengthSqr()>1)wanted=wanted.normalize(); // vanilla diagonal normalization
        Vec3 turn=wanted.subtract(axis.scale(wanted.dot(axis)));
        double vanillaAirImpulse=p.isSprinting()?.026:.020;
        p.setDeltaMovement(before.add(turn.scale(vanillaAirImpulse*.15)));
    }
}
