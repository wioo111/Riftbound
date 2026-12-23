package privateqa.wildcross;
import java.util.*;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.*;
import net.minecraft.network.protocol.*;
import net.minecraft.server.level.*;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import dev.riftstrata.world.wildweapons.WildWeapons;
import dev.riftstrata.world.wildlife.WildCreatureTraits;
import dev.riftstrata.world.wildlife.IronMaskPrisoner;
import dev.riftstrata.Eater;
import dev.riftstrata.Destroyer;

@Mod("wildcrossqa") public class WildCross {
 static ServerLevel w;static ServerPlayer p;static EmbeddedChannel wire;static Vec3 at;static int checks,phase;static boolean active;static long start;static IronMaskPrisoner guard;
 public WildCross(){MinecraftForge.EVENT_BUS.register(this);}
 static void ck(boolean x,String m){if(!x)throw new AssertionError(m);System.out.println("WILDCROSS_ASSERT "+(++checks)+" "+m);}
 static void point(){p.moveTo(at.x,at.y,at.z,0,0);p.setDeltaMovement(Vec3.ZERO);p.setOnGround(true);}
 static EntityType<?> type(String id){return net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES.getValue(new net.minecraft.resources.ResourceLocation("riftstrata",id));}
 static Mob spawn(String id,double dx,double dz){Mob m=(Mob)type(id).create(w);m.setNoAi(true);m.setNoGravity(true);m.moveTo(at.x+dx,at.y,at.z+dz,180,0);m.yBodyRot=180;m.setYHeadRot(180);ck(w.addFreshEntity(m),"actual registered entity "+id);return m;}
 static void place(Mob m){m.moveTo(at.x,at.y,at.z+3,180,0);m.yBodyRot=180;m.setYHeadRot(180);m.setDeltaMovement(Vec3.ZERO);}
 static AbstractArrow bow(Item bow,Item ammo,boolean cross){
  p.getInventory().clearContent();point();var tool=new ItemStack(bow);p.setItemInHand(InteractionHand.MAIN_HAND,tool);p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(ammo,2));
  var before=new HashSet<>(w.getEntitiesOfClass(AbstractArrow.class,new AABB(at,at).inflate(12)));
  ck(p.gameMode.useItem(p,w,tool,InteractionHand.MAIN_HAND).consumesAction(),"native weapon load "+bow);
  tool.releaseUsing(w,p,tool.getUseDuration()-(cross?CrossbowItem.getChargeDuration(tool)+1:20));p.stopUsingItem();
  if(cross){ck(CrossbowItem.isCharged(tool),"real original charged");p.gameMode.useItem(p,w,tool,InteractionHand.MAIN_HAND);}
  var after=new ArrayList<>(w.getEntitiesOfClass(AbstractArrow.class,new AABB(at,at).inflate(12)));after.removeAll(before);ck(after.size()==1&&p.getOffhandItem().getCount()==1,"native weapon shot consumes once");
  return after.get(0);
 }
 static float strike(AbstractArrow a,Mob target,Mob hpOwner,double y){
  a.setPos(at.x,at.y+y,at.z+1);a.setDeltaMovement(new Vec3(0,0,3));a.setBaseDamage(2);a.setCritArrow(false);float hp=hpOwner.getHealth();a.tick();float d=hp-hpOwner.getHealth();System.out.println("WILDCROSS_ARROW target="+target.getType()+" hpLoss="+d+" mark="+a.getPersistentData()+" delta="+a.getDeltaMovement());a.discard();return d;
 }
 static float compareBoss(Mob target,Mob healthOwner){
  place(target);float initialHp=healthOwner.getHealth();healthOwner.invulnerableTime=0;float base=strike(bow(Items.CROSSBOW,Items.ARROW,true),target,healthOwner,Math.min(1,target.getBbHeight()*.5));
  healthOwner.setHealth(initialHp);healthOwner.invulnerableTime=0;ck(Math.abs(healthOwner.getHealth()-initialHp)<.001,"controlled same original HP before comparison "+initialHp);float marked=strike(bow(WildWeapons.NIGHTWATCH.get(),Items.ARROW,true),target,healthOwner,Math.min(1,target.getBbHeight()*.5));
  ck(base>0&&Math.abs(marked-base)<.001,"boss or part physically hit twice, ordinary="+base+" nightwatch="+marked+" without extra opener");
  ck(!p.getPersistentData().contains("riftstrata:wild_next_opener"),"excluded boss or part never claims player opener");return base;
 }
 static void bossCases(){
  var wall=spawn("wall_of_flesh",0,3);compareBoss(wall,wall);wall.discard();
  var root=(Eater)spawn("eater_of_worlds",17,10);root.tick();
  var parts=w.getEntitiesOfClass(Eater.class,new AABB(at,at).inflate(48),x->x!=root&&x.craftsContributionRoot()==root&&x.form()==Eater.BODY);
  ck(parts.size()>3,"actual Eater root creates owned body entities");var part=parts.get(1);compareBoss(part,part);root.discard();for(var m:w.getEntitiesOfClass(Eater.class,new AABB(at,at).inflate(60)))m.discard();
  w.setDayTime(13000);var destroyer=(Destroyer)spawn("the_destroyer",17,10);destroyer.tick();
  var dparts=w.getEntitiesOfClass(Destroyer.class,new AABB(at,at).inflate(48),x->x!=destroyer&&x.getType()==type("destroyer_segment"));
  ck(dparts.size()>2,"actual Destroyer creates body/tail entities");var d=dparts.stream().filter(x->x.role()==Destroyer.TAIL).findFirst().orElse(dparts.get(2));compareBoss(d,destroyer);destroyer.discard();for(var m:w.getEntitiesOfClass(Destroyer.class,new AABB(at,at).inflate(60)))m.discard();
 }
 @SubscribeEvent public void cmd(RegisterCommandsEvent e){e.getDispatcher().register(Commands.literal("wildcrossqa").requires(c->c.hasPermission(4)).executes(c->{try{w=c.getSource().getLevel();ck(w.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).normalize().getFileName().toString().contains("Synthetic"),"isolated world");BlockPos b=BlockPos.containing(c.getSource().getPosition().add(0,2,0));at=new Vec3(b.getX()+.5,b.getY(),b.getZ()+.5);for(int x=-4;x<=18;x++)for(int z=-3;z<=10;z++){w.setBlockAndUpdate(b.offset(x,-1,z),Blocks.STONE.defaultBlockState());for(int y=0;y<8;y++)w.setBlockAndUpdate(b.offset(x,y,z),Blocks.AIR.defaultBlockState());}
 p=new ServerPlayer(w.getServer(),w,new GameProfile(UUID.randomUUID(),"WildCross"));Connection conn=new Connection(PacketFlow.SERVERBOUND){@Override public void send(Packet<?> x){}@Override public void send(Packet<?> x,PacketSendListener y){}};wire=new EmbeddedChannel(conn);p.connection=new ServerGamePacketListenerImpl(w.getServer(),conn,p);p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);p.setNoGravity(true);point();w.addNewPlayer(p);
 guard=(IronMaskPrisoner)spawn("iron_mask_prisoner",0,3);
 ck(!WildCreatureTraits.isGuardExposed(guard),"natural guarded state before melee");
 float closed=strike(bow(WildWeapons.PALE_HUNTER.get(),WildWeapons.ARMOR_PIERCING.get(),false),guard,guard,1.55);
 ck(closed==0&&!guard.hasEffect(MobEffects.GLOWING),"guarded front arrow including piercing rejected, no pale glow");
 p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_AXE));for(int i=0;i<45;i++)p.doTick();point();p.attack(guard);ck(WildCreatureTraits.isGuardExposed(guard),"actual native full axe attack opens guard");
 guard.invulnerableTime=0;float opened=strike(bow(WildWeapons.PALE_HUNTER.get(),WildWeapons.ARMOR_PIERCING.get(),false),guard,guard,.55);
 ck(opened>0&&guard.hasEffect(MobEffects.GLOWING),"actual exposed guard accepts piercing/pale low-body arrow, marks vulnerability");
 guard.removeEffect(MobEffects.GLOWING);start=w.getGameTime();phase=1;active=true;
 }catch(Throwable t){fail(t);}return 1;}));}
 @SubscribeEvent public void tick(TickEvent.LevelTickEvent e){if(!active||e.phase!=TickEvent.Phase.END||e.level!=w)return;try{if(phase==1&&w.getGameTime()-start>=46){place(guard);guard.invulnerableTime=0;ck(!WildCreatureTraits.isGuardExposed(guard),"actual 46 world ticks guard recovered");
 float closed=strike(bow(WildWeapons.PALE_HUNTER.get(),WildWeapons.ARMOR_PIERCING.get(),false),guard,guard,1.55);ck(closed==0&&!guard.hasEffect(MobEffects.GLOWING),"guard recovered rejects arrow and glow again");guard.discard();
 bossCases();active=false;System.out.println("WILDCROSS_PASS total="+checks);}
 }catch(Throwable t){fail(t);}}
 static void fail(Throwable t){active=false;System.out.println("WILDCROSS_HOLD total="+checks);t.printStackTrace();}
}
