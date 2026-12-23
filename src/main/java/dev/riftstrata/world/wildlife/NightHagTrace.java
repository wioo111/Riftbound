package dev.riftstrata.world.wildlife;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.block.Blocks;
public final class NightHagTrace {
    private NightHagTrace(){}
    public static void render(LongNightBeast.Hag mob,PoseStack pose,MultiBufferSource buffers,float partial){
        if(mob.isDeadOrDying()||mob.immersionBasket().isEmpty())return;
        var p=mob.immersionBasket().get();
        if(!mob.level().hasChunkAt(p))return;
        var o=mob.getPosition(partial);
        pose.pushPose();
        pose.translate(p.getX()+.27-o.x,p.getY()-o.y,p.getZ()+.27-o.z);
        pose.scale(.46f,.36f,.46f);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(Blocks.COMPOSTER.defaultBlockState(),
                pose,buffers,LevelRenderer.getLightColor(mob.level(),p),OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }
}
