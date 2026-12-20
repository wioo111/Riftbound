package dev.riftstrata;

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

@Mod.EventBusSubscriber(modid="riftstrata")
public final class RitualProbe {
    static final BlockPos FLOOR=new BlockPos(8,119,8);
    static int y=120;
    static float pitch;
    static Item item(String id) {
        return net.minecraft.core.registries.BuiltInRegistries.ITEM.get(new net.minecraft.resources.ResourceLocation("riftstrata",id));
    }
    static void biome(ServerLevel w,String id) {
        w.getServer().getCommands().performPrefixedCommand(w.getServer().createCommandSourceStack(),
            "fillbiome 0 12 0 15 132 15 "+id);
    }
    static void check(ServerLevel w,Item item,boolean block,boolean pass) {
        var p=new net.minecraftforge.common.util.FakePlayer(w,FakePlayerFactory.getMinecraft(w).getGameProfile()) {
            @Override public void displayClientMessage(net.minecraft.network.chat.Component message,boolean bar) {
                System.out.println("Hint: "+message.getString());
            }
        };
        p.moveTo(8.5,y,8.5,0,pitch);
        if (y==30) { p.baseTick(); p.baseTick(); }
        p.setOnGround(true);
        p.getAbilities().instabuild=false;
        var hand=InteractionHand.MAIN_HAND;
        var stack=new ItemStack(item,2);
        boolean attuned=item instanceof dev.riftstrata.world.ResonantItem;
        if (attuned) stack.getOrCreateTag().putBoolean("RiftstrataAttuned",true);
        p.setItemInHand(hand,stack);
        var pos=FLOOR.east(3);
        System.out.println("Context "+w.getBiome(p.blockPosition()).unwrapKey()+" sky="+w.canSeeSky(p.blockPosition())+" wet="+p.isUnderWater());
        var result=block ? item.useOn(new UseOnContext(p,hand,
            new BlockHitResult(Vec3.atCenterOf(pos),Direction.UP,pos,false))) : item.use(w,p,hand).getResult();
        System.out.println("RITUAL "+item+" expected="+pass+" result="+result+" remaining="+stack.getCount());
        if (attuned) {
            var effect=item==Riftstrata.FOOD.get()?net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE:
                item==DestroyerContent.WORM.get()?net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED:
                item==item("bloody_spine")?net.minecraft.world.effect.MobEffects.REGENERATION:
                net.minecraft.world.effect.MobEffects.WATER_BREATHING;
            int seconds=item==DestroyerContent.WORM.get()?40:item==item("abyssal_conch")?90:20;
            int duration=p.hasEffect(effect)?p.getEffect(effect).getDuration():0;
            if(duration!=(pass?seconds*20:0) || !stack.getOrCreateTag().getBoolean("RiftstrataAttuned"))
                throw new AssertionError(item+" effect duration "+duration);
            System.out.println("ATTUNED "+item+" duration="+duration);
        }
        if(result.consumesAction()!=pass || stack.getCount()!=(pass?1:2)) throw new AssertionError(item);
    }
    static void dive(ServerLevel world,boolean blocked) {
        var ray=Riftstrata.RAY.get().create(world);
        ray.moveTo(8.5,132,8.5,0,0);
        if(!world.addFreshEntity(ray)) throw new AssertionError("Ray placement");
        var barrier=new BlockPos(8,130,9);
        if(blocked) world.setBlockAndUpdate(barrier,Blocks.STONE.defaultBlockState());
        ray.beginArrival();
        double bottom=132;
        for(int i=0;i<36;i++) {
            var old=ray.position();
            ray.customServerAiStep();
            if(!world.noCollision(ray,ray.getBoundingBox().deflate(.001)) ||
                old.distanceToSqr(ray.position())>.36 || i<11 && ray.getY()!=132)
                throw new AssertionError("Breach collision or timing at "+i);
            bottom=Math.min(bottom,ray.getY());
        }
        if(blocked ? bottom<131 : Math.abs(bottom-128.85)>.01 || Math.abs(ray.getY()-129.73)>.01)
            throw new AssertionError("Breach bottom "+bottom+" final "+ray.position());
        System.out.println("DIVE PASS blocked="+blocked+" bottom="+bottom+" final="+ray.position());
        ray.discard();
        if(blocked) world.setBlockAndUpdate(barrier,Blocks.AIR.defaultBlockState());
    }

    static void responses(ServerLevel w) {
        var p=new net.minecraftforge.common.util.FakePlayer(w,FakePlayerFactory.getMinecraft(w).getGameProfile());
        var target=net.minecraft.world.entity.EntityType.ZOMBIE.create(w);
        p.moveTo(8.5,120,8.5,0,0);
        target.moveTo(8.5,120,15.5,0,0);
        for(var response:Arrival.Response.values()) {
            if(response.matches(p,target)!=(response==Arrival.Response.FACE))
                throw new AssertionError("Unexpected initial response "+response);
        }
        p.setYRot(180);
        if(!Arrival.Response.AWAY.matches(p,target) || Arrival.Response.FACE.matches(p,target))
            throw new AssertionError("Turn");
        p.setYRot(0);
        BlockPos wall=new BlockPos(8,121,11);
        w.setBlockAndUpdate(wall,Blocks.STONE.defaultBlockState());
        if(Arrival.Response.FACE.matches(p,target)) throw new AssertionError("Through wall");
        w.setBlockAndUpdate(wall,Blocks.AIR.defaultBlockState());
        p.setXRot(-45);
        if(!Arrival.Response.UP.matches(p,target)) throw new AssertionError("Pitch");
        p.setShiftKeyDown(true);
        if(!Arrival.Response.BRACE.matches(p,target)) throw new AssertionError("Sneak");
        p.setShiftKeyDown(false);
        p.setSprinting(true);
        if(!Arrival.Response.RUN.matches(p,target)) throw new AssertionError("Sprint");
        var water=p.blockPosition().above();
        w.setBlockAndUpdate(water,Blocks.WATER.defaultBlockState());
        p.baseTick();
        p.baseTick();
        if(!Arrival.Response.DIVE.matches(p,target)) throw new AssertionError("Dive");
        w.setBlockAndUpdate(water,Blocks.AIR.defaultBlockState());
        System.out.println("RESPONSES PASS six initial states, turn, occlusion, pitch, sneak, sprint, dive");
    }

    static void wild(ServerLevel w) {
        var p=FakePlayerFactory.getMinecraft(w);
        p.moveTo(8.5,120,8.5,0,0);
        p.setOnGround(true);
        var ray=new WildEncounters.Ray();
        var eye=new WildEncounters.Eye();
        var slime=new WildEncounters.Slime();
        w.setDayTime(12000);
        if(!ray.canStart(w,p,false) || eye.canStart(w,p,false)) throw new AssertionError("dusk");
        var rules=w.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING);
        rules.set(false,w.getServer());
        if(ray.canStart(w,p,false)) throw new AssertionError("doMobSpawning");
        rules.set(true,w.getServer());
        w.setDayTime(15000);
        biome(w,"minecraft:swamp");
        if(ray.canStart(w,p,false) || eye.canStart(w,p,false) || !slime.canStart(w,p,false))
            throw new AssertionError("full moon or early growth");
        w.setDayTime(39000);
        if(slime.canStart(w,p,false)) throw new AssertionError("other moon");
        w.setDayTime(15000);
        var cap=net.minecraftforge.common.capabilities.CapabilityManager.get(
            new net.minecraftforge.common.capabilities.CapabilityToken<dev.riftstrata.progression.PlayerProgression>() {});
        var progress=p.getCapability(cap).orElseThrow(AssertionError::new);
        var tag=progress.serializeNBT();
        tag.putInt("lifeCrystals",5);
        progress.deserializeNBT(tag);
        if(!eye.canStart(w,p,false)) throw new AssertionError("eye growth threshold");
        w.getServer().getCommands().performPrefixedCommand(w.getServer().createCommandSourceStack(),
            "fillbiome 16 112 0 39 132 15 minecraft:swamp");
        var ground=FLOOR.east(22).above();
        for (var event:new WildEncounters.Wild[]{ray,eye,slime}) {
            var site=event.site(w,ground);
            if(event.spawn(w,p,site)==null) throw new AssertionError(event.warning+" site");
            p.moveTo(72.5,120,8.5,0,0);
            if(event.spawn(w,p,site)!=null) throw new AssertionError("escape");
            p.moveTo(8.5,120,8.5,0,0);
        }
        System.out.println("WILD PASS dusk, full moon, growth threshold, doMobSpawning, 3 sites and escape");
    }
    @SubscribeEvent public static void run(ServerStartedEvent event) {
        var server=event.getServer();
        if (!server.getWorldData().getLevelName().startsWith("ritual-lab-")) return;
        try {
            var w=server.overworld();
            w.getChunk(0,0);
            responses(w);
            dive(w,false);
            dive(w,true);
            w.setDayTime(15000);
            w.setBlockAndUpdate(FLOOR,Blocks.STONE.defaultBlockState());
            var rock=FLOOR.east(3);
            w.setBlockAndUpdate(rock,Blocks.STONE.defaultBlockState());
            biome(w,"minecraft:plains");
            check(w,Riftstrata.SIGIL.get(),true,false);
            check(w,Riftstrata.FOOD.get(),false,false);
            check(w,DestroyerContent.WORM.get(),false,false);
            biome(w,"minecraft:snowy_plains");
            check(w,Riftstrata.SIGIL.get(),true,false);
            w.setBlockAndUpdate(rock.below(),Blocks.ICE.defaultBlockState());
            check(w,Riftstrata.SIGIL.get(),true,true);
            check(w,Riftstrata.SIGIL.get(),true,false);
            biome(w,"riftstrata:corruption");
            check(w,Riftstrata.FOOD.get(),false,true);
            check(w,Riftstrata.FOOD.get(),false,false);
            w.setBlockAndUpdate(FLOOR,Blocks.REDSTONE_LAMP.defaultBlockState());
            check(w,DestroyerContent.WORM.get(),false,false);
            w.setBlockAndUpdate(FLOOR.below(),Blocks.REDSTONE_BLOCK.defaultBlockState());
            check(w,DestroyerContent.WORM.get(),false,true);
            check(w,DestroyerContent.WORM.get(),false,false);
            for (int x=-1;x<=2;x++) for(int z=-1;z<=1;z++) w.getChunk(x,z);
            for (var pos:BlockPos.betweenClosed(1,119,1,36,119,15))
                w.setBlockAndUpdate(pos,Blocks.STONE.defaultBlockState());
            wild(w);
            check(w,Riftstrata.FLARE.get(),false,false);
            biome(w,"minecraft:snowy_plains");
            check(w,Riftstrata.FLARE.get(),false,true);
            check(w,Riftstrata.LURE.get(),true,false);
            w.setDayTime(12000);
            check(w,Riftstrata.LURE.get(),true,true);
            w.setDayTime(15000);
            check(w,Riftstrata.LENS.get(),false,false);
            pitch=-45;
            check(w,Riftstrata.LENS.get(),false,true);
            pitch=0;
            check(w,item("slime_crown"),true,false);
            biome(w,"minecraft:swamp");
            for(var e:w.getEntities(null,new AABB(FLOOR).inflate(6))) e.discard();
            check(w,item("slime_crown"),true,true);
            w.getChunkSource().getLightEngine().tryScheduleUpdate();
            for (int n=0;n<100 && w.canSeeSky(new BlockPos(8,30,8));n++) Thread.sleep(20);
            y=30;
            check(w,item("bloody_spine"),false,false);
            biome(w,"riftstrata:crimson");
            check(w,item("bloody_spine"),false,true);
            check(w,item("abyssal_conch"),false,false);
            biome(w,"minecraft:deep_ocean");
            for(var pos:BlockPos.betweenClosed(0,22,0,15,48,15)) w.setBlock(pos,Blocks.WATER.defaultBlockState(),2);
            check(w,item("abyssal_conch"),false,true);
            y=120;
            var end=server.getLevel(net.minecraft.world.level.Level.END);
            for(int x=-1;x<=1;x++) for(int z=-1;z<=1;z++) end.getChunk(x,z);
            end.setBlockAndUpdate(FLOOR,Blocks.OBSIDIAN.defaultBlockState());
            check(end,item("celestial_sigil"),false,false);
            for(var dir:Direction.Plane.HORIZONTAL) end.setBlockAndUpdate(FLOOR.relative(dir),Blocks.PURPUR_BLOCK.defaultBlockState());
            check(end,item("celestial_sigil"),false,true);
            System.out.println("RITUAL PASS");
        } catch(Throwable t) { t.printStackTrace(); }
        finally { server.halt(false); }
    }
}
