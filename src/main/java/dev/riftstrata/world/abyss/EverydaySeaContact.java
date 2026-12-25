package dev.riftstrata.world.abyss;

import dev.riftstrata.Riftstrata;
import dev.riftstrata.world.crafts.CraftsMaterials;
import dev.riftstrata.world.wayfinding.VillageWayfinding;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.EntityEvent;
import net.minecraftforge.event.entity.EntityTeleportEvent;
import net.minecraftforge.event.entity.player.ItemFishedEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Two bounded natural ocean contacts: one existing salvage on a real fish
 * catch, and a chart fragment only at a witnessed native wreck.
 * No terrain requests, chest mutation, entity births, persistent scans or maps
 * to a wreck's guessed center. Existing native navigation owns the sea-city lead.
 */
@Mod.EventBusSubscriber(modid=Riftstrata.ID)
public final class EverydaySeaContact {
    private static final ResourceLocation SALVAGE=id("long_night/trail/sea_salvage"),CHART=id("long_night/trail/wreck_chart");
    private static final ResourceLocation WRECK=id("abyss/large_wreck"),SEA_CITY=id("deep_sea_trench");
    private static final int[][] MASTS={{20,30,28},{49,32,30},{81,27,25}};
    private record Pending(ServerLevel origin,ItemFishedEvent event,int before,long tick,boolean salvage,boolean chart) {}
    private record BoatGate(long next, Long lastRoot) {}
    private record Wreck(long root,BlockPos mast) {}
    private static final Map<UUID,Pending> FISHING=new HashMap<>();
    private static final Map<UUID,BoatGate> BOATS=new HashMap<>();
    private EverydaySeaContact(){}
    private static ResourceLocation id(String s){return new ResourceLocation(Riftstrata.ID,s);}
    private static boolean recipient(ServerPlayer p){
        return p.serverLevel().dimension().equals(Level.OVERWORLD)&&p.isAlive()&&!p.isRemoved()
            &&!p.isCreative()&&!p.isSpectator()&&!(p instanceof FakePlayer)&&p.connection!=null
            &&p.connection.isAcceptingMessages()&&p.serverLevel().getServer().isSameThread()
            &&p.serverLevel().getServer().getPlayerList().getPlayer(p.getUUID())==p;
    }
    private static boolean available(ServerPlayer p,ResourceLocation id){
        var a=p.serverLevel().getServer().getAdvancements().getAdvancement(id);
        return a!=null&&!p.getAdvancements().getOrStartProgress(a).isDone();
    }
    private static void complete(ServerPlayer p,ResourceLocation id){
        var a=p.serverLevel().getServer().getAdvancements().getAdvancement(id);
        if(a!=null&&!p.getAdvancements().getOrStartProgress(a).isDone())p.getAdvancements().award(a,"observed");
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void fish(ItemFishedEvent e){
        if(!(e.getEntity() instanceof ServerPlayer p)||!recipient(p)||e.getHookEntity().getPlayerOwner()!=p
            ||e.getHookEntity().level()!=p.level()||FISHING.containsKey(p.getUUID())
            ||e.getDrops().stream().noneMatch(s->s.is(ItemTags.FISHES)))return;
        var l=p.serverLevel();var hook=e.getHookEntity();BlockPos at=hook.blockPosition();
        if((!wet(l,at)&&!wet(l,at.below()))||!ocean(l,at))return;
        boolean salvage=available(p,SALVAGE);
        boolean chart=available(p,CHART)&&nearby(l,at,null)!=null;
        // Reject duplicated drops delivered by another compatible loot modifier.
        salvage&=e.getDrops().stream().noneMatch(s->s.is(CraftsMaterials.SCRAP_COPPER_PARTS.get()));
        chart&=e.getDrops().stream().noneMatch(s->s.hasTag()&&s.getTag().getBoolean("RiftstrataWreckClue"));
        if(!salvage&&!chart)return;
        if(salvage)e.getDrops().add(new ItemStack(CraftsMaterials.SCRAP_COPPER_PARTS.get()));
        if(chart){
            ItemStack book=VillageWayfinding.newClueBook(l,at,SEA_CITY);
            book.getOrCreateTag().putBoolean("RiftstrataWreckClue",true);
            e.getDrops().add(book);
        }
        // Forge's fishing event precedes native retrieval. Do not spend the
        // hidden observation if the event was canceled; only a real fish stat
        // increment in this actual player's retrieval completes it.
        var stat=Stats.CUSTOM.get(Stats.FISH_CAUGHT);int before=p.getStats().getValue(stat);
        var server=l.getServer();UUID who=p.getUUID();long now=l.getGameTime();var token=new Pending(l,e,before,now,salvage,chart);
        FISHING.put(who,token);
        server.tell(new TickTask(server.getTickCount(),()->{
            if(FISHING.get(who)!=token)return;
            var actual=server.getPlayerList().getPlayer(who);
            // A native logout/clone handler settles the original actual player before its
            // state is saved. Do not drop a successful retrieval just because the connection closed.
            if(actual!=null)settle(actual,token);
            else FISHING.remove(who,token);
        }));
    }
    private static void settle(ServerPlayer actual,Pending token){
        var who=actual.getUUID();if(!FISHING.remove(who,token))return;
        if(token.event().getEntity()!=actual||token.event().isCanceled()
            ||actual instanceof FakePlayer||token.origin().getServer()!=actual.serverLevel().getServer()
            ||token.origin().getGameTime()>token.tick()+10
            ||actual.getStats().getValue(Stats.CUSTOM.get(Stats.FISH_CAUGHT))<=token.before())return;
        // The real native reward must still be in Forge's actual drop list; a later
        // canceled or removed result never consumes the one-time observation.
        if(token.salvage()&&token.event().getDrops().stream().anyMatch(drop->drop.is(CraftsMaterials.SCRAP_COPPER_PARTS.get())&&drop.getCount()==1))complete(actual,SALVAGE);
        if(token.chart()&&token.event().getDrops().stream().anyMatch(drop->drop.hasTag()&&drop.getTag().getBoolean("RiftstrataWreckClue")&&drop.getCount()==1))complete(actual,CHART);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void boat(EntityEvent.EnteringSection e){
        if(!(e.getEntity() instanceof ServerPlayer p)||!recipient(p)||!e.didChunkChange()
            ||!(p.getVehicle() instanceof Boat b)||!b.isAlive()||!b.isInWater())return;
        var old=e.getOldPos();var next=e.getNewPos();int dx=Math.abs(next.x()-old.x()),dz=Math.abs(next.z()-old.z());
        if(dx+dz==0||dx>1||dz>1)return;
        double move=b.position().subtract(new Vec3(b.xo,b.yo,b.zo)).horizontalDistanceSqr();
        if(move<.0025||move>4)return;
        var l=p.serverLevel();if(!ocean(l,b.blockPosition()))return;
        UUID who=p.getUUID();long now=l.getGameTime();var before=BOATS.get(who);
        if(before!=null&&now<before.next())return;
        var gate=new BoatGate(now+200,before==null?null:before.lastRoot());BOATS.put(who,gate);
        var server=l.getServer();Vec3 start=b.position();UUID boat=b.getUUID();
        server.tell(new TickTask(server.getTickCount(),()->{
            var actual=server.getPlayerList().getPlayer(who);
            if(BOATS.get(who)!=gate||actual==null||!recipient(actual)||actual.level()!=l
                ||!(actual.getVehicle() instanceof Boat moving)||!moving.getUUID().equals(boat)
                ||!moving.isInWater()||moving.position().distanceToSqr(start)>16||l.getGameTime()>now+10)return;
            var wreck=nearby(l,moving.blockPosition(),actual);
            if(wreck==null||java.util.Objects.equals(gate.lastRoot(),wreck.root()))return;
            BOATS.put(who,new BoatGate(gate.next(),wreck.root()));
            // It is already in the player's ordinary line of sight.
            // Keep the clue transient; do not make a permanent waypoint or HUD.
            actual.displayClientMessage(Component.translatable("riftstrata.daily.wreck_sighting"),true);
        }));
    }
    @SubscribeEvent public static void teleport(EntityTeleportEvent e){
        if(e.getEntity() instanceof ServerPlayer p&&recipient(p))holdBoat(p);
    }
    private static void holdBoat(ServerPlayer p){
        var old=BOATS.get(p.getUUID());BOATS.put(p.getUUID(),new BoatGate(p.serverLevel().getGameTime()+200,old==null?null:old.lastRoot()));
    }
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent e){
        if(e.getEntity() instanceof ServerPlayer p&&!(p instanceof FakePlayer)){
            var pending=FISHING.get(p.getUUID());if(pending!=null)settle(p,pending);holdBoat(p);
        }
    }
    @SubscribeEvent public static void clone(PlayerEvent.Clone e){
        if(e.getOriginal() instanceof ServerPlayer original&&!(original instanceof FakePlayer)){
            var pending=FISHING.get(original.getUUID());if(pending!=null)settle(original,pending);
        }
        if(e.getEntity() instanceof ServerPlayer p&&!(p instanceof FakePlayer))holdBoat(p);
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){
        var who=e.getEntity().getUUID();
        if(e.getEntity() instanceof ServerPlayer p&&!(p instanceof FakePlayer)){
            var pending=FISHING.get(who);if(pending!=null)settle(p,pending);
        }else FISHING.remove(who);
        BOATS.remove(who);
    }
    @SubscribeEvent public static void stop(net.minecraftforge.event.server.ServerStoppedEvent e){FISHING.clear();BOATS.clear();}

    private static boolean ocean(ServerLevel l,BlockPos p){
        var c=l.getChunkSource().getChunkNow(p.getX()>>4,p.getZ()>>4);
        return c!=null&&!l.isOutsideBuildHeight(p)&&c.getNoiseBiome(p.getX()>>2,p.getY()>>2,p.getZ()>>2).is(BiomeTags.IS_OCEAN);
    }
    private static boolean wet(ServerLevel l,BlockPos p){
        var c=l.getChunkSource().getChunkNow(p.getX()>>4,p.getZ()>>4);
        return c!=null&&!l.isOutsideBuildHeight(p)&&c.getFluidState(p).is(FluidTags.WATER);
    }
    private static Wreck nearby(ServerLevel l,BlockPos at,ServerPlayer observer){
        var structure=l.registryAccess().registryOrThrow(Registries.STRUCTURE).get(WRECK);
        if(structure==null)return null;
        var chunks=l.getChunkSource();int cx=at.getX()>>4,cz=at.getZ()>>4;
        Set<Long> roots=new HashSet<>();Wreck best=null;
        // Nine actual loaded neighbors, at most four discovered native roots.
        for(int x=cx-1;x<=cx+1;x++)for(int z=cz-1;z<=cz+1;z++){
            var chunk=chunks.getChunkNow(x,z);if(chunk==null)continue;
            var refs=chunk.getReferencesForStructure(structure);
            if(refs.size()>4)continue;
            var own=chunk.getStartForStructure(structure);
            if(own!=null&&own.isValid()&&roots.size()<4&&roots.add(chunk.getPos().toLong()))
                best=better(at,best,witness(l,at,observer,own,chunk));
            for(long ref:refs){
                if(roots.size()>=4||!roots.add(ref))continue;
                var root=chunks.getChunkNow(ChunkPos.getX(ref),ChunkPos.getZ(ref));
                if(root==null)continue;
                best=better(at,best,witness(l,at,observer,root.getStartForStructure(structure),root));
            }
        }
        return best;
    }
    private static Wreck better(BlockPos at,Wreck a,Wreck b){
        return b!=null&&(a==null||b.mast().distSqr(at)<a.mast().distSqr(at))?b:a;
    }
    private static Wreck witness(ServerLevel l,BlockPos at,ServerPlayer observer,StructureStart st,LevelChunk root){
        if(st==null||!st.getChunkPos().equals(root.getPos())||!MarineAdaptivePiece.completeWreck(st)
            ||!(st.getPieces().get(0) instanceof MarineAdaptivePiece part))return null;
        Wreck best=null;
        for(int[] pair:MASTS){
            BlockPos mast=local(part,pair[0],pair[1],16),beam=local(part,pair[0],pair[2],17);
            long dx=(long)mast.getX()-at.getX(),dz=(long)mast.getZ()-at.getZ();
            if(dx*dx+dz*dz>36*36||Math.abs(mast.getY()-at.getY())>16
                ||!l.getWorldBorder().isWithinBounds(mast)||!l.getWorldBorder().isWithinBounds(beam))continue;
            var a=l.getChunkSource().getChunkNow(mast.getX()>>4,mast.getZ()>>4);
            var b=l.getChunkSource().getChunkNow(beam.getX()>>4,beam.getZ()>>4);
            if(a==null||b==null||!part.authoredBox().isInside(mast)||!part.authoredBox().isInside(beam))continue;
            var m=a.getBlockState(mast);var n=b.getBlockState(beam);
            Direction.Axis beamAxis=part.getRotation().rotate(Direction.SOUTH).getAxis();
            if(!m.is(Blocks.STRIPPED_SPRUCE_LOG)||m.getValue(BlockStateProperties.AXIS)!=Direction.Axis.Y
                ||!n.is(Blocks.STRIPPED_DARK_OAK_LOG)||n.getValue(BlockStateProperties.AXIS)!=beamAxis
                ||!MarinePlacementWitness.proves(l,a,st,part)||!MarinePlacementWitness.proves(l,b,st,part))continue;
            if(observer!=null&&(mast.getY()<l.getSeaLevel()||!a.getBlockState(mast.above()).isAir()
                ||!visible(l,observer,mast)))continue;
            best=better(at,best,new Wreck(st.getChunkPos().toLong(),mast));
        }
        return best;
    }
    private static BlockPos local(MarineAdaptivePiece p,int x,int y,int z){
        return p.getPosition().offset(StructureTemplate.transform(new BlockPos(x,y,z),Mirror.NONE,p.getRotation(),BlockPos.ZERO));
    }
    private static boolean visible(ServerLevel l,ServerPlayer p,BlockPos mast){
        var from=p.getEyePosition();var to=Vec3.atCenterOf(mast);var delta=to.subtract(from);
        if(delta.lengthSqr()>36*36||p.getLookAngle().dot(delta.normalize())<.15)return false;
        var q=BlockPos.containing(from);
        for(int x=(Math.min(q.getX(),mast.getX())-1)>>4;x<=((Math.max(q.getX(),mast.getX())+1)>>4);x++)
            for(int z=(Math.min(q.getZ(),mast.getZ())-1)>>4;z<=((Math.max(q.getZ(),mast.getZ())+1)>>4);z++)
                if(l.getChunkSource().getChunkNow(x,z)==null)return false;
        var hit=l.clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        return hit.getType()==HitResult.Type.BLOCK&&hit.getBlockPos().equals(mast);
    }
}
