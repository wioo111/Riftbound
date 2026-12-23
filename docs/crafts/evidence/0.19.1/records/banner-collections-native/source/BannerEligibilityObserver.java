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
    private static final String[] CASES={"eye_of_cthulhu","eater_of_worlds","brain_of_cthulhu","the_destroyer","eidolon_wyrm","moon_lord"};
    private static final String[] MOTIFS={"gaze","ring_serpent","veins","gear","deep_tide","moonwheel"};
    private static ServerLevel world;
    private static BlockPos center,sky;
    private static Client ca,cb;
    private static Mob current;
    private static int index,caseTick,started,segmentHits,guardHits,partHits,mask;
    private static boolean active;
    private static int crownTrials,crownWins;
    private static void prepare(ServerLevel w,BlockPos p){
      if(active)throw new IllegalStateException("already running");
      world=w;center=p;sky=p;index=3;current=null;active=true;number=0;caseTick=0;
      ca=player(w,p,"BannerNewA");cb=player(w,p.east(1),"BannerNewB");
      for(var c:List.of(ca,cb)){c.player().setNoGravity(true);c.player().setHealth(20);}
    }
    private static void beginCase(){
      String motif=MOTIFS[index];
      confirm(!claimed(ca.player(),motif)&&!claimed(cb.player(),motif),"clean first-kill claims "+motif);
      center=index==4?sky.atY(50):sky;world.setDayTime(14000);
      if(index==4){
        // Bounded controlled water arena, valid native submerged attack gate. No production flags bypassed.
        for(int dx=-9;dx<=9;dx++)for(int dz=-9;dz<=9;dz++)for(int dy=-1;dy<=4;dy++){
          boolean wall=Math.abs(dx)==9||Math.abs(dz)==9||dy==-1;
          world.setBlock(center.offset(dx,dy,dz),(wall?net.minecraft.world.level.block.Blocks.GLASS:net.minecraft.world.level.block.Blocks.WATER).defaultBlockState(),3);
        }
      }
      ca.player().teleportTo(center.getX()+.5,center.getY()+.5,center.getZ()+.5);
      cb.player().teleportTo(center.getX()+1.5,center.getY()+.5,center.getZ()+.5);
      current=boss(world,center.east(3).above(1),CASES[index]);caseTick=0;segmentHits=guardHits=partHits=mask=0;
      started=0;System.out.println("BANNER289_BEGIN "+CASES[index]+" uuid="+current.getUUID());
    }
    private static void pump(Client c){
      var p=c.player();p.setHealth(20);p.getFoodData().setFoodLevel(20);p.doTick();
      c.wire().runPendingTasks();Object x;
      while((x=c.wire().readOutbound())!=null)io.netty.util.ReferenceCountUtil.release(x);
    }
    private static void hit(Mob m,ServerPlayer p,float dmg){m.invulnerableTime=0;m.hurt(m.damageSources().playerAttack(p),dmg);}
    @SubscribeEvent public static void tick(net.minecraftforge.event.TickEvent.ServerTickEvent e){
      if(!active||e.phase!=net.minecraftforge.event.TickEvent.Phase.END)return;
      try{
        pump(ca);pump(cb);
        if(current==null){beginCase();return;}
        caseTick++;
        // Native boss logic advances between real server ticks; no phase/health state modifications.
        if(caseTick>2400)throw new AssertionError("case timed out "+CASES[index]);
        var a=ca.player();var b=cb.player();
        if(!current.isAlive()||current.isDeadOrDying()){
          String motif=MOTIFS[index];confirm(claimed(a,motif)&&claimed(b,motif)&&held(a,motif)==1&&held(b,motif)==1,"first actual final death pays both true contributors "+motif);
          System.out.println("BANNER289_CASE_PASS "+CASES[index]+" ticks="+caseTick+" segments="+segmentHits+" guards="+guardHits+" organs="+partHits);
          current.discard();current=null;index++;
          if(index==CASES.length){System.out.println("BANNER289_ALL_FIRST_PASS "+number);finish();return;}
          return;
        }
        if(caseTick<5)return;
        if(current instanceof dev.riftstrata.Eater root){
          for(var part:world.getEntitiesOfClass(dev.riftstrata.Eater.class,new AABB(center).inflate(48),m->m!=root&&((Mob)m).isAlive()&&m.craftsContributionRoot()==root)){
            if(segmentHits%2==0)hit(part,a,100);else hit(part,b,100);segmentHits++;
          }
          if(caseTick%10==0&&((Mob)root).isAlive())confirm(!claimed(a,MOTIFS[index])&&!claimed(b,MOTIFS[index]),"intermediate Eater segments no reward");
        }else if(current instanceof dev.riftstrata.brain.CthulhuBrain){
          for(var g:world.getEntitiesOfClass(dev.riftstrata.brain.BrainGuard.class,new AABB(center).inflate(48),Mob::isAlive)){hit(g,a,100);guardHits++;}
          if(caseTick%8==0){
            if(started==0){float before=current.getHealth();hit(current,b,2);if(current.getHealth()<before)started=1;}
            else {hit(current,a,10000);}
          }
        }else if(current instanceof dev.riftstrata.moon.MoonLord moon){
          for(int p=0;p<4;p++){
            if(!moon.canHit(p))continue;
            if(p<3){if((mask&(1<<p))==0){var part=moon.getParts()[p];if(part.hurt(part.damageSources().playerAttack(b),2)){mask|=1<<p;partHits++;}}
              else if(caseTick%8==0){var part=moon.getParts()[p];if(part.hurt(part.damageSources().playerAttack(a),1000))partHits++;}
            }else{if(caseTick%8==0){var part=moon.getParts()[p];part.hurt(part.damageSources().playerAttack(a),10000);}}
          }
        }else if(caseTick%5==0){
            if(index==4)confirm(a.isInWater()&&b.isInWater(),"adult Wyrm native submerged eligible players");
            if(started==0){float before=current.getHealth();hit(current,b,2);if(current.getHealth()<before)started=1;}
            else hit(current,a,10000);
        }
      }catch(Throwable t){t.printStackTrace();System.out.println("BANNER289_FAIL "+t);finish();}
    }
    private static void finish(){active=false;if(current!=null){current.discard();current=null;}
      for(var c:List.of(ca,cb)){world.getServer().getPlayerList().remove(c.player());c.wire().finishAndReleaseAll();}
    }
    private static void repeat(ServerLevel w,BlockPos p,int n){
      var c=player(w,p,"BannerRepeat");var actor=c.player(); // separate ledger
      try{
        var m=boss(w,p.east(2),"king_slime");kill(actor,m);m.discard();
        confirm(claimed(actor,"crown")&&held(actor,"crown")==1,"first actual Crown guaranteed");
        int hits=0;
        for(int i=0;i<n;i++){
          actor.getInventory().clearContent();m=boss(w,p.east(2),"king_slime");kill(actor,m);
          int count=held(actor,"crown");if(count>1)throw new AssertionError("repeat issued multiple flags");
          hits+=count;m.discard();
          for(var it:w.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,new AABB(p).inflate(10)))it.discard();
        }
        System.out.println("BANNER289_REPEAT "+hits+"/"+n+" actual RNG, no forced/replaced seeds");
        confirm(hits>0&&hits<n,"native repeat has both positive and negative cases");
      }finally{w.getServer().getPlayerList().remove(actor);c.wire().finishAndReleaseAll();}
    }
    @SubscribeEvent public static void registered(RegisterCommandsEvent event){
        if(!Boolean.getBoolean("riftstrata.crafts9.bossqa"))return;
        event.getDispatcher().register(Commands.literal("banner289cold").requires(c->c.hasPermission(4)).executes(c->{
          var w=c.getSource().getLevel();var p=BlockPos.containing(c.getSource().getPosition());
          var a=player(w,p,"BannerNewA");var b=player(w,p.east(1),"BannerNewB");
          try{for(String motif:MOTIFS){confirm(claimed(a.player(),motif)&&claimed(b.player(),motif)&&held(a.player(),motif)==1&&held(b.player(),motif)==1,"cold saved actual first contribution flag remains once "+motif);}System.out.println("BANNER289_COLD_PASS");}
          finally{for(var x:List.of(a,b)){w.getServer().getPlayerList().remove(x.player());x.wire().finishAndReleaseAll();}}
          return 1;
        }));
        event.getDispatcher().register(Commands.literal("banner289all").requires(c->c.hasPermission(4)).executes(c->{prepare(c.getSource().getLevel(),BlockPos.containing(c.getSource().getPosition()));return 1;}));
        event.getDispatcher().register(Commands.literal("banner289repeat").requires(c->c.hasPermission(4)).executes(c->{repeat(c.getSource().getLevel(),BlockPos.containing(c.getSource().getPosition()),100);return 1;}));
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
