package dev.riftstrata.world.longnight;

import dev.riftstrata.Riftstrata;
import dev.riftstrata.world.wayfinding.DirectionCue;
import dev.riftstrata.world.reshape.AdaptiveSurfacePiece;
import dev.riftstrata.world.wayfinding.Wayfinding;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.StairsShape;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.EntityEvent;
import net.minecraftforge.event.entity.EntityTeleportEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** One optional first visible surface landmark, driven only by real horizontal section changes. */
@Mod.EventBusSubscriber(modid=Riftstrata.ID)
public final class FirstSurfaceTrail {
    private static final ResourceLocation LANDMARK = id("long_night/trail/surface_landmark");
    private static final ResourceLocation WOOD = id("long_night/trail/wood");
    private static final ResourceLocation MINE = id("long_night/trail/mine");
    private record Gate(long until) {}
    private static final Map<UUID,Gate> NEXT = new HashMap<>();
    private record Pair(BlockPos a, Block first, BlockPos b, Block second,
                        @javax.annotation.Nullable BlockState exactFirst,@javax.annotation.Nullable BlockState exactSecond) {
        Pair(BlockPos a,Block first,BlockPos b,Block second){this(a,first,b,second,null,null);}
        Pair(BlockPos a,BlockState first,BlockPos b,BlockState second){this(a,first.getBlock(),b,second.getBlock(),first,second);}
    }
    private record Site(ResourceLocation structure,String template,String family,String text,Pair[] signatures,boolean modernOnly) {
        Site(ResourceLocation structure,String template,String family,String text,Pair[] signatures){this(structure,template,family,text,signatures,false);}
    }
    private static BlockState campRoof(Direction facing){
        return Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,facing)
            .setValue(BlockStateProperties.HALF,Half.BOTTOM).setValue(BlockStateProperties.STAIRS_SHAPE,StairsShape.STRAIGHT)
            .setValue(BlockStateProperties.WATERLOGGED,false);
    }
    private static BlockState campBeam(){return Blocks.SPRUCE_LOG.defaultBlockState().setValue(BlockStateProperties.AXIS,Direction.Axis.Z);}
    private record Witness(BlockPos at,String text) {}
    private static final Site[] SITES = {
        new Site(id("facility/abandoned_farm"),"riftstrata:facility/abandoned_farm","abandoned_farm","surface_farm",new Pair[]{
            new Pair(new BlockPos(10,5,3),Blocks.OAK_PLANKS,new BlockPos(10,4,3),Blocks.OAK_LOG),
            new Pair(new BlockPos(2,5,14),Blocks.OAK_PLANKS,new BlockPos(2,4,14),Blocks.OAK_LOG)}),
        new Site(id("ancient_watchtower"),"riftstrata:ancient/watchtower","watchtower","surface_tower",new Pair[]{
            new Pair(new BlockPos(3,4,0),Blocks.CUT_COPPER,new BlockPos(2,1,0),Blocks.YELLOW_WOOL),
            new Pair(new BlockPos(3,4,6),Blocks.CUT_COPPER,new BlockPos(2,1,6),Blocks.YELLOW_WOOL)}),
        // First ordinary sighting of the native forest camp. Two distinct
        // actual opposite roof/beam pairs from the unchanged source asset;
        // require the adaptive writer's real clip witness, not stock lookalikes.
        new Site(id("long_night/forest_hunting_camp"),"riftstrata:long_night/forest_hunting_camp","forest_hunting_camp","surface_hunting_camp",new Pair[]{
            new Pair(new BlockPos(1,5,10),campRoof(Direction.EAST),new BlockPos(2,5,11),campBeam()),
            new Pair(new BlockPos(10,5,18),campRoof(Direction.WEST),new BlockPos(9,5,19),campBeam())},true)
    };
    private FirstSurfaceTrail() {}
    private static ResourceLocation id(String path){return new ResourceLocation(Riftstrata.ID,path);}
    private static boolean done(ServerPlayer p,ResourceLocation key){
        var a=p.serverLevel().getServer().getAdvancements().getAdvancement(key);
        return a!=null&&p.getAdvancements().getOrStartProgress(a).isDone();
    }
    private static boolean recipient(ServerPlayer p){
        return p.serverLevel().dimension().equals(Level.OVERWORLD)&&p.isAlive()&&!p.isRemoved()
                &&!p.isCreative()&&!p.isSpectator()&&!(p instanceof FakePlayer)&&p.connection!=null
                &&p.connection.isAcceptingMessages();
    }
    private static boolean walking(ServerPlayer p){
        return recipient(p)&&!p.isPassenger()&&!p.isSleeping()&&!p.isFallFlying()&&!p.getAbilities().flying
                &&!p.isInWater()&&!p.isSwimming()&&p.onGround();
    }
    private static boolean eligible(ServerPlayer p){
        return walking(p)&&(done(p,WOOD)||done(p,MINE))&&!done(p,LANDMARK)&&!Wayfinding.hasActiveFollow(p);
    }
    private static boolean remember(ServerPlayer p){
        if(!recipient(p)||done(p,LANDMARK))return false;
        var a=p.serverLevel().getServer().getAdvancements().getAdvancement(LANDMARK);
        return a!=null&&p.getAdvancements().award(a,"observed");
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void section(EntityEvent.EnteringSection event){
        if(!(event.getEntity() instanceof ServerPlayer p)||!p.serverLevel().getServer().isSameThread()
                ||!event.didChunkChange()||!eligible(p))return;
        var old=event.getOldPos();var next=event.getNewPos();
        int dx=Math.abs(next.x()-old.x()), dz=Math.abs(next.z()-old.z());
        if(dx+dz==0||dx>1||dz>1)return;
        // Approximate prior-tick real movement rather than a coordinate jump.
        Vec3 pos=p.position(),prior=new Vec3(p.xo,p.yo,p.zo);
        double horizontal=pos.subtract(prior).horizontalDistanceSqr();
        if(horizontal<.0025||horizontal>2.25||Math.abs(pos.y-prior.y)>1.25)return;
        var server=p.serverLevel().getServer();
        long now=p.serverLevel().getGameTime();UUID who=p.getUUID();
        var previous=NEXT.get(who);
        if(previous!=null&&now<previous.until())return;
        var scheduled=new Gate(now+80);NEXT.put(who,scheduled);
        // No player/level retained in a queue. Recheck connection, position and eligibility after event dispatch.
        server.tell(new TickTask(server.getTickCount(),()->{
            var actual=server.getPlayerList().getPlayer(who);
            if(NEXT.get(who)!=scheduled||actual==null||!eligible(actual)||actual.position().distanceToSqr(pos)>9)return;
            var level=actual.serverLevel();
            if(level.getGameTime()<now||level.getGameTime()>now+10)return;
            var witness=localWitness(level,actual);
            if(witness!=null&&remember(actual))
                DirectionCue.pointArea(actual,witness.at(),Component.translatable("riftstrata.long_night.trail."+witness.text()),ParticleTypes.ASH);
        }));
    }
    @SubscribeEvent
    public static void teleport(EntityTeleportEvent e){
        if(e.getEntity() instanceof ServerPlayer p&&!(p instanceof FakePlayer)&&p.serverLevel().getServer().isSameThread()
                &&p.serverLevel().getServer().getPlayerList().getPlayer(p.getUUID())==p)
            NEXT.put(p.getUUID(),new Gate(p.serverLevel().getGameTime()+80));
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){NEXT.remove(e.getEntity().getUUID());}
    @SubscribeEvent public static void changedDimension(PlayerEvent.PlayerChangedDimensionEvent e){
        if(e.getEntity() instanceof ServerPlayer p&&!(p instanceof FakePlayer))NEXT.put(p.getUUID(),new Gate(p.serverLevel().getGameTime()+80));
    }

    @SubscribeEvent public static void clone(PlayerEvent.Clone e){
        if(e.getEntity() instanceof ServerPlayer p&&!(p instanceof FakePlayer))NEXT.put(p.getUUID(),new Gate(p.serverLevel().getGameTime()+80));
    }
    @SubscribeEvent public static void stopped(net.minecraftforge.event.server.ServerStoppedEvent e){NEXT.clear();}

    private static Witness localWitness(ServerLevel level,ServerPlayer p){
        var chunks=level.getChunkSource();var registry=level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        Witness best=null;
        for(Site site:SITES){
            var type=registry.get(site.structure());if(type==null)continue;
            Set<Long> visitedRoots=new HashSet<>(),references=new HashSet<>();
            int cx=p.chunkPosition().x,cz=p.chunkPosition().z;
            for(int x=cx-1;x<=cx+1;x++)for(int z=cz-1;z<=cz+1;z++){
                var chunk=chunks.getChunkNow(x,z);if(chunk==null)continue;
                long key=chunk.getPos().toLong();
                if(visitedRoots.add(key))best=better(p,best,witness(level,p,site,chunk,chunk.getStartForStructure(type)));
                var refs=chunk.getReferencesForStructure(type);
                if(refs.size()>4)continue;
                long[] sorted=refs.toLongArray();Arrays.sort(sorted);
                for(long ref:sorted){
                    if(visitedRoots.contains(ref)||references.size()>=4)continue;
                    references.add(ref);visitedRoots.add(ref);
                    var root=chunks.getChunkNow(ChunkPos.getX(ref),ChunkPos.getZ(ref));
                    if(root!=null)best=better(p,best,witness(level,p,site,root,root.getStartForStructure(type)));
                }
            }
        }
        return best;
    }
    private static Witness better(ServerPlayer p,Witness a,Witness b){
        if(b==null)return a;
        return a==null||b.at().distSqr(p.blockPosition())<a.at().distSqr(p.blockPosition())?b:a;
    }
    private static Witness witness(ServerLevel l,ServerPlayer p,Site site,LevelChunk owner,StructureStart start){
        if(start==null||!start.isValid()||!start.getChunkPos().equals(owner.getPos())||start.getPieces().size()!=1
                ||!(start.getPieces().get(0) instanceof PoolElementStructurePiece piece)
                ||!(piece.getElement() instanceof SinglePoolElement el))return null;
        // The modern adaptive writer may have an authentic start even if this
        // particular local feature clip was held. A pair of coincidental stock
        // blocks alone must not consume the player's lifetime first-landmark cue.
        if(owner.getStartForStructure(start.getStructure())!=start)return null;
        AdaptiveSurfacePiece modern=piece instanceof AdaptiveSurfacePiece a?a:null;
        if(modern!=null&&(!modern.validSurface()||!modern.rootChunk().equals(owner.getPos())
                ||!modern.structureId().equals(site.structure().toString())
                ||!modern.nativeFamily().equals(site.family())||!modern.templateId().equals(site.template())))return null;
        if(modern==null&&(site.modernOnly()||piece.getClass()!=PoolElementStructurePiece.class))return null;
        var box=start.getBoundingBox();BlockPos feet=p.blockPosition();
        if(feet.getX()<box.minX()-32||feet.getX()>box.maxX()+32||feet.getZ()<box.minZ()-32||feet.getZ()>box.maxZ()+32
                ||feet.getY()<box.minY()-12||feet.getY()>box.maxY()+12)return null;
        var tag=SinglePoolElement.CODEC.encodeStart(RegistryOps.create(NbtOps.INSTANCE,l.registryAccess()),el).result();
        if(tag.isEmpty()||!(tag.get() instanceof CompoundTag typed)||!site.template().equals(typed.getString("location")))return null;
        Witness best=null;
        for(Pair pair:site.signatures()){
            BlockPos a=world(piece,pair.a()),b=world(piece,pair.b());
            if(!piece.getBoundingBox().isInside(a)||!piece.getBoundingBox().isInside(b)
                    ||!matches(l,a,pair.first(),pair.exactFirst(),piece.getRotation())
                    ||!matches(l,b,pair.second(),pair.exactSecond(),piece.getRotation()))continue;
            if(modern!=null){
                var ac=l.getChunkSource().getChunkNow(a.getX()>>4,a.getZ()>>4);
                var bc=l.getChunkSource().getChunkNow(b.getX()>>4,b.getZ()>>4);
                if(!modern.authoredBox().isInside(a)||!modern.authoredBox().isInside(b)
                        ||!modern.loadedWitness(l,ac)||!modern.loadedWitness(l,bc))continue;
            }
            if(visible(l,p,a))best=better(p,best,new Witness(a,site.text()));
            if(visible(l,p,b))best=better(p,best,new Witness(b,site.text()));
        }
        return best;
    }
    private static BlockPos world(PoolElementStructurePiece p,BlockPos local){
        return p.getPosition().offset(StructureTemplate.transform(local,Mirror.NONE,p.getRotation(),BlockPos.ZERO));
    }
    private static boolean matches(ServerLevel l,BlockPos p,Block expected,@javax.annotation.Nullable BlockState exact,Rotation rotation){
        if(l.isOutsideBuildHeight(p)||!l.getWorldBorder().isWithinBounds(p))return false;
        var c=l.getChunkSource().getChunkNow(p.getX()>>4,p.getZ()>>4);
        if(c==null)return false;
        var actual=c.getBlockState(p);
        return actual.is(expected)&&(exact==null||actual.equals(exact.rotate(rotation)));
    }
    private static boolean visible(ServerLevel l,ServerPlayer p,BlockPos at){
        var eye=p.getEyePosition();var to=Vec3.atCenterOf(at);var delta=to.subtract(eye);
        if(delta.horizontalDistanceSqr()>32*32||Math.abs(delta.y)>12)return false;
        BlockPos from=BlockPos.containing(eye);
        // Preflight the bounded ray rectangle plus one block of padding for DDA/collision adjacency.
        for(int x=(Math.min(from.getX(),at.getX())-1)>>4;x<=((Math.max(from.getX(),at.getX())+1)>>4);x++)
            for(int z=(Math.min(from.getZ(),at.getZ())-1)>>4;z<=((Math.max(from.getZ(),at.getZ())+1)>>4);z++)
                if(l.getChunkSource().getChunkNow(x,z)==null)return false;
        var hit=l.clip(new ClipContext(eye,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        return hit.getType()==HitResult.Type.BLOCK&&hit.getBlockPos().equals(at);
    }
}
