package dev.riftbound;

import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid="riftbound")
public final class RitualProbe {
    static final BlockPos FLOOR=new BlockPos(8,119,8);
    static void biome(ServerLevel w,String id) {
        w.getServer().getCommands().performPrefixedCommand(w.getServer().createCommandSourceStack(),
            "fillbiome 0 108 0 15 132 15 "+id);
    }
    static void check(ServerLevel w,Item item,boolean block,boolean pass) {
        var p=FakePlayerFactory.getMinecraft(w);
        p.moveTo(8.5,120,8.5,0,0);
        p.setOnGround(true);
        p.getAbilities().instabuild=false;
        var hand=InteractionHand.MAIN_HAND;
        var stack=new ItemStack(item,2);
        p.setItemInHand(hand,stack);
        var pos=FLOOR.east(3);
        var result=block ? item.useOn(new UseOnContext(p,hand,
            new BlockHitResult(Vec3.atCenterOf(pos),Direction.UP,pos,false))) : item.use(w,p,hand).getResult();
        System.out.println("RITUAL "+item+" expected="+pass+" result="+result+" remaining="+stack.getCount());
        if(result.consumesAction()!=pass || stack.getCount()!=(pass?1:2)) throw new AssertionError(item);
    }
    @SubscribeEvent public static void run(ServerStartedEvent event) {
        var server=event.getServer();
        if (!server.getWorldData().getLevelName().equals("ritual-lab")) return;
        try {
            var w=server.overworld();
            w.getChunk(0,0);
            w.setDayTime(15000);
            w.setBlockAndUpdate(FLOOR,Blocks.STONE.defaultBlockState());
            var rock=FLOOR.east(3);
            w.setBlockAndUpdate(rock,Blocks.STONE.defaultBlockState());
            biome(w,"minecraft:plains");
            check(w,Riftbound.SIGIL.get(),true,false);
            check(w,Riftbound.FOOD.get(),false,false);
            check(w,DestroyerContent.WORM.get(),false,false);
            biome(w,"minecraft:snowy_plains");
            check(w,Riftbound.SIGIL.get(),true,false);
            w.setBlockAndUpdate(rock.below(),Blocks.ICE.defaultBlockState());
            check(w,Riftbound.SIGIL.get(),true,true);
            check(w,Riftbound.SIGIL.get(),true,false);
            biome(w,"riftbound:corruption");
            check(w,Riftbound.FOOD.get(),false,true);
            check(w,Riftbound.FOOD.get(),false,false);
            w.setBlockAndUpdate(FLOOR,Blocks.REDSTONE_LAMP.defaultBlockState());
            check(w,DestroyerContent.WORM.get(),false,false);
            w.setBlockAndUpdate(FLOOR.below(),Blocks.REDSTONE_BLOCK.defaultBlockState());
            check(w,DestroyerContent.WORM.get(),false,true);
            check(w,DestroyerContent.WORM.get(),false,false);
            System.out.println("RITUAL PASS");
        } catch(Throwable t) { t.printStackTrace(); }
        finally { server.halt(false); }
    }
}
