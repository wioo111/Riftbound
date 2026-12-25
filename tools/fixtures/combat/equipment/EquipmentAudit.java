package privateqa.equipment;

import com.google.gson.*;
import com.mojang.authlib.GameProfile;
import dev.riftstrata.progression.PlayerProgression;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.network.*;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/** Deliberately controlled server-only audit. Never bundles in production. All attacks/use/release
 * use vanilla player packet handlers. A fresh private floor, kit and no-AI stock targets are test setup.
 * During sampling neither victim health, invulnerability, mana, cooldown nor damage is rewritten. */
@Mod("equipmentauditqa")
public final class EquipmentAudit {
    private static final UUID PLAYER=UUID.fromString("337d0000-0000-4000-8000-00000000f334");
    private static final String ROOT="riftstrata:";
    private static final String[] MELEE={"minecraft:iron_sword","minecraft:diamond_sword","minecraft:netherite_sword",ROOT+"rimeblade",ROOT+"nameless_dagger",ROOT+"ash_oath_sword",ROOT+"funeral_bell_axe",ROOT+"gravedigger_shovel"};
    private static final String[] RANGED={"minecraft:bow","minecraft:crossbow",ROOT+"pale_hunter_bow",ROOT+"nightwatch_crossbow",ROOT+"amethyst_staff",ROOT+"starlight_staff",ROOT+"prism_lance"};
    private static final String[] RELICS={"blind_eye","ash_pocket_watch","hunter_finger","silent_copper_bell","drowned_heart","rift_featherbone","blood_rosary","old_king_seal","miners_lamp","star_fragment","iron_coffin_nail","hollow_mask"};
    record Trial(String id,String weapon,String mode,String armor,double distance,int charge,int window,String enchant,String ammo,String offhand,boolean moving,boolean kill){}
    record PendingDamage(int tick,float proposed,String source,String direct){}
    ServerLevel w;ServerPlayer p;Connection conn;EmbeddedChannel wire;Mob victim;Trial current;Path dir;
    final List<Trial> plan=new ArrayList<>();final List<PendingDamage> pending=new ArrayList<>();final List<JsonObject> output=new ArrayList<>();
    final Map<UUID,Projectile> shots=new LinkedHashMap<>();final Set<UUID> impacted=new HashSet<>();final Set<UUID> hitVictim=new HashSet<>();
    final List<Float> liveLoss=new ArrayList<>();final List<JsonObject> shotData=new ArrayList<>(),damageTrace=new ArrayList<>();double maxLateral;int index=-1,tick,age,startWait,seq,attacks,castCount,releaseAt,netHit,firstHit=-1,killTime=-1;int used,wear,initialArrows,initialArmorWear;
    float before,lastHp,initialMana,manaSpent,ten,thirty;boolean active,sampling,defense,crouchProof;
    Vec3 at,targetAt;Item currentItem;String profile=System.getProperty("equipmentqa.profile","");
    static void need(boolean b,String why){if(!b)throw new IllegalStateException(why);}
    static void log(String v){System.out.println("EQUIPMENT_QA "+v);}
    static Item item(String key){var v=ForgeRegistries.ITEMS.getValue(new ResourceLocation(key));need(v!=null&&v!=Items.AIR,"missing registered item "+key);return v;}
    static Enchantment enchant(String key){var v=ForgeRegistries.ENCHANTMENTS.getValue(new ResourceLocation(key));need(v!=null,"missing enchantment "+key);return v;}
    public EquipmentAudit(){if(!Set.of("pulse","long","defense").contains(profile))return;var b=MinecraftForge.EVENT_BUS;b.addListener(this::start);b.addListener(this::tick);b.addListener(EventPriority.LOWEST,this::damage);b.addListener(EventPriority.LOWEST,this::born);b.addListener(EventPriority.LOWEST,this::impact);}
    void plan(){
        // Deliberately fixed before results. Pulse tests every main weapon plus native armor/launch controls;
        // long tests keep native recovery, cooldown and ammo for 10/30 seconds and separately time kills.
        if(profile.equals("defense")){
            for(String armor:List.of("none","iron","diamond","netherite","iron_prot2"))for(String hand:List.of("none",ROOT+"iron_coffin_nail",ROOT+"hollow_mask",ROOT+"old_king_seal","minecraft:shield"))
                plan.add(new Trial("def-"+armor+"-"+hand,"minecraft:iron_sword","incoming",armor,1.6,0,80,"none","minecraft:arrow",hand,false,false));
            for(String r:RELICS)plan.add(new Trial("offhand-"+r,"minecraft:iron_sword","relic","iron",1.6,0,60,"none","minecraft:arrow",ROOT+r,false,false));
            plan.add(new Trial("ward-iron",ROOT+"lunar_ward","ward","iron",1.6,0,100,"none","minecraft:arrow","none",false,false));return;
        }
        for(String armor:List.of("none","iron")){
            for(String n:MELEE)caseOf(n,"melee",armor,1.6,0,"none","minecraft:arrow",false);
            for(String n:RANGED){String mode=n.endsWith("crossbow")?"crossbow":n.endsWith("bow")?"bow":"cast";caseOf(n,mode,armor,6,20,"none","minecraft:arrow",false);}
            caseOf(ROOT+"rimeblade","cone",armor,5,0,"none","minecraft:arrow",false);
            caseOf(ROOT+"rimeblade","empowered",armor,8,0,"none","minecraft:arrow",false);
            for(String a:List.of("silverlight_arrow","armor_piercing_arrow","ringing_arrow"))for(String n:List.of(ROOT+"pale_hunter_bow",ROOT+"nightwatch_crossbow"))caseOf(n,n.endsWith("crossbow")?"crossbow":"bow",armor,8,20,"none",ROOT+a,false);
            for(String n:List.of("corrosion_bottle","frost_bottle","holy_salt_bottle","deep_well_staff"))caseOf(ROOT+n,n.endsWith("staff")?"support":"bottle",armor,4,0,"none","minecraft:arrow",false);
        }
        for(String n:List.of("minecraft:bow",ROOT+"pale_hunter_bow"))for(int range:new int[]{6,14,22})for(int charge:new int[]{8,20})for(boolean moving:new boolean[]{false,true})
            caseOf(n,"bow","iron",range,charge,"minecraft:power", "minecraft:arrow",moving);
        for(String n:List.of("minecraft:crossbow",ROOT+"nightwatch_crossbow"))for(String en:List.of("minecraft:multishot","minecraft:piercing","minecraft:quick_charge"))caseOf(n,"crossbow","iron",9,20,en,"minecraft:arrow",false);
        for(String n:List.of(ROOT+"amethyst_staff",ROOT+"starlight_staff",ROOT+"prism_lance")){if(n.endsWith("prism_lance")&&Boolean.getBoolean("equipmentqa.legacyPrism"))continue;caseOf(n,"cast","iron",8,0,ROOT+"mana_power","minecraft:arrow",false);}
    }
    void caseOf(String n,String mode,String armor,double dist,int charge,String e,String ammo,boolean moving){
        String id="c"+plan.size()+"_"+n+"_"+mode+"_"+armor;int duration=profile.equals("long")?600:mode.equals("crossbow")?100:mode.equals("bottle")?65:mode.equals("bow")?80:50;
        plan.add(new Trial(id,n,mode,armor,dist,charge,duration,e,ammo,"none",moving,false));
        if(profile.equals("long")&&List.of("cast","bow","crossbow","melee","cone").contains(mode))plan.add(new Trial(id+"_kill",n,mode,armor,dist,charge,600,e,ammo,"none",moving,true));
    }
    void inventoryReport()throws Exception {
        var entries=new JsonArray();var list=ForgeRegistries.ITEMS.getKeys().stream().filter(x->x.getNamespace().equals("riftstrata")).sorted().toList();
        for(var id:list){Item i=ForgeRegistries.ITEMS.getValue(id);ItemStack s=new ItemStack(i);var j=new JsonObject();j.addProperty("id",id.toString());j.addProperty("class",i.getClass().getName());j.addProperty("wearMax",s.getMaxDamage());j.addProperty("stackMax",s.getMaxStackSize());j.addProperty("enchantable",s.isEnchantable());j.addProperty("enchantmentValue",i.getEnchantmentValue());j.addProperty("use",s.getUseDuration());
            j.addProperty("isArmor",i instanceof ArmorItem);j.addProperty("isArrow",i instanceof ArrowItem);j.addProperty("isBow",i instanceof BowItem);j.addProperty("isCrossbow",i instanceof CrossbowItem);j.addProperty("isMelee",i instanceof TieredItem);j.addProperty("isEdible",i.isEdible());
            var attrs=new JsonObject();for(var slot:EquipmentSlot.values()){var a=new JsonObject();for(var entry:s.getAttributeModifiers(slot).entries())a.addProperty(ForgeRegistries.ATTRIBUTES.getKey(entry.getKey())+":"+entry.getValue().getOperation().name(),entry.getValue().getAmount());if(a.size()>0)attrs.add(slot.getName(),a);}j.add("slotAttrs",attrs);
            var compatible=new JsonArray();for(var e:ForgeRegistries.ENCHANTMENTS.getValues())if(e.canEnchant(s))compatible.add(String.valueOf(ForgeRegistries.ENCHANTMENTS.getKey(e)));j.add("ordinaryEnchantments",compatible);entries.add(j);
        }
        var lance=new ItemStack(item(ROOT+"prism_lance"));for(String e:List.of("mana_efficiency","mana_echo","mana_power"))need(enchant(ROOT+e).canEnchant(lance)==!Boolean.getBoolean("equipmentqa.legacyPrism"),"ordinary Prism Lance enchant path "+e);
        need(!enchant(ROOT+"mana_leech").canEnchant(lance),"Prism uses no bolt leech");
        Files.writeString(dir.resolve("runtime-registry.json"),new GsonBuilder().setPrettyPrinting().create().toJson(entries),StandardOpenOption.CREATE_NEW);
        var special=new JsonObject();for(var type:List.of("enchantment","potion")){var rows=new JsonArray();var keys=type.equals("enchantment")?ForgeRegistries.ENCHANTMENTS.getKeys():ForgeRegistries.POTIONS.getKeys();for(var k:keys.stream().filter(x->x.getNamespace().equals("riftstrata")).sorted().toList())rows.add(k.toString());special.add(type,rows);}Files.writeString(dir.resolve("runtime-effects.json"),new Gson().toJson(special),StandardOpenOption.CREATE_NEW);
    }
    void start(ServerStartedEvent e){try{
        var srv=e.getServer();w=srv.overworld();var world=srv.getWorldPath(LevelResource.ROOT).toRealPath();dir=world.getParent();need(world.getFileName().toString().equals("RiftEquipmentQA")&&Files.readString(dir.resolve("equipment-private-marker")).equals("new private F334 fixture\n")&&!Files.exists(dir.resolve("warm-results.json")),"private new world only");
        boolean flat=w.getChunkSource().getGenerator() instanceof net.minecraft.world.level.levelgen.FlatLevelSource;
        boolean structures=srv.getWorldData().worldGenOptions().generateStructures();
        log("PRIVATE_START path="+world+" seed="+w.getSeed()+" players="+w.players().size()+" forced="+w.getForcedChunks().size()+" flat="+flat+" structures="+structures);
        need(w.players().isEmpty()&&w.getForcedChunks().isEmpty()&&w.getDifficulty()==Difficulty.NORMAL&&w.getSeed()==334_2026L,"fixed normal world");
        need(!Boolean.getBoolean("equipmentqa.controlledFlat")||flat&&!structures,"requested isolated native flat no-structures world");
        plan();String selected=System.getProperty("equipmentqa.casePrefix","");if(!selected.isEmpty())plan.removeIf(t->!t.id().startsWith(selected));need(!plan.isEmpty(),"no tests");inventoryReport();var sp=w.getSharedSpawnPos();at=new Vec3(sp.getX()+.5,Math.max(130,sp.getY()+8),sp.getZ()+.5);
        p=new ServerPlayer(srv,w,new GameProfile(PLAYER,"F334NativeQA"));p.moveTo(at.x,at.y,at.z,90,0);conn=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(conn);conn.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();srv.getPlayerList().placeNewPlayer(conn,p);srv.getConnection().getConnections().add(conn);p.teleportTo(w,at.x,at.y,at.z,90,0);
        need(!p.isCreative()&&!p.isSpectator(),"survival only");w.getGameRules().getRule(GameRules.RULE_NATURAL_REGENERATION).set(false,srv);w.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,srv);w.setDayTime(18000);
        startWait=80;active=true;log("start controlled server platform; no world generation or ordinary survival claim; cases="+plan.size());
    }catch(Throwable t){hold(t);}}
    void room(){var a=BlockPos.containing(at);for(int x=-32;x<=32;x++)for(int z=-6;z<=6;z++){
        var q=a.offset(x,-1,z);need(w.hasChunkAt(q),"arena has no ordinary loaded chunk "+q);w.setBlock(q,Blocks.STONE.defaultBlockState(),3);for(int y=0;y<4;y++)w.setBlock(q.above(1+y),Blocks.AIR.defaultBlockState(),3);w.setBlock(q.above(5),Blocks.STONE.defaultBlockState(),3);}
        // Nine normal crystal item uses establish the existing 200 MP progression in the test actor; no fixture-created mana system.
        for(int i=0;i<9;i++){p.getInventory().setItem(0,new ItemStack(item(ROOT+"mana_crystal")));p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);}
        need(PlayerProgression.getMaxMana(p)==200,"native crystal growth failed");
    }
    void clear(){sampling=false;if(victim!=null){victim.discard();victim=null;}for(Projectile s:shots.values())if(!s.isRemoved())s.discard();shots.clear();if(p!=null){p.stopUsingItem();if(p.isShiftKeyDown())p.connection.handlePlayerCommand(new ServerboundPlayerCommandPacket(p,ServerboundPlayerCommandPacket.Action.RELEASE_SHIFT_KEY));p.removeAllEffects();p.getInventory().clearContent();p.setHealth(p.getMaxHealth());}}
    void armor(LivingEntity e,String k){
        String type=k.replace("_prot2","");for(var slot:List.of(EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET)){
            ItemStack i=type.equals("none")?ItemStack.EMPTY:new ItemStack(item("minecraft:"+type+"_"+switch(slot){case HEAD->"helmet";case CHEST->"chestplate";case LEGS->"leggings";default->"boots";}));if(k.endsWith("_prot2"))i.enchant(Enchantments.ALL_DAMAGE_PROTECTION,2);e.setItemSlot(slot,i);}
    }
    static int armorWear(LivingEntity e){int n=0;for(var s:e.getArmorSlots())n+=s.getDamageValue();return n;}
    void next()throws Exception{clear();if(++index>=plan.size()){finish();return;}current=plan.get(index);defense=Set.of("incoming","relic","ward").contains(current.mode());sampling=false;age=0;startWait=22;attacks=used=wear=netHit=0;releaseAt=-1;firstHit=killTime=-1;ten=thirty=0;liveLoss.clear();shotData.clear();damageTrace.clear();maxLateral=0;hitVictim.clear();impacted.clear();pending.clear();manaSpent=0;castCount=0;crouchProof=false;
        p.teleportTo(w,at.x,at.y,at.z,90,0);p.setDeltaMovement(Vec3.ZERO);p.getFoodData().setFoodLevel(20);p.getFoodData().setSaturation(5);PlayerProgression.restoreMana(p,200);currentItem=item(current.weapon());var held=new ItemStack(currentItem);
        if(!current.enchant().equals("none")){var e=enchant(current.enchant());need(e.canEnchant(held),"fixture requested unsupported enchantment "+current.id());held.enchant(e,Math.min(2,e.getMaxLevel()));}
        p.setItemSlot(EquipmentSlot.MAINHAND,held);p.getCooldowns().removeCooldown(currentItem);p.getInventory().setItem(0,held);p.getInventory().selected=0;
        if(!current.offhand().equals("none"))p.setItemSlot(EquipmentSlot.OFFHAND,new ItemStack(item(current.offhand())));
        armor(p,defense?current.armor():"none");p.getInventory().setItem(8,new ItemStack(item(current.ammo()),64));
        // Vanilla skeleton has no innate armor. For incoming trials use vanilla zombie with its original attack stats.
        victim=(defense?EntityType.ZOMBIE:EntityType.SKELETON).create(w);need(victim!=null,"stock test target");victim.setNoAi(true);victim.setPersistenceRequired();victim.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);victim.setItemSlot(EquipmentSlot.OFFHAND,ItemStack.EMPTY);
        if(!defense)armor(victim,current.armor());targetAt=at.add(-current.distance(),0,0);victim.moveTo(targetAt.x,targetAt.y,targetAt.z,-90,0);
        if(!current.kill()&&!defense){victim.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024);victim.setHealth(victim.getMaxHealth());}
        // Only this test mob ignores knockback displacement during stationary samples. Attack acceptance and normal armor remain native.
        victim.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);need(w.addFreshEntity(victim),"native target creation");
        log("case "+current.id()+" "+current.mode()+" armor="+current.armor()+" dist="+current.distance()+" window="+current.window()+" setup=controlled");
    }
    void aim(){var target=victim.getBoundingBox().getCenter();var delta=target.subtract(p.getEyePosition());if(current.mode().equals("cone")||current.mode().equals("empowered"))delta=victim.position().subtract(p.position());float yaw=(float)(Math.toDegrees(Math.atan2(delta.z,delta.x))-90),pitch=(float)-Math.toDegrees(Math.atan2(delta.y,Math.hypot(delta.x,delta.z)));p.setYRot(yaw);p.setXRot(pitch);p.setYHeadRot(yaw);}
    void use(){int prior=p.getMainHandItem().getDamageValue();float mp=PlayerProgression.getMana(p);p.connection.handleUseItem(new ServerboundUseItemPacket(InteractionHand.MAIN_HAND,seq++));float d=Math.max(0,mp-PlayerProgression.getMana(p));if(d>0){manaSpent+=d;castCount++;}if(p.getMainHandItem().getDamageValue()!=prior||d>0)attacks++;}
    void release(){p.connection.handlePlayerAction(new ServerboundPlayerActionPacket(ServerboundPlayerActionPacket.Action.RELEASE_USE_ITEM,BlockPos.ZERO,Direction.DOWN,seq++));releaseAt=-1;}
    void action(){aim();switch(current.mode()){
        case "melee"->{if(p.getAttackStrengthScale(.5F)>=.99F&&(!profile.equals("pulse")||attacks==0)){attacks++;p.connection.handleInteract(ServerboundInteractPacket.createAttackPacket(victim,false));}}
        case "bow","crossbow"->{boolean cross=current.mode().equals("crossbow");if(cross&&CrossbowItem.isCharged(p.getMainHandItem())&&!p.isUsingItem()){use();return;}
            if(p.isUsingItem()){if(age>=releaseAt&&releaseAt>=0)release();return;}
            if(profile.equals("pulse")&&used>0)return;
            if(age%2==0&&releaseAt<0){p.connection.handleUseItem(new ServerboundUseItemPacket(InteractionHand.MAIN_HAND,seq++));if(p.isUsingItem()){releaseAt=age+(cross?CrossbowItem.getChargeDuration(p.getMainHandItem()):current.charge());if(!cross)used++;}if(cross)used++;}}
        case "cast","cone","empowered","support","bottle"->{if(profile.equals("pulse")&&used>0)return;if(p.getCooldowns().isOnCooldown(currentItem))return;
            if(current.mode().equals("empowered")){
                // The real item tests native Player.isCrouching (pose), not the
                // raw shift flag. Let normal entity ticks apply the packet first.
                if(!p.isShiftKeyDown()){p.connection.handlePlayerCommand(new ServerboundPlayerCommandPacket(p,ServerboundPlayerCommandPacket.Action.PRESS_SHIFT_KEY));return;}
                if(!p.isCrouching()){need(age<12,"native crouching pose did not apply before empowered cast");return;}
                crouchProof=true;
            }
            int prior=p.getMainHandItem().getCount();use();used++;if(current.mode().equals("bottle")&&p.getMainHandItem().getCount()<prior)attacks++;}
        case "incoming","relic","ward"->{if(current.mode().equals("ward")&&age==1)use();if(current.offhand().equals("minecraft:shield")&&!p.isUsingItem())p.startUsingItem(InteractionHand.OFF_HAND);if(age==12||age==52){attacks++;victim.doHurtTarget(p);}}
    }}
    void born(EntityJoinLevelEvent e){if(!sampling||e.loadedFromDisk()||!(e.getEntity() instanceof Projectile proj)||proj.getOwner()!=p)return;shots.put(proj.getUUID(),proj);var row=new JsonObject();row.addProperty("id",proj.getUUID().toString());row.addProperty("type",String.valueOf(ForgeRegistries.ENTITY_TYPES.getKey(proj.getType())));row.addProperty("tick",age);row.addProperty("speed",proj.getDeltaMovement().length());if(proj instanceof AbstractArrow a){row.addProperty("baseDamage",a.getBaseDamage());row.addProperty("critical",a.isCritArrow());row.addProperty("nightwatchRevision",a.getPersistentData().getLong("riftstrata:nightwatch_volley"));row.addProperty("pale",a.getPersistentData().getBoolean("riftstrata:pale_hunter_shot"));}shotData.add(row);}
    void impact(ProjectileImpactEvent e){if(!sampling||!shots.containsKey(e.getProjectile().getUUID()))return;impacted.add(e.getProjectile().getUUID());if(e.getRayTraceResult() instanceof net.minecraft.world.phys.EntityHitResult hit&&hit.getEntity()==victim)hitVictim.add(e.getProjectile().getUUID());}
    void damage(LivingDamageEvent e){if(!sampling||e.isCanceled()||e.getEntity()!=(defense?p:victim))return;if(e.getSource().getEntity()!=(defense?victim:p))return;var direct=e.getSource().getDirectEntity();pending.add(new PendingDamage(age,e.getAmount(),e.getSource().getMsgId(),direct==null?"none":String.valueOf(ForgeRegistries.ENTITY_TYPES.getKey(direct.getType()))));}
    void pump(){wire.runPendingTasks();wire.runScheduledPendingTasks();Object m;for(int i=0;i<4096&&(m=wire.readOutbound())!=null;i++)try{if(m instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));else if(m instanceof ClientboundPlayerPositionPacket k)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(k.getId()));}finally{ReferenceCountUtil.release(m);}}
    void tick(TickEvent.ServerTickEvent e){if(!active||e.phase!=TickEvent.Phase.END)return;try{pump();need(w.getForcedChunks().isEmpty(),"forced chunk contamination");if(++tick>180000)throw new IllegalStateException("fixed max 2.5-hour game time");
        if(index==-1){if(--startWait<=0){room();next();}return;}
        if(startWait>0){if(--startWait>0)return;need(victim.isAlive()&&p.isAlive()&&victim.hasLineOfSight(p)&&p.hasLineOfSight(victim),"native setup target");p.getCooldowns().removeCooldown(currentItem);before=lastHp=(defense?p:victim).getHealth();initialMana=PlayerProgression.getMana(p);initialArrows=countAmmo();initialArmorWear=armorWear(defense?p:victim);sampling=true;return;}
        age++;var measured=defense?p:victim;float hp=measured.getHealth();need(p.isAlive()&&!p.isCreative()&&!p.isSpectator(),"actor state changed");if(hp<lastHp){float loss=lastHp-hp;need(!pending.isEmpty(),"unsolicited actual damage");var sum=0F;for(var x:pending)sum+=x.proposed();need(Math.abs(loss-Math.min(lastHp,sum))<.08,"actual HP mismatch "+loss+" / "+sum);var trace=new JsonObject();trace.addProperty("tick",age);trace.addProperty("before",lastHp);trace.addProperty("after",hp);trace.addProperty("actual",loss);trace.add("events",new Gson().toJsonTree(pending));damageTrace.add(trace);pending.clear();netHit++;liveLoss.add(loss);if(firstHit<0)firstHit=age;}
        else if(!pending.isEmpty()){float total=0;for(var x:pending)total+=x.proposed();need(total<.001,"event damage without actual HP loss");pending.clear();}
        if(victim.isAlive())maxLateral=Math.max(maxLateral,Math.abs(victim.getZ()-targetAt.z));lastHp=hp;if(age<=200)ten=before-hp;if(age<=600)thirty=before-hp;
        if(hp<=0&&killTime<0)killTime=age;
        if(age>=current.window()||killTime>=0){record(measured);next();return;}
        if(current.moving()&&victim.isAlive()){var path=targetAt.add(0,0,Math.sin(age*.085)*1.5); // controlled lateral target; documented no-AI track;
            victim.setDeltaMovement(path.subtract(victim.position()).scale(.25));}
        action();
    }catch(Throwable t){hold(t);}}
    int countAmmo(){int n=0;for(ItemStack s:p.getInventory().items)if(s.is(item(current.ammo())))n+=s.getCount();return n;}
    void record(LivingEntity target)throws Exception{var j=new JsonObject();var gson=new Gson();j.add("trial",gson.toJsonTree(current));j.addProperty("elapsed",age);j.addProperty("actualHpBefore",before);j.addProperty("actualHpAfter",target.getHealth());j.addProperty("armor",target.getArmorValue());j.addProperty("toughness",target.getAttributeValue(Attributes.ARMOR_TOUGHNESS));j.addProperty("armorWear",armorWear(target)-initialArmorWear);j.addProperty("playerAttack",p.getAttributeValue(Attributes.ATTACK_DAMAGE));j.addProperty("playerAttackSpeed",p.getAttributeValue(Attributes.ATTACK_SPEED));j.addProperty("playerMaxHp",p.getMaxHealth());j.addProperty("playerSpeed",p.getAttributeValue(Attributes.MOVEMENT_SPEED));j.addProperty("hits",netHit);j.addProperty("firstHitTicks",firstHit);j.addProperty("killTicks",killTime);j.addProperty("actions",attacks);j.addProperty("nativeProjectiles",shots.size());j.addProperty("projectileVictimContacts",hitVictim.size());j.addProperty("ammoUsed",initialArrows-countAmmo());j.addProperty("durabilityUsed",p.getMainHandItem().getDamageValue());j.addProperty("manaStart",initialMana);j.addProperty("manaEnd",PlayerProgression.getMana(p));j.addProperty("manaSpent",manaSpent);j.addProperty("castsPaid",castCount);j.addProperty("nativeCrouchBeforeCast",crouchProof);j.add("actualHpLosses",gson.toJsonTree(liveLoss));j.add("nativeDamageTimeline",gson.toJsonTree(damageTrace));j.addProperty("measuredLateralMotion",maxLateral);j.add("projectileBirths",gson.toJsonTree(shotData));
        if(age>=200)j.addProperty("dps10",ten/10);else j.add("dps10",JsonNull.INSTANCE);if(age>=600)j.addProperty("dps30",thirty/30);else j.add("dps30",JsonNull.INSTANCE);j.addProperty("effects",target.getActiveEffects().toString());output.add(j);Files.writeString(dir.resolve("trial-events.jsonl"),gson.toJson(j)+"\n",StandardOpenOption.CREATE,StandardOpenOption.APPEND);log("result "+current.id()+" actual loss="+(before-target.getHealth())+" hit="+netHit+" projectile="+shots.size());}
    void finish()throws Exception{clear();Files.writeString(dir.resolve("warm-results.json"),new GsonBuilder().setPrettyPrinting().create().toJson(output),StandardOpenOption.CREATE_NEW);var srv=w.getServer();srv.getConnection().getConnections().remove(conn);srv.getPlayerList().remove(p);wire.finishAndReleaseAll();srv.saveEverything(true,true,true);active=false;log("WARM_ONLY cases="+output.size()+" no unassisted survival / graphical client claim");srv.halt(false);}
    void hold(Throwable t){t.printStackTrace(System.out);log("HOLD "+t);active=false;if(w!=null)w.getServer().halt(false);else throw new IllegalStateException(t);}
}
