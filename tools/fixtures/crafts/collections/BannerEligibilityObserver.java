package privateqa.bannereligibility;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import dev.riftstrata.Deerclops;
@Mod("riftbannerelegibilityqa")
public final class BannerEligibilityObserver{
    private static int number;
    public BannerEligibilityObserver(){MinecraftForge.EVENT_BUS.register(BannerEligibilityObserver.class);}
    static void confirm(boolean condition,String label){
        if(!condition)throw new AssertionError(label);
        System.out.println("CRAFTS9_BOSS_ASSERT "+(++number)+" "+label);
    }
    static ResourceLocation id(String s){return new ResourceLocation("riftstrata",s);}
    record Client(ServerPlayer player,EmbeddedChannel wire){}
    static Client player(ServerLevel w,BlockPos p,String name){
        var uuid=UUID.nameUUIDFromBytes(("crafts09-private:"+name).getBytes(StandardCharsets.UTF_8));
        var player=new ServerPlayer(w.getServer(),w,new GameProfile(uuid,name));
        var conn=new Connection(PacketFlow.SERVERBOUND);
        var wire=new EmbeddedChannel(conn);
        conn.setProtocol(ConnectionProtocol.PLAY);
        wire.runPendingTasks();
        w.getServer().getPlayerList().placeNewPlayer(conn,player);
        player.setGameMode(GameType.SURVIVAL);
        player.teleportTo(p.getX()+.5,p.getY(),p.getZ()+.5);
        return new Client(player,wire);
    }
    static Mob boss(ServerLevel w,BlockPos p,String label){
        var monster=(Mob)Objects.requireNonNull(ForgeRegistries.ENTITY_TYPES.getValue(id(label))).create(w);
        monster.setNoAi(true);monster.setNoGravity(true);
        monster.moveTo(p.getX()+.5,p.getY(),p.getZ()+.5,0,0);
        if(!w.addFreshEntity(monster))throw new AssertionError("cannot place test fixture "+label);
        return monster;
    }
    static boolean claimed(ServerPlayer player,String label){
        var adv=player.getServer().getAdvancements().getAdvancement(id("crafts/patterns/"+label));
        return player.getAdvancements().getOrStartProgress(adv).isDone();
    }
    static int held(ServerPlayer player,String label){
        var item=ForgeRegistries.ITEMS.getValue(id("pattern_"+label));
        return player.getInventory().items.stream().filter(s->s.is(item)).mapToInt(ItemStack::getCount).sum();
    }
    static void kill(ServerPlayer p,Mob m){
        m.invulnerableTime=0;
        confirm(m.hurt(m.damageSources().playerAttack(p),10000)&&!m.isAlive(),"actual native accepted killing hit "+m.getType());
    }
    static void run(ServerLevel w,BlockPos p){
        if(w.getDifficulty()==net.minecraft.world.Difficulty.PEACEFUL)throw new IllegalStateException("Normal synthetic save required");
        var o=w.getGameRules().getRule(GameRules.RULE_DOMOBLOOT);
        boolean old=o.get();
        var a=player(w,p,"Crafts9AuditA");
        var b=player(w,p.offset(0,0,1),"Crafts9AuditB");
        try{
            var one=a.player();var two=b.player();
            confirm(!claimed(one,"crown")&&!claimed(two,"crown")&&!claimed(one,"winter_horn")&&!claimed(two,"winter_horn"),"two clean synthetic player reward ledgers");
            BlockPos center=p.east(2);
            o.set(false,w.getServer());
            var disabled=boss(w,center,"king_slime");
            kill(one,disabled);
            confirm(!claimed(one,"crown")&&held(one,"crown")==0,"doMobLoot=false yields no item and no claim");
            disabled.discard();
            o.set(true,w.getServer());
            var slime=boss(w,center,"king_slime");
            confirm(slime.hurt(slime.damageSources().playerAttack(two),2)&&slime.isAlive(),"second real player landed accepted nonfinal hit");
            kill(one,slime);
            confirm(claimed(one,"crown")&&claimed(two,"crown")&&held(one,"crown")==1&&held(two,"crown")==1,"first kill each contributor receives exactly one");
            slime.die(slime.damageSources().playerAttack(one));
            confirm(held(one,"crown")==1&&held(two,"crown")==1,"repeat death callback cannot issue another award");
            slime.discard();
            var original=(Deerclops)boss(w,center,"deerclops");
            kill(one,original);
            confirm(claimed(one,"winter_horn")&&held(one,"winter_horn")==1&&!claimed(two,"winter_horn"),"original Deerclops eligible, nonparticipant not paid");
            var bodies=w.getEntitiesOfClass(Deerclops.class,new AABB(p).inflate(8),Deerclops::isCorpse);
            confirm(bodies.size()==1,"actual Deerclops death produced one original native corpse");
            var revived=bodies.get(0);
            two.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.AMETHYST_SHARD));
            var res=revived.interact(two,InteractionHand.MAIN_HAND);
            confirm(res.consumesAction()&&!revived.isCorpse()&&revived.isAlive()&&two.getMainHandItem().isEmpty(),"normal native revive spent original amethyst and produced living revived boss");
            kill(two,revived);
            confirm(!claimed(two,"winter_horn")&&held(two,"winter_horn")==0&&held(one,"winter_horn")==1,"revived boss yields no collectible flag");
            System.out.println("CRAFTS9_BOSS_PASS "+number);
        }finally{
            o.set(old,w.getServer());
            for(var c:List.of(a,b)){w.getServer().getPlayerList().remove(c.player());c.wire().finishAndReleaseAll();}
        }
    }
    @SubscribeEvent public static void registered(RegisterCommandsEvent event){
        if(!Boolean.getBoolean("riftstrata.crafts9.bossqa"))return;
        event.getDispatcher().register(Commands.literal("riftcrafts9bossprobe").requires(c->c.hasPermission(4)).executes(ctx->{
            var w=ctx.getSource().getLevel();var at=BlockPos.containing(ctx.getSource().getPosition());
            if(!w.getServer().getWorldPath(LevelResource.ROOT).normalize().getFileName().toString().contains("Synthetic")||at.getY()<250||at.getY()>315)
                throw new IllegalStateException("explicit private Synthetic sky fixture only");
            number=0;
            try{run(w,at);}catch(Throwable error){error.printStackTrace();System.out.println("CRAFTS9_BOSS_FAIL "+error);return 0;}
            return 1;
        }));
    }
}
