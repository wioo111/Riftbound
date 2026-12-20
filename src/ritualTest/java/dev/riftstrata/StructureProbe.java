package dev.riftstrata;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Only for the dedicated seed-12001 lab. Visit recorded structure starts in a newly generated world. */
@Mod.EventBusSubscriber(modid="riftstrata")
public final class StructureProbe {
    private static void verify(ServerLevel w,int cx,int cz,String site,Block focus,String id) {
        var type=w.registryAccess().registryOrThrow(Registries.STRUCTURE).get(new ResourceLocation("riftstrata",site));
        var start=w.getChunk(cx,cz).getStartForStructure(type);
        if(start==null || !start.isValid()) throw new AssertionError(site+" start");
        BlockPos target=null;
        outer: for(var piece:start.getPieces()) {
            var b=piece.getBoundingBox();
            for(var pos:BlockPos.betweenClosed(b.minX(),b.minY(),b.minZ(),b.maxX(),b.maxY(),b.maxZ())) {
                if(w.getBlockState(pos).is(focus)) {target=pos.immutable(); break outer;}
            }
        }
        if(target==null) throw new AssertionError(site+" focus");
        var p=FakePlayerFactory.getMinecraft(w);
        var stack=new ItemStack(RitualProbe.item(id),2);
        p.setItemInHand(InteractionHand.MAIN_HAND,stack);
        p.setShiftKeyDown(true);
        var control=new BlockPos(0,224,0);
        w.setBlockAndUpdate(control,focus.defaultBlockState());
        for(var pos:new BlockPos[]{control,target}) {
            p.moveTo(pos.getX()+.5,pos.getY()+1,pos.getZ()+.5,0,0);
            var context=new UseOnContext(p,InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos),Direction.UP,pos,false));
            var result=stack.getItem().onItemUseFirst(stack,context);
            boolean charged=stack.hasTag() && stack.getTag().getBoolean("RiftstrataAttuned");
            System.out.println("STRUCTURE "+site+" "+id+" "+pos+" charged="+charged+" count="+stack.getCount());
            if(charged!=pos.equals(target) || charged!=result.consumesAction() || stack.getCount()!=2)
                throw new AssertionError(site+" activation");
        }
        var saved=ItemStack.of(stack.save(new net.minecraft.nbt.CompoundTag()));
        if(!saved.getOrCreateTag().getBoolean("RiftstrataAttuned")) throw new AssertionError("lost attunement");
        p.setShiftKeyDown(false);
    }
    @SubscribeEvent public static void start(ServerStartedEvent event) {
        var server=event.getServer();
        if(!server.getWorldData().getLevelName().startsWith("structure-lab-")) return;
        try {
            var w=server.overworld();
            if(w.getSeed()!=12001) throw new AssertionError("seed");
            verify(w,-14,17,"corruption_rift",Blocks.CRYING_OBSIDIAN,"worm_food");
            verify(w,-32,3,"crimson_nest",Blocks.REDSTONE_BLOCK,"bloody_spine");
            verify(w,0,191,"ancient_waystation",Blocks.REDSTONE_LAMP,"mechanical_worm");
            verify(w,22,-34,"abyss_trench",Blocks.SEA_LANTERN,"abyssal_conch");
            System.out.println("STRUCTURE PASS");
        } catch(Throwable problem) {problem.printStackTrace();}
        finally {server.halt(false);}
    }
}
