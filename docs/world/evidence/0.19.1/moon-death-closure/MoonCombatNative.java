package privatemoonqa;

import net.minecraft.core.BlockPos;
import dev.riftstrata.wall.*;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.level.storage.LevelResource;
import java.io.IOException;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.network.protocol.game.ClientboundKeepAlivePacket;
import net.minecraft.network.protocol.game.ServerboundKeepAlivePacket;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import io.netty.util.ReferenceCountUtil;
import java.util.HashMap;
import java.util.Map;
import io.netty.channel.embedded.EmbeddedChannel;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

@Mod("privatemoonqa")
@Mod.EventBusSubscriber(modid="privatemoonqa")
public final class MoonCombatNative {
    private record LocalClient(ServerPlayer player, EmbeddedChannel channel) {}
    private static final Map<UUID,LocalClient> LOCAL_CLIENTS=new HashMap<>();
    /** Consume actual outbound packets and acknowledge the real teleport packet on the owning server thread. */
    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent event) {
        if(event.phase!=TickEvent.Phase.END)return;
        for(var local:LOCAL_CLIENTS.values()) {
            local.channel().runPendingTasks();
            ClientboundPlayerPositionPacket teleport=null;
            ClientboundKeepAlivePacket keepalive=null;
            Object message;
            while((message=local.channel().readOutbound())!=null) {
                if(message instanceof ClientboundPlayerPositionPacket pos)teleport=pos;
                if(message instanceof ClientboundKeepAlivePacket keep)keepalive=keep;
                ReferenceCountUtil.release(message);
            }
            var connection=local.player().connection;
            if(teleport!=null)connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(teleport.getId()));
            if(keepalive!=null)connection.handleKeepAlive(new ServerboundKeepAlivePacket(keepalive.getId()));
        }
    }
    /** In-process server connection: no socket, client authentication or fake teleport implementation. */
    private static ServerPlayer join(ServerLevel spawn, GameProfile profile, BlockPos physicalStand) {
        var server=spawn.getServer();
        var p=new ServerPlayer(server,spawn,profile);
        p.moveTo(physicalStand.getX()+.5,physicalStand.getY(),physicalStand.getZ()+.5,0,0);
        var wire=new Connection(PacketFlow.SERVERBOUND);
        var ch=new EmbeddedChannel(wire);
        wire.setProtocol(ConnectionProtocol.PLAY);
        ch.runPendingTasks();
        server.getPlayerList().placeNewPlayer(wire,p);
        LOCAL_CLIENTS.put(profile.getId(),new LocalClient(p,ch));
        server.getConnection().getConnections().add(wire); // native packet-listener and player tick scheduling
        return p;
    }

    private static final BlockPos ORIGIN=new BlockPos(4,120,4);
    private static ServerLevel world;
    private static dev.riftstrata.moon.MoonLord boss;
    private static ServerPlayer actor;
    private static UUID[] eyes;
    private static int phase, age, deathEvents, canceled;
    private static long committedAt;
    private static boolean cold;
    private static int coldGround;
    private static void check(boolean ok,String m){if(!ok)throw new IllegalStateException(m);}
    @SubscribeEvent public static void commands(net.minecraftforge.event.RegisterCommandsEvent e){
        e.getDispatcher().register(net.minecraft.commands.Commands.literal("moonqa").requires(q->q.hasPermission(4)).executes(c->{
            world=c.getSource().getServer().overworld();world.setChunkForced(ORIGIN.getX()>>4,ORIGIN.getZ()>>4,true);cold=Boolean.getBoolean("riftstrata.moonqa.cold");phase=cold?10:1;return 1;
        }));
    }
    private static final String COMMIT="MoonDeathCommitted";
    static void export(String label, CompoundTag payload){
        try{NbtIo.writeCompressed(payload,world.getServer().getWorldPath(LevelResource.ROOT).resolve(label).toFile());}
        catch(IOException x){throw new IllegalStateException(x);}
    }
    static CompoundTag read(String label){
        try{return NbtIo.readCompressed(world.getServer().getWorldPath(LevelResource.ROOT).resolve(label).toFile());}
        catch(IOException x){throw new IllegalStateException(x);}
    }
    static dev.riftstrata.moon.MoonLord decode(CompoundTag tag){
        var copy=(dev.riftstrata.moon.MoonLord)net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES.getValue(new net.minecraft.resources.ResourceLocation("riftstrata","moon_lord")).create(world);
        check(copy!=null,"native Moon deserializer");copy.load(tag);return copy;
    }
    @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.HIGHEST)
    public static void death(net.minecraftforge.event.entity.living.LivingDeathEvent e){
        if(e.getEntity()!=boss)return;
        deathEvents++;
        check(e.getSource().getEntity()==actor,"lethal core is attributed to native test player");
        if(deathEvents==1){
            e.setCanceled(true);
            var raw=boss.saveWithoutId(new CompoundTag());
            check(raw.getFloat("Health")==0&&raw.getShort("DeathTime")==0&&!raw.getBoolean(COMMIT),"cancel capture has exact zero health and no commit");
            export("moonqa-canceled-zero.dat",raw);
            boss.setHealth(5);canceled++;
            System.out.println("MOONQA_CANCELED native event restored 5hp");
        }
    }
    static UUID[] activeEyes(){
        var tag=new CompoundTag();boss.addAdditionalSaveData(tag);
        UUID[] ids=new UUID[3];
        for(int i=0;i<3;i++){check(tag.hasUUID("TrueEye"+i),"native broken eye uuid "+i);ids[i]=tag.getUUID("TrueEye"+i);
          check(world.getEntity(ids[i]) instanceof dev.riftstrata.moon.MoonTrueEye eye&&eye.isAlive(),"live original eye "+i);}
        return ids;
    }
    static int ownedLuminite(){
        int n=actor==null?0:actor.getInventory().items.stream().filter(s->s.is(net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation("riftstrata","luminite_shard")))).mapToInt(ItemStack::getCount).sum();
        for(var entity:world.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,boss.getBoundingBox().inflate(18)))
            if(entity.getItem().is(net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation("riftstrata","luminite_shard"))))n+=entity.getItem().getCount();
        return n;
    }
    static void stop(boolean ok,String reason){
        if(world!=null)world.setChunkForced(ORIGIN.getX()>>4,ORIGIN.getZ()>>4,false);
        phase=-1;System.out.println("MOONQA_END "+(ok?"PASS":"HOLD")+" "+reason);
    }
    @SubscribeEvent public static void test(TickEvent.ServerTickEvent t){
        if(t.phase!=TickEvent.Phase.END||phase<=0)return;
        try{
            check(++age<2600,"timeout phase="+phase);
            if(phase==10){
                if(!world.isPositionEntityTicking(ORIGIN)||!world.areEntitiesLoaded(new net.minecraft.world.level.ChunkPos(ORIGIN).toLong()))return;
                var rawCanceled=read("moonqa-canceled-zero.dat");
                var rawCommit=read("moonqa-committed-immediate.dat");
                var actual=read("moonqa-native-corpse.dat");
                check(rawCanceled.getFloat("Health")==0&&rawCanceled.getShort("DeathTime")==0&&!rawCanceled.getBoolean(COMMIT),"canceled NBT receipt");
                check(rawCommit.getFloat("Health")==0&&rawCommit.getShort("DeathTime")==0&&rawCommit.getBoolean(COMMIT),"immediate commit NBT receipt");
                check(actual.getFloat("Health")==0&&actual.getShort("DeathTime")>=6&&actual.getBoolean(COMMIT),"six-tick commit NBT receipt");
                var uncommitted=decode(rawCanceled);
                check(uncommitted.action()!=7&&!uncommitted.saveWithoutId(new CompoundTag()).getBoolean(COMMIT),"zero HP alone does not set commit");
                uncommitted.setHealth(5);
                check(uncommitted.isAlive(),"canceled restored actor recoverable");
                var immediate=decode(rawCommit);
                check(immediate.action()==7&&immediate.saveWithoutId(new CompoundTag()).getBoolean(COMMIT),"zero DeathTime with real commit stays terminal");
                var legacy=actual.copy();legacy.remove(COMMIT);
                var ambiguity=decode(legacy);
                check(ambiguity.action()!=7&&!ambiguity.saveWithoutId(new CompoundTag()).getBoolean(COMMIT),"unmarked legacy DeathTime does not infer commit");
                System.out.println("MOONQA_COLD_MATRIX cancelHealth0Time0=uncommitted immediateTime0=committed progressedTime="+actual.getShort("DeathTime")+"=committed legacyUnmarked=uncommitted");
                var retained=world.getEntity(actual.getUUID("UUID"));
                if(retained instanceof dev.riftstrata.moon.MoonLord moon){boss=moon;}
                else{
                    boss=(dev.riftstrata.moon.MoonLord)net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES.getValue(new net.minecraft.resources.ResourceLocation("riftstrata","moon_lord")).create(world);
                    check(boss!=null,"cold decode entity");boss.load(actual);
                    check(world.addFreshEntity(boss),"load exported actual corpse only when native world has none");
                }
                check(boss.isDeadOrDying()&&boss.action()==7,"cold restore death action, not recovery");
                coldGround=ownedLuminite();committedAt=world.getGameTime();phase=11;
                System.out.println("MOONQA_COLD_BODY "+(retained==boss?"saved world entity":"explicit genuine serialized corpse import")+" rewardInitial="+coldGround);
                return;
            }
            if(phase==11){
                if(world.getGameTime()-committedAt<28)return;
                check(boss.isRemoved()&&deathEvents==0&&ownedLuminite()==coldGround,"no second death event or extra loot, corpse discarded");
                stop(true,"cold corpse only restored death pose, reward unchanged");return;
            }
            if(phase==1){
                if(!world.isPositionEntityTicking(ORIGIN))return;
                boss=(dev.riftstrata.moon.MoonLord)net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES.getValue(new net.minecraft.resources.ResourceLocation("riftstrata","moon_lord")).create(world);
                check(boss!=null,"native entity registry");
                boss.moveTo(ORIGIN.getX()+.5,ORIGIN.getY(),ORIGIN.getZ()+.5,0,0);
                check(world.addFreshEntity(boss),"real native boss spawn");
                actor=join(world,new GameProfile(UUID.fromString("c0b10fad-5701-4ec0-a257-5ea7e48481a1"),"MoonCommitQA"),ORIGIN.offset(3,0,0));
                actor.setGameMode(GameType.SURVIVAL);actor.setNoGravity(true);
                actor.teleportTo(world,ORIGIN.getX()+3.5,ORIGIN.getY(),ORIGIN.getZ()+.5,0,0);
                check(ownedLuminite()==0,"zero baseline reward");
                phase=2;return;
            }
            if(actor.isAlive())actor.setHealth(actor.getMaxHealth());
            check(actor.isAlive()&&actor.level()==world,"same living survival player");
            var parts=boss.getParts();
            var attribution=world.damageSources().playerAttack(actor);
            if(phase==2){
                if(age%10!=0)return;
                if(boss.broken()!=7){for(int i=0;i<3;i++)if(boss.canHit(i))parts[i].hurt(attribution,24);return;}
                if(!boss.canHit(3))return;
                eyes=activeEyes();
                System.out.println("MOONQA_EYES broken="+boss.broken()+" uuids="+java.util.Arrays.toString(eyes));
                parts[3].hurt(attribution,1000);
                check(canceled==1&&boss.isAlive()&&boss.getHealth()==5&&boss.getPose()!=net.minecraft.world.entity.Pose.DYING,"canceled lethal hit leaves a live encounter");
                check(java.util.Arrays.equals(eyes,activeEyes()),"canceled lethal hit kept all exact eye UUIDs");
                check(ownedLuminite()==0,"canceled death gave no loot");
                phase=3;return;
            }
            if(phase==3){
                if(age%30!=0||!boss.canHit(3))return;
                parts[3].hurt(attribution,1000);
                if(deathEvents<2)return;
                check(deathEvents==2&&boss.getPose()==net.minecraft.world.entity.Pose.DYING&&!boss.isAlive(),"second real core hit committed exactly once");
                check(java.util.Arrays.stream(eyes).noneMatch(id->world.getEntity(id) instanceof dev.riftstrata.moon.MoonTrueEye eye&&eye.isAlive()),"true eyes cleared after commit");
                var immediate=boss.saveWithoutId(new CompoundTag());
                check(immediate.getFloat("Health")==0&&immediate.getShort("DeathTime")==0&&immediate.getBoolean(COMMIT),"true immediate commit is persisted");
                export("moonqa-committed-immediate.dat",immediate);
                committedAt=world.getGameTime();
                phase=4;return;
            }
            if(world.getGameTime()-committedAt>=6){
                check(ownedLuminite()==4&&deathEvents==2,"only four real luminite once");
                var raw=new CompoundTag();boss.saveWithoutId(raw);
                check(raw.getFloat("Health")==0&&raw.getShort("DeathTime")>=6&&raw.getBoolean(COMMIT),"capture exact native in-progress corpse");
                export("moonqa-native-corpse.dat",raw);
                System.out.println("MOONQA_COMMITTED loot="+ownedLuminite()+" rawHealth="+raw.getFloat("Health")+" nativeDeathTime="+raw.getShort("DeathTime"));
                stop(true,"canceled native death preserves eyes, subsequent true core committed once and awarded four");
            }
        }catch(Exception x){stop(false,x.toString());}
    }
}
