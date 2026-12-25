package dev.riftstrata.world.badlands;

import com.google.gson.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.ForgeEventFactory;

/** Finite authored guards, only at the source feet of a locally witnessed
 * town. The existing atmosphere owns the persisted one-shot encounter state. */
public final class BadlandsProductionEncounters {
    public enum Attempt { SPAWNED, RETRY_OCCUPIED, RETRY_NOT_READY, SKIP }
    private record Site(ResourceLocation type,BlockPos local){}
    private static final Set<String> TYPES=Set.of("corpse_dog","ash_feather_hunter","bone_stitcher",
            "red_clad_ghost","bell_keeper","silent_miner","acid_beetle","lampless_watchman","stele_bearer");
    private static final org.slf4j.Logger LOG=com.mojang.logging.LogUtils.getLogger();
    private static Map<String,List<Site>> load(){
        try(var in=BadlandsProductionEncounters.class.getResourceAsStream("/data/riftstrata/badlands_production/integration.json")){
            if(in==null)throw new IOException("missing canonical encounter source");
            var areas=JsonParser.parseString(new String(in.readAllBytes(),StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonObject("areas");
            var map=new HashMap<String,List<Site>>();var points=new HashSet<BlockPos>();int total=0;
            for(var e:areas.entrySet()){
                var sites=new ArrayList<Site>();
                for(var row:e.getValue().getAsJsonObject().getAsJsonArray("spawn_feet")){
                    var site=row.getAsJsonObject();var key=new ResourceLocation(site.get("entity").getAsString());var a=site.getAsJsonArray("block");
                    var p=new BlockPos(a.get(0).getAsInt(),a.get(1).getAsInt(),a.get(2).getAsInt());
                    if(!key.getNamespace().equals("riftstrata")||!TYPES.contains(key.getPath())||!points.add(p)
                            ||p.getX()<0||p.getX()>=224||p.getZ()<0||p.getZ()>=224||p.getY()<1||p.getY()>=112)
                        throw new IOException("illegal source guardian "+row);
                    sites.add(new Site(key,p));total++;
                }
                map.put(e.getKey(),List.copyOf(sites));
            }
            if(map.size()!=14||total!=21)throw new IOException("incomplete guardian roster");
            return Map.copyOf(map);
        }catch(Exception e){throw new IllegalStateException("Badlands authored encounters",e);}
    }
    private static final class Source { static final Map<String,List<Site>> SITES=load(); }
    private static boolean owns(ServerLevel l,BadlandsProductionTown.Instance i,BlockPos p){
        var c=l.getChunkSource().getChunkNow(p.getX()>>4,p.getZ()>>4);
        return c!=null&&BadlandsProductionTown.loadedInstance(l,c).filter(i::equals).isPresent();
    }
    private static boolean loaded(ServerLevel l,AABB box){
        for(int x=(int)Math.floor(box.minX-1)>>4;x<=(int)Math.floor(box.maxX+1)>>4;x++)
            for(int z=(int)Math.floor(box.minZ-1)>>4;z<=(int)Math.floor(box.maxZ+1)>>4;z++)
                if(l.getChunkSource().getChunkNow(x,z)==null)return false;
        return true;
    }
    private static UUID uuid(ServerLevel l,BadlandsProductionTown.Instance i,String area,int index){
        return UUID.nameUUIDFromBytes(("riftstrata:town_guard/"+l.dimension().location()+"/"+l.getSeed()+"/"+i.root().toLong()+"/"+
                i.origin().asLong()+"/"+i.rotation()+"/"+i.version()+"/"+area+"/"+index).getBytes(StandardCharsets.UTF_8));
    }
    private static boolean liveNear(ServerLevel l,BlockPos p,int radius){
        return l.players().stream().anyMatch(a->a.isAlive()&&a.gameMode.getGameModeForPlayer()==net.minecraft.world.level.GameType.SURVIVAL
                &&a.distanceToSqr(p.getX()+.5,p.getY()+.5,p.getZ()+.5)<=radius*radius);
    }
    private static boolean eligible(ServerLevel l,BlockPos p){
        return l.getDifficulty()!=Difficulty.PEACEFUL&&l.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING)
                &&liveNear(l,p,40);
    }
    public static boolean awaitingEntityTicks(ServerLevel l,BadlandsProductionTown.Instance i,String area,int n){
        var sites=Source.SITES.get(area);
        if(sites==null||n<0||n>=sites.size()||!i.valid())return false;
        var p=i.world(sites.get(n).local());
        return eligible(l,p)&&(!l.isPositionEntityTicking(p)||!owns(l,i,p));
    }
    public static Attempt attempt(ServerLevel l,BadlandsProductionTown.Instance i,String area,int siteIndex){
        var sites=Source.SITES.get(area);if(sites==null||siteIndex<0||siteIndex>=sites.size()||!i.valid())return Attempt.SKIP;
        var site=sites.get(siteIndex);var p=i.world(site.local());UUID id=uuid(l,i,area,siteIndex);
        // Entity-ticking is required before consulting the native UUID index.
        // No tickets are ever requested. Retrying the same exact site is safe.
        if(!eligible(l,p))return Attempt.SKIP;
        if(!l.isPositionEntityTicking(p)||!owns(l,i,p))return Attempt.RETRY_NOT_READY;
        var old=l.getEntity(id);
        if(old!=null)return old.getType()==BuiltInRegistries.ENTITY_TYPE.get(site.type())?Attempt.SPAWNED:Attempt.SKIP;
        if(liveNear(l,p,4))return Attempt.RETRY_OCCUPIED;
        var type=BuiltInRegistries.ENTITY_TYPE.getOptional(site.type()).orElse(null);
        if(type==null||!(type.create(l) instanceof Mob mob))return Attempt.SKIP;
        mob.setUUID(id);mob.setPersistenceRequired();
        if(!owns(l,i,p.below()))return Attempt.RETRY_NOT_READY;
        // Exact source foot cell. A carpet has a physical 1/16 top and the
        // 1.05-wide stele needs a small within-cell lateral alignment. Neither
        // case changes the authored block or searches a different spawn site.
        var floor=l.getBlockState(p.below());var foot=l.getBlockState(p);
        if(!floor.isFaceSturdy(l,p.below(),net.minecraft.core.Direction.UP)||floor.is(Blocks.MAGMA_BLOCK)
                ||!l.getFluidState(p).isEmpty())return Attempt.SKIP;
        double dy=foot.getBlock() instanceof net.minecraft.world.level.block.CarpetBlock?1.0/16:0;
        AABB box=null;
        for(double[] delta:new double[][]{{0,0},{0,-.12},{.12,0},{0,.12},{-.12,0}}){
            mob.moveTo(p.getX()+.5+delta[0],p.getY()+dy,p.getZ()+.5+delta[1],i.world(net.minecraft.core.Direction.SOUTH).toYRot(),0);
            var trial=mob.getBoundingBox();
            if(!loaded(l,trial))return Attempt.RETRY_NOT_READY;
            if(l.getWorldBorder().isWithinBounds(trial)&&!l.getBlockCollisions(mob,trial).iterator().hasNext()){box=trial;break;}
        }
        if(box==null)return Attempt.SKIP;
        if(!l.getEntities(mob,box,e->e.isAlive()).isEmpty())return Attempt.RETRY_OCCUPIED;
        ForgeEventFactory.onFinalizeSpawn(mob,l,l.getCurrentDifficultyAt(p),MobSpawnType.STRUCTURE,null,null);
        if(mob.isSpawnCancelled()||!mob.getUUID().equals(id)||!mob.blockPosition().equals(p)||!mob.isAlive()
                ||!mob.isPersistenceRequired()||!loaded(l,mob.getBoundingBox())||!l.noCollision(mob,mob.getBoundingBox()))return Attempt.SKIP;
        mob.restrictTo(p,area.equals("gate")||area.equals("station")?16:12);
        if(!l.addFreshEntity(mob))return Attempt.SKIP;
        LOG.info("RIFTSTRATA_BADLANDS_GUARD root={} area={} site={} uuid={} type={} pos={}",i.root(),area,siteIndex,id,site.type(),p);
        return Attempt.SPAWNED;
    }
}
