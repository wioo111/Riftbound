package privateqa.daily;

import com.google.gson.*;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.nio.file.*;
import java.util.*;
import java.lang.reflect.Field;
import net.minecraft.core.BlockPos;
import net.minecraft.network.*;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.stats.Stats;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.player.ItemFishedEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import net.minecraftforge.registries.ForgeRegistries;

/** Native axe, source bucket, and vanilla fishing retrieval with actual server player/stat events.
 * Arena and habitat are deliberately controlled, not claimed as natural-world or actual client evidence.
 * Ordinary actor AI is left enabled; native fishing timers are observed, never altered.
 */
@Mod("dailycontactqa")
public final class DailyContactAudit {
    static final UUID PLAYER=UUID.fromString("337d0000-0000-4000-8000-00000000d336");
    static final String SCRAP="riftstrata:scrap_copper_parts", SALVAGE="riftstrata:long_night/trail/sea_salvage";
    static final Field BITE=ObfuscationReflectionHelper.findField(FishingHook.class,"f_37089_");
    final List<JsonObject> observations=new ArrayList<>(); final List<String> sounds=new ArrayList<>();
    ServerLevel w;ServerPlayer p;Mob actor;Connection conn;EmbeddedChannel wire;Path dir;BlockPos origin;
    int ticks,stage,deadline,beforeMined,beforeBucket,fishBefore,canceledFish,successFish,castAttempts,scrapJoin;
    boolean active,fishExamined;ItemFishedEvent observedFish;
    static void need(boolean ok,String message){if(!ok)throw new IllegalStateException(message);}
    static void log(String line){System.out.println("DAILY_CONTACT_QA "+line);}
    public DailyContactAudit(){
        var b=MinecraftForge.EVENT_BUS;b.addListener(this::start);b.addListener(this::tick);
        b.addListener(EventPriority.HIGHEST,this::cancelFirstNativeFish);
        b.addListener(EventPriority.LOWEST,true,this::observeFish);
        b.addListener(EventPriority.LOWEST,this::join);
    }
    void start(ServerStartedEvent e){
        try{
            var srv=e.getServer();w=srv.overworld();var world=srv.getWorldPath(LevelResource.ROOT).toRealPath();dir=world.getParent();
            need(world.getFileName().toString().equals("RiftDailyQA")&&Files.readString(dir.resolve("daily-private-marker")).equals("private controlled #336 fixture\n")&&!Files.exists(dir.resolve("daily-observed.json")),"exact isolated world identity");
            need(w.getSeed()==3362026L&&w.players().isEmpty()&&w.getForcedChunks().isEmpty()
                &&w.getChunkSource().getGenerator() instanceof net.minecraft.world.level.levelgen.FlatLevelSource
                &&!srv.getWorldData().worldGenOptions().generateStructures(),"exact native controlled world settings");
            var sp=w.getSharedSpawnPos();origin=new BlockPos(sp.getX(),132,sp.getZ());
            p=new ServerPlayer(srv,w,new GameProfile(PLAYER,"DailyNativeQA"));
            Vec3 at=Vec3.atBottomCenterOf(origin);p.moveTo(at.x,at.y,at.z,-90,0);
            conn=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(conn);conn.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();srv.getPlayerList().placeNewPlayer(conn,p);srv.getConnection().getConnections().add(conn);p.teleportTo(w,at.x,at.y,at.z,-90,0);
            need(!p.isCreative()&&!p.isSpectator(),"native survival player");
            w.getGameRules().getRule(GameRules.RULE_NATURAL_REGENERATION).set(false,srv);
            w.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(true,srv);w.setDayTime(18000);
            need(w.getBiome(origin).is(BiomeTags.IS_OCEAN),"controlled ocean biome really selected");
            active=true;deadline=80;log("native controlled ocean startup fixed seed, no natural structure claim");
        }catch(Throwable t){hold(t);}
    }
    void set(BlockPos pos,net.minecraft.world.level.block.state.BlockState state){need(w.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4)!=null,"ordinary loaded arena "+pos);w.setBlock(pos,state,3);}
    void arena(){
        for(int x=-39;x<=13;x++)for(int z=-9;z<=9;z++){
            set(origin.offset(x,-1,z),Blocks.GLOWSTONE.defaultBlockState());
            for(int y=0;y<=4;y++)set(origin.offset(x,y,z),Blocks.AIR.defaultBlockState());
        }
        for(int z=-8;z<=8;z++)for(int y=0;y<=5;y++)set(origin.offset(5,y,z),Blocks.STONE.defaultBlockState());
        for(int x=-35;x<=-7;x++)for(int z=-6;z<=6;z++){
            set(origin.offset(x,-2,z),Blocks.GLOWSTONE.defaultBlockState());
            set(origin.offset(x,-1,z),Blocks.WATER.defaultBlockState());set(origin.offset(x,0,z),Blocks.WATER.defaultBlockState());
        }
        // A real bounded source-water cell facing the player's ordinary ray.
        BlockPos q=origin.offset(3,0,0);for(var d:net.minecraft.core.Direction.Plane.HORIZONTAL)set(q.relative(d),Blocks.STONE.defaultBlockState());
        set(q.relative(net.minecraft.core.Direction.WEST),Blocks.AIR.defaultBlockState());set(q,Blocks.WATER.defaultBlockState());
    }
    void placeMob(String entity,int x,int z){
        var type=ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation("riftstrata",entity));
        need(type!=null,"actual registered native mob "+entity);
        var made=type.create(w);need(made instanceof Mob,"native mob factory");actor=(Mob)made;var at=Vec3.atBottomCenterOf(origin.offset(x,0,z));
        actor.moveTo(at.x,at.y,at.z,-90,0);actor.setPersistenceRequired();need(w.addFreshEntity(actor),"actual controlled native creature");need(!actor.isNoAi(),"real AI enabled");
    }
    void removeMob(){if(actor!=null&&!actor.isRemoved())actor.discard();actor=null;}
    void movePlayer(BlockPos pos,float yaw,float pitch){
        var a=Vec3.atBottomCenterOf(pos);p.teleportTo(w,a.x,a.y,a.z,yaw,pitch);p.setYRot(yaw);p.setXRot(pitch);p.setYHeadRot(yaw);
    }
    void held(ItemStack stack){p.getInventory().selected=0;p.getInventory().setItem(0,stack);}
    void use(){p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);}
    int mined(){return p.getStats().getValue(Stats.BLOCK_MINED.get(Blocks.OAK_LOG));}
    int bucketed(){return p.getStats().getValue(Stats.ITEM_USED.get(Items.BUCKET));}
    int fishStat(){return p.getStats().getValue(Stats.CUSTOM.get(Stats.FISH_CAUGHT));}
    boolean salvageDone(){var a=w.getServer().getAdvancements().getAdvancement(new ResourceLocation(SALVAGE));need(a!=null,"actual hidden observation advancement exists");return p.getAdvancements().getOrStartProgress(a).isDone();}
    void row(String name,Object... items)throws Exception{
        var a=new JsonObject();a.addProperty("actualTick",ticks);a.addProperty("stage",name);Gson gson=new Gson();for(int i=0;i<items.length;i+=2)a.add(String.valueOf(items[i]),gson.toJsonTree(items[i+1]));observations.add(a);
        Files.writeString(dir.resolve("daily-observed.jsonl"),gson.toJson(a)+"\n",StandardOpenOption.CREATE,StandardOpenOption.APPEND);log(gson.toJson(a));
    }
    void cancelFirstNativeFish(ItemFishedEvent e){
        if(active&&stage==8&&e.getEntity()==p&&canceledFish==0&&e.getDrops().stream().anyMatch(s->s.is(ItemTags.FISHES))){e.setCanceled(true);canceledFish++;}
    }
    void observeFish(ItemFishedEvent e){
        if(active&&stage==8&&e.getEntity()==p){observedFish=e;fishExamined=false;}
    }
    void join(EntityJoinLevelEvent e){
        if(active&&stage==8&&e.getLevel()==w&&e.getEntity() instanceof ItemEntity drop
            &&SCRAP.equals(String.valueOf(ForgeRegistries.ITEMS.getKey(drop.getItem().getItem()))))scrapJoin+=drop.getItem().getCount();
    }
    void pump(){wire.runPendingTasks();wire.runScheduledPendingTasks();Object obj;
        for(int i=0;i<4096&&(obj=wire.readOutbound())!=null;i++)try{
            if(obj instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));
            else if(obj instanceof ClientboundPlayerPositionPacket k)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(k.getId()));
            else if(actor!=null&&obj instanceof ClientboundSoundPacket k&&Math.abs(k.getVolume()-.47f)<.0001
                &&actor.distanceToSqr(k.getX(),k.getY(),k.getZ())<=9){
                sounds.add(k.getSound().value().getLocation().toString());
            }
        }finally{ReferenceCountUtil.release(obj);}
    }
    void tick(TickEvent.ServerTickEvent e){
        if(!active||e.phase!=TickEvent.Phase.END)return;
        try{
            pump();++ticks;need(ticks<4500&&w.getForcedChunks().isEmpty(),"bounded no-force daily test");
            if(ticks<deadline&&stage!=8)return;
            switch(stage){
                case 0 -> {arena();placeMob("wendigo",10,0);movePlayer(origin,-90,0);deadline=ticks+30;stage=1;}
                case 1 -> {
                    var q=origin.offset(2,1,0);set(q,Blocks.OAK_LOG.defaultBlockState());beforeMined=mined();sounds.clear();
                    held(new ItemStack(Items.IRON_AXE));need(p.gameMode.destroyBlock(q),"actual survival axe break");
                    deadline=ticks+30;stage=2;
                }
                case 2 -> {
                    need(mined()==beforeMined+1&&!w.getBlockState(origin.offset(2,1,0)).is(BlockTags.LOGS),"actual counted cut");
                    need(sounds.stream().anyMatch(x->x.equals("riftstrata:night.wendigo.breath")),"actual action-specific native Wendigo sound");
                    row("chop","nativeMined",mined()-beforeMined,"nativeSound",List.copyOf(sounds),"existingActor",actor.getUUID().toString());
                    removeMob();deadline=ticks+180;stage=3;
                }
                case 3 -> {
                    for(int x=7;x<=12;x++)for(int z=-3;z<=3;z++){
                        boolean wall=x==7||x==12||Math.abs(z)==3;
                        set(origin.offset(x,0,z),wall?Blocks.STONE.defaultBlockState():Blocks.WATER.defaultBlockState());
                    }
                    placeMob("drowner",9,0);movePlayer(origin,-90,24);deadline=ticks+20;stage=4;
                }
                case 4 -> {
                    need(actor.isInWater(),"actual existing drowner has real water");beforeBucket=bucketed();sounds.clear();
                    held(new ItemStack(Items.BUCKET));use();deadline=ticks+30;stage=5;
                }
                case 5 -> {
                    need(bucketed()==beforeBucket+1&&p.getMainHandItem().is(Items.WATER_BUCKET),"actual source bucket retrieval");
                    need(sounds.stream().anyMatch(x->x.equals("riftstrata:night.drowner.reverse")),"actual action-specific drowner sound");
                    row("water","nativeBucketUses",bucketed()-beforeBucket,"nativeSound",List.copyOf(sounds),"existingActor",actor.getUUID().toString());
                    removeMob();deadline=ticks+30;stage=6;
                }
                case 6 -> {movePlayer(origin.offset(-38,1,0),-90,15);var rod=new ItemStack(Items.FISHING_ROD);rod.enchant(Enchantments.FISHING_SPEED,3);held(rod);need(!salvageDone(),"no preexisting salvage observation");deadline=ticks+30;stage=7;}
                case 7 -> {need(castAttempts++<12&&p.fishing==null,"bounded native rod casts");fishBefore=fishStat();scrapJoin=0;observedFish=null;fishExamined=false;use();need(p.fishing!=null,"real native fishing hook");deadline=ticks+650;stage=8;}
                case 8 -> {
                    if(observedFish!=null&&!fishExamined&&p.fishing==null){
                        fishExamined=true;boolean nativeFish=observedFish.getDrops().stream().anyMatch(s->s.is(ItemTags.FISHES));
                        if(nativeFish&&observedFish.isCanceled()){
                            need(fishStat()==fishBefore&&!salvageDone()&&scrapJoin==0,"canceled true native catch leaves item/stat/observation untouched");
                            row("canceled_real_fish","nativeFish",true,"nativeCanceled",true,"fishStatChange",fishStat()-fishBefore,"actualScrapJoin",scrapJoin,"hiddenDone",salvageDone());
                        }else if(nativeFish){
                            // The production TickTask may not yet have committed the hidden observation.
                            deadline=ticks+5;stage=9;return;
                        }
                        deadline=ticks+15;stage=7;return;
                    }
                    if(p.fishing!=null&&BITE.getInt(p.fishing)>0){use();return;}
                    need(ticks<deadline,"real native hook did not produce a bite before bound");
                }
                case 9 -> {
                    need(fishStat()>fishBefore,"actual completed native fishing stat");successFish++;
                    int reward=observedFish.getDrops().stream().filter(s->SCRAP.equals(String.valueOf(ForgeRegistries.ITEMS.getKey(s.getItem())))).mapToInt(ItemStack::getCount).sum();
                    need(salvageDone()&&reward==(successFish==1?1:0)&&scrapJoin==reward,"first-only actual existing scrap and native join");
                    row("completed_native_fish","success",successFish,"fishStatChange",fishStat()-fishBefore,"actualScrapJoin",scrapJoin,"actualReward",reward,"hiddenDone",salvageDone());
                    if(successFish==2){finish();return;}deadline=ticks+15;stage=7;
                }
                default -> throw new IllegalStateException("unexpected stage "+stage);
            }
        }catch(Throwable t){hold(t);}
    }
    void finish()throws Exception{
        need(canceledFish==1&&successFish==2,"actual canceled and two completed fish rounds");
        Files.writeString(dir.resolve("daily-observed.json"),new GsonBuilder().setPrettyPrinting().create().toJson(observations),StandardOpenOption.CREATE_NEW);
        active=false;log("CONTROLLED_PASS no natural quest or wreck proof");w.getServer().halt(false);
    }
    void hold(Throwable t){t.printStackTrace();active=false;log("HOLD "+t);if(w!=null)w.getServer().halt(false);}
}
