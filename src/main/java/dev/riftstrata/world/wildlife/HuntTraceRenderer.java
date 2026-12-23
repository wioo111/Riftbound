package dev.riftstrata.world.wildlife;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;

/** Scoped, non-collectible trace geometry. Actual synchronized server contact points,
 * no block placement, persistent save data, particles dependency or world loading. */
final class HuntTraceRenderer {
    static void render(WildMonster mob,PoseStack pose,MultiBufferSource buffers,float partial){
        if(mob.isDeadOrDying())return;
        if(mob instanceof LongNightBeast.Wendigo hunter){
            hunter.treeTrace().ifPresent(p->bark(hunter,p,pose,buffers,partial));
            hunter.boneTrace().ifPresent(p->ground(hunter,p,pose,buffers,partial,true));
        }
        if(mob instanceof LongNightBeast.Werewolf wolf)
            wolf.scuffTrace().ifPresent(p->ground(wolf,p,pose,buffers,partial,false));
    }
    static boolean visible(WildMonster mob,net.minecraft.client.renderer.culling.Frustum frustum){
        if(mob instanceof LongNightBeast.Wendigo hunter)
            return hunter.treeTrace().filter(p->mob.level().hasChunkAt(p)).map(p->frustum.isVisible(new AABB(p).inflate(.6))).orElse(false)
                || hunter.boneTrace().filter(p->mob.level().hasChunkAt(p)).map(p->frustum.isVisible(new AABB(p).inflate(.6))).orElse(false);
        if(mob instanceof LongNightBeast.Werewolf wolf)
            return wolf.scuffTrace().filter(p->mob.level().hasChunkAt(p)).map(p->frustum.isVisible(new AABB(p).inflate(.6))).orElse(false);
        return false;
    }
    private static void ground(WildMonster mob,BlockPos floor,PoseStack pose,MultiBufferSource buffers,float partial,boolean bones){
        var level=mob.level();
        if(!level.hasChunkAt(floor)||!level.getBlockState(floor).isFaceSturdy(level,floor,Direction.UP)
                || !level.getBlockState(floor.above()).isAir())return;
        Vec3 base=mob.getPosition(partial);
        double x=floor.getX()-base.x,y=floor.getY()+1.015-base.y,z=floor.getZ()-base.z;
        int light=LevelRenderer.getLightColor(level,floor.above());
        if(bones){
            piece(pose,buffers,Blocks.BONE_BLOCK.defaultBlockState(),x+.22,y,z+.58,.18,.045,.055,light);
            piece(pose,buffers,Blocks.BONE_BLOCK.defaultBlockState(),x+.59,y,z+.35,.055,.045,.23,light);
            piece(pose,buffers,Blocks.BONE_BLOCK.defaultBlockState(),x+.49,y,z+.74,.08,.035,.10,light);
        }else{
            for(int i=0;i<3;i++)piece(pose,buffers,Blocks.GRAY_TERRACOTTA.defaultBlockState(),x+.18+i*.13,y,z+.26,.037,.015,.34-i*.027,light);
            piece(pose,buffers,Blocks.GRAY_WOOL.defaultBlockState(),x+.67,y+.008,z+.65,.10,.04,.08,light);
        }
    }
    private static void bark(WildMonster mob,BlockPos trunk,PoseStack pose,MultiBufferSource buffers,float partial){
        var level=mob.level();
        if(!level.hasChunkAt(trunk)||!level.getBlockState(trunk).is(net.minecraft.tags.BlockTags.LOGS))return;
        Vec3 base=mob.getPosition(partial);
        for(Direction face:Direction.Plane.HORIZONTAL){
            BlockPos adjacent=trunk.relative(face);
            if(!level.hasChunkAt(adjacent)||!level.getBlockState(adjacent).isAir())continue;
            double x=trunk.getX()-base.x,y=trunk.getY()-base.y,z=trunk.getZ()-base.z;
            int light=LevelRenderer.getLightColor(level,adjacent);
            for(int i=0;i<3;i++){
                double spacing=.26+i*.17;
                boolean alongX=face.getAxis()==Direction.Axis.X;
                double px=x+(alongX?(face==Direction.EAST?1.004:-.021):spacing);
                double pz=z+(alongX?spacing:(face==Direction.SOUTH?1.004:-.021));
                piece(pose,buffers,Blocks.STRIPPED_OAK_LOG.defaultBlockState(),px,y+.23+i*.07,pz,alongX?.014:.055,.36,alongX?.055:.014,light);
            }
            break;
        }
    }
    private static void piece(PoseStack pose,MultiBufferSource buffers,BlockState state,double x,double y,double z,double width,double height,double depth,int light){
        pose.pushPose();pose.translate(x,y,z);pose.scale((float)width,(float)height,(float)depth);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(state,pose,buffers,light,OverlayTexture.NO_OVERLAY);pose.popPose();
    }
}
