package privateqa.ecology;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.arguments.StringArgumentType;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.*;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

@Mod("ecologyclosureqa")
public class EcologyClosure{
 static final Map<String,String> DROPS=Map.of("star_deer","raw_venison","void_eel","raw_eel","abyss_stalker","raw_shark","wreck_hermit","raw_crab","rock_shell","rock_shell_fragment","copper_sentinel","rusted_iron_parts","ruin_scavenger","rusted_iron_parts");
 static final Map<String,Integer> MAX=Map.of("star_deer",2,"void_eel",2,"abyss_stalker",3,"wreck_hermit",2,"rock_shell",3,"copper_sentinel",2,"ruin_scavenger",2);
 ServerLevel w;ServerPlayer p;EmbeddedChannel wire;int phase,count;BlockPos center;String wanted;long start;String lastDrop;int lastLooting;Mob witness;
 Map<UUID,MobSpawnType> reasons=new HashMap<>();Map<String,Integer> samples=new HashMap<>();
 public EcologyClosure(){var bus=MinecraftForge.EVENT_BUS;bus.addListener(this::commands);bus.addListener(this::tick);bus.addListener(EventPriority.LOWEST,this::drops);bus.addListener(EventPriority.LOWEST,this::spawn);}
 void commands(RegisterCommandsEvent e){if(!Boolean.getBoolean("riftstrata.ecology.closure"))return;
   e.getDispatcher().register(Commands.literal("ecologysaved").requires(c->c.hasPermission(4)).then(Commands.argument("uuid",StringArgumentType.word()).executes(c->saved(c.getSource().getLevel(),UUID.fromString(StringArgumentType.getString(c,"uuid"))))));
   e.getDispatcher().register(Commands.literal("ecologycontrolled").requires(c->c.hasPermission(4)).executes(c->controlled(c.getSource().getLevel())));
   e.getDispatcher().register(Commands.literal("ecologynear").requires(c->c.hasPermission(4)).then(Commands.argument("target",StringArgumentType.word()).executes(c->near(c.getSource().getLevel(),BlockPos.containing(c.getSource().getPosition()),StringArgumentType.getString(c,"target")))));
   e.getDispatcher().register(Commands.literal("ecologynatural").requires(c->c.hasPermission(4)).then(Commands.argument("target",StringArgumentType.word()).executes(c->natural(c.getSource().getLevel(),BlockPos.containing(c.getSource().getPosition()),StringArgumentType.getString(c,"target")))));
 }
 void check(String name,boolean ok){if(!ok)throw new AssertionError(name);System.out.println("ECO281_ASSERT "+(++count)+" "+name);}
 String id(Mob m){var k=ForgeRegistries.ENTITY_TYPES.getKey(m.getType());return k==null?"":k.getPath();}
 void spawn(MobSpawnEvent.FinalizeSpawn e){Mob m=e.getEntity();if(DROPS.containsKey(id(m)))reasons.put(m.getUUID(),e.getSpawnType());}
 void drops(LivingDropsEvent e){if(witness==null||e.getEntity()!=witness)return;
   lastLooting=e.getLootingLevel();var k=id(witness);var material=DROPS.get(k);var cooked=material.startsWith("raw_")?"cooked_"+material.substring(4):material;
   var a=e.getDrops().stream().map(ItemEntity::getItem).filter(x->{var n=ForgeRegistries.ITEMS.getKey(x.getItem());return n!=null&&n.getNamespace().equals("riftstrata")&&(n.getPath().equals(material)||n.getPath().equals(cooked)||k.equals("copper_sentinel")&&n.getPath().equals("scrap_copper_parts"));}).toList();
   if(a.size()!=1){lastDrop="BAD "+a;return;}var item=a.get(0);lastDrop=ForgeRegistries.ITEMS.getKey(item.getItem()).getPath()+":"+item.getCount();
 }
 void setup(ServerLevel l,BlockPos pos){
   if(!l.getServer().getWorldPath(LevelResource.ROOT).normalize().getFileName().toString().contains("Synthetic"))throw new IllegalStateException("private QA only");
   w=l;count=0;p=new ServerPlayer(l.getServer(),l,new GameProfile(UUID.randomUUID(),"Eco281Synthetic"));var c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();l.getServer().getPlayerList().placeNewPlayer(c,p);p.setGameMode(GameType.SURVIVAL);p.setNoGravity(true);visit(pos);
   var sword=new ItemStack(Items.DIAMOND_SWORD);sword.enchant(Enchantments.MOB_LOOTING,3);p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,sword);
 }
 void visit(BlockPos p0){p.teleportTo(w,p0.getX()+.5,p0.getY(),p0.getZ()+.5,0,0);w.getChunkSource().move(p);}
 void kill(Mob mob,boolean fire,boolean natural){
   witness=mob;lastDrop="";lastLooting=-1;String k=id(mob);if(fire)mob.setSecondsOnFire(10);
   boolean burning=mob.isOnFire();mob.hurt(w.damageSources().playerAttack(p),200);
   check("actual player-attributed death "+k+" fire="+burning+" natural="+natural,!mob.isAlive()&&lastLooting==3&&!lastDrop.startsWith("BAD")&&lastDrop.contains(":"));
   var parts=lastDrop.split(":");String expected=DROPS.get(k);if(expected.startsWith("raw_")&&burning)expected="cooked_"+expected.substring(4);
   int max=parts[0].equals("scrap_copper_parts")?3:MAX.get(k);
   check("actual bounded Looting III single mutual-exclusive output "+k+" "+lastDrop,(parts[0].equals(expected)||k.equals("copper_sentinel")&&parts[0].equals("scrap_copper_parts"))&&Integer.parseInt(parts[1])>=1&&Integer.parseInt(parts[1])<=max);
   samples.merge(lastDrop,1,Integer::sum);witness=null;
 }
 int controlled(ServerLevel l){
   try{var s=l.getSharedSpawnPos();var at=new BlockPos(s.getX(),290,s.getZ());setup(l,at);
     for(var name:DROPS.keySet())for(int i=0;i<(name.equals("copper_sentinel")?16:DROPS.get(name).startsWith("raw_")?2:1);i++){
       var type=ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation("riftstrata",name));var mob=(Mob)type.create(l);mob.moveTo(at.getX()+2.5,at.getY(),at.getZ()+.5,0,0);mob.setNoAi(true);mob.setNoGravity(true);l.addFreshEntity(mob);kill(mob,i==1&&DROPS.get(name).startsWith("raw_"),false);
     }
     check("controlled copper sentinel both exclusive material routes observed",samples.keySet().stream().anyMatch(x->x.startsWith("rusted_iron_parts:"))&&samples.keySet().stream().anyMatch(x->x.startsWith("scrap_copper_parts:")));
     System.out.println("ECO281_CONTROLLED_PASS "+count+" "+samples);done();return 1;
   }catch(Throwable ex){fail(ex);return 0;}
 }
 int saved(ServerLevel level,UUID uuid){
   try{
     var entity=level.getEntity(uuid);
     if(!(entity instanceof Mob mob)||!mob.isAlive()){System.out.println("ECO281_SAVED_HOLD not loaded "+uuid);return 0;}
     var name=id(mob);if(!name.equals("star_deer")&&!name.equals("ruin_scavenger"))throw new IllegalArgumentException("wrong native specimen");
     setup(level,mob.blockPosition().north());
     check("actual previously saved original entity UUID "+uuid,level.getEntity(uuid)==mob);
     if(name.equals("star_deer")){
       var key=level.getBiome(mob.blockPosition()).unwrapKey().map(k->k.location().getPath()).orElse("");
       check("saved star deer in original native spawn biome",key.equals("far_rift_starlit_woods")||key.equals("far_rift_sky_isles"));
     }else{
       var reg=level.registryAccess().registryOrThrow(Registries.STRUCTURE);boolean enclosed=false;
       var q=mob.blockPosition();for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++){
         var c=level.getChunkSource().getChunkNow((q.getX()>>4)+dx,(q.getZ()>>4)+dz);if(c==null)continue;
         for(var s:c.getAllStarts().entrySet())if(reg.getKey(s.getKey())!=null&&reg.getKey(s.getKey()).getNamespace().equals("riftstrata")&&s.getValue().isValid()&&s.getValue().getBoundingBox().isInside(q))enclosed=true;
       }
       check("saved ruin scavenger belongs genuine original structure bbox",enclosed);
     }
     System.out.println("ECO281_SAVED_NATIVE type="+name+" uuid="+uuid+" pos="+mob.blockPosition()+" biome="+level.getBiome(mob.blockPosition()).unwrapKey());
     kill(mob,false,true);System.out.println("ECO281_SAVED_PASS "+name+" "+count);done();return 1;
   }catch(Throwable ex){fail(ex);return 0;}
 }
 int near(ServerLevel level,BlockPos near,String name){
   try{
     setup(level,near);var reg=level.registryAccess().registryOrThrow(Registries.STRUCTURE);var bounds=new ArrayList<net.minecraft.world.level.levelgen.structure.BoundingBox>();
     for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++){
       var c=level.getChunkSource().getChunkNow((near.getX()>>4)+dx,(near.getZ()>>4)+dz);if(c==null)continue;
       for(var s:c.getAllStarts().entrySet()){var key=reg.getKey(s.getKey());if(key!=null&&key.getNamespace().equals("riftstrata")&&s.getValue().isValid())bounds.add(s.getValue().getBoundingBox());}
     }
     var mob=level.getEntitiesOfClass(Mob.class,new AABB(near).inflate(48),m->id(m).equals(name)&&m.isAlive()&&bounds.stream().anyMatch(b->b.isInside(m.blockPosition()))).stream().findFirst().orElse(null);
     if(mob==null){System.out.println("ECO281_NATIVE_NEAR_HOLD "+name+" no alive template creature within authentic bounded start");done();return 0;}
     check("actual pre-existing native template creature inside structure bbox "+name,true);System.out.println("ECO281_NATURAL_TEMPLATE type="+name+" uuid="+mob.getUUID()+" pos="+mob.blockPosition());
     visit(mob.blockPosition().north());kill(mob,false,true);System.out.println("ECO281_NATIVE_NEAR_PASS "+name+" "+count);done();return 1;
   }catch(Throwable ex){fail(ex);return 0;}
 }
 int natural(ServerLevel l,BlockPos origin,String name){
   try{
     wanted=name;var type=ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation("riftstrata",name));if(type==null)throw new IllegalArgumentException("unknown type");
     BlockPos anchor=origin;
     if(!name.equals("abyss_stalker")){
       // Only biome names registered for this mob; bounded lookup without building chunks beyond selected region.
       Set<String> names=switch(name){case "star_deer"->Set.of("far_rift_starlit_woods","far_rift_sky_isles");case "rock_shell"->Set.of("far_rift_void_wastes","far_rift_shattered_court");case "void_eel"->Set.of("far_rift_void_wastes");default->throw new IllegalArgumentException();};
       var pair=l.findClosestBiome3d(b->b.unwrapKey().map(k->names.contains(k.location().getPath())).orElse(false),origin,4096,48,16);
       if(pair==null)throw new AssertionError("no allowed native biome candidate");
       anchor=pair.getFirst();
     }
     setup(l,anchor);center=anchor;visit(center);start=l.getGameTime();phase=1;return 1;
   }catch(Throwable x){fail(x);return 0;}
 }
 void tick(TickEvent.ServerTickEvent e){if(phase==0||e.phase!=TickEvent.Phase.END)return;
   try{p.doTick();Object m;while((m=wire.readOutbound())!=null)ReferenceCountUtil.release(m);long age=w.getGameTime()-start;
     if(age>800){System.out.println("ECO281_NATURAL_HOLD no original spawn for "+wanted);done();return;}
     var mob=w.getEntitiesOfClass(Mob.class,new AABB(center).inflate(81),x->id(x).equals(wanted)&&x.isAlive()&&reasons.containsKey(x.getUUID())).stream().findFirst().orElse(null);
     if(mob!=null){
       var reason=reasons.get(mob.getUUID());check("actual native spawn reason "+wanted+" "+reason,reason==MobSpawnType.NATURAL||reason==MobSpawnType.CHUNK_GENERATION);
       System.out.println("ECO281_NATIVE_SPAWN type="+wanted+" reason="+reason+" uuid="+mob.getUUID()+" pos="+mob.blockPosition()+" biome="+w.getBiome(mob.blockPosition()).unwrapKey());
       visit(mob.blockPosition().north());kill(mob,false,true);System.out.println("ECO281_NATURAL_PASS "+wanted+" "+count);done();return;
     }
     if(age<120||age%10!=0)return;
     var type=ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation("riftstrata",wanted));MobCategory cat=type.getCategory();
     // Find genuine loaded native spawnable sites in the actual biome and real terrain, only accelerate original spawner.
     for(int i=0;i<40;i++){
       int dx=w.random.nextInt(109)-54,dz=w.random.nextInt(109)-54;if(dx*dx+dz*dz<28*28||dx*dx+dz*dz>55*55)continue;
       var col=center.offset(dx,0,dz);if(!w.hasChunkAt(col))continue;
       BlockPos at=wanted.equals("abyss_stalker")?col.atY(w.getSeaLevel()-18-w.random.nextInt(22)):w.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,col);
       if(!w.isPositionEntityTicking(at))continue;
       var spawners=w.getBiome(at).value().getMobSettings().getMobs(cat).unwrap();
       if(spawners.stream().noneMatch(s->s.type==type))continue;
       if(wanted.equals("abyss_stalker")){if(!w.getFluidState(at).is(net.minecraft.tags.FluidTags.WATER)||!w.getFluidState(at.above()).is(net.minecraft.tags.FluidTags.WATER))continue;}
       else if(!w.getBlockState(at).isAir()||!w.getBlockState(at.below()).isFaceSturdy(w,at.below(),net.minecraft.core.Direction.UP))continue;
       NaturalSpawner.spawnCategoryForPosition(cat,w,at);
     }
     if(age%100==0)System.out.println("ECO281_ACCEL_NATIVE "+wanted+" no weight, terrain or placement changes");
   }catch(Throwable x){fail(x);}
 }
 void done(){phase=0;if(p!=null){w.getServer().getPlayerList().remove(p);p=null;}if(wire!=null){wire.finishAndReleaseAll();wire=null;}}
 void fail(Throwable x){x.printStackTrace();System.out.println("ECO281_FAIL "+count+" "+x);done();}
}
