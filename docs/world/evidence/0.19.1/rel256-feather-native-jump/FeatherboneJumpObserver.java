package privateqa.wild275;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
@Mod("riftwild275qa") public final class FeatherboneJumpObserver {
 static final String[] CASES={"A-empty","B-featherbone","A-shield"};
 static final UUID PLAYER=UUID.fromString("98ca706d-6a35-4ea7-83a8-002560000256");
 ServerLevel w; ServerPlayer p; Connection connection; EmbeddedChannel wire; BlockPos base; int phase=-1,worldAge,phaseAge,stable,flight,apexAt,jumpsBefore,playerTicks; boolean active,flying,lifted; double y0,apex; long previousGameTime=-1; int previousPlayerAge=-1; final List<Double> yTrace=new ArrayList<>(),vTrace=new ArrayList<>(); final List<Result> results=new ArrayList<>();
 record Result(String id,double gravity,double height,int ticks,int apexAt,int descent,double firstDescentVelocity,double thirdDescentVelocity,float hp,int jumpDelta){}
 public FeatherboneJumpObserver(){if(Boolean.getBoolean("riftwild275qa")){var b=MinecraftForge.EVENT_BUS;b.addListener(this::start);b.addListener(this::tick);b.addListener(this::playerTick);}}
 static void out(String s){System.out.println("WILD275_NATIVE FEATHER256 "+s);}
 void start(ServerStartedEvent e){var s=e.getServer();if(!s.getWorldPath(LevelResource.ROOT).toString().contains("Synthetic"))throw new IllegalStateException("private isolated world only");w=s.overworld();w.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,s);base=w.getSharedSpawnPos().atY(180);p=new ServerPlayer(s,w,new GameProfile(PLAYER,"FeatherJumpQA"));connection=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(connection);connection.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();s.getPlayerList().placeNewPlayer(connection,p);p.setGameMode(GameType.SURVIVAL);p.getInventory().clearContent();w.getChunkSource().move(p);active=true;out("START actualNativeServerPlayer=true uuid="+p.getUUID()+" seed="+w.getSeed()+" oneDoTickPerRealLevelTick=true connectionNotManagerTicked="+!s.getConnection().getConnections().contains(connection)+" fixtureControlledPlatform=true");}
 void playerTick(TickEvent.PlayerTickEvent event){if(active&&event.player==p&&event.phase==TickEvent.Phase.END)playerTicks++;}
 void drain(){wire.runPendingTasks();wire.runScheduledPendingTasks();for(int i=0;i<4096;i++){Object x=wire.readOutbound();if(x==null)break;if(x instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));else if(x instanceof ClientboundPlayerPositionPacket a)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(a.getId()));ReferenceCountUtil.release(x);}}
 double gravity(){return p.getAttributeValue(ForgeMod.ENTITY_GRAVITY.get());}
 int jumps(){return p.getStats().getValue(Stats.CUSTOM.get(Stats.JUMP));}
 void choose(){phase++;phaseAge=stable=flight=apexAt=0;flying=lifted=false;yTrace.clear();vTrace.clear();if(phase>=CASES.length){boolean ok=results.size()==3;var a=results.get(0);var b=results.get(1);var c=results.get(2);ok&=Math.abs(a.gravity-.08)<1e-6&&Math.abs(b.gravity-.052)<1e-6&&Math.abs(c.gravity-.08)<1e-6&&b.height>a.height+.2&&b.ticks>a.ticks&&b.descent>a.descent&&Math.abs(b.thirdDescentVelocity)<Math.abs(a.thirdDescentVelocity)&&Math.abs(a.height-c.height)<.002&&a.ticks==c.ticks&&a.jumpDelta==1&&b.jumpDelta==1&&c.jumpDelta==1;out("COMPARISON actualA="+a+" actualB="+b+" actualA2="+c+" nativeTrajectoryComparison="+ok+" noMidAirIntervention=true");finish(ok?"PASS_native_aba":"HOLD_native_trajectory_mismatch");return;}ItemStack stack=phase==0?ItemStack.EMPTY:phase==2?new ItemStack(Items.SHIELD):new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation("riftstrata","rift_featherbone")));p.setItemInHand(InteractionHand.OFF_HAND,stack);out("EQUIP case="+CASES[phase]+" stack="+stack+" pos="+p.position()+" health="+p.getHealth());}
 void floor(){for(int x=-3;x<=3;x++)for(int z=-3;z<=3;z++){w.setBlockAndUpdate(base.offset(x,0,z),Blocks.STONE.defaultBlockState());for(int y=1;y<=9;y++)w.setBlockAndUpdate(base.offset(x,y,z),Blocks.AIR.defaultBlockState());}p.teleportTo(w,base.getX()+.5,base.getY()+1,base.getZ()+.5,Set.of(),0,0);w.getChunkSource().move(p);out("PLATFORM_INITIAL_POSITIONING oneOnly=true floor="+base+" ceilingAir="+w.getBlockState(base.above(7))+" actualStone="+w.getBlockState(base));choose();}
 void tick(TickEvent.LevelTickEvent e){if(!active||e.phase!=TickEvent.Phase.END||e.level!=w)return;try{worldAge++;drain();if(phase<0){if(worldAge>=100&&w.isPositionEntityTicking(base))floor();return;}long now=w.getGameTime();if(previousGameTime>=0&&now!=previousGameTime+1){finish("HOLD_duplicate_or_skipped_real_level_tick");return;}previousGameTime=now;if(w.getServer().getConnection().getConnections().contains(connection)||!p.isControlledByLocalInstance()||p.isSpectator()||p.isCreative()||p.getAbilities().flying||p.isSprinting()||!p.getActiveEffects().isEmpty()){finish("HOLD_not_identical_native_survival_conditions");return;}// ServerLevel.tickNonPassenger has already advanced the entity tickCount.
 // The genuine Player.tick inside doTick does not increment tickCount again.
 int before=p.tickCount,count=playerTicks;if(previousPlayerAge>=0&&before!=previousPlayerAge+1){finish("HOLD_nonconsecutive_native_entity_tick");return;}previousPlayerAge=before;p.doTick();if(p.tickCount!=before||playerTicks-count!=1){out("TICK_FAULT unexpectedExtraEntityTickDelta="+(p.tickCount-before)+" forgeEndDelta="+(playerTicks-count));finish("HOLD_not_exactly_one_native_player_tick");return;}drain();phaseAge++;if(!p.isAlive()||w.getBlockState(base)!=Blocks.STONE.defaultBlockState()||Math.abs(p.getX()-(base.getX()+.5))>.02||Math.abs(p.getZ()-(base.getZ()+.5))>.02){finish("HOLD_uncontrolled_path_or_death");return;}
  if(!flying){double expect=phase==1?.052:.08;if(p.onGround()&&Math.abs(p.getY()-(base.getY()+1))<.002&&Math.abs(gravity()-expect)<1e-6&&Math.abs(p.getDeltaMovement().y)<.1)stable++;else stable=0;if(stable>=5){flying=true;y0=p.getY();apex=0;apexAt=0;jumpsBefore=jumps();p.jumpFromGround();yTrace.add(0.0);vTrace.add(p.getDeltaMovement().y);out("JUMP_NATIVE case="+CASES[phase]+" worldTick="+now+" y0="+y0+" gravity="+gravity()+" actualJumpVelocity="+p.getDeltaMovement().y+" jumpStatDelta="+(jumps()-jumpsBefore)+" effects="+p.getActiveEffects().size());}else if(phaseAge>80){finish("HOLD_equipment_or_ground_not_ready gravity="+gravity()+" ground="+p.onGround()+" y="+p.getY());}return;}
  flight++;double y=p.getY()-y0;double v=p.getDeltaMovement().y;yTrace.add(y);vTrace.add(v);if(y>apex){apex=y;apexAt=flight;}if(y>.05)lifted=true;out("TRAJECTORY case="+CASES[phase]+" step="+flight+" worldTick="+now+" playerTick="+p.tickCount+" y="+p.getY()+" relativeY="+y+" nativeVelocityY="+v+" gravity="+gravity()+" ground="+p.onGround()+" health="+p.getHealth());
  if(lifted&&p.onGround()&&Math.abs(y)<.002){double first= vTrace.get(Math.min(apexAt+1,vTrace.size()-1)),third=vTrace.get(Math.min(apexAt+3,vTrace.size()-1));var r=new Result(CASES[phase],gravity(),apex,flight,apexAt,flight-apexAt,first,third,p.getHealth(),jumps()-jumpsBefore);results.add(r);out("RESULT "+r+" actualYTrace="+yTrace+" nativeVelocityTrace="+vTrace);choose();return;}if(flight>80)finish("HOLD_jump_no_natural_landing");
 }catch(Throwable x){x.printStackTrace();finish("HOLD_exception "+x);}}
 void finish(String why){out("END reason="+why+" cases="+results.size()+" sameUuid="+p.getUUID()+" pHealth="+p.getHealth()+" actualNativePlayerTicks="+playerTicks);active=false;w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();out("COMPLETE_FOR_STOP");}
}
