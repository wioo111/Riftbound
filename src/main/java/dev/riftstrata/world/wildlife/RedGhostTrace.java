package dev.riftstrata.world.wildlife;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Thin faded fabric rendered at the actual leaf attachment; no entity/block placed in the save. */
public final class RedGhostTrace {
    private RedGhostTrace(){}
    public static void render(RedCladGhost ghost, PoseStack pose, MultiBufferSource buffers, float partial) {
        if (ghost.isDeadOrDying() || ghost.clothTrace().isEmpty()) return;
        BlockPos p=ghost.clothTrace().get();
        if (!ghost.level().hasChunkAt(p)
                || !ghost.level().getBlockState(p).is(net.minecraft.tags.BlockTags.LEAVES)
                || !ghost.level().getBlockState(p.below()).isAir()) return;
        Vec3 o=ghost.getPosition(partial);
        pose.pushPose();
        pose.translate(p.getX()+.43-o.x,p.getY()-.43-o.y,p.getZ()+.48-o.z);
        pose.scale(.16F,.43F,.035F);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(Blocks.RED_TERRACOTTA.defaultBlockState(),
                pose,buffers,LevelRenderer.getLightColor(ghost.level(),p.below()),OverlayTexture.NO_OVERLAY);
        pose.popPose();
        pose.pushPose();
        pose.translate(p.getX()+.45-o.x,p.getY()-.55-o.y,p.getZ()+.48-o.z);
        pose.scale(.075F,.13F,.035F);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(Blocks.RED_WOOL.defaultBlockState(),
                pose,buffers,LevelRenderer.getLightColor(ghost.level(),p.below()),OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }
}
