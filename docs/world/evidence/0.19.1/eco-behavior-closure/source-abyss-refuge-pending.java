package privateqa.wild275;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

@Mod("riftwild275qa") public final class Wild275Observer{
 final BlockPos REFUGE=new BlockPos(358,39,-538), OUTSIDE=new BlockPos(366,39,-543), OPEN=new BlockPos(320,40,-560);
 final String[] IDS={"abyss_stalker","lantern_jelly","wreck_hermit"}; ServerLevel w;ServerPlayer p;EmbeddedChannel wire;int stage,age,tick;boolean active;Mob stalker,jelly,hermit,boss;int[] light; final Set<UUID> drops=new HashSet<>();float hp0;Set<Integer> phases=new TreeSet<>();double minDist;
 public Wild275Observer(){if(Boolean.getBoolean("riftwild275qa")){var b=MinecraftForge.EVENT_BUS;b.addListener(this::start);b.addListener(this::tick);b.addListener(this::loot);}}
 void out(String s){System.out.println("WILD275_NATIVE "+s);}
 void start(ServerStartedEvent e){var s=e.getServer();if(!s.getWorldPath(LevelResource.ROOT).toString().contains("Synthetic"))throw new IllegalStateException("private QA only");w=s.overworld();p=new ServerPlayer(s,w,new GameProfile(UUID.fromString("6b458fee-ded2-4a59-80be-c3617df4e275"),"AbyssCounterObserver"));Connection c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();s.getPlayerList().placeNewPlayer(c,p);p.setGameMode(GameType.SURVIVAL);p.getInventory().clearContent();p.removeAllEffects();w.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,s);visit(REFUGE);p.setItemInHand(InteractionHand.MAIN_HAND,net.minecraft.world.item.alchemy.PotionUtils.setPotion(new ItemStack(Items.POTION),net.minecraft.world.item.alchemy.Potions.LONG_WATER_BREATHING));var potion=p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);out("ABYSS_COUNTER_TEST_SUPPLY actualRealPotionUse="+potion+" controlled health recovery allowed for separate attack observations");active=true;}
 void visit(BlockPos q){p.teleportTo(w,q.getX()+.5,q.getY(),q.getZ()+.5,Set.of(),0,0);p.setDeltaMovement(Vec3.ZERO);w.getChunkSource().move(p);}
 void drain(){wire.runPendingTasks();wire.runScheduledPendingTasks();for(int i=0;i<2048;i++){Object x=wire.readOutbound();if(x==null)break;if(x instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));else if(x instanceof ClientboundPlayerPositionPacket pp)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(pp.getId()));ReferenceCountUtil.release(x);}}
 Mob spawn(String id,BlockPos q){Mob m=(Mob)net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES.getValue(new net.minecraft.resources.ResourceLocation("riftstrata",id)).create(w);m.moveTo(q.getX()+.5,q.getY(),q.getZ()+.5,0,0);if(!w.addFreshEntity(m))throw new IllegalStateException(id);return m;}
 int phase(Mob m){try{var f=m.getClass().getDeclaredField("PHASE");f.setAccessible(true);return m.getEntityData().get((net.minecraft.network.syncher.EntityDataAccessor<Integer>)f.get(null));}catch(Exception e){return -1;}}
 int[] lights(){return new int[]{w.getBrightness(LightLayer.BLOCK,OPEN),w.getBrightness(LightLayer.BLOCK,OPEN.north()),w.getBrightness(LightLayer.BLOCK,OPEN.south()),w.getBrightness(LightLayer.BLOCK,OPEN.east()),w.getBrightness(LightLayer.BLOCK,OPEN.west())};}
 void loot(net.minecraftforge.event.entity.living.LivingDropsEvent e){if(e.getEntity().level()!=w||e.getSource().getEntity()!=p)return;String id=net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES.getKey(e.getEntity().getType()).getPath();if(!Arrays.asList(IDS).contains(id))return;drops.add(e.getEntity().getUUID());out("ABYSS_COUNTER_REAL_LOOT id="+id+" uuid="+e.getEntity().getUUID()+" items="+e.getDrops().stream().map(x->x.getItem().toString()).toList());}
 void end(String why){out("ABYSS_COUNTER_END "+why);active=false;w.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(true,w.getServer());w.getServer().setDifficulty(Difficulty.NORMAL,true);w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();out("COMPLETE_FOR_STOP");}
 void stage(int v){stage=v;age=0;}
 void tick(TickEvent.LevelTickEvent e){if(!active||e.phase!=TickEvent.Phase.END||e.level!=w)return;try{tick++;age++;drain();p.setDeltaMovement(Vec3.ZERO);p.doTick();if(tick%20==0){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));w.getChunkSource().move(p);}if(!p.isAlive()||tick>1800){end("timeout/death stage="+stage);return;}if(!w.isPositionEntityTicking(p.blockPosition()))return;
 if(stage==0&&age>=80){if(!p.hasEffect(net.minecraft.world.effect.MobEffects.WATER_BREATHING)){end("test supply potion did not activate");return;}stalker=spawn("abyss_stalker",OUTSIDE);hp0=p.getHealth();phases.clear();minDist=99;out("ABYSS_COUNTER_FLOODED_REFUGE start actualUnderwater="+p.isUnderWater()+" normal="+w.getDifficulty()+" realNativeBlock="+w.getBlockState(REFUGE.above(5))+" allowed="+SpawnPlacements.checkSpawnRules(stalker.getType(),w,MobSpawnType.NATURAL,REFUGE,w.getRandom())+" controlledSpawn="+stalker.getUUID());stage(1);return;}
 if(stage==1){phases.add(phase(stalker));minDist=Math.min(minDist,stalker.distanceTo(p));if(age>=100){out("ABYSS_COUNTER_REFUGE_RESULT underwater="+p.isUnderWater()+" hp="+hp0+"->"+p.getHealth()+" actualPhases="+phases+" minDistance="+minDist+" alive="+stalker.isAlive());stalker.discard();visit(OPEN);p.setHealth(20);p.getInventory().clearContent();p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_SWORD));stage(2);return;}}
 if(stage==2&&age>=80){light=lights();jelly=spawn("lantern_jelly",OPEN.east(2));hermit=spawn("wreck_hermit",OPEN.west(2));stalker=spawn("abyss_stalker",OPEN.north(4));boss=spawn("eidolon_wyrm",OPEN.south(8));out("ABYSS_COUNTER_BOSS_COEXIST start="+boss.getUUID()+" ecology="+List.of(jelly.getUUID(),hermit.getUUID(),stalker.getUUID())+" blockLightBefore="+Arrays.toString(light));stage(3);return;}
 if(stage==3){if(p.getHealth()<7)p.setHealth(20);if(age>=100){out("ABYSS_COUNTER_BOSS_RESULT actualBossAlive="+boss.isAlive()+" actualBossTicks="+boss.tickCount+" ecologyAlive="+List.of(jelly.isAlive(),hermit.isAlive(),stalker.isAlive())+" ecologyTicks="+List.of(jelly.tickCount,hermit.tickCount,stalker.tickCount)+" nativeLightAfter="+Arrays.toString(lights())+" sameBlockLight="+Arrays.equals(light,lights()));if(boss.isAlive())boss.discard();stage(4);return;}}
 if(stage>=4&&stage<=6){Mob m=stage==4?stalker:stage==5?jelly:hermit;if(p.getHealth()<7)p.setHealth(20);if(!m.isAlive()||age>=280){out("ABYSS_COUNTER_KILL id="+IDS[stage-4]+" dead="+!m.isAlive()+" actualLootEvent="+drops.contains(m.getUUID()));stage(stage+1);return;}if(age%18==0){visit(m.blockPosition().offset(1,0,0));p.attack(m);}return;}
 if(stage==7&&age>=20){stalker=spawn("abyss_stalker",OPEN.north(4));jelly=spawn("lantern_jelly",OPEN.east(2));hermit=spawn("wreck_hermit",OPEN.west(2));w.getServer().setDifficulty(Difficulty.PEACEFUL,true);stage(8);return;}
 if(stage==8&&age>=40){out("ABYSS_COUNTER_PEACE actualDifficulty="+w.getDifficulty()+" hostileAlive="+stalker.isAlive()+" passiveJelly="+jelly.isAlive()+" passiveHermit="+hermit.isAlive());end("completed controlled refuge, light, coexist, drops and Peaceful observations");}
 }catch(Throwable x){x.printStackTrace();end("FAIL "+x);}}
}
