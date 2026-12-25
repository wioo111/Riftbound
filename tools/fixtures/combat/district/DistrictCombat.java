package privateqa.district;

import com.google.gson.*;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.*;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.server.level.*;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.*;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.player.EntityItemPickupEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/** Never ship. No entity creation outside test player; no change to resident, terrain, loot or air.
 * Reads cold.py's copy-specific receipt. Reaches the source through normal server tick/player tracking.
 */
@Mod("districtcombatqa")
public final class DistrictCombat {
    static final UUID ACTOR=UUID.fromString("337d0000-0000-4000-8000-000000000001");
    ServerLevel w; ServerPlayer p; EmbeddedChannel wire; Mob victim; UUID victimId;
    boolean hermit,armed,active,hadWarningSound,hadWarningPhase,creditedDeath,seenRemoved;
    int ticks,attacks,successfulSwordHits,lastAttack=-1000,deathAt=-1,warnAt=-1,soundAt=-1,combatPhase=-1;
    int quantity; float beforeHp=Float.NaN,finalDamage,previousLoss,loss;
    String food;
    Path output;
    final Map<UUID,Integer> drops=new LinkedHashMap<>();
    final Set<UUID> requested=new HashSet<>();
    final List<String> timeline=new ArrayList<>();
    final List<Float> swordHits=new ArrayList<>();
    static void need(boolean b,String why){if(!b)throw new IllegalStateException(why);}
    void row(String text){timeline.add(ticks+":"+text);System.out.println("DISTRICT_COMBAT "+ticks+" "+text);}
    public DistrictCombat(){
        if(Boolean.getBoolean("districtcombat.donor")){need(System.getProperty("districtcombat.receipt")==null,"choose only one private fixture mode");new MarineDonor();return;}
        if(System.getProperty("districtcombat.receipt")==null)return;
        var bus=MinecraftForge.EVENT_BUS;
        bus.addListener(this::start);bus.addListener(this::tick);bus.addListener(EventPriority.LOWEST,this::damage);
        bus.addListener(EventPriority.LOWEST,this::death);bus.addListener(EventPriority.LOWEST,this::drop);bus.addListener(EventPriority.LOWEST,this::pickup);
    }
    void start(ServerStartedEvent evt){
        try{
            var srv=evt.getServer();var receipt=Path.of(System.getProperty("districtcombat.receipt")).toRealPath();
            var r=JsonParser.parseString(Files.readString(receipt)).getAsJsonObject();
            var folder=srv.getWorldPath(LevelResource.ROOT).toRealPath();
            need(folder.getFileName().toString().startsWith("RiftResidentQA-")&&folder.equals(Path.of(r.get("copy").getAsString()).toRealPath())
                &&!folder.equals(Path.of(r.get("donor").getAsString()).toRealPath()),"refuse nonfixture world");
            output=receipt.resolveSibling(receipt.getFileName()+".warm.json");
            need(!Files.exists(output),"previous warm record; do not overwrite");
            w=srv.overworld();need(w.getSeed()==r.get("seed").getAsLong()&&w.getDifficulty()==Difficulty.NORMAL&&w.getForcedChunks().isEmpty()
                &&w.players().isEmpty()&&!Files.exists(folder.resolve("playerdata/"+ACTOR+".dat")),"fresh QA actor; ordinary case");
            need(w.getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT),"native drops disabled");
            String name=r.get("case").getAsString();need(name.equals("hermit")||name.equals("stalker"),"unexpected case");hermit=name.equals("hermit");
            food=hermit?"riftstrata:raw_crab":"riftstrata:raw_shark";
            need(r.get("residents").getAsJsonObject().size()==15&&r.get("actor").getAsString().equals(ACTOR.toString())&&food.equals(r.get("expectedFood").getAsString()),"case identity");
            var root=r.get("root").getAsJsonArray();
            var key="riftstrata:abyss/district:"+w.getSeed()+":"+root.get(0).getAsInt()+":"+root.get(1).getAsInt()+":riftstrata:abyss/district/body_"+(hermit?"market":"archive")+(r.get("layout").getAsString().equals("full")?"_full":"")+":0";
            victimId=UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8));
            need(victimId.toString().equals(r.get("victim").getAsString()),"donor/selected UUID");
            var xyz=r.getAsJsonObject("residents").getAsJsonObject(victimId.toString()).getAsJsonArray("pos");
            var at=new Vec3(xyz.get(0).getAsDouble()+(hermit?1.5:3.0),xyz.get(1).getAsDouble(),xyz.get(2).getAsDouble());
            p=new ServerPlayer(srv,w,new GameProfile(ACTOR,"DistrictQA"));
            p.moveTo(at.x,at.y,at.z,90,0);
            var conn=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(conn);conn.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();
            srv.getPlayerList().placeNewPlayer(conn,p);srv.getConnection().getConnections().add(conn);
            need(p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&p.getInventory().isEmpty(),"new native Survival actor and normal inventory");
            p.teleportTo(w,at.x,at.y,at.z,90,0); // single disclosed setup; never teleports a wandering target
            p.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.IRON_HELMET));p.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.IRON_CHESTPLATE));
            p.setItemSlot(EquipmentSlot.LEGS,new ItemStack(Items.IRON_LEGGINGS));p.setItemSlot(EquipmentSlot.FEET,new ItemStack(Items.IRON_BOOTS));
            p.getInventory().setItem(0,new ItemStack(Items.IRON_SWORD));p.getInventory().selected=0;
            need(p.getActiveEffects().isEmpty()&&p.getArmorValue()==15&&p.getHealth()==20,"unenchanted full iron at normal health");
            boolean before=w.getGameRules().getBoolean(GameRules.RULE_NATURAL_REGENERATION);
            w.getGameRules().getRule(GameRules.RULE_NATURAL_REGENERATION).set(false,srv);
            active=true;row("isolated copy: controlled actor position="+at+", regeneration "+before+" -> false, no other rules altered");
        }catch(Exception ex){if(w!=null){row("HOLD setup "+ex);w.getServer().halt(false);}else throw new IllegalStateException(ex);}
    }
    @SuppressWarnings("unchecked")
    int phase()throws Exception{
        var f=victim.getClass().getDeclaredField("PHASE");f.setAccessible(true);
        return victim.getEntityData().get((EntityDataAccessor<Integer>)f.get(null));
    }
    void drain(){
        wire.runPendingTasks();wire.runScheduledPendingTasks();
        Object m;while((m=wire.readOutbound())!=null)try{
            if(m instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));
            else if(m instanceof ClientboundPlayerPositionPacket k)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(k.getId()));
            else if(m instanceof ClientboundSoundPacket k&&victim!=null){
                var expected=hermit?"riftstrata:wreck_hermit_claw":"riftstrata:abyss_stalker.rumble";
                if(k.getSound().value().getLocation().toString().equals(expected)&&Math.abs(k.getPitch()-(hermit?1.32F:.92F))<.01
                    &&victim.distanceToSqr(k.getX(),k.getY(),k.getZ())<1.0){hadWarningSound=true;soundAt=ticks;row("warning packet "+expected+" at "+k.getX()+","+k.getY()+","+k.getZ());}
            }
        }finally{ReferenceCountUtil.release(m);}
    }
    void damage(LivingDamageEvent e){
        if(!active||e.isCanceled()||p==null)return;
        if(e.getEntity()==p){
            if(victim==null||e.getSource().getEntity()!=victim||e.getSource().getDirectEntity()!=victim||!e.getSource().is(DamageTypes.MOB_ATTACK)
                ||!armed||!hadWarningPhase||!hadWarningSound||ticks-warnAt>45||ticks-soundAt>45||!Float.isNaN(beforeHp)||p.isBlocking()
                ||p.getAbsorptionAmount()!=0||p.getArmorValue()!=15){hold("uncontrolled or untelegraphed injury "+e.getSource());return;}
            beforeHp=p.getHealth();finalDamage=e.getAmount();row("CONTACT before="+beforeHp+" postArmorEvent="+finalDamage+" armor="+p.getArmorValue());
        }
        if(e.getEntity()==victim){
            if(e.getSource().getEntity()!=p||e.getSource().getDirectEntity()!=p||!e.getSource().is(DamageTypes.PLAYER_ATTACK)||attacks<1||loss<=0){hold("unexpected injury to donor resident");return;}
            successfulSwordHits++;swordHits.add(e.getAmount());row("native sword damage="+e.getAmount());
        }
    }
    void death(LivingDeathEvent e){
        if(active&&victim!=null&&e.getEntity()==victim){
            if(e.isCanceled()||e.getSource().getEntity()!=p||e.getSource().getDirectEntity()!=p||successfulSwordHits<1||creditedDeath){hold("uncredited/double death");return;}
            creditedDeath=true;deathAt=ticks;row("credited player death UUID="+victimId);
        }
    }
    void drop(LivingDropsEvent e){
        if(!active||victim==null||e.getEntity()!=victim||e.isCanceled())return;
        if(e.getSource().getEntity()!=p||!e.isRecentlyHit()){hold("uncredited drops");return;}
        for(var item:e.getDrops())if(food.equals(String.valueOf(ForgeRegistries.ITEMS.getKey(item.getItem().getItem())))){
            if(drops.putIfAbsent(item.getUUID(),item.getItem().getCount())!=null){hold("duplicate offered drop");return;}
            row("offered "+item.getUUID()+" "+food+" x"+item.getItem().getCount());
        }
    }
    void pickup(EntityItemPickupEvent e){
        if(active&&e.getEntity()==p&&!e.isCanceled()&&drops.containsKey(e.getItem().getUUID())){
            var id=e.getItem().getUUID();requested.add(id);row("native pickup request "+id);
        }
    }
    void moveTo(Vec3 dest,double speed){
        Vec3 here=p.position(),v=dest.subtract(here);if(v.lengthSqr()<.04)return;
        Vec3 next=here.add(v.normalize().scale(Math.min(speed,v.length())));
        if(!w.hasChunkAt(BlockPos.containing(next)))return;
        p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(next.x,next.y,next.z,false));
    }
    void tick(TickEvent.LevelTickEvent e){
        if(!active||e.phase!=TickEvent.Phase.END||e.level!=w)return;
        try{
            ticks++;drain();
            need(ticks<=360&&p.isAlive()&&p.getHealth()>0&&p.getActiveEffects().isEmpty()&&!p.isBlocking()&&!p.isCreative()&&!p.isSpectator()
                &&w.getForcedChunks().isEmpty(),"native timeout/contamination: hp="+p.getHealth()+" air="+p.getAirSupply());
            if(victim==null){
                if(!(w.getEntity(victimId) instanceof Mob m)||m.tickCount<1||!w.isPositionEntityTicking(m.blockPosition()))return;
                need(m.isAlive()&&!m.isRemoved()&&m.isPersistenceRequired()&&!m.isNoAi()&&m.getHealth()==m.getMaxHealth()&&m.isInWater()
                    &&(hermit?"riftstrata:wreck_hermit":"riftstrata:abyss_stalker").equals(String.valueOf(ForgeRegistries.ENTITY_TYPES.getKey(m.getType()))),
                    "invalid source resident at first live observation");
                victim=m;row("owned living donor UUID="+m.getUUID()+" at="+m.position());
            }
            if(!armed){
                if(!w.isPositionEntityTicking(victim.blockPosition())||!p.isUnderWater())return;
                need(p.hasLineOfSight(victim)&&p.distanceToSqr(victim)<25&&p.getHealth()==20,"fixed initial line-of-sight or distance failed");
                armed=true;row("armed true age="+victim.tickCount+" serverClock="+w.getGameTime());
            }
            if(!Float.isNaN(beforeHp)){
                float measured=beforeHp-p.getHealth();need(measured>0&&Math.abs(measured-finalDamage)<.011,"event vs real health delta "+measured+"/"+finalDamage);
                need(measured>=2&&measured<=4,"ordinary iron hit outside 2..4 HP: "+measured);
                if(loss==0)loss=measured;previousLoss=measured;beforeHp=Float.NaN;row("actual iron HP loss="+measured);
            }
            if(!victim.isDeadOrDying()){
                int field=phase();if(field!=combatPhase){row("phase "+combatPhase+" -> "+field);combatPhase=field;}
                if(field==(hermit?4:2)){hadWarningPhase=true;warnAt=ticks;}
                // Before the first measured hit keep the actor at its current normal swimming position.
                if(loss>0){
                    if(!p.hasLineOfSight(victim)||p.distanceTo(victim)>2.25)moveTo(victim.position(),.12);
                    else if(ticks-lastAttack>=14&&p.getAttackStrengthScale(.5F)>=.98F){
                        need(p.getMainHandItem().is(Items.IRON_SWORD),"kit changed");
                        lastAttack=ticks;attacks++;p.connection.handleInteract(ServerboundInteractPacket.createAttackPacket(victim,false));
                        row("ordinary attack packet "+attacks+" distance="+p.distanceTo(victim));
                    }
                }
            }
            if(creditedDeath){
                int elapsed=ticks-deathAt;
                if(victim.isRemoved()){
                    need(victim.getRemovalReason()==Entity.RemovalReason.KILLED,"nondeath removal");
                    if(w.getEntity(victimId)==null)seenRemoved=true;
                }
                need(seenRemoved||elapsed<=45,"native corpse never reached KILLED cleanup: deathTime="+victim.deathTime);
                if(!drops.isEmpty()){
                    for(UUID id:drops.keySet())if(w.getEntity(id) instanceof ItemEntity item){moveTo(item.position(),.12);break;}
                    quantity=0;for(ItemStack stack:p.getInventory().items)
                        if(food.equals(String.valueOf(ForgeRegistries.ITEMS.getKey(stack.getItem()))))quantity+=stack.getCount();
                }
                int offered=drops.values().stream().mapToInt(Integer::intValue).sum();
                if(seenRemoved&&elapsed>=21&&quantity==offered&&offered>=1&&offered<=(hermit?2:3)&&requested.containsAll(drops.keySet())
                    &&drops.keySet().stream().allMatch(id->w.getEntity(id)==null)){
                    need(p.getMainHandItem().getDamageValue()>0,"no actual sword wear");
                    var result=new JsonObject();result.addProperty("case",hermit?"hermit":"stalker");result.addProperty("actor",ACTOR.toString());
                    result.addProperty("victim",victimId.toString());result.addProperty("food",food);result.addProperty("picked",quantity);
                    result.addProperty("removed",victim.getRemovalReason().name());result.addProperty("seenRemoved",true);result.addProperty("creditedDeath",true);
                    result.addProperty("naturalPickup",true);result.addProperty("attackPackets",attacks);result.addProperty("authoredWarning",hadWarningPhase&&hadWarningSound);
                    result.addProperty("contactHpLoss",loss);result.addProperty("lastContactHpLoss",previousLoss);result.addProperty("lastDamageAmount",finalDamage);
                    var gson=new GsonBuilder().setPrettyPrinting().create();result.add("dropUuids",gson.toJsonTree(drops.keySet()));
                    result.add("swordHits",gson.toJsonTree(swordHits));result.add("timeline",gson.toJsonTree(timeline));
                    w.getServer().getPlayerList().saveAll();w.getServer().saveEverything(true,true,true);
                    Files.writeString(output,gson.toJson(result),StandardOpenOption.CREATE_NEW);
                    active=false;row("WARM ONLY: cold re-open still required");w.getServer().halt(false);
                }
                need(elapsed<=110,"no native pickup/cleanup by deadline");
            }
        }catch(Exception ex){hold(ex.toString());}
    }
    void hold(String message){if(!active)return;active=false;row("HOLD "+message);w.getServer().halt(false);}
}
