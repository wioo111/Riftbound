package dev.riftstrata.qa.storm;

import com.mojang.authlib.GameProfile;
import dev.riftstrata.DestroyerContent;
import dev.riftstrata.encounter.LocalStorm;
import dev.riftstrata.world.storm.StormItems;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod("private_crafts_storm_observer")
public final class StormObserver {
    private int step, age;
    private ServerPlayer player;
    private ItemFrame frame;
    private BlockPos fixtureRod;
    private LocalStorm.Target target;
    private EmbeddedChannel channel;
    public StormObserver(){MinecraftForge.EVENT_BUS.register(this);}
    private static void require(boolean pass,String text){if(!pass)throw new IllegalStateException(text);}
    @SubscribeEvent public void tick(TickEvent.ServerTickEvent e){
        if(e.phase!=TickEvent.Phase.END || step<0)return;
        try {
            if(step==0 && ++age>35)begin(e.getServer().overworld());
            else if(step==1)chargeAndRepair();
            else if(step==2)waitForStorm();
            else if(step==3)waitForVisualPulse();
        }catch(Throwable t){step=-1; System.out.println("CRAFTS04_NATIVE_FAIL "+t);t.printStackTrace();}
    }
    private void begin(ServerLevel l){
        l.getGameRules().getRule(GameRules.RULE_DOFIRETICK).set(false,l.getServer());
        l.setWeatherParameters(0,12000,true,true);
        l.setRainLevel(1);l.setThunderLevel(1);
        BlockPos start=l.getSharedSpawnPos();
        int y=l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,start.getX(),start.getZ())+6;
        BlockPos at=new BlockPos(start.getX(),y,start.getZ());
        for(BlockPos p:BlockPos.betweenClosed(at.offset(-6,0,-6),at.offset(6,0,6)))l.setBlockAndUpdate(p.immutable(),Blocks.STONE.defaultBlockState());
        var profile=new GameProfile(UUID.fromString("0b16ef0c-ae98-4dea-9e7a-32c173b386db"),"CraftStormQA");
        player=new ServerPlayer(l.getServer(),l,profile);
        Connection wire=new Connection(PacketFlow.SERVERBOUND){
            @Override public void send(Packet<?> p){}
            @Override public void send(Packet<?> p,PacketSendListener listener){}
        };
        channel=new EmbeddedChannel(wire);
        player.connection=new ServerGamePacketListenerImpl(l.getServer(),wire,player);
        player.moveTo(at.getX()+.5, y+1, at.getZ()+3.5, 0, 0);
        l.addNewPlayer(player);
        fixtureRod=at.above(2);
        frame=placeRig(l,fixtureRod,Items.AMETHYST_SHARD);
        flash(l,fixtureRod);
        step=1; age=0;
    }
    private static ItemFrame placeRig(ServerLevel l,BlockPos rod,net.minecraft.world.item.Item material){
        BlockPos base=rod.below();
        BlockPos frameAnchor=base.east();
        l.setBlockAndUpdate(base,Blocks.STONE.defaultBlockState());
        l.setBlockAndUpdate(frameAnchor,Blocks.AIR.defaultBlockState());
        l.setBlockAndUpdate(frameAnchor.above(),Blocks.STONE.defaultBlockState());
        l.setBlockAndUpdate(rod,Blocks.LIGHTNING_ROD.defaultBlockState());
        l.removeBlock(rod.above(),false);
        ItemFrame f=new ItemFrame(l,frameAnchor,Direction.EAST);
        f.setItem(new ItemStack(material));
        require(f.survives(),"fixture frame has no physical support");
        require(l.addFreshEntity(f),"unable to place fixture frame");
        return f;
    }
    private static void flash(ServerLevel l,BlockPos rod){
        var bolt=EntityType.LIGHTNING_BOLT.create(l);
        require(bolt!=null,"lightning factory unavailable");
        bolt.moveTo(rod.getX()+.5,rod.getY()+1.0,rod.getZ()+.5);
        require(l.addFreshEntity(bolt),"lightning not added");
    }
    private void chargeAndRepair(){
        player.doTick();
        if(!frame.getItem().is(StormItems.CHARGED.get())){
            require(++age<120,"real lightning did not convert sheltered shard frame");
            return;
        }
        require(frame.getItem().getCount()==1,"real lightning output count");
        var lance=new ItemStack(DestroyerContent.LANCE.get());
        lance.setDamageValue(200);
        player.setShiftKeyDown(true);
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(StormItems.CHARGED.get(),2));
        player.setItemInHand(InteractionHand.OFF_HAND,lance);
        var charged=player.getMainHandItem().getItem();
        require(charged.use(player.serverLevel(),player,InteractionHand.MAIN_HAND).getResult().consumesAction()
            && lance.getDamageValue()==116 && player.getMainHandItem().getCount()==1,"one prism must mend exactly 84");
        lance.setDamageValue(0);
        require(!charged.use(player.serverLevel(),player,InteractionHand.MAIN_HAND).getResult().consumesAction()
            && player.getMainHandItem().getCount()==1,"undamaged lance charged player");
        System.out.println("CRAFTS04_NATIVE_REAL_LIGHTNING_AND_REPAIR_PASS");
        player.setShiftKeyDown(false);
        frame.setItem(new ItemStack(Items.COMPASS));
        step=2;age=0;
    }
    private void waitForStorm(){
        player.doTick();
        var l=player.serverLevel();
        // Wait until the real prior rod cooldown is over before requesting a second controlled native lightning.
        if(++age==40)flash(l,fixtureRod);
        if(frame.getItem().is(StormItems.COMPASS.get())){
            if(!player.getMainHandItem().is(StormItems.COMPASS.get())){
                player.setItemInHand(InteractionHand.MAIN_HAND,frame.getItem().copy());
                System.out.println("CRAFTS04_NATIVE_COMPASS_FRAME_PASS");
            }
            target=LocalStorm.target(l,player.blockPosition(),null);
            if(target!=null){
                var item=player.getMainHandItem();
                item.getItem().use(l,player,InteractionHand.MAIN_HAND);
                require(item.hasTag() && item.getTag().contains(StormItems.TARGET),"real active target not encoded");
                var at=target.center();
                BlockPos rod=at.offset(1,2,0);
                require(l.getChunkSource().getChunkNow(rod.getX()>>4,rod.getZ()>>4)!=null,"target not locally loaded");
                frame=placeRig(l,rod,Items.AMETHYST_SHARD);
                step=3;age=0;
                return;
            }
        }
        require(age<700,"compass or scheduled storm not observed");
    }
    private void waitForVisualPulse(){
        player.doTick();
        if(frame.getItem().is(StormItems.CHARGED.get())){
            var l=player.serverLevel();
            l.setWeatherParameters(12000,0,false,false);l.setRainLevel(0);l.setThunderLevel(0);
            var s=player.getMainHandItem();
            s.getItem().use(l,player,InteractionHand.MAIN_HAND);
            require(LocalStorm.target(l,player.blockPosition(),target.id())==null &&
                !s.getTag().contains(StormItems.TARGET),"clearing weather left stale compass lock");
            System.out.println("CRAFTS04_NATIVE_SCHEDULED_PULSE_AND_DISSIPATION_PASS");
            System.out.println("CRAFTS04_NATIVE_COMPLETE");
            step=-1;
        }else require(++age<830,"active storm failed to produce a local pulse with supported frame");
    }
}
